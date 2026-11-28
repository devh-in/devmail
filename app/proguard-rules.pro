# Add project specific ProGuard rules here.
-dontwarn edu.umd.cs.findbugs.annotations.SuppressFBWarnings
-dontwarn com.microsoft.identity.common.**
-keep class com.microsoft.identity.common.** { *; }
-dontwarn net.zetetic.database.sqlcipher.**
-keep class net.zetetic.database.sqlcipher.** { *; }
-dontwarn com.google.auto.value.AutoValue

# Gson - preserve generic signatures needed by TypeToken
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn sun.misc.**
-keep class com.google.gson.** { *; }
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer

# Keep Gson serialized/deserialized classes
-keepclassmembers class in.devh.mail.core.data.auth.UserProfile {
    <fields>;
}
-keepclassmembers class in.devh.mail.data.model.** {
    <fields>;
}
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# Keep Gson-serialized data classes in AccountManager
-keepclassmembers class in.devh.mail.core.data.auth.UserProfile {
    <fields>;
}
-keepclassmembers class in.devh.mail.core.network.provider.imap.ImapAccountConfig {
    <fields>;
}
-keepclassmembers class in.devh.mail.core.database.local.ScheduledMessageEntity {
    <fields>;
}
-keepclassmembers class in.devh.mail.data.model.EmailAttachment {
    <fields>;
}
-keepclassmembers class in.devh.mail.data.model.EmailAttachmentInfo {
    <fields>;
}

# Explicitly keep all Gmail/Outlook API response DTOs (R8 can strip these)
-keep class in.devh.mail.core.network.remote.** { *; }
-keep class in.devh.mail.data.model.** { *; }
-keep class in.devh.mail.core.network.provider.** { *; }
-keep class in.devh.mail.core.database.local.** { *; }

# Keep Kotlin data classes that Gson creates via UnsafeAllocator
-keep class in.devh.mail.core.data.auth.UserProfile {
    *;
}
-keep class in.devh.mail.core.data.settings.** { *; }

# angus-mail / Jakarta Mail
-keep class org.eclipse.angus.mail.** { *; }
-keep class jakarta.mail.** { *; }
-keep class jakarta.activation.** { *; }
-keep class org.eclipse.angus.mail.handlers.** { *; }
-dontwarn org.eclipse.angus.**
-dontwarn jakarta.mail.**
-dontwarn jakarta.activation.**

# ImapAccountConfig is serialized via Gson — keep all fields
-keep class in.devh.mail.core.network.provider.imap.ImapAccountConfig { *; }

# WebRTC (JNI)
-keep class org.webrtc.** { *; }
-dontwarn org.webrtc.**
