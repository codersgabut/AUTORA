package id.sarama.autora.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private object BitmapMemoryCache {
    // 16 MiB cap measured in KiB
    private val cache = object : LruCache<String, ImageBitmap>(16 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return (value.asAndroidBitmap().allocationByteCount / 1024).coerceAtLeast(1)
        }
    }

    fun get(key: String): ImageBitmap? = cache.get(key)

    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }

    fun remove(key: String) {
        if (key.isBlank()) return
        cache.remove(key)
        val prefix = "$key@"
        cache.snapshot().keys.filter { it.startsWith(prefix) }.forEach { cache.remove(it) }
    }
}

private fun calculateInSampleSize(outWidth: Int, outHeight: Int, maxDimension: Int): Int {
    if (maxDimension <= 0 || outWidth <= 0 || outHeight <= 0) return 1
    var sampleSize = 1
    while (outWidth / (sampleSize * 2) >= maxDimension && outHeight / (sampleSize * 2) >= maxDimension) {
        sampleSize *= 2
    }
    if (outWidth / sampleSize > maxDimension * 2 || outHeight / sampleSize > maxDimension * 2) {
        while (outWidth / sampleSize > maxDimension || outHeight / sampleSize > maxDimension) {
            sampleSize *= 2
        }
    }
    return sampleSize.coerceAtLeast(1)
}

/**
 * Zero-permission local photo helper paired with Android Photo Picker (PickVisualMedia).
 * Copies & downscales selected photos into app-private internal storage so profiles remain
 * accessible across restarts without requesting READ_MEDIA_IMAGES / READ_EXTERNAL_STORAGE.
 */
object LocalPhotoHelper {

    private fun applyExifOrientation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                android.media.ExifInterface(stream).getAttributeInt(
                    android.media.ExifInterface.TAG_ORIENTATION,
                    android.media.ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrNull() ?: android.media.ExifInterface.ORIENTATION_NORMAL

        val matrix = android.graphics.Matrix()
        when (orientation) {
            android.media.ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            android.media.ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            android.media.ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            android.media.ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            android.media.ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            android.media.ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            android.media.ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return runCatching {
            val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            if (rotated !== bitmap) {
                bitmap.recycle()
            }
            rotated
        }.getOrDefault(bitmap)
    }

    suspend fun savePickedPhotoToInternal(
        context: Context,
        uri: Uri,
        previousPath: String = ""
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@withContext null

            var sampleSize = 1
            val maxDim = 1280
            while (boundsOpts.outWidth / sampleSize > maxDim || boundsOpts.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null
            val bitmap = applyExifOrientation(context, uri, decoded)

            val dir = File(context.filesDir, "motor_photos").apply { mkdirs() }
            val outFile = File(dir, "motor_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 86, fos)
            }
            bitmap.recycle()

            if (previousPath.isNotBlank()) {
                deletePhotoFile(previousPath)
            }
            outFile.absolutePath
        }.getOrNull()
    }

    suspend fun saveBackgroundPhotoToInternal(
        context: Context,
        uri: Uri,
        previousPath: String = ""
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@withContext null

            var sampleSize = 1
            val maxDim = 1920
            while (boundsOpts.outWidth / sampleSize > maxDim || boundsOpts.outHeight / sampleSize > maxDim) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return@withContext null
            val bitmap = applyExifOrientation(context, uri, decoded)

            val dir = File(context.filesDir, "backgrounds").apply { mkdirs() }
            val outFile = File(dir, "bg_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }
            bitmap.recycle()

            if (previousPath.isNotBlank()) {
                deletePhotoFile(previousPath)
            }
            outFile.absolutePath
        }.getOrNull()
    }

    fun deletePhotoFile(path: String) {
        if (path.isBlank()) return
        BitmapMemoryCache.remove(path)
        runCatching {
            val file = File(path)
            if (file.exists()) file.delete()
        }
    }
}

@Composable
fun rememberMotorPhotoBitmap(
    photoPath: String,
    maxDimension: Int = 1280,
    enabled: Boolean = true
): State<ImageBitmap?> {
    val cacheKey = remember(photoPath, maxDimension) {
        if (photoPath.isBlank()) "" else "$photoPath@$maxDimension"
    }
    val cached = remember(cacheKey, enabled) {
        if (!enabled || cacheKey.isBlank()) null else BitmapMemoryCache.get(cacheKey)
    }
    return produceState<ImageBitmap?>(initialValue = cached, key1 = cacheKey, key2 = enabled) {
        if (!enabled || cacheKey.isBlank()) {
            value = null
            return@produceState
        }
        val hit = BitmapMemoryCache.get(cacheKey)
        if (hit != null) {
            value = hit
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val file = File(photoPath)
                if (!file.exists()) return@runCatching null
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = Bitmap.Config.RGB_565
                    inSampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDimension)
                }
                BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()?.also { decoded ->
                    BitmapMemoryCache.put(cacheKey, decoded)
                }
            }.getOrNull()
        }
    }
}

@Composable
fun rememberBundledDrawableBitmap(
    resId: Int,
    maxDimension: Int = 1280,
    enabled: Boolean = true,
    preserveAlpha: Boolean = false
): State<ImageBitmap?> {
    val context = androidx.compose.ui.platform.LocalContext.current
    val cacheKey = remember(resId, maxDimension, preserveAlpha) { "res:$resId@$maxDimension:$preserveAlpha" }
    val cached = remember(cacheKey, enabled) {
        if (!enabled) null else BitmapMemoryCache.get(cacheKey)
    }
    return produceState<ImageBitmap?>(initialValue = cached, key1 = cacheKey, key2 = enabled) {
        if (!enabled) {
            value = null
            return@produceState
        }
        val hit = BitmapMemoryCache.get(cacheKey)
        if (hit != null) {
            value = hit
            return@produceState
        }
        value = withContext(Dispatchers.IO) {
            runCatching {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeResource(context.resources, resId, boundsOpts)
                val opts = BitmapFactory.Options().apply {
                    inPreferredConfig = if (preserveAlpha) Bitmap.Config.ARGB_8888 else Bitmap.Config.RGB_565
                    inSampleSize = calculateInSampleSize(boundsOpts.outWidth, boundsOpts.outHeight, maxDimension)
                }
                BitmapFactory.decodeResource(context.resources, resId, opts)?.asImageBitmap()?.also { decoded ->
                    BitmapMemoryCache.put(cacheKey, decoded)
                }
            }.getOrNull()
        }
    }
}
