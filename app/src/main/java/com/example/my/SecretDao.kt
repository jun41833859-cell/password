package com.example.my

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface SecretDao {
    @Query("SELECT * FROM secret_records ORDER BY timestamp DESC")
    fun getAllSecrets(): Flow<List<SecretRecord>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: SecretRecord)

    @Update
    suspend fun update(record: SecretRecord)

    @Delete
    suspend fun delete(record: SecretRecord)

    @Query("DELETE FROM secret_records WHERE id = :id")
    suspend fun deleteById(id: String)
}
