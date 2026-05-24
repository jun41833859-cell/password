package com.example.my

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "common_inputs",
    indices = [Index(value = ["type", "value"], unique = true)]
)
data class CommonInput(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val type: String, // "username", "email", "phone"
    val value: String,
    val lastUsed: Long = System.currentTimeMillis()
)
