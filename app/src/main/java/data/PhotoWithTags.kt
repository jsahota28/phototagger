package com.example.phototagger.data

import androidx.room.Embedded
import androidx.room.Relation

data class PhotoWithTags(
    @Embedded val photo: PhotoEntity,
    @Relation(
        parentColumn = "photoId",
        entityColumn = "photoOwnerId"
    )
    val tags: List<TagEntity>
)
