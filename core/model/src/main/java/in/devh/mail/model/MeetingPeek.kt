package `in`.devh.mail.model

/** The one meeting worth surfacing on the inbox: live now, or the next one scheduled. */
data class MeetingPeek(
    val title: String,
    val code: String,
    val startsAtMillis: Long?,
    val durationMin: Int,
    val live: Int,
    val members: Int,
)
