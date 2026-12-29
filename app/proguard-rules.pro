# Keep Room entities & schema metadata
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**
-keep class com.starparty.app.domain.model.** { *; }
