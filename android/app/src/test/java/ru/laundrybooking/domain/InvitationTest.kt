package ru.laundrybooking.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.laundrybooking.BuildConfig

class InvitationTest {
    @Test
    fun sharedLinkAndShortCodeOpenTheSameLaundry() {
        val link = Invitation.link("A3B4C5")
        assertEquals(BuildConfig.API_URL + "/join/A3B4C5", link)
        assertEquals("A3B4C5", Invitation.fromLink(link))
        assertEquals("A3B4C5", Invitation.fromInput("  $link/  "))
        assertEquals("A3B4C5", Invitation.fromInput(" a3b4c5 "))
        assertEquals("A3B4C5", Invitation.fromLink("laundrybooking://join/A3B4C5"))
    }

    @Test
    fun externalIntentsCannotChangeServerOrSupplyExtraPathSegments() {
        assertNull(Invitation.fromLink("A3B4C5"))
        assertNull(Invitation.fromInput("http://example.org/join/A3B4C5"))
        assertNull(Invitation.fromLink(Invitation.link("A3B4C5") + "/extra"))
        assertNull(Invitation.fromLink(Invitation.link("A3B4C5") + "?redirect=1"))
        assertNull(Invitation.fromInput("laundrybooking://join/../A3B4C5"))
        assertNull(Invitation.fromInput("ABCÄ12"))
    }
}
