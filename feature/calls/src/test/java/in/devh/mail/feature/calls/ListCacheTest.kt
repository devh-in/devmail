package `in`.devh.mail.feature.calls

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.nio.file.Files

class ListCacheTest {
    @Test fun keepsTheLastAnswer() = runBlocking {
        val cache = ListCache(Files.createTempDirectory("lists").toFile())
        var answer = "one"
        suspend fun list() = cache.keep("/api/list") { answer }
        assertNull(cache.cached { list() })
        assertEquals("one", list())
        answer = "two"
        assertEquals("one", cache.cached { list() })
        assertEquals("two", list())
        assertEquals("two", cache.cached { list() })
        cache.clear()
        assertNull(cache.cached { list() })
    }
}
