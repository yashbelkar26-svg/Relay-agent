package com.relayagent.app

import com.relayagent.app.service.PreAiFilter
import org.junit.Assert.*
import org.junit.Test

class FilterAndCooldownTest {
    @Test
    fun supportedPackagesCheck() {
        assertTrue(PreAiFilter.isSupportedPackage("com.whatsapp"))
        assertTrue(PreAiFilter.isSupportedPackage("com.whatsapp.w4b"))
        assertTrue(PreAiFilter.isSupportedPackage("com.instagram.android"))
        assertFalse(PreAiFilter.isSupportedPackage("com.android.mms"))
    }

    @Test
    fun skipsOtpAndReactions() {
        assertNotNull(PreAiFilter.shouldSkipText("Your OTP for login is 482910"))
        assertNotNull(PreAiFilter.shouldSkipText("Liked \"See you soon\""))
        assertNull(PreAiFilter.shouldSkipText("Bhai kal meeting kitne baje hai?"))
    }
}
