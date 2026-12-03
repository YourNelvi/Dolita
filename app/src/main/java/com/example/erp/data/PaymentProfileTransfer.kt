package com.example.erp.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** Why a backup file was refused before it could touch the saved profiles. */
enum class PaymentProfileImportError {
    /** The bytes are not a Dolita backup: another JSON, a photo, a truncated file. */
    NOT_A_BACKUP,

    /** Written by a newer app version whose format this build cannot promise to read. */
    NEWER_VERSION,

    /** A valid backup that holds no profiles. */
    EMPTY,

    /** The picked file could not be opened or read. */
    UNREADABLE,

    /** Larger than any profile list could be, so it is not one. */
    TOO_LARGE
}

/** What reading a backup file produced. */
sealed interface PaymentProfileImportResult {
    data class Success(val profiles: List<PaymentProfile>) : PaymentProfileImportResult
    data class Failure(val error: PaymentProfileImportError) : PaymentProfileImportResult
}

/**
 * What an import would change.
 *
 * [added] profiles are new to the phone; [skipped] ones already had the same id
 * and stay exactly as they are. Importing never deletes or rewrites a saved
 * profile, so a stale backup cannot undo later edits.
 */
data class PaymentProfileMerge(
    val profiles: List<PaymentProfile>,
    val added: Int,
    val skipped: Int
)

/**
 * The file a user keeps when they export their payment profiles.
 *
 * The wrapper is what tells a real backup apart from any other JSON the user
 * might pick: a bare array would decode to an empty list and look like a
 * backup with nothing inside. The version lets a future build refuse a file it
 * cannot read instead of guessing at fields.
 */
@Serializable
private data class PaymentProfileBackup(
    val format: String,
    val version: Int,
    val exportedAt: String = "",
    val profiles: List<PaymentProfile>
)

/**
 * Reads and writes the backup file for the local payment profiles.
 *
 * Everything here is pure: the UI owns the file picker and the store owns the
 * phone's copy, so the same bytes can be exercised by JVM tests. Decoding is
 * total, like [PaymentProfileCodec]: a file that is not a backup becomes a
 * typed failure, never an exception and never a silent empty import.
 */
object PaymentProfileTransfer {

    const val FORMAT = "dolita.payment-profiles"
    const val VERSION = 1

    /**
     * A profile list is a few kilobytes. The bound is what keeps a mis-picked
     * video from being read into memory just to be rejected as JSON.
     */
    const val MAX_FILE_BYTES = 1024 * 1024

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encode(profiles: List<PaymentProfile>, exportedAt: Instant = Instant.now()): String =
        json.encodeToString(
            PaymentProfileBackup(
                format = FORMAT,
                version = VERSION,
                exportedAt = exportedAt.toString(),
                profiles = profiles
            )
        )

    fun decode(text: String): PaymentProfileImportResult {
        // A file edited on a desktop editor may carry a BOM; it is not part of
        // the JSON and would fail the first character.
        val cleaned = text.removePrefix("\uFEFF")
        if (cleaned.isBlank()) {
            return PaymentProfileImportResult.Failure(PaymentProfileImportError.NOT_A_BACKUP)
        }

        val backup = runCatching { json.decodeFromString<PaymentProfileBackup>(cleaned) }
            .getOrElse {
                return PaymentProfileImportResult.Failure(PaymentProfileImportError.NOT_A_BACKUP)
            }

        if (backup.format != FORMAT || backup.version < 1) {
            return PaymentProfileImportResult.Failure(PaymentProfileImportError.NOT_A_BACKUP)
        }
        if (backup.version > VERSION) {
            return PaymentProfileImportResult.Failure(PaymentProfileImportError.NEWER_VERSION)
        }

        // An entry without an id cannot be merged with anything, and two
        // entries sharing one id would make the list ambiguous. Our own
        // exports never produce either; a hand-edited file can.
        val profiles = backup.profiles
            .filter { it.id.isNotBlank() }
            .distinctBy { it.id }

        if (profiles.isEmpty()) {
            return PaymentProfileImportResult.Failure(PaymentProfileImportError.EMPTY)
        }
        return PaymentProfileImportResult.Success(profiles)
    }

    /** Bounded read, so a file picked by mistake cannot exhaust memory. */
    fun decode(stream: InputStream): PaymentProfileImportResult {
        val bytes = ByteArrayOutputStream()
        val chunk = ByteArray(8 * 1024)
        while (true) {
            val read = runCatching { stream.read(chunk) }
                .getOrElse {
                    return PaymentProfileImportResult.Failure(PaymentProfileImportError.UNREADABLE)
                }
            if (read < 0) break
            if (bytes.size() + read > MAX_FILE_BYTES) {
                return PaymentProfileImportResult.Failure(PaymentProfileImportError.TOO_LARGE)
            }
            bytes.write(chunk, 0, read)
        }
        return decode(bytes.toByteArray().toString(Charsets.UTF_8))
    }

    /**
     * Appends the profiles the phone does not have yet, in file order.
     *
     * Matching by id is what makes a re-import harmless: a profile that was
     * edited after the export keeps its newer values. The user who wants the
     * backup's version back can delete the profile and import again.
     */
    fun merge(existing: List<PaymentProfile>, imported: List<PaymentProfile>): PaymentProfileMerge {
        val known = existing.mapTo(HashSet()) { it.id }
        val incoming = imported.distinctBy { it.id }
        val fresh = incoming.filterNot { it.id in known }
        return PaymentProfileMerge(
            profiles = existing + fresh,
            added = fresh.size,
            skipped = incoming.size - fresh.size
        )
    }

    fun suggestedFileName(today: LocalDate = LocalDate.now()): String =
        "dolita-perfiles-${today.format(DateTimeFormatter.BASIC_ISO_DATE)}.json"
}
