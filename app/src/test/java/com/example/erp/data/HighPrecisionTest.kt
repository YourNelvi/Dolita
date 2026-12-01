package com.example.erp.data

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The four decimals used to be one switch for every rate. The scope replaced it
 * with a per-rate choice, and the rules that decide which card gets them are the
 * whole feature: a scope that leaks onto a rate the reader left at two decimals
 * is the bug the setting exists to fix.
 */
class HighPrecisionTest {

    private val known = listOf("usd", "eur", "usdt")

    private val prefs = FakeSharedPreferences()

    private val context: Context = object : ContextWrapper(null) {
        override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = prefs
    }

    private fun repository(): ThemeRepository =
        ThemeRepositoryImpl(ThemePreferencesImpl(context, prefs))

    @Test
    fun `all applies to every source`() {
        assertTrue(HighPrecision.appliesTo(HighPrecision.ALL, "usd"))
        assertTrue(HighPrecision.appliesTo(HighPrecision.ALL, "eur"))
        assertTrue(HighPrecision.appliesTo(HighPrecision.ALL, "usdt"))
    }

    @Test
    fun `none applies to no source`() {
        assertFalse(HighPrecision.appliesTo(HighPrecision.NONE, "usd"))
        assertFalse(HighPrecision.appliesTo(HighPrecision.NONE, "usdt"))
    }

    @Test
    fun `a source id applies only to that source`() {
        assertTrue(HighPrecision.appliesTo("usd", "usd"))
        assertFalse(
            "a scope naming the dollar must not put four decimals on the euro",
            HighPrecision.appliesTo("usd", "eur")
        )
    }

    @Test
    fun `a list applies to every listed source and to no other`() {
        assertTrue(HighPrecision.appliesTo("usd,usdt", "usd"))
        assertTrue(HighPrecision.appliesTo("usd,usdt", "usdt"))
        assertFalse(HighPrecision.appliesTo("usd,usdt", "eur"))
    }

    @Test
    fun `source matching ignores case and padding`() {
        assertTrue(HighPrecision.appliesTo("USDT", "usdt"))
        assertTrue(HighPrecision.appliesTo(" usd , usdt ", "usdt"))
    }

    @Test
    fun `a missing source never gets the extra decimals`() {
        assertFalse(HighPrecision.appliesTo(HighPrecision.ALL, null))
        assertFalse(HighPrecision.appliesTo(HighPrecision.ALL, ""))
        assertFalse(HighPrecision.appliesTo(HighPrecision.ALL, "   "))
    }

    @Test
    fun `all expands to every known source and none to no source`() {
        assertEquals(known.toSet(), HighPrecision.sourcesOf(HighPrecision.ALL, known))
        assertEquals(emptySet<String>(), HighPrecision.sourcesOf(HighPrecision.NONE, known))
    }

    @Test
    fun `a list keeps only the sources this build serves`() {
        assertEquals(
            setOf("usd", "usdt"),
            HighPrecision.sourcesOf("usd,usdt,gone", known)
        )
    }

    @Test
    fun `checking every rate collapses to all and clearing them to none`() {
        assertEquals(HighPrecision.ALL, HighPrecision.scopeOf(known, known))
        assertEquals(HighPrecision.NONE, HighPrecision.scopeOf(emptySet(), known))
    }

    @Test
    fun `a subset is stored in display order, not tap order`() {
        assertEquals("usd,usdt", HighPrecision.scopeOf(setOf("usdt", "usd"), known))
    }

    @Test
    fun `a stored scope round-trips through the dialog model`() {
        for (scope in listOf(HighPrecision.ALL, HighPrecision.NONE, "usd", "usd,usdt", "eur")) {
            assertEquals(
                scope,
                HighPrecision.scopeOf(HighPrecision.sourcesOf(scope, known), known)
            )
        }
    }

    @Test
    fun `an install without the old switch starts with no extra decimals`() = runBlocking {
        assertEquals(HighPrecision.NONE, repository().highPrecisionScope.first())
    }

    @Test
    fun `an install with the old switch on keeps four decimals everywhere`() = runBlocking {
        prefs.edit().putBoolean("high_precision_enabled", true).apply()

        assertEquals(HighPrecision.ALL, repository().highPrecisionScope.first())
    }

    @Test
    fun `an install with the old switch off keeps two decimals`() = runBlocking {
        prefs.edit().putBoolean("high_precision_enabled", false).apply()

        assertEquals(HighPrecision.NONE, repository().highPrecisionScope.first())
    }

    @Test
    fun `choosing sources survives a reload and retires the old switch`() = runBlocking {
        prefs.edit().putBoolean("high_precision_enabled", true).apply()

        repository().setHighPrecisionScope("usd,usdt")

        assertEquals(
            "a new repository must read the stored scope, not the migrated switch",
            "usd,usdt",
            repository().highPrecisionScope.first()
        )
        assertFalse(
            "the migrated switch must be gone, or a later read could bring back every rate",
            prefs.contains("high_precision_enabled")
        )
    }
}
