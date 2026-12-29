package com.starparty.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UserEntity::class,
        WatchRoomEntity::class,
        RoomMemberEntity::class,
        RoomInviteEntity::class,
        RoomMessageEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class StarPartyDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun watchRoomDao(): WatchRoomDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE watch_rooms ADD COLUMN originalHostId TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE watch_rooms SET originalHostId = hostId WHERE originalHostId = ''")
                db.execSQL("ALTER TABLE watch_rooms ADD COLUMN emptySinceMs INTEGER")
                db.execSQL("ALTER TABLE watch_rooms ADD COLUMN isClosed INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE room_members ADD COLUMN isActive INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE room_members ADD COLUMN firstJoinedAtMs INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE room_members SET firstJoinedAtMs = joinedAtMs WHERE firstJoinedAtMs = 0")
            }
        }

        @Volatile
        private var instance: StarPartyDatabase? = null

        fun getInstance(context: Context): StarPartyDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    StarPartyDatabase::class.java,
                    "starparty.db",
                )
                    .addMigrations(MIGRATION_1_2)
                    .build()
                    .also { instance = it }
            }
    }
}
