package com.digitalroom.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CreatorTest {
    @Test fun creatorDetailsExact() {
        assertEquals("Bishal Aryal", Creator.NAME)
        assertEquals("https://bishalaryal.com.np", Creator.WEBSITE_URL)
        assertEquals("mail@bishalaryal.com.np", Creator.EMAIL)
        assertEquals("https://github.com/arybishal/DigiRoom", Creator.GITHUB_URL)
    }

    @Test fun paypalDonateUsesCreatorEmailNoInventedUsername() {
        assertTrue(Creator.PAYPAL_URL.startsWith("https://www.paypal.com/donate/"))
        assertTrue(Creator.PAYPAL_URL.contains("business=mail@bishalaryal.com.np"))
        assertTrue(!Creator.PAYPAL_URL.contains("paypal.me"))
    }

    @Test fun shareTextPointsToGithub() {
        assertTrue(Creator.SHARE_TEXT.contains("https://github.com/arybishal/DigiRoom"))
    }
}
