package com.magickamy.liquid.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Process
import android.os.Process as AndroidProcess
import android.util.LruCache
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.tensorflow.lite.Interpreter
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.MessageDigest
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Lightweight, fully on-device poster subject extraction powered by U²-NetP.
 *
 * The 320px saliency model is downloaded once, SHA-256 verified and kept in app-private storage.
 * Inference, mask refinement and disk-cache writes run on a single background-priority worker.
 * ML Kit is not used for subject segmentation.
 */
object PosterCutout {
    private const val CACHE_VERSION = "u2netp-v1"
    private const val MODEL_FILE_NAME = "u2netp.tflite"
    private const val MODEL_URL =
        "https://huggingface.co/wasi-master/u2netp-tflite/resolve/main/u2netp.tflite"
    private const val MODEL_SHA256 =
        "558136589a47e97f53944ac3f65ba56f4efb5f6bae8e92b573e7c463d20fdb58"
    private const val MODEL_BYTES = 4_575_464L
    private const val INPUT_SIZE = 320
    private const val MAX_EDGE = 1500
    private const val MIN_SUBJECT_AREA = 0.008f
    private const val RETRY_AFTER_MS = 60_000L

    private val memory = LruCache<String, Bitmap>(5)
    private val failedAt = HashMap<String, Long>()
    private val mutex = Mutex()
    private var interpreter: Interpreter? = null
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .callTimeout(45, TimeUnit.SECONDS)
        .build()

    private val worker = Executors.newSingleThreadExecutor { task ->
        Thread {
            AndroidProcess.setThreadPriority(AndroidProcess.THREAD_PRIORITY_BACKGROUND)
            task.run()
        }.apply { name = "u2netp-cutout" }
    }.asCoroutineDispatcher()

    var status by mutableStateOf("U²-NetP not initialized")
        private set

    fun resetFailures() {
        synchronized(failedAt) { failedAt.clear() }
        status = "Ready to retry"
    }

    suspend fun get(context: Context, url: String): Bitmap? {
        if (url.isBlank()) return null
        memory.get(url)?.let { return it }
        val app = context.applicationContext
        return mutex.withLock {
            memory.get(url)?.let { return@withLock it }
            withContext(worker) {
                val dir = File(app.cacheDir, "cutouts").apply { mkdirs() }
                val output = File(dir, "${sha(url)}_$CACHE_VERSION.png")
                if (output.isFile) {
                    BitmapFactory.decodeFile(output.path)?.let {
                        memory.put(url, it)
                        return@withContext it
                    }
                }
                val failed = synchronized(failedAt) { failedAt[url] }
                if (failed != null && System.currentTimeMillis() - failed < RETRY_AFTER_MS) {
                    return@withContext null
                }

                val source = runCatching { loadPoster(app, url) }.getOrNull()
                if (source == null) {
                    status = "Poster image could not be loaded"
                    synchronized(failedAt) { failedAt[url] = System.currentTimeMillis() }
                    return@withContext null
                }

                val cutout = runCatching {
                    val raw = inferAndCompose(source, app)
                    finish(raw)
                }.onFailure {
                    status = "U²-NetP: ${(it.message ?: it.javaClass.simpleName).take(100)}"
                }.getOrNull()

                if (cutout == null) {
                    if (status.startsWith("U²-NetP not")) status = "No reliable subject found"
                    synchronized(failedAt) { failedAt[url] = System.currentTimeMillis() }
                    null
                } else {
                    status = "U²-NetP ready · cached"
                    memory.put(url, cutout)
                    runCatching {
                        output.outputStream().use {
                            cutout.compress(Bitmap.CompressFormat.PNG, 100, it)
                        }
                    }
                    cutout
                }
            }
        }
    }

    private suspend fun loadPoster(context: Context, url: String): Bitmap? {
        val request = ImageRequest.Builder(context).data(url)
            .size(640, 960).allowHardware(false)
            .bitmapConfig(Bitmap.Config.ARGB_8888).build()
        return (context.imageLoader.execute(request) as? SuccessResult)?.drawable?.toBitmap()
    }

    private fun getInterpreter(context: Context): Interpreter {
        interpreter?.let { return it }
        val model = ensureModel(context)
        val options = Interpreter.Options().setNumThreads(2)
        return Interpreter(model, options).also { interpreter = it }
    }

    private fun ensureModel(context: Context): File {
        val directory = File(context.filesDir, "models").apply { mkdirs() }
        val model = File(directory, MODEL_FILE_NAME)
        if (model.isFile && model.length() == MODEL_BYTES &&
            sha256(model) == MODEL_SHA256
        ) return model

        status = "Downloading U²-NetP model"
        val temporary = File(directory, "$MODEL_FILE_NAME.part")
        val request = Request.Builder().url(MODEL_URL).get().build()
        http.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "Model download HTTP ${response.code}" }
            val body = response.body ?: error("Empty model response")
            check(body.contentLength() == -1L || body.contentLength() == MODEL_BYTES) {
                "Unexpected model size"
            }
            temporary.outputStream().use { output ->
                body.byteStream().use { input -> input.copyTo(output) }
            }
        }
        check(temporary.length() == MODEL_BYTES) { "Incomplete U²-NetP model" }
        check(sha256(temporary) == MODEL_SHA256) { "U²-NetP checksum mismatch" }
        if (model.exists()) model.delete()
        check(temporary.renameTo(model)) { "Could not install U²-NetP model" }
        status = "U²-NetP model ready"
        return model
    }

    /**
     * U²-NetP contract: RGB NHWC 320x320, per-image max normalization followed by ImageNet
     * normalization. The fused saliency output is selected by tensor name when available.
     */
    private suspend fun inferAndCompose(source: Bitmap, context: Context): Bitmap? {
        val engine = getInterpreter(context)
        val input = ByteBuffer.allocateDirect(INPUT_SIZE * INPUT_SIZE * 3 * 4)
            .order(ByteOrder.nativeOrder())
        val scaled = Bitmap.createScaledBitmap(source, INPUT_SIZE, INPUT_SIZE, true)
        val pixels = IntArray(INPUT_SIZE * INPUT_SIZE)
        scaled.getPixels(pixels, 0, INPUT_SIZE, 0, 0, INPUT_SIZE, INPUT_SIZE)
        if (scaled !== source) scaled.recycle()

        var peak = 1f / 255f
        for (color in pixels) {
            peak = max(peak, max(
                max((color shr 16 and 255) / 255f, (color shr 8 and 255) / 255f),
                (color and 255) / 255f
            ))
        }
        val means = floatArrayOf(0.485f, 0.456f, 0.406f)
        val deviations = floatArrayOf(0.229f, 0.224f, 0.225f)
        for (color in pixels) {
            val red = (color shr 16 and 255) / 255f / peak
            val green = (color shr 8 and 255) / 255f / peak
            val blue = (color and 255) / 255f / peak
            input.putFloat((red - means[0]) / deviations[0])
            input.putFloat((green - means[1]) / deviations[1])
            input.putFloat((blue - means[2]) / deviations[2])
        }
        input.rewind()

        val fusedIndex = (0 until engine.outputTensorCount).firstOrNull {
            engine.getOutputTensor(it).name().contains("1959")
        } ?: (engine.outputTensorCount - 1).coerceAtLeast(0)
        val outputTensor = engine.getOutputTensor(fusedIndex)
        val outputShape = outputTensor.shape()
        val outputCount = outputShape.fold(1) { total, dimension -> total * dimension }
        check(outputCount == INPUT_SIZE * INPUT_SIZE) {
            "Unexpected U²-NetP output shape: ${outputShape.contentToString()}"
        }
        val output = ByteBuffer.allocateDirect(outputCount * 4).order(ByteOrder.nativeOrder())
        engine.runForMultipleInputsOutputs(arrayOf(input), hashMapOf(fusedIndex to output))
        output.rewind()

        val saliency = FloatArray(outputCount)
        var low = Float.POSITIVE_INFINITY
        var high = Float.NEGATIVE_INFINITY
        for (i in saliency.indices) {
            val value = output.float
            saliency[i] = value
            low = min(low, value)
            high = max(high, value)
        }
        if (!low.isFinite() || high - low < 1e-5f) return null
        val range = high - low
        val normalized = FloatArray(outputCount) {
            ((saliency[it] - low) / range).coerceIn(0f, 1f)
        }

        // Bilinear upsample the soft mask and apply a smooth contrast curve. Keeping
        // intermediate alpha values preserves hair, fur and anti-aliased object contours.
        val sourcePixels = IntArray(source.width * source.height)
        source.getPixels(sourcePixels, 0, source.width, 0, 0, source.width, source.height)
        val resultPixels = IntArray(sourcePixels.size)
        val scaleX = INPUT_SIZE.toFloat() / source.width
        val scaleY = INPUT_SIZE.toFloat() / source.height
        var visible = 0
        for (y in 0 until source.height) {
            val fy = ((y + 0.5f) * scaleY - 0.5f).coerceIn(0f, INPUT_SIZE - 1f)
            val y0 = fy.toInt()
            val y1 = min(INPUT_SIZE - 1, y0 + 1)
            val wy = fy - y0
            for (x in 0 until source.width) {
                val fx = ((x + 0.5f) * scaleX - 0.5f).coerceIn(0f, INPUT_SIZE - 1f)
                val x0 = fx.toInt()
                val x1 = min(INPUT_SIZE - 1, x0 + 1)
                val wx = fx - x0
                val top = normalized[y0 * INPUT_SIZE + x0] * (1f - wx) +
                    normalized[y0 * INPUT_SIZE + x1] * wx
                val bottom = normalized[y1 * INPUT_SIZE + x0] * (1f - wx) +
                    normalized[y1 * INPUT_SIZE + x1] * wx
                val mask = top * (1f - wy) + bottom * wy
                val t = ((mask - 0.08f) / 0.84f).coerceIn(0f, 1f)
                val smooth = t * t * (3f - 2f * t)
                val alpha = (smooth * 255f).toInt().coerceIn(0, 255)
                if (alpha > 24) visible++
                resultPixels[y * source.width + x] =
                    (sourcePixels[y * source.width + x] and 0x00FFFFFF) or (alpha shl 24)
            }
        }
        if (visible.toFloat() / resultPixels.size < MIN_SUBJECT_AREA) return null

        val foreground = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        foreground.setPixels(resultPixels, 0, source.width, 0, 0, source.width, source.height)

        // Preserve nearby poster lettering as glyph-shaped pixels, without retaining its box.
        val bounds = alphaBounds(foreground) ?: return foreground
        val textParts = runCatching { PosterTextMask.detect(source) }.getOrDefault(emptyList())
        if (textParts.isEmpty()) return foreground
        val composite = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(composite)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(foreground, 0f, 0f, paint)
        val joinDistance = max(40f, max(source.width, source.height) * 0.14f)
        textParts.forEach { part ->
            val dx = max(0, max(bounds.left - (part.left + part.width),
                part.left - (bounds.right + 1)))
            val dy = max(0, max(bounds.top - (part.top + part.height),
                part.top - (bounds.bottom + 1)))
            if (sqrt((dx * dx + dy * dy).toFloat()) <= joinDistance) {
                canvas.drawBitmap(part.bitmap, part.left.toFloat(), part.top.toFloat(), paint)
            }
        }
        foreground.recycle()
        return composite
    }

    private fun alphaBounds(bitmap: Bitmap): android.graphics.Rect? {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        var left = width
        var top = height
        var right = -1
        var bottom = -1
        for (y in 0 until height) for (x in 0 until width) {
            if ((pixels[y * width + x] ushr 24) > 24) {
                left = min(left, x)
                top = min(top, y)
                right = max(right, x)
                bottom = max(bottom, y)
            }
        }
        return if (right < left || bottom < top) null
        else android.graphics.Rect(left, top, right + 1, bottom + 1)
    }

    private fun finish(raw: Bitmap?): Bitmap? {
        raw ?: return null
        val longEdge = max(raw.width, raw.height)
        val scale = min(2f, MAX_EDGE.toFloat() / longEdge)
        val scaled = if (scale > 1.05f) {
            Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt(),
                (raw.height * scale).toInt(), true)
        } else raw
        if (scaled !== raw) raw.recycle()
        return trim(feather(scaled))
    }

    /** Light alpha-only erosion and separable blur produce a soft, decontaminated edge. */
    private fun feather(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val px = IntArray(w * h)
        src.getPixels(px, 0, w, 0, 0, w, h)
        var alpha = FloatArray(w * h) { (px[it] ushr 24) / 255f }
        alpha = boxBlur(erode(alpha, w, h, 1), w, h, 2)
        for (i in px.indices) {
            val t = ((alpha[i] - 0.035f) / 0.93f).coerceIn(0f, 1f)
            val smooth = t * t * (3f - 2f * t)
            px[i] = (px[i] and 0x00FFFFFF) or ((smooth * 255f).toInt() shl 24)
        }
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also {
            it.setPixels(px, 0, w, 0, 0, w, h)
            if (it !== src) src.recycle()
        }
    }

    private fun erode(a: FloatArray, w: Int, h: Int, r: Int): FloatArray {
        val tmp = FloatArray(a.size)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                var value = 1f
                for (k in max(0, x - r)..min(w - 1, x + r)) value = min(value, a[row + k])
                tmp[row + x] = value
            }
        }
        val out = FloatArray(a.size)
        for (x in 0 until w) for (y in 0 until h) {
            var value = 1f
            for (k in max(0, y - r)..min(h - 1, y + r)) value = min(value, tmp[k * w + x])
            out[y * w + x] = value
        }
        return out
    }

    private fun boxBlur(a: FloatArray, w: Int, h: Int, r: Int): FloatArray {
        val tmp = FloatArray(a.size)
        val size = (2 * r + 1).toFloat()
        for (y in 0 until h) {
            val row = y * w
            var sum = 0f
            for (k in -r..r) sum += a[row + k.coerceIn(0, w - 1)]
            for (x in 0 until w) {
                tmp[row + x] = sum / size
                sum += a[row + (x + r + 1).coerceIn(0, w - 1)] -
                    a[row + (x - r).coerceIn(0, w - 1)]
            }
        }
        val out = FloatArray(a.size)
        for (x in 0 until w) {
            var sum = 0f
            for (k in -r..r) sum += tmp[k.coerceIn(0, h - 1) * w + x]
            for (y in 0 until h) {
                out[y * w + x] = sum / size
                sum += tmp[(y + r + 1).coerceIn(0, h - 1) * w + x] -
                    tmp[(y - r).coerceIn(0, h - 1) * w + x]
            }
        }
        return out
    }

    private fun trim(bitmap: Bitmap?): Bitmap? {
        bitmap ?: return null
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        var minX = w; var minY = h; var maxX = -1; var maxY = -1
        for (y in 0 until h) for (x in 0 until w) {
            if ((pixels[y * w + x] ushr 24) > 24) {
                minX = min(minX, x); minY = min(minY, y)
                maxX = max(maxX, x); maxY = max(maxY, y)
            }
        }
        if (maxX < 0) return null
        val cropW = maxX - minX + 1
        val cropH = maxY - minY + 1
        if (cropW.toLong() * cropH < w.toLong() * h * MIN_SUBJECT_AREA) return null
        return Bitmap.createBitmap(bitmap, minX, minY, cropW, cropH).also {
            if (it !== bitmap) bitmap.recycle()
        }
    }

    private fun sha(text: String): String =
        MessageDigest.getInstance("SHA-1").digest(text.toByteArray())
            .joinToString("") { "%02x".format(it) }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
