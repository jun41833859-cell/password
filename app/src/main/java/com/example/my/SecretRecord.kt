package com.example.my

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID

@Entity(tableName = "secret_records")
data class SecretRecord(
    @PrimaryKey 
    val id: String = UUID.randomUUID().toString(),
    val appname: String,
    val username: String,
    val email: String = "",
    val phone: String = "",
    val code: String,
    val comment: String,
    val timestamp: Long = System.currentTimeMillis()
)
