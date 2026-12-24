# Keep Room entities & DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-keepclassmembers class * {
    @androidx.room.Embedded <fields>;
    @androidx.room.Relation <fields>;
}

# Keep VoiceInteractionService classes referenced by manifest
-keep class com.nosmith.nova.assistant.** { *; }
-keep class com.nosmith.nova.scheduler.** { *; }
