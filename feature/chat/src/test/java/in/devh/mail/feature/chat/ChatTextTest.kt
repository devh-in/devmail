package `in`.devh.mail.feature.chat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatTextTest {
    @Test fun marks() {
        val s = parseMessage("**bold** _it_ ~~no~~ `a*b` see https://xatya.com. hi @satya")
        assertEquals("bold it no a*b see https://xatya.com. hi @satya", s.joinToString("") { it.text })
        assertEquals("bold", s.single { it.bold }.text)
        assertEquals("a*b", s.single { it.code }.text)
        assertEquals("https://xatya.com", s.single { it.link != null }.link)
        assertEquals("@satya", s.single { it.mention }.text)
    }

    @Test fun plainTextAndAddressesAreLeftAlone() {
        assertEquals(listOf("mail me a@b.com, 2 * 3"), parseMessage("mail me a@b.com, 2 * 3").map { it.text })
    }

    @Test fun mentions() {
        assertEquals("sa", mentionQuery("hi @sa"))
        assertNull(mentionQuery("a@b"))
        assertEquals("hi @satya ", applyMention("hi @sa", "satya"))
    }
}
