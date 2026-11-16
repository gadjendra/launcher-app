package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Point
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.view.Display
import android.view.WindowManager
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class WallpaperCropMode {
    FILL,
    FIT,
    STRETCH,
}

enum class VignetteShape {
    OVAL,
    CIRCLE,
}

@Immutable
data class VignetteSettings(
    val enabled: Boolean = false,
    val strength: Float = DEFAULT_STRENGTH,
    val size: Float = DEFAULT_SIZE,
    val softness: Float = DEFAULT_SOFTNESS,
    val shape: VignetteShape = VignetteShape.OVAL,
    val centerX: Float = 0f,
    val centerY: Float = 0f,
    val colorArgb: Int = DEFAULT_COLOR_ARGB,
) {
    companion object {
        const val MIN_STRENGTH = 0.0f
        const val MAX_STRENGTH = 1.0f
        const val DEFAULT_STRENGTH = 0.65f

        const val MIN_SIZE = 0.0f
        const val MAX_SIZE = 0.95f
        const val DEFAULT_SIZE = 0.45f

        const val MIN_SOFTNESS = 0.05f
        const val MAX_SOFTNESS = 1.0f
        const val DEFAULT_SOFTNESS = 0.55f

        const val MIN_CENTER = -0.5f
        const val MAX_CENTER = 0.5f

        const val DEFAULT_COLOR_ARGB = 0xFF000000.toInt()
    }
}

@Immutable
data class WallpaperCropTransform(
    val mode: WallpaperCropMode = WallpaperCropMode.FILL,
    val scale: Float = 1.0f,
    val offsetNormX: Float = 0f,
    val offsetNormY: Float = 0f,
) {
    companion object {
        const val MIN_SCALE = 0.2f
        const val MAX_SCALE = 8.0f
        const val MIN_OFFSET_NORM = -4.0f
        const val MAX_OFFSET_NORM = 4.0f
    }
}

@Immutable
data class WallpaperSettings(
    val hasWallpaper: Boolean = false,
    val imageRevision: Int = 0,
    val brightness: Float = DEFAULT_BRIGHTNESS,
    val saturation: Float = DEFAULT_SATURATION,
    val contrast: Float = DEFAULT_CONTRAST,
    val cropTransform: WallpaperCropTransform = WallpaperCropTransform(),
    val vignette: VignetteSettings = VignetteSettings(),
) {
    companion object {
        const val MIN_BRIGHTNESS = 0.15f
        const val MAX_BRIGHTNESS = 1.25f
        const val DEFAULT_BRIGHTNESS = 0.65f

        const val MIN_SATURATION = 0.0f
        const val MAX_SATURATION = 1.0f
        const val DEFAULT_SATURATION = 1.0f

        const val MIN_CONTRAST = 0.5f
        const val MAX_CONTRAST = 1.5f
        const val DEFAULT_CONTRAST = 1.0f
    }
}

sealed interface WallpaperLoadResult {
    data object Success : WallpaperLoadResult
    data class Failure(val errorDetail: String) : WallpaperLoadResult
}

sealed interface WallpaperCropSourceResult {
    data class Ready(
        val bitmap: ImageBitmap,
        val width: Int,
        val height: Int,
        val fromPendingSource: Boolean,
    ) : WallpaperCropSourceResult

    data class Failure(val errorDetail: String) : WallpaperCropSourceResult
}

internal fun formatThrowableDiagnostic(t: Throwable): String {
    val type = t::class.java.simpleName.ifBlank { t::class.java.name }
    val msg = t.message?.takeIf { it.isNotBlank() }
        ?: t.cause?.let { c ->
            val cType = c::class.java.simpleName.ifBlank { c::class.java.name }
            val cMsg = c.message?.takeIf { it.isNotBlank() }
            if (cMsg != null) "$cType: $cMsg" else cType
        }
    return if (!msg.isNullOrBlank()) "$type: $msg" else type
}

interface WallpaperRepository {
    val settings: Flow<WallpaperSettings>
    val wallpaperBitmap: StateFlow<ImageBitmap?>
    suspend fun setWallpaperFromUri(uri: Uri): WallpaperLoadResult
    suspend fun preparePendingSourceFromUri(uri: Uri): WallpaperCropSourceResult =
        WallpaperCropSourceResult.Failure("UnsupportedOperationException: preparePendingSourceFromUri")
    suspend fun loadExistingSourceForCrop(): WallpaperCropSourceResult =
        WallpaperCropSourceResult.Failure("UnsupportedOperationException: loadExistingSourceForCrop")
    suspend fun applyCroppedWallpaper(
        transform: WallpaperCropTransform,
        fromPendingSource: Boolean,
        targetWidthPx: Int,
        targetHeightPx: Int,
    ): WallpaperLoadResult = WallpaperLoadResult.Success
    suspend fun discardPendingWallpaperSource() {}
    suspend fun removeWallpaper()
    suspend fun saveAdjustments(brightness: Float, saturation: Float, contrast: Float)
    suspend fun resetAdjustments()
    suspend fun saveVignette(vignette: VignetteSettings) {}
    suspend fun resetVignette() {}
}

object NoOpWallpaperRepository : WallpaperRepository {
    private val bitmapFlow = MutableStateFlow<ImageBitmap?>(null)
    override val settings: Flow<WallpaperSettings> = flowOf(WallpaperSettings())
    override val wallpaperBitmap: StateFlow<ImageBitmap?> = bitmapFlow.asStateFlow()
    override suspend fun setWallpaperFromUri(uri: Uri): WallpaperLoadResult =
        WallpaperLoadResult.Failure("IllegalStateException: NoOpWallpaperRepository")
    override suspend fun removeWallpaper() {}
    override suspend fun saveAdjustments(brightness: Float, saturation: Float, contrast: Float) {}
    override suspend fun resetAdjustments() {}
}

class DefaultWallpaperRepository(
    private val context: Context,
) : WallpaperRepository {

    private val hasWallpaperKey = booleanPreferencesKey("wallpaper_enabled")
    private val imageRevisionKey = intPreferencesKey("wallpaper_image_revision")
    private val brightnessKey = floatPreferencesKey("wallpaper_brightness")
    private val saturationKey = floatPreferencesKey("wallpaper_saturation")
    private val contrastKey = floatPreferencesKey("wallpaper_contrast")
    private val cropModeKey = stringPreferencesKey("wallpaper_crop_mode")
    private val cropScaleKey = floatPreferencesKey("wallpaper_crop_scale")
    private val cropOffsetXKey = floatPreferencesKey("wallpaper_crop_offset_x")
    private val cropOffsetYKey = floatPreferencesKey("wallpaper_crop_offset_y")

    private val vignetteEnabledKey = booleanPreferencesKey("vignette_enabled")
    private val vignetteStrengthKey = floatPreferencesKey("vignette_strength")
    private val vignetteSizeKey = floatPreferencesKey("vignette_size")
    private val vignetteSoftnessKey = floatPreferencesKey("vignette_softness")
    private val vignetteShapeKey = stringPreferencesKey("vignette_shape")
    private val vignetteCenterXKey = floatPreferencesKey("vignette_center_x")
    private val vignetteCenterYKey = floatPreferencesKey("vignette_center_y")
    private val vignetteColorArgbKey = intPreferencesKey("vignette_color_argb")

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fileMutex = Mutex()

    private val wallpaperFile: File
        get() = File(context.filesDir, WALLPAPER_FILE_NAME)

    private val sourceFile: File
        get() = File(context.filesDir, WALLPAPER_SOURCE_FILE_NAME)

    private val pendingSourceFile: File
        get() = File(context.cacheDir, WALLPAPER_PENDING_SOURCE_FILE_NAME)

    private val _wallpaperBitmap = MutableStateFlow<ImageBitmap?>(null)
    override val wallpaperBitmap: StateFlow<ImageBitmap?> = _wallpaperBitmap.asStateFlow()

    override val settings: Flow<WallpaperSettings> =
        context.launcherDataStore.data.map { prefs ->
            val fileExists = prefs[hasWallpaperKey] == true && wallpaperFile.exists()
            val mode = prefs[cropModeKey]?.let { name ->
                runCatching { WallpaperCropMode.valueOf(name) }.getOrNull()
            } ?: WallpaperCropMode.FILL
            val scale = (prefs[cropScaleKey] ?: 1.0f)
                .coerceIn(WallpaperCropTransform.MIN_SCALE, WallpaperCropTransform.MAX_SCALE)
            val offsetX = (prefs[cropOffsetXKey] ?: 0f)
                .coerceIn(WallpaperCropTransform.MIN_OFFSET_NORM, WallpaperCropTransform.MAX_OFFSET_NORM)
            val offsetY = (prefs[cropOffsetYKey] ?: 0f)
                .coerceIn(WallpaperCropTransform.MIN_OFFSET_NORM, WallpaperCropTransform.MAX_OFFSET_NORM)

            val vignetteShape = prefs[vignetteShapeKey]?.let { name ->
                runCatching { VignetteShape.valueOf(name) }.getOrNull()
            } ?: VignetteShape.OVAL

            WallpaperSettings(
                hasWallpaper = fileExists,
                imageRevision = prefs[imageRevisionKey] ?: 0,
                brightness = (prefs[brightnessKey] ?: WallpaperSettings.DEFAULT_BRIGHTNESS)
                    .coerceIn(WallpaperSettings.MIN_BRIGHTNESS, WallpaperSettings.MAX_BRIGHTNESS),
                saturation = (prefs[saturationKey] ?: WallpaperSettings.DEFAULT_SATURATION)
                    .coerceIn(WallpaperSettings.MIN_SATURATION, WallpaperSettings.MAX_SATURATION),
                contrast = (prefs[contrastKey] ?: WallpaperSettings.DEFAULT_CONTRAST)
                    .coerceIn(WallpaperSettings.MIN_CONTRAST, WallpaperSettings.MAX_CONTRAST),
                cropTransform = WallpaperCropTransform(
                    mode = mode,
                    scale = scale,
                    offsetNormX = offsetX,
                    offsetNormY = offsetY,
                ),
                vignette = VignetteSettings(
                    enabled = prefs[vignetteEnabledKey] ?: false,
                    strength = (prefs[vignetteStrengthKey] ?: VignetteSettings.DEFAULT_STRENGTH)
                        .coerceIn(VignetteSettings.MIN_STRENGTH, VignetteSettings.MAX_STRENGTH),
                    size = (prefs[vignetteSizeKey] ?: VignetteSettings.DEFAULT_SIZE)
                        .coerceIn(VignetteSettings.MIN_SIZE, VignetteSettings.MAX_SIZE),
                    softness = (prefs[vignetteSoftnessKey] ?: VignetteSettings.DEFAULT_SOFTNESS)
                        .coerceIn(VignetteSettings.MIN_SOFTNESS, VignetteSettings.MAX_SOFTNESS),
                    shape = vignetteShape,
                    centerX = (prefs[vignetteCenterXKey] ?: 0f)
                        .coerceIn(VignetteSettings.MIN_CENTER, VignetteSettings.MAX_CENTER),
                    centerY = (prefs[vignetteCenterYKey] ?: 0f)
                        .coerceIn(VignetteSettings.MIN_CENTER, VignetteSettings.MAX_CENTER),
                    colorArgb = prefs[vignetteColorArgbKey] ?: VignetteSettings.DEFAULT_COLOR_ARGB,
                ),
            )
        }.distinctUntilChanged()

    init {
        scope.launch {
            fileMutex.withLock {
                val prefs = context.launcherDataStore.data.first()
                if (prefs[hasWallpaperKey] == true && wallpaperFile.exists()) {
                    _wallpaperBitmap.value = runCatching { decodeSavedBitmap(wallpaperFile).asImageBitmap() }.getOrNull()
                }
            }
        }
    }

    override suspend fun setWallpaperFromUri(uri: Uri): WallpaperLoadResult {
        val prepared = preparePendingSourceFromUri(uri)
        if (prepared is WallpaperCropSourceResult.Failure) {
            return WallpaperLoadResult.Failure(prepared.errorDetail)
        }
        val ready = prepared as WallpaperCropSourceResult.Ready
        val (screenW, screenH) = resolveSystemScreenSizePx(context)
        val fillTransform = createFillCropTransform(
            frameWidth = screenW.toFloat(),
            frameHeight = screenH.toFloat(),
            sourceWidth = ready.width.toFloat(),
            sourceHeight = ready.height.toFloat(),
        )
        return applyCroppedWallpaper(
            transform = fillTransform,
            fromPendingSource = true,
            targetWidthPx = screenW,
            targetHeightPx = screenH,
        )
    }

    override suspend fun preparePendingSourceFromUri(uri: Uri): WallpaperCropSourceResult =
        withContext(Dispatchers.IO) {
            fileMutex.withLock {
                val rawTemp = File(context.cacheDir, WALLPAPER_RAW_URI_CACHE_NAME)
                try {
                    copyUriToFile(uri, rawTemp)
                    val normalized = decodeAndNormalizeSource(rawTemp)
                    var handedOff = false
                    try {
                        writeBitmapJpegAtomically(normalized, pendingSourceFile, quality = 92)
                        val result = WallpaperCropSourceResult.Ready(
                            bitmap = normalized.asImageBitmap(),
                            width = normalized.width,
                            height = normalized.height,
                            fromPendingSource = true,
                        )
                        handedOff = true
                        result
                    } finally {
                        if (!handedOff) {
                            normalized.recycle()
                        }
                    }
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    runCatching { if (pendingSourceFile.exists()) pendingSourceFile.delete() }
                    WallpaperCropSourceResult.Failure(formatThrowableDiagnostic(t))
                } finally {
                    runCatching { if (rawTemp.exists()) rawTemp.delete() }
                }
            }
        }

    override suspend fun loadExistingSourceForCrop(): WallpaperCropSourceResult =
        withContext(Dispatchers.IO) {
            fileMutex.withLock {
                try {
                    val activeSource = when {
                        sourceFile.exists() -> sourceFile
                        wallpaperFile.exists() -> {
                            wallpaperFile.copyTo(sourceFile, overwrite = true)
                            sourceFile
                        }
                        else -> throw FileNotFoundException("Saved wallpaper source does not exist")
                    }
                    val bitmap = decodeSavedBitmap(activeSource)
                    WallpaperCropSourceResult.Ready(
                        bitmap = bitmap.asImageBitmap(),
                        width = bitmap.width,
                        height = bitmap.height,
                        fromPendingSource = false,
                    )
                } catch (t: Throwable) {
                    if (t is CancellationException) throw t
                    WallpaperCropSourceResult.Failure(formatThrowableDiagnostic(t))
                }
            }
        }

    override suspend fun applyCroppedWallpaper(
        transform: WallpaperCropTransform,
        fromPendingSource: Boolean,
        targetWidthPx: Int,
        targetHeightPx: Int,
    ): WallpaperLoadResult = withContext(Dispatchers.IO) {
        fileMutex.withLock {
            var sourceBitmap: Bitmap? = null
            var renderedBitmap: Bitmap? = null
            var handedOffToUi = false
            try {
                if (fromPendingSource) {
                    if (!pendingSourceFile.exists()) {
                        throw FileNotFoundException("Missing pending wallpaper source")
                    }
                    promoteFileAtomically(pendingSourceFile, sourceFile)
                } else if (!sourceFile.exists()) {
                    if (wallpaperFile.exists()) {
                        wallpaperFile.copyTo(sourceFile, overwrite = true)
                    } else {
                        throw FileNotFoundException("Missing wallpaper source file")
                    }
                }

                sourceBitmap = decodeSavedBitmap(sourceFile)
                val (outW, outH) = resolveOutputTargetSize(targetWidthPx, targetHeightPx)
                val clampedTransform = transform.copy(
                    scale = transform.scale.coerceIn(
                        WallpaperCropTransform.MIN_SCALE,
                        WallpaperCropTransform.MAX_SCALE,
                    ),
                    offsetNormX = transform.offsetNormX.coerceIn(
                        WallpaperCropTransform.MIN_OFFSET_NORM,
                        WallpaperCropTransform.MAX_OFFSET_NORM,
                    ),
                    offsetNormY = transform.offsetNormY.coerceIn(
                        WallpaperCropTransform.MIN_OFFSET_NORM,
                        WallpaperCropTransform.MAX_OFFSET_NORM,
                    ),
                )

                val baked = renderCroppedWallpaperBitmap(
                    source = sourceBitmap,
                    outputWidth = outW,
                    outputHeight = outH,
                    transform = clampedTransform,
                )
                renderedBitmap = baked
                sourceBitmap.recycle()
                sourceBitmap = null

                writeBitmapJpegAtomically(baked, wallpaperFile, quality = 90)
                _wallpaperBitmap.value = baked.asImageBitmap()
                handedOffToUi = true

                context.launcherDataStore.edit { prefs ->
                    prefs[hasWallpaperKey] = true
                    prefs[imageRevisionKey] = (prefs[imageRevisionKey] ?: 0) + 1
                    prefs[cropModeKey] = clampedTransform.mode.name
                    prefs[cropScaleKey] = clampedTransform.scale
                    prefs[cropOffsetXKey] = clampedTransform.offsetNormX
                    prefs[cropOffsetYKey] = clampedTransform.offsetNormY
                }
                WallpaperLoadResult.Success
            } catch (t: Throwable) {
                if (t is CancellationException) throw t
                WallpaperLoadResult.Failure(formatThrowableDiagnostic(t))
            } finally {
                runCatching { sourceBitmap?.recycle() }
                if (!handedOffToUi) {
                    runCatching { renderedBitmap?.recycle() }
                }
                if (fromPendingSource) {
                    runCatching { if (pendingSourceFile.exists()) pendingSourceFile.delete() }
                }
            }
        }
    }

    override suspend fun discardPendingWallpaperSource(): Unit = withContext(Dispatchers.IO) {
        fileMutex.withLock {
            runCatching {
                if (pendingSourceFile.exists()) {
                    pendingSourceFile.delete()
                }
            }
        }
    }

    override suspend fun removeWallpaper(): Unit = withContext(Dispatchers.IO) {
        fileMutex.withLock {
            runCatching { if (wallpaperFile.exists()) wallpaperFile.delete() }
            runCatching { if (sourceFile.exists()) sourceFile.delete() }
            runCatching { if (pendingSourceFile.exists()) pendingSourceFile.delete() }
            _wallpaperBitmap.value = null
            context.launcherDataStore.edit { prefs ->
                prefs[hasWallpaperKey] = false
                prefs[imageRevisionKey] = (prefs[imageRevisionKey] ?: 0) + 1
                prefs.remove(cropModeKey)
                prefs.remove(cropScaleKey)
                prefs.remove(cropOffsetXKey)
                prefs.remove(cropOffsetYKey)
            }
        }
    }

    override suspend fun saveAdjustments(
        brightness: Float,
        saturation: Float,
        contrast: Float,
    ) {
        val clampedB = brightness.coerceIn(WallpaperSettings.MIN_BRIGHTNESS, WallpaperSettings.MAX_BRIGHTNESS)
        val clampedS = saturation.coerceIn(WallpaperSettings.MIN_SATURATION, WallpaperSettings.MAX_SATURATION)
        val clampedC = contrast.coerceIn(WallpaperSettings.MIN_CONTRAST, WallpaperSettings.MAX_CONTRAST)
        context.launcherDataStore.edit { prefs ->
            prefs[brightnessKey] = clampedB
            prefs[saturationKey] = clampedS
            prefs[contrastKey] = clampedC
        }
    }

    override suspend fun resetAdjustments() {
        saveAdjustments(
            brightness = WallpaperSettings.DEFAULT_BRIGHTNESS,
            saturation = WallpaperSettings.DEFAULT_SATURATION,
            contrast = WallpaperSettings.DEFAULT_CONTRAST,
        )
    }

    override suspend fun saveVignette(vignette: VignetteSettings) {
        val clamped = clampVignetteSettings(vignette)
        context.launcherDataStore.edit { prefs ->
            prefs[vignetteEnabledKey] = clamped.enabled
            prefs[vignetteStrengthKey] = clamped.strength
            prefs[vignetteSizeKey] = clamped.size
            prefs[vignetteSoftnessKey] = clamped.softness
            prefs[vignetteShapeKey] = clamped.shape.name
            prefs[vignetteCenterXKey] = clamped.centerX
            prefs[vignetteCenterYKey] = clamped.centerY
            prefs[vignetteColorArgbKey] = clamped.colorArgb
        }
    }

    override suspend fun resetVignette() {
        saveVignette(VignetteSettings())
    }

    private fun copyUriToFile(uri: Uri, destination: File) {
        val parent = destination.parentFile
        if (parent != null && !parent.exists()) {
            parent.mkdirs()
        }
        val input = context.contentResolver.openInputStream(uri)
            ?: throw FileNotFoundException("openInputStream returned null for $uri")
        var totalBytes = 0L
        input.use { src ->
            FileOutputStream(destination).use { out ->
                val buffer = ByteArray(STREAM_BUFFER_BYTES)
                while (true) {
                    val read = src.read(buffer)
                    if (read <= 0) break
                    out.write(buffer, 0, read)
                    totalBytes += read
                }
                out.flush()
            }
        }
        if (totalBytes <= 0L) {
            throw IOException("Empty image stream (0 bytes) for $uri")
        }
    }

    private fun decodeSavedBitmap(file: File): Bitmap {
        if (!file.exists()) {
            throw FileNotFoundException("Missing saved wallpaper file: ${file.absolutePath}")
        }
        val opts = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
            ?: throw IOException("BitmapFactory.decodeFile returned null for ${file.name}")
    }

    private fun decodeAndNormalizeSource(sourceRawFile: File): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourceRawFile.absolutePath, bounds)

        val srcW = bounds.outWidth
        val srcH = bounds.outHeight
        if (srcW <= 0 || srcH <= 0) {
            throw IllegalArgumentException(
                "Invalid image dimensions ${srcW}x${srcH} (mime=${bounds.outMimeType ?: "unknown"})",
            )
        }

        val exifRotationDeg = readExifRotationDegrees(sourceRawFile)
        val sampleSize = calculateInSampleSize(
            rawWidth = srcW,
            rawHeight = srcH,
            reqWidth = MAX_SOURCE_SIDE_PX,
            reqHeight = MAX_SOURCE_SIDE_PX,
        )

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val sampled = BitmapFactory.decodeFile(sourceRawFile.absolutePath, decodeOpts)
            ?: throw IllegalStateException(
                "BitmapFactory.decodeFile returned null (sampleSize=$sampleSize, src=${srcW}x${srcH})",
            )

        val oriented = if (exifRotationDeg != 0) {
            val matrix = Matrix().apply { postRotate(exifRotationDeg.toFloat()) }
            val rotated = Bitmap.createBitmap(sampled, 0, 0, sampled.width, sampled.height, matrix, true)
            if (rotated !== sampled) sampled.recycle()
            rotated
        } else {
            sampled
        }

        val maxDim = max(oriented.width, oriented.height)
        if (maxDim <= MAX_SOURCE_SIDE_PX) {
            return oriented
        }

        val scale = MAX_SOURCE_SIDE_PX.toFloat() / maxDim.toFloat()
        val scaledW = (oriented.width * scale).roundToInt().coerceAtLeast(1)
        val scaledH = (oriented.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(oriented, scaledW, scaledH, true)
        if (scaled !== oriented) {
            oriented.recycle()
        }
        return scaled
    }

    private fun readExifRotationDegrees(file: File): Int {
        return runCatching {
            val exif = ExifInterface(file.absolutePath)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        }.getOrDefault(0)
    }

    private fun writeBitmapJpegAtomically(bitmap: Bitmap, targetFile: File, quality: Int) {
        val dir = targetFile.parentFile ?: context.filesDir
        if (!dir.exists() && !dir.mkdirs()) {
            throw IOException("Cannot create dir: ${dir.absolutePath}")
        }
        val tempFile = File(dir, "${targetFile.name}.tmp")
        FileOutputStream(tempFile).use { out ->
            val ok = bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            if (!ok) {
                throw IOException("Bitmap.compress(JPEG) returned false")
            }
            out.flush()
        }
        promoteFileAtomically(tempFile, targetFile)
    }

    private fun promoteFileAtomically(fromFile: File, targetFile: File) {
        val dir = targetFile.parentFile
        if (dir != null && !dir.exists() && !dir.mkdirs()) {
            throw IOException("Cannot create dir: ${dir.absolutePath}")
        }
        if (targetFile.exists() && !targetFile.delete()) {
            throw IOException("Cannot replace existing file ${targetFile.absolutePath}")
        }
        if (!fromFile.renameTo(targetFile)) {
            fromFile.copyTo(targetFile, overwrite = true)
            fromFile.delete()
        }
    }

    companion object {
        private const val WALLPAPER_FILE_NAME = "launcher_wallpaper.jpg"
        private const val WALLPAPER_SOURCE_FILE_NAME = "launcher_wallpaper_source.jpg"
        private const val WALLPAPER_PENDING_SOURCE_FILE_NAME = "launcher_wallpaper_source_pending.jpg"
        private const val WALLPAPER_RAW_URI_CACHE_NAME = "wallpaper_picker_temp"
        private const val STREAM_BUFFER_BYTES = 32 * 1024
        const val MAX_SOURCE_SIDE_PX = 2048
        const val MAX_OUTPUT_SIDE_PX = 2560
    }
}

internal fun clampVignetteSettings(v: VignetteSettings): VignetteSettings = v.copy(
    strength = v.strength.coerceIn(VignetteSettings.MIN_STRENGTH, VignetteSettings.MAX_STRENGTH),
    size = v.size.coerceIn(VignetteSettings.MIN_SIZE, VignetteSettings.MAX_SIZE),
    softness = v.softness.coerceIn(VignetteSettings.MIN_SOFTNESS, VignetteSettings.MAX_SOFTNESS),
    centerX = v.centerX.coerceIn(VignetteSettings.MIN_CENTER, VignetteSettings.MAX_CENTER),
    centerY = v.centerY.coerceIn(VignetteSettings.MIN_CENTER, VignetteSettings.MAX_CENTER),
)

internal fun resolveSystemScreenSizePx(context: Context): Pair<Int, Int> {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        val wm = context.getSystemService(WindowManager::class.java)
        val bounds = runCatching { wm?.maximumWindowMetrics?.bounds }.getOrNull()
        if (bounds != null && bounds.width() > 0 && bounds.height() > 0) {
            return bounds.width() to bounds.height()
        }
    }
    val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
    val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
    if (display != null) {
        val point = Point()
        @Suppress("DEPRECATION")
        display.getRealSize(point)
        if (point.x > 0 && point.y > 0) {
            return point.x to point.y
        }
    }
    val metrics = context.resources.displayMetrics
    return metrics.widthPixels.coerceAtLeast(1) to metrics.heightPixels.coerceAtLeast(1)
}

internal fun resolveOutputTargetSize(widthPx: Int, heightPx: Int): Pair<Int, Int> {
    val w = widthPx.coerceAtLeast(1)
    val h = heightPx.coerceAtLeast(1)
    val maxSide = max(w, h)
    if (maxSide <= DefaultWallpaperRepository.MAX_OUTPUT_SIDE_PX) {
        return w to h
    }
    val scale = DefaultWallpaperRepository.MAX_OUTPUT_SIDE_PX.toFloat() / maxSide.toFloat()
    return (w * scale).roundToInt().coerceAtLeast(1) to (h * scale).roundToInt().coerceAtLeast(1)
}

internal fun computeCropBaseSize(
    mode: WallpaperCropMode,
    frameWidth: Float,
    frameHeight: Float,
    sourceWidth: Float,
    sourceHeight: Float,
): Pair<Float, Float> {
    val fw = frameWidth.coerceAtLeast(1f)
    val fh = frameHeight.coerceAtLeast(1f)
    val sw = sourceWidth.coerceAtLeast(1f)
    val sh = sourceHeight.coerceAtLeast(1f)
    return when (mode) {
        WallpaperCropMode.FILL -> {
            val s = max(fw / sw, fh / sh)
            (sw * s) to (sh * s)
        }
        WallpaperCropMode.FIT -> {
            val s = min(fw / sw, fh / sh)
            (sw * s) to (sh * s)
        }
        WallpaperCropMode.STRETCH -> fw to fh
    }
}

/**
 * Ratio of "Fill" size to "Fit" size (>= 1.0f), clamped to [MIN_SCALE, MAX_SCALE].
 */
internal fun computeFillScaleRelativeToFit(
    frameWidth: Float,
    frameHeight: Float,
    sourceWidth: Float,
    sourceHeight: Float,
): Float {
    val fw = frameWidth.coerceAtLeast(1f)
    val fh = frameHeight.coerceAtLeast(1f)
    val sw = sourceWidth.coerceAtLeast(1f)
    val sh = sourceHeight.coerceAtLeast(1f)
    val fitS = min(fw / sw, fh / sh).coerceAtLeast(0.0001f)
    val fillS = max(fw / sw, fh / sh)
    return (fillS / fitS).coerceIn(WallpaperCropTransform.MIN_SCALE, WallpaperCropTransform.MAX_SCALE)
}

internal fun createFillCropTransform(
    frameWidth: Float,
    frameHeight: Float,
    sourceWidth: Float,
    sourceHeight: Float,
): WallpaperCropTransform = WallpaperCropTransform(
    mode = WallpaperCropMode.FIT,
    scale = computeFillScaleRelativeToFit(frameWidth, frameHeight, sourceWidth, sourceHeight),
    offsetNormX = 0f,
    offsetNormY = 0f,
)

internal fun normalizeCropTransformForEditor(
    saved: WallpaperCropTransform,
    frameWidth: Float,
    frameHeight: Float,
    sourceWidth: Float,
    sourceHeight: Float,
): WallpaperCropTransform {
    return when (saved.mode) {
        WallpaperCropMode.FILL -> {
            val fillRatio = computeFillScaleRelativeToFit(frameWidth, frameHeight, sourceWidth, sourceHeight)
            WallpaperCropTransform(
                mode = WallpaperCropMode.FIT,
                scale = (saved.scale * fillRatio).coerceIn(
                    WallpaperCropTransform.MIN_SCALE,
                    WallpaperCropTransform.MAX_SCALE,
                ),
                offsetNormX = saved.offsetNormX.coerceIn(
                    WallpaperCropTransform.MIN_OFFSET_NORM,
                    WallpaperCropTransform.MAX_OFFSET_NORM,
                ),
                offsetNormY = saved.offsetNormY.coerceIn(
                    WallpaperCropTransform.MIN_OFFSET_NORM,
                    WallpaperCropTransform.MAX_OFFSET_NORM,
                ),
            )
        }
        WallpaperCropMode.FIT, WallpaperCropMode.STRETCH -> saved.copy(
            scale = saved.scale.coerceIn(WallpaperCropTransform.MIN_SCALE, WallpaperCropTransform.MAX_SCALE),
            offsetNormX = saved.offsetNormX.coerceIn(
                WallpaperCropTransform.MIN_OFFSET_NORM,
                WallpaperCropTransform.MAX_OFFSET_NORM,
            ),
            offsetNormY = saved.offsetNormY.coerceIn(
                WallpaperCropTransform.MIN_OFFSET_NORM,
                WallpaperCropTransform.MAX_OFFSET_NORM,
            ),
        )
    }
}

internal data class CropDestRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

internal fun computeCropDestRect(
    outputWidth: Int,
    outputHeight: Int,
    sourceWidth: Int,
    sourceHeight: Int,
    transform: WallpaperCropTransform,
): CropDestRect {
    val fw = outputWidth.coerceAtLeast(1).toFloat()
    val fh = outputHeight.coerceAtLeast(1).toFloat()
    val sw = sourceWidth.coerceAtLeast(1).toFloat()
    val sh = sourceHeight.coerceAtLeast(1).toFloat()

    val (baseW, baseH) = computeCropBaseSize(transform.mode, fw, fh, sw, sh)
    val scale = transform.scale.coerceIn(WallpaperCropTransform.MIN_SCALE, WallpaperCropTransform.MAX_SCALE)
    val imgW = baseW * scale
    val imgH = baseH * scale
    val tx = transform.offsetNormX.coerceIn(
        WallpaperCropTransform.MIN_OFFSET_NORM,
        WallpaperCropTransform.MAX_OFFSET_NORM,
    ) * fw
    val ty = transform.offsetNormY.coerceIn(
        WallpaperCropTransform.MIN_OFFSET_NORM,
        WallpaperCropTransform.MAX_OFFSET_NORM,
    ) * fh
    val left = (fw - imgW) * 0.5f + tx
    val top = (fh - imgH) * 0.5f + ty
    return CropDestRect(left = left, top = top, right = left + imgW, bottom = top + imgH)
}

internal fun renderCroppedWallpaperBitmap(
    source: Bitmap,
    outputWidth: Int,
    outputHeight: Int,
    transform: WallpaperCropTransform,
): Bitmap {
    val outW = outputWidth.coerceAtLeast(1)
    val outH = outputHeight.coerceAtLeast(1)
    val outBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.RGB_565)
    outBitmap.eraseColor(Color.BLACK)
    val canvas = Canvas(outBitmap)

    val rect = computeCropDestRect(
        outputWidth = outW,
        outputHeight = outH,
        sourceWidth = source.width,
        sourceHeight = source.height,
        transform = transform,
    )
    val dstRect = RectF(rect.left, rect.top, rect.right, rect.bottom)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
    canvas.drawBitmap(source, null, dstRect, paint)
    return outBitmap
}

internal fun calculateInSampleSize(
    rawWidth: Int,
    rawHeight: Int,
    reqWidth: Int,
    reqHeight: Int,
): Int {
    var inSampleSize = 1
    if (rawHeight > reqHeight || rawWidth > reqWidth) {
        val halfHeight = rawHeight / 2
        val halfWidth = rawWidth / 2
        while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
            inSampleSize *= 2
        }
    }
    while ((rawWidth / inSampleSize) > reqWidth * 4 || (rawHeight / inSampleSize) > reqHeight * 4) {
        inSampleSize *= 2
    }
    return inSampleSize.coerceAtLeast(1)
}

internal fun buildWallpaperColorMatrix(
    brightness: Float,
    saturation: Float,
    contrast: Float,
): ColorMatrix {
    val sat = saturation.coerceIn(WallpaperSettings.MIN_SATURATION, WallpaperSettings.MAX_SATURATION)
    val con = contrast.coerceIn(WallpaperSettings.MIN_CONTRAST, WallpaperSettings.MAX_CONTRAST)
    val bri = brightness.coerceIn(WallpaperSettings.MIN_BRIGHTNESS, WallpaperSettings.MAX_BRIGHTNESS)

    val scale = bri * con
    val offset = bri * 128f * (1f - con)
    val invSat = 1f - sat
    val r = 0.213f * invSat * scale
    val g = 0.715f * invSat * scale
    val b = 0.072f * invSat * scale
    val diagSat = sat * scale

    return ColorMatrix(
        floatArrayOf(
            r + diagSat, g, b, 0f, offset,
            r, g + diagSat, b, 0f, offset,
            r, g, b + diagSat, 0f, offset,
            0f, 0f, 0f, 1f, 0f,
        ),
    )
}
