package com.nazzilha.app.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

/**
 * الإصدار 1. أي تغيير في الجداول بعد كده لازم يبقى بـ Migration مكتوبة،
 * ومفيش fallbackToDestructiveMigration عشان السجل مايتمسحش أبدًا.
 */
@Database(entities = [DownloadEntity::class], version = 1, exportSchema = true)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao

    companion object {
        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "nazzilha.db")
                .build()
    }
}
