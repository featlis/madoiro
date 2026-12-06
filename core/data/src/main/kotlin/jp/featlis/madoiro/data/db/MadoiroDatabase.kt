package jp.featlis.madoiro.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FavoriteAppEntity::class,
        HiddenAppEntity::class,
        AppUsageLocalEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class MadoiroDatabase : RoomDatabase() {

    abstract fun madoiroDao(): MadoiroDao

    companion object {
        const val DATABASE_NAME = "madoiro.db"

        @Volatile
        private var instance: MadoiroDatabase? = null

        fun getInstance(context: Context): MadoiroDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    MadoiroDatabase::class.java,
                    DATABASE_NAME,
                ).build().also { instance = it }
            }
        }
    }
}
