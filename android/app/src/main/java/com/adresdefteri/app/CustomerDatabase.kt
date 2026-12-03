package com.adresdefteri.app

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [Customer::class], version = 1, exportSchema = true)
abstract class CustomerDatabase : RoomDatabase() {
    abstract fun customers(): CustomerDao

    companion object {
        @Volatile private var instance: CustomerDatabase? = null
        fun get(context: Context): CustomerDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, CustomerDatabase::class.java, "musteriler.db")
                .build().also { instance = it }
        }
    }
}
