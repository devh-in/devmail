package `in`.devh.mail.core.data.repository

import org.junit.Assert.assertEquals
import org.junit.Test

class OutgoingBodyTest {
    @Test
    fun splitUndoesBuild() {
        val quoted = "a<br><br><blockquote>nested</blockquote>"
        for (signature in listOf(true, false)) {
            assertEquals("hi" to quoted, splitOutgoingBody(outgoingBody("hi", signature, quoted), isReply = true))
            assertEquals("hi" to null, splitOutgoingBody(outgoingBody("hi", signature, null), isReply = false))
        }
    }

    @Test
    fun keepsTheWritersOwnQuoteInANewMail() {
        val typed = "see<br><br><blockquote>this</blockquote>"
        assertEquals(typed to null, splitOutgoingBody(outgoingBody(typed, true, null), isReply = false))
    }
}
