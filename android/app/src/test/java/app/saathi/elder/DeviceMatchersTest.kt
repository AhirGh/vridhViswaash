package app.saathi.elder

import app.saathi.elder.device.AppEntry
import app.saathi.elder.device.ContactPick
import app.saathi.elder.device.PhoneEntry
import app.saathi.elder.device.matchApp
import app.saathi.elder.device.pickContact
import app.saathi.elder.device.whatsappNumber
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceMatchersTest {
    private val apps = listOf(
        AppEntry("Camera", "com.sec.camera"),
        AppEntry("Camera Assistant", "com.sec.camassist"),
        AppEntry("WhatsApp", "com.whatsapp"),
        AppEntry("WhatsApp Business", "com.whatsapp.w4b"),
        AppEntry("YouTube", "com.google.youtube"),
        AppEntry("Gallery", "com.sec.gallery"),
        AppEntry("Messages", "com.sec.messages"),
        AppEntry("Phone", "com.sec.dialer"),
        AppEntry("Settings", "com.sec.settings"),
        AppEntry("Saathi", "app.saathi.elder"),
    )

    private fun pkg(q: String) = matchApp(q, apps)?.packageName

    @Test fun exactNameWins() = assertEquals("com.whatsapp", pkg("WhatsApp"))
    @Test fun caseAndSpacesDoNotMatter() = assertEquals("com.google.youtube", pkg("you tube"))
    @Test fun shorterLabelWinsTheTie() = assertEquals("com.sec.camera", pkg("camera"))
    @Test fun aliasPhotosFindsGallery() = assertEquals("com.sec.gallery", pkg("photos"))
    @Test fun aliasSmsFindsMessages() = assertEquals("com.sec.messages", pkg("sms"))
    @Test fun aliasCallFindsPhone() = assertEquals("com.sec.dialer", pkg("call"))
    @Test fun partOfAName() = assertEquals("com.sec.settings", pkg("setting"))
    @Test fun unknownAppIsNull() = assertNull(pkg("Snapchat"))
    @Test fun tooShortIsNull() = assertNull(pkg("a"))
    @Test fun emptyListIsNull() = assertNull(matchApp("WhatsApp", emptyList()))

    private val book = listOf(
        PhoneEntry("Rahul Sharma", "+91 98300 11111"),
        PhoneEntry("Rahul Sharma", "033 2222 3333"), // second number of the same person
        PhoneEntry("Rahul Verma", "98300 22222"),
        PhoneEntry("Mrs. Das", "98300 33333"),
        PhoneEntry("Doodh wala", "98300 44444"),
        PhoneEntry("No Number", ""),
    )

    @Test fun oneClearPerson() {
        val p = pickContact("mrs das", book) as ContactPick.One
        assertEquals("Mrs. Das", p.name)
    }

    @Test fun twoPeopleWithTheSameFirstNameAreNotGuessed() {
        val p = pickContact("Rahul", book)
        assertTrue(p is ContactPick.Many)
        assertEquals(setOf("Rahul Sharma", "Rahul Verma"), (p as ContactPick.Many).names.toSet())
    }

    @Test fun fullNameResolvesTheTie() {
        val p = pickContact("Rahul Verma", book) as ContactPick.One
        assertEquals("98300 22222", p.number)
    }

    @Test fun samePersonWithTwoNumbersIsOnePerson() {
        assertTrue(pickContact("sharma", book) is ContactPick.One)
    }

    @Test fun startOfAWordMatches() {
        assertTrue(pickContact("doodh", book) is ContactPick.One)
    }

    @Test fun unknownNameIsNone() = assertEquals(ContactPick.None, pickContact("Zoya", book))
    @Test fun emptyQueryIsNone() = assertEquals(ContactPick.None, pickContact("  ", book))
    @Test fun contactWithoutANumberIsIgnored() = assertEquals(ContactPick.None, pickContact("No Number", book))

    @Test fun whatsappTenDigitsGetsIndiaCode() = assertEquals("919830012345", whatsappNumber("98300 12345"))
    @Test fun whatsappPlusNumberKeepsItsCode() = assertEquals("919830012345", whatsappNumber("+91 98300-12345"))
    @Test fun whatsappLeadingZeroIsDropped() = assertEquals("919830012345", whatsappNumber("09830012345"))
    @Test fun whatsappForeignNumberIsKept() = assertEquals("447911123456", whatsappNumber("+44 7911 123456"))
    @Test fun whatsappShortOrJunkIsNull() {
        assertNull(whatsappNumber("12345"))
        assertNull(whatsappNumber("abc"))
        assertNull(whatsappNumber(""))
        assertNull(whatsappNumber("1234567890123456"))
    }
}
