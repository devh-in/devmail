package `in`.devh.mail

import org.junit.Ignore
import org.junit.Test
import org.junit.Assert.*

@Ignore("requires Android Keystore / EncryptedSharedPreferences — run on device or with Robolectric")
class SecurityUtilTest {
    @Test
    fun encryption_roundtrip_returnsOriginal() {
        val original = "sensitive-data-123"
        val encrypted = `in`.devh.mail.security.SecurityUtil.encryptString(original)
        assertNotNull(encrypted)
        assertNotEquals(original, encrypted)
        val decrypted = `in`.devh.mail.security.SecurityUtil.decryptString(encrypted)
        assertEquals(original, decrypted)
    }

    @Test
    fun decrypt_invalidData_returnsNull() {
        val result = `in`.devh.mail.security.SecurityUtil.decryptString("invalid-base64")
        assertNull(result)
    }
}
