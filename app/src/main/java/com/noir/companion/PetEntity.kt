package com.noir.companion

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "pet_state")
data class PetEntity(
    @PrimaryKey
    val id: Int = 1,
    val hunger: Int = 95,
    val mood: Int = 5,
    val evolutionStage: Int = 1,
    val lastInteractionTimestamp: Long = System.currentTimeMillis(),
    val lastInteractionType: String = "",
    val creationTimestamp: Long = System.currentTimeMillis(),
    val isDead: Boolean = false
)
