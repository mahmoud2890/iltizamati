package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "obligation_groups")
data class ObligationGroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String,
    val colorValue: Long,
    val defaultType: String, // ObligationCategory name
    val sortOrder: Int = 0,
    val isSystem: Boolean = false,
    val monthlyBudget: Double = 0.0
)
