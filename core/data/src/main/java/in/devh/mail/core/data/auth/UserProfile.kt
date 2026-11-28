package `in`.devh.mail.core.data.auth
data class UserProfile(
    val id: String,
    val displayName: String,
    val email: String,
    val photoUrl: String?,
    val accessToken: String,
    val provider: String,          
    val refreshToken: String = ""  
)