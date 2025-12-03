package com.example.phototagger.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface PhotoDao {

    @Insert
    suspend fun insertPhoto(photo: PhotoEntity): Long

    @Insert
    suspend fun insertTags(tags: List<TagEntity>)

    @Transaction
    suspend fun insertPhotoWithTags(imageBytes: ByteArray, tags: List<String>) {
        val photoId = insertPhoto(PhotoEntity(imageData = imageBytes))
        val tagEntities = tags.mapNotNull { raw ->
            val cleaned = raw.trim().lowercase()
            if (cleaned.isNotEmpty()) TagEntity(photoOwnerId = photoId, tag = cleaned) else null
        }
        if (tagEntities.isNotEmpty()) {
            insertTags(tagEntities)
        }
    }

    @Query("SELECT * FROM photos")
    suspend fun getAllPhotos(): List<PhotoEntity>

    @Query("SELECT * FROM tags")
    suspend fun getAllTags(): List<TagEntity>

    @Transaction
    @Query(
        """
        SELECT DISTINCT p.* FROM photos p
        INNER JOIN tags t ON p.photoId = t.photoOwnerId
        WHERE t.tag IN (:tags)
        ORDER BY p.timestamp ASC
    """
    )
    suspend fun getPhotosByAnyTag(tags: List<String>): List<PhotoWithTags>

    @Transaction
    @Query(
        """
        SELECT DISTINCT p.* FROM photos p
        INNER JOIN tags t ON p.photoId = t.photoOwnerId
        WHERE t.tag = :tag
        ORDER BY p.timestamp ASC
    """
    )
    suspend fun getPhotosBySingleTag(tag: String): List<PhotoWithTags>
}
