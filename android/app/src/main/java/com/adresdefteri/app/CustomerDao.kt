package com.adresdefteri.app

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers ORDER BY name COLLATE NOCASE")
    fun all(): List<Customer>

    @Query("SELECT * FROM customers WHERE id = :id LIMIT 1")
    fun byId(id: Long): Customer?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun save(customer: Customer): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    fun saveAll(customers: List<Customer>)

    @Query("DELETE FROM customers WHERE id = :id")
    fun delete(id: Long)
}
