package com.shrivatsav.monomail.core.network.provider.imap

import jakarta.mail.FetchProfile
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadFetchProfileTest {
    @Test fun batchesStructureAndThreadHeaders() {
        val profile = ImapProvider.threadFetchProfile()
        assertTrue(profile.contains(FetchProfile.Item.ENVELOPE))
        assertTrue(profile.contains(FetchProfile.Item.FLAGS))
        assertTrue(profile.contains(FetchProfile.Item.CONTENT_INFO))
        for (header in listOf("Message-ID", "References", "In-Reply-To")) {
            assertTrue(profile.contains(header))
        }
    }
}
