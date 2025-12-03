package com.example.phototagger.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "photos")
data class PhotoEntity(
    @PrimaryKey(autoGenerate = true) val photoId: Long = 0,
    val imageData: ByteArray,
    val timestamp: Long = System.currentTimeMillis()
)
