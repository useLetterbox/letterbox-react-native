package com.useletterbox.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max
import kotlin.math.roundToInt

/** Team photos, logos and pictures in messages, kept in memory while the app runs. */
internal object ImageCache {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    fun peek(url: String): ImageBitmap? = cache.get(url)?.asImageBitmap()

    suspend fun load(url: String): ImageBitmap? {
        cache.get(url)?.let { return it.asImageBitmap() }
        return withContext(Dispatchers.IO) {
            try {
                val connection = URL(url).openConnection() as HttpURLConnection
                val bytes = try {
                    connection.connectTimeout = 15_000
                    connection.readTimeout = 20_000
                    connection.inputStream.use { it.readBytes() }
                } finally {
                    connection.disconnect()
                }
                Photos.decode(bytes, maxSide = 1280)?.also { cache.put(url, it) }?.asImageBitmap()
            } catch (error: Exception) {
                null
            }
        }
    }
}

/** An image from the web, with [placeholder] until it's there (or if it can't load). */
@Composable
internal fun RemoteImage(
    url: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    placeholder: @Composable () -> Unit = {},
) {
    val image by produceState(initialValue = url?.let(ImageCache::peek), url) {
        if (url != null && value == null) value = ImageCache.load(url)
    }
    Box(modifier) {
        val loaded = image
        if (loaded != null) {
            Image(loaded, contentDescription = null, modifier = Modifier.matchParentSize(), contentScale = contentScale)
        } else {
            placeholder()
        }
    }
}

internal object Photos {
    /** Decodes at most about [maxSide] pixels across, to keep memory low. */
    fun decode(bytes: ByteArray, maxSide: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    /**
     * A picked photo as a JPEG at most 2048 px across, turned the right way
     * up. Drawing it again leaves out its metadata (location, camera).
     */
    fun jpeg(context: Context, uri: Uri, longest: Int = 2048): ByteArray? = try {
        val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val side = max(info.size.width, info.size.height)
                if (side > longest) {
                    val scale = longest.toFloat() / side
                    decoder.setTargetSize((info.size.width * scale).roundToInt(), (info.size.height * scale).roundToInt())
                }
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val decoded = decode(bytes, longest) ?: return null
            val turned = upright(decoded, bytes)
            val side = max(turned.width, turned.height)
            if (side > longest) {
                val scale = longest.toFloat() / side
                Bitmap.createScaledBitmap(turned, (turned.width * scale).roundToInt(), (turned.height * scale).roundToInt(), true)
            } else {
                turned
            }
        }
        ByteArrayOutputStream().use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
            out.toByteArray()
        }
    } catch (error: Exception) {
        null
    }

    private fun upright(bitmap: Bitmap, bytes: ByteArray): Bitmap {
        val degrees = try {
            when (ExifInterface(bytes.inputStream()).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                else -> 0f
            }
        } catch (error: Exception) {
            0f
        }
        if (degrees == 0f) return bitmap
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, Matrix().apply { postRotate(degrees) }, true)
    }
}
