# App-specific shrinker rules. Room, Hilt and Compose ship their own.

# Keep model names readable in crash reports.
-keepnames class com.tejesh.growup.data.local.** { *; }

# kotlinx.serialization: keep generated serializers for our API models.
-keepclassmembers @kotlinx.serialization.Serializable class com.tejesh.growup.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
