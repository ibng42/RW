# Keep Room entities
-keep class com.example.inputmapper.data.database.** { *; }
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**
