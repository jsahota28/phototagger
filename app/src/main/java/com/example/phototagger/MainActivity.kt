package com.example.phototagger

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.phototagger.data.AppDatabase
import com.example.phototagger.data.PhotoWithTags
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

class MainActivity : AppCompatActivity() {

    private lateinit var db: AppDatabase

    private lateinit var imageViewPhoto: ImageView
    private lateinit var editTextTags: EditText
    private lateinit var buttonCapture: Button
    private lateinit var buttonSave: Button
    private lateinit var buttonLoad: Button
    private lateinit var buttonPrev: Button
    private lateinit var buttonNext: Button
    private lateinit var textViewStatus: TextView

    private var currentBitmap: Bitmap? = null
    private var searchResults: List<PhotoWithTags> = emptyList()
    private var currentIndex: Int = 0

    private val cameraLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val bitmap = result.data?.extras?.get("data") as? Bitmap
                if (bitmap != null) {
                    currentBitmap = bitmap
                    imageViewPhoto.setImageBitmap(bitmap)
                    textViewStatus.text = "Photo captured"
                } else {
                    Toast.makeText(this, "No phooto returned from camera", Toast.LENGTH_SHORT).show()
                }
            }
        }

    private val cameraPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                openCamera()
            } else {
                Toast.makeText(this, "Camera permission is requied", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        db = AppDatabase.getInstance(this)

        imageViewPhoto = findViewById(R.id.imageViewPhoto)
        editTextTags = findViewById(R.id.editTextTags)
        buttonCapture = findViewById(R.id.buttonCapture)
        buttonSave = findViewById(R.id.buttonSave)
        buttonLoad = findViewById(R.id.buttonLoad)
        buttonPrev = findViewById(R.id.buttonPrev)
        buttonNext = findViewById(R.id.buttonNext)
        textViewStatus = findViewById(R.id.textViewStatus)

        buttonCapture.setOnClickListener {
            checkCameraPermissionAndCapture()
        }

        buttonSave.setOnClickListener {
            saveCurrentPhoto()
        }

        buttonLoad.setOnClickListener {
            loadPhotosByTags()
        }

        buttonPrev.setOnClickListener {
            showPreviousPhoto()
        }

        buttonNext.setOnClickListener {
            showNextPhoto()
        }
    }

    private fun checkCameraPermissionAndCapture() {
        val permission = Manifest.permission.CAMERA
        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            openCamera()
        } else {
            cameraPermissionLauncher.launch(permission)
        }
    }

    private fun openCamera() {
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE)
        if (intent.resolveActivity(packageManager) != null) {
            cameraLauncher.launch(intent)
        } else {
            Toast.makeText(this, "No camera app available!", Toast.LENGTH_SHORT).show()
        }
    }

    // Save photo & tags into Room and log table contents
    private fun saveCurrentPhoto() {
        val bitmap = currentBitmap
        if (bitmap == null) {
            Toast.makeText(this, "Capture a photo first!", Toast.LENGTH_SHORT).show()
            return
        }

        val tagsText = editTextTags.text.toString()
        if (tagsText.isBlank()) {
            Toast.makeText(this, "Enter at least one tag", Toast.LENGTH_SHORT).show()
            return
        }

        val tags = tagsText.split(";")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }

        if (tags.isEmpty()) {
            Toast.makeText(this, "Enter valid tags", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            // Convert Bitmap to ByteArray
            val stream = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream)
            val imageBytes = stream.toByteArray()

            db.photoDao().insertPhotoWithTags(imageBytes, tags)

            // print both tables to Logcat
            myPrintTable("photos")
            myPrintTable("tags")

            withContext(Dispatchers.Main) {
                Toast.makeText(this@MainActivity, "Photo saved with tags", Toast.LENGTH_SHORT).show()
                textViewStatus.text = "Saved ${tags.size} tag(s)"
            }
        }
    }

    // Load images matching any tag, then navigate with Prev / Next
    private fun loadPhotosByTags() {
        val tagsText = editTextTags.text.toString()
        if (tagsText.isBlank()) {
            Toast.makeText(this, "Enter one or more tags to search", Toast.LENGTH_SHORT).show()
            return
        }

        val tags = tagsText.split(";")
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }

        if (tags.isEmpty()) {
            Toast.makeText(this, "Enter valid tags", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            searchResults = db.photoDao().getPhotosByAnyTag(tags)
            currentIndex = 0

            withContext(Dispatchers.Main) {
                if (searchResults.isNotEmpty()) {
                    showPhotoAtIndex(currentIndex)
                    textViewStatus.text = "Found ${searchResults.size} photo(s)"
                } else {
                    Toast.makeText(this@MainActivity, "No photos found for these tags", Toast.LENGTH_SHORT).show()
                    textViewStatus.text = "No results"
                }
            }
        }
    }

    private fun showPhotoAtIndex(index: Int) {
        if (searchResults.isEmpty() || index < 0 || index >= searchResults.size) return

        val entity = searchResults[index].photo
        val bytes = entity.imageData
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        currentBitmap = bitmap
        imageViewPhoto.setImageBitmap(bitmap)

        textViewStatus.text = "Showing ${index + 1} of ${searchResults.size}"
    }

    private fun showPreviousPhoto() {
        if (searchResults.isEmpty()) {
            Toast.makeText(this, "Load photos first", Toast.LENGTH_SHORT).show()
            return
        }
        if (currentIndex > 0) {
            currentIndex--
            showPhotoAtIndex(currentIndex)
        } else {
            Toast.makeText(this, "Already at first photo", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showNextPhoto() {
        if (searchResults.isEmpty()) {
            Toast.makeText(this, "Load photos first", Toast.LENGTH_SHORT).show()
            return
        }
        if (currentIndex < searchResults.size - 1) {
            currentIndex++
            showPhotoAtIndex(currentIndex)
        } else {
            Toast.makeText(this, "Already at last photo", Toast.LENGTH_SHORT).show()
        }
    }

    // prints contents of tables in Logcat
    private fun myPrintTable(tableName: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            when (tableName.lowercase()) {
                "photos" -> {
                    val photos = db.photoDao().getAllPhotos()
                    Log.v("DB_PHOTOS", "Table PHOTOS has ${photos.size} row(s)")
                    for (p in photos) {
                        Log.v(
                            "DB_PHOTOS",
                            "id=${p.photoId}, size=${p.imageData.size}, ts=${p.timestamp}"
                        )
                    }
                }

                "tags" -> {
                    val tags = db.photoDao().getAllTags()
                    Log.v("DB_TAGS", "Table TAGS has ${tags.size} row(s)")
                    for (t in tags) {
                        Log.v(
                            "DB_TAGS",
                            "tagId=${t.tagId}, photoOwnerId=${t.photoOwnerId}, tag=${t.tag}"
                        )
                    }
                }

                else -> {
                    Log.v("DB_PRINT", "Unknown table name: $tableName")
                }
            }
        }
    }

    // logs all photos that have the given tag
    private fun searchByTag(tag: String) {
        val cleaned = tag.trim().lowercase()
        if (cleaned.isEmpty()) return

        lifecycleScope.launch(Dispatchers.IO) {
            val results = db.photoDao().getPhotosBySingleTag(cleaned)
            Log.v("SEARCH_BY_TAG", "Found ${results.size} photo(s) for tag '$cleaned'")
            for (photoWithTags in results) {
                Log.v(
                    "SEARCH_BY_TAG",
                    "photoId=${photoWithTags.photo.photoId}, ts=${photoWithTags.photo.timestamp}"
                )
            }
        }
    }
}
