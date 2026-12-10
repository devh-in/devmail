package `in`.devh.mail.feature.inbox

import `in`.devh.mail.core.data.auth.UserProfile
import `in`.devh.mail.ui.design.DevhProfiles

/** The account with its devh profile's name and picture (profile.devh.in), when known. */
fun UserProfile.withDevhProfile(): UserProfile = copy(
    displayName = DevhProfiles.nameFor(email) ?: displayName,
    photoUrl = photoUrl ?: DevhProfiles.avatarFor(email),
)
