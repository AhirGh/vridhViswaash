package app.saathi.elder.ui.pages

import app.saathi.elder.data.Lang
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OemBatteryAndStringsTest {

    @Test
    fun classifiesKnownIndianOemManufacturers() {
        assertEquals(OemFamily.XIAOMI, OemBatteryGuide.classify("Xiaomi"))
        assertEquals(OemFamily.XIAOMI, OemBatteryGuide.classify("Redmi"))
        assertEquals(OemFamily.REALME, OemBatteryGuide.classify("realme"))
        assertEquals(OemFamily.VIVO, OemBatteryGuide.classify("vivo"))
        assertEquals(OemFamily.OPPO, OemBatteryGuide.classify("OnePlus"))
        assertEquals(OemFamily.SAMSUNG, OemBatteryGuide.classify("samsung"))
        assertEquals(OemFamily.GENERIC, OemBatteryGuide.classify("Google"))
    }

    @Test
    fun allPageStringsHaveNonBlankCopyInEveryLanguage() {
        for (entry in PS.entries) {
            for (lang in Lang.entries) {
                assertTrue("Blank string for ${entry.name} in $lang", entry.text(lang).isNotBlank())
            }
        }
    }

    @Test
    fun allOemAdviceEntriesHaveNonBlankStepsInEveryLanguage() {
        val brands = listOf("Xiaomi", "Realme", "Vivo", "Oppo", "Samsung", "Pixel")
        for (brand in brands) {
            val advice = OemBatteryGuide.adviceFor(brand)
            for (lang in Lang.entries) {
                assertTrue("Blank advice for $brand in $lang", advice.steps(lang).isNotBlank())
            }
        }
    }
}
