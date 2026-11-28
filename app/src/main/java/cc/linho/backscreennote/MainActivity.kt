package cc.linho.backscreennote

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResult
import androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.core.content.edit
import androidx.core.net.toUri
import java.io.File
import java.io.IOException

class MainActivity : ComponentActivity() {
    private val preferences by lazy { getSharedPreferences("settings", MODE_PRIVATE) }
    private val photoDirectory by lazy { File(cacheDir, "photos") }
    private var cropEnabled by mutableStateOf(true)
    private var capturePath: String? = null
    private var cropPath: String? = null
    private var cropFallbackPath by mutableStateOf<String?>(null)

    private val camera = registerForActivityResult(StartActivityForResult(), ::onCameraResult)
    private val cropper = registerForActivityResult(StartActivityForResult(), ::onCropResult)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        capturePath = savedInstanceState?.getString("capturePath")
        cropPath = savedInstanceState?.getString("cropPath")
        cropFallbackPath = savedInstanceState?.getString("cropFallbackPath")
        cropEnabled = preferences.getBoolean(CROP_KEY, true)
        enableEdgeToEdge()
        setContent {
            BackscreenScreen(
                cropEnabled = cropEnabled,
                onCropEnabledChange = {
                    cropEnabled = it
                    preferences.edit { putBoolean(CROP_KEY, it) }
                },
                onPinText = ::pinText,
                onTakePhoto = ::takePhoto,
                onOpenProject = ::openProject,
                offerOriginal = cropFallbackPath != null,
                onOriginalDecision = ::onOriginalDecision,
            )
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("capturePath", capturePath)
        outState.putString("cropPath", cropPath)
        outState.putString("cropFallbackPath", cropFallbackPath)
        super.onSaveInstanceState(outState)
    }

    private fun pinText(text: String): Boolean = sendToBackscreen(
        Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        },
    )

    private fun openProject() {
        val intent = Intent(Intent.ACTION_VIEW, getString(R.string.project_url).toUri())
        if (!launchExternal { startActivity(intent) }) showMessage(R.string.project_open_error)
    }

    private fun takePhoto() {
        if (capturePath != null) return
        val expiry = System.currentTimeMillis() - PHOTO_CACHE_AGE_MS
        photoDirectory.listFiles()?.filter { it.lastModified() < expiry }?.forEach { it.delete() }
        val photo = try {
            createPhoto("capture-")
        } catch (_: IOException) {
            showMessage(R.string.photo_create_error)
            return
        }
        capturePath = photo.path
        val uri = photoUri(photo)
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, uri)
            clipData = ClipData.newRawUri("photo", uri)
            addFlags(URI_READ_WRITE)
        }
        if (!launchExternal { camera.launch(intent) }) {
            capturePath = null
            photo.delete()
            showMessage(R.string.camera_unavailable)
        }
    }

    private fun onCameraResult(result: ActivityResult) {
        val photo = capturePath?.let(::File) ?: return
        when {
            result.resultCode != Activity.RESULT_OK -> {
                capturePath = null
                photo.delete()
            }
            photo.length() == 0L -> {
                capturePath = null
                photo.delete()
                showMessage(R.string.photo_error)
            }
            cropEnabled -> startCrop(photo)
            else -> {
                capturePath = null
                pinPhoto(photo)
            }
        }
    }

    private fun startCrop(photo: File) {
        val cropped = try {
            createPhoto("crop-")
        } catch (_: IOException) {
            offerOriginal(photo)
            return
        }
        cropPath = cropped.path
        val source = photoUri(photo)
        val output = photoUri(cropped)
        val intent = Intent(CROP_ACTION).apply {
            setPackage(GALLERY_PACKAGE)
            setDataAndType(source, JPEG)
            putExtra("crop", "true")
            putExtra("scale", true)
            putExtra("return-data", false)
            putExtra("outputFormat", Bitmap.CompressFormat.JPEG.name)
            putExtra(MediaStore.EXTRA_OUTPUT, output)
            clipData = ClipData.newRawUri("photo", source).apply {
                addItem(ClipData.Item(output))
            }
            addFlags(URI_READ_WRITE)
        }
        if (!launchExternal { cropper.launch(intent) }) {
            cropPath = null
            cropped.delete()
            offerOriginal(photo)
        }
    }

    private fun onCropResult(result: ActivityResult) {
        val cropped = cropPath?.let(::File) ?: return
        val original = capturePath?.let(::File)
        cropPath = null
        capturePath = null
        when {
            result.resultCode != Activity.RESULT_OK -> {
                cropped.delete()
                original?.delete()
            }
            cropped.length() > 0L -> {
                original?.delete()
                pinPhoto(cropped)
            }
            else -> {
                cropped.delete()
                if (original != null) offerOriginal(original) else showMessage(R.string.photo_error)
            }
        }
    }

    private fun offerOriginal(photo: File) {
        capturePath = null
        cropFallbackPath = photo.path
    }

    private fun onOriginalDecision(pin: Boolean) {
        val photo = cropFallbackPath?.let(::File) ?: return
        cropFallbackPath = null
        if (pin) pinPhoto(photo) else photo.delete()
    }

    private fun pinPhoto(photo: File) {
        val uri = photoUri(photo)
        val sent = sendToBackscreen(Intent(Intent.ACTION_SEND).apply {
            type = JPEG
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("photo", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        })
        // Keep a handed-off file available while the receiver reads its URI.
        if (!sent) photo.delete()
    }

    private fun sendToBackscreen(intent: Intent): Boolean {
        intent.setPackage(BACKSCREEN_PACKAGE)
        val sent = launchExternal { startActivity(intent) }
        if (!sent) showMessage(R.string.pin_unavailable)
        return sent
    }

    private fun launchExternal(launch: () -> Unit): Boolean = try {
        launch()
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    private fun createPhoto(prefix: String): File {
        photoDirectory.mkdirs()
        return File.createTempFile(prefix, ".jpg", photoDirectory)
    }

    private fun photoUri(file: File): Uri =
        FileProvider.getUriForFile(this, "$packageName.photos", file)

    private fun showMessage(@StringRes message: Int) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }

    private companion object {
        const val BACKSCREEN_PACKAGE = "com.xiaomi.subscreencenter"
        const val GALLERY_PACKAGE = "com.miui.gallery"
        const val CROP_ACTION = "com.android.camera.action.CROP"
        const val JPEG = "image/jpeg"
        const val CROP_KEY = "crop_after_capture"
        const val PHOTO_CACHE_AGE_MS = 24 * 60 * 60 * 1000L
        const val URI_READ_WRITE = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}
