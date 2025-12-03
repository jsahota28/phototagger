package com.example.phototagger.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "tags",
    foreignKeys = [
        ForeignKey(
            entity = PhotoEntity::class,
            parentColumns = ["photoId"],
            childColumns = ["photoOwnerId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("photoOwnerId"), Index("tag")]
)
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val tagId: Long = 0,
    val photoOwnerId: Long,
    val tag: String
)
