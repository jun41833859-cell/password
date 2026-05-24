package com.example.my

import androidx.room.*

@Dao
interface CommonInputDao {
    @Query("SELECT DISTINCT value FROM common_inputs WHERE type = :type ORDER BY lastUsed DESC LIMIT 20")
    suspend fun getCommonValues(type: String): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(input: CommonInput)

    @Query("DELETE FROM common_inputs WHERE type = :type AND value = :value")
    suspend fun delete(type: String, value: String)
}
