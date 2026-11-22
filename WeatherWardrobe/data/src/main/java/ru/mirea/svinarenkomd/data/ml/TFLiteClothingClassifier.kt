package ru.mirea.svinarenkomd.data.ml

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.exifinterface.media.ExifInterface
import org.tensorflow.lite.DataType
import org.tensorflow.lite.Interpreter
import ru.mirea.svinarenkomd.domain.models.RecognitionResult
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import kotlin.math.exp
import kotlin.math.min

class TFLiteClothingClassifier(
    private val context: Context
) {

    private data class Prediction(val label: String, val confidence: Float)

    private data class ClothingMapping(
        val russianName: String,
        val category: String,
        val minTemp: Int,
        val maxTemp: Int
    )

    private val labels: List<String> by lazy { loadLabels() }

    private val interpreter: Interpreter by lazy { createInterpreter() }

    private fun createInterpreter(): Interpreter {
        val modelBuffer = loadModelBuffer()
        val options = Interpreter.Options().setNumThreads(4)
        val tflite = Interpreter(modelBuffer, options)
        val inputTensor = tflite.getInputTensor(0)
        val outputTensor = tflite.getOutputTensor(0)
        val inQuant = inputTensor.quantizationParams()
        val outQuant = outputTensor.quantizationParams()
        Log.d(
            TAG,
            "Loaded $MODEL_ASSET | input=${inputTensor.shape().contentToString()} ${inputTensor.dataType()} " +
                "quant(scale=${inQuant.scale}, zp=${inQuant.zeroPoint}) | " +
                "output=${outputTensor.shape().contentToString()} ${outputTensor.dataType()} " +
                "quant(scale=${outQuant.scale}, zp=${outQuant.zeroPoint})"
        )
        return tflite
    }

    private fun loadModelBuffer(): ByteBuffer {
        return try {
            context.assets.openFd(MODEL_ASSET).use { afd ->
                FileInputStream(afd.fileDescriptor).use { fis ->
                    fis.channel.map(FileChannel.MapMode.READ_ONLY, afd.startOffset, afd.declaredLength)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Asset openFd failed (${e.message}), reading stream into direct ByteBuffer")
            val bytes = context.assets.open(MODEL_ASSET).use { it.readBytes() }
            ByteBuffer.allocateDirect(bytes.size).apply {
                order(ByteOrder.nativeOrder())
                put(bytes)
                rewind()
            }
        }
    }

    private fun loadLabels(): List<String> {
        return context.assets.open(LABELS_ASSET).bufferedReader(Charsets.UTF_8).use { reader ->
            reader.readLines().map { it.trim() }.filter { it.isNotEmpty() }
        }
    }

    fun classify(imagePath: String): RecognitionResult {
        val decoded = decodeBitmap(imagePath)
            ?: return RecognitionResult(
                recognizedLabel = "Не удалось прочитать изображение",
                confidence = 0f,
                suggestedCategory = "Ошибка декодирования",
                suggestedMinTemp = 10,
                suggestedMaxTemp = 20,
                isClothingDetected = false,
                imageUri = imagePath
            )

        val tflite = interpreter
        val inputTensor = tflite.getInputTensor(0)
        val outputTensor = tflite.getOutputTensor(0)
        val inputShape = inputTensor.shape()
        val inputHeight = inputShape.getOrNull(1) ?: 224
        val inputWidth = inputShape.getOrNull(2) ?: 224
        val numClasses = outputTensor.shape().last()

        val squared = centerCropSquare(decoded)
        val resized = if (squared.width == inputWidth && squared.height == inputHeight) {
            squared
        } else {
            Bitmap.createScaledBitmap(squared, inputWidth, inputHeight, true)
        }
        if (squared !== decoded && squared !== resized) {
            squared.recycle()
        }

        val inputBuffer = buildInputBuffer(
            bitmap = resized,
            inputWidth = inputWidth,
            inputHeight = inputHeight,
            dataType = inputTensor.dataType(),
            scale = inputTensor.quantizationParams().scale,
            zeroPoint = inputTensor.quantizationParams().zeroPoint
        )
        if (resized !== decoded) {
            resized.recycle()
        }
        decoded.recycle()

        val outputBytesPerElement = when (outputTensor.dataType()) {
            DataType.FLOAT32 -> 4
            DataType.UINT8, DataType.INT8 -> 1
            else -> 4
        }
        val outputBuffer = ByteBuffer.allocateDirect(numClasses * outputBytesPerElement)
            .order(ByteOrder.nativeOrder())

        val startMs = SystemClock.elapsedRealtime()
        tflite.run(inputBuffer, outputBuffer)
        val elapsedMs = SystemClock.elapsedRealtime() - startMs

        val probabilities = extractProbabilities(
            outputBuffer = outputBuffer,
            numClasses = numClasses,
            dataType = outputTensor.dataType(),
            scale = outputTensor.quantizationParams().scale,
            zeroPoint = outputTensor.quantizationParams().zeroPoint
        )

        val top5 = probabilities.indices
            .sortedByDescending { probabilities[it] }
            .take(5)
            .map { index ->
                val label = labels.getOrElse(index) { "class_$index" }
                Prediction(label = label, confidence = probabilities[index].coerceIn(0f, 1f))
            }

        val top3Formatted = top5.take(3).map { pred ->
            "${pred.label} (${(pred.confidence * 100).toInt()}%)"
        }
        Log.d(TAG, "Inference ${elapsedMs}ms for '$imagePath' | top-3: ${top3Formatted.joinToString(", ")}")

        val top1 = top5.first()
        val matched = findClothingMatch(top5)
        return if (matched != null) {
            val (prediction, mapping) = matched
            RecognitionResult(
                recognizedLabel = mapping.russianName,
                confidence = prediction.confidence,
                suggestedCategory = mapping.category,
                suggestedMinTemp = mapping.minTemp,
                suggestedMaxTemp = mapping.maxTemp,
                rawModelLabel = prediction.label,
                topPredictions = top3Formatted,
                isClothingDetected = true,
                imageUri = imagePath
            )
        } else {
            RecognitionResult(
                recognizedLabel = "Не одежда (${top1.label})",
                confidence = top1.confidence,
                suggestedCategory = "Не распознано как одежда",
                suggestedMinTemp = 10,
                suggestedMaxTemp = 20,
                rawModelLabel = top1.label,
                topPredictions = top3Formatted,
                isClothingDetected = false,
                imageUri = imagePath
            )
        }
    }

    private fun decodeBitmap(imagePath: String): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            openStream(imagePath)?.use { BitmapFactory.decodeStream(it, null, bounds) }

            val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, 768, 768)
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val bitmap = openStream(imagePath)?.use { BitmapFactory.decodeStream(it, null, opts) }
                ?: return null
            applyExifRotationIfNeeded(imagePath, bitmap)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decode '$imagePath': ${e.message}", e)
            null
        }
    }

    private fun openStream(imagePath: String) = when {
        imagePath.startsWith(ASSET_PREFIX) -> {
            context.assets.open(imagePath.removePrefix(ASSET_PREFIX))
        }
        imagePath.startsWith("content://") -> {
            context.contentResolver.openInputStream(Uri.parse(imagePath))
        }
        imagePath.startsWith("file://") -> {
            val path = Uri.parse(imagePath).path
            if (path != null) FileInputStream(File(path)) else null
        }
        else -> {
            val file = File(imagePath)
            if (file.exists()) FileInputStream(file) else context.assets.open(imagePath)
        }
    }

    private fun applyExifRotationIfNeeded(imagePath: String, bitmap: Bitmap): Bitmap {
        if (imagePath.startsWith(ASSET_PREFIX)) return bitmap
        val orientation = try {
            openStream(imagePath)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }

        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return bitmap

        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (height > reqH || width > reqW) {
            val halfH = height / 2
            val halfW = width / 2
            while ((halfH / inSampleSize) >= reqH && (halfW / inSampleSize) >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun centerCropSquare(source: Bitmap): Bitmap {
        val size = min(source.width, source.height)
        val x = (source.width - size) / 2
        val y = (source.height - size) / 2
        return Bitmap.createBitmap(source, x, y, size, size)
    }

    private fun buildInputBuffer(
        bitmap: Bitmap,
        inputWidth: Int,
        inputHeight: Int,
        dataType: DataType,
        scale: Float,
        zeroPoint: Int
    ): ByteBuffer {
        val pixels = IntArray(inputWidth * inputHeight)
        bitmap.getPixels(pixels, 0, inputWidth, 0, 0, inputWidth, inputHeight)

        val bytesPerChannel = if (dataType == DataType.FLOAT32) 4 else 1
        val buffer = ByteBuffer.allocateDirect(inputWidth * inputHeight * 3 * bytesPerChannel)
            .order(ByteOrder.nativeOrder())

        for (pixel in pixels) {
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF

            when (dataType) {
                DataType.UINT8 -> {
                    // Модель ожидает исходные значения RGB в диапазоне [0, 255]
                    buffer.put(r.toByte())
                    buffer.put(g.toByte())
                    buffer.put(b.toByte())
                }
                DataType.INT8 -> {
                    val effectiveScale = if (scale > 0f) scale else (1f / 128f)
                    val normR = (r - 127.5f) / 127.5f
                    val normG = (g - 127.5f) / 127.5f
                    val normB = (b - 127.5f) / 127.5f
                    val qr = (normR / effectiveScale + zeroPoint).toInt().coerceIn(-128, 127)
                    val qg = (normG / effectiveScale + zeroPoint).toInt().coerceIn(-128, 127)
                    val qb = (normB / effectiveScale + zeroPoint).toInt().coerceIn(-128, 127)
                    buffer.put(qr.toByte())
                    buffer.put(qg.toByte())
                    buffer.put(qb.toByte())
                }
                DataType.FLOAT32 -> {
                    // Нормализация RGB в [-1, 1] для float32-входа EfficientNet-Lite0
                    buffer.putFloat((r - 127.5f) / 127.5f)
                    buffer.putFloat((g - 127.5f) / 127.5f)
                    buffer.putFloat((b - 127.5f) / 127.5f)
                }
                else -> {
                    buffer.put(r.toByte())
                    buffer.put(g.toByte())
                    buffer.put(b.toByte())
                }
            }
        }
        buffer.rewind()
        return buffer
    }

    private fun extractProbabilities(
        outputBuffer: ByteBuffer,
        numClasses: Int,
        dataType: DataType,
        scale: Float,
        zeroPoint: Int
    ): FloatArray {
        outputBuffer.rewind()
        val raw = FloatArray(numClasses)
        when (dataType) {
            DataType.UINT8 -> {
                val effectiveScale = if (scale > 0f) scale else (1f / 255f)
                for (i in 0 until numClasses) {
                    val unsignedVal = outputBuffer.get().toInt() and 0xFF
                    raw[i] = (unsignedVal - zeroPoint) * effectiveScale
                }
            }
            DataType.INT8 -> {
                val effectiveScale = if (scale > 0f) scale else (1f / 128f)
                for (i in 0 until numClasses) {
                    val signedVal = outputBuffer.get().toInt()
                    raw[i] = (signedVal - zeroPoint) * effectiveScale
                }
            }
            DataType.FLOAT32 -> {
                for (i in 0 until numClasses) {
                    raw[i] = outputBuffer.float
                }
            }
            else -> {
                for (i in 0 until numClasses) {
                    raw[i] = (outputBuffer.get().toInt() and 0xFF) / 255f
                }
            }
        }

        if (dataType == DataType.UINT8 && zeroPoint == 0) {
            // Квантованная модель сразу возвращает вероятности в [0.0, 1.0]
            return raw
        }

        val sum = raw.sum()
        val hasNegative = raw.any { it < 0f }
        val isProbDistribution = !hasNegative && sum in 0.90f..1.10f && raw.any { it > 0.01f }
        if (isProbDistribution) {
            return raw
        }

        // Применяем softmax, если модель вернула сырые логиты
        val maxLogit = raw.maxOrNull() ?: 0f
        var expSum = 0f
        val probs = FloatArray(numClasses)
        for (i in 0 until numClasses) {
            val e = exp((raw[i] - maxLogit).toDouble()).toFloat()
            probs[i] = e
            expSum += e
        }
        if (expSum > 0f) {
            for (i in 0 until numClasses) {
                probs[i] /= expSum
            }
        }
        return probs
    }

    private fun findClothingMatch(top5: List<Prediction>): Pair<Prediction, ClothingMapping>? {
        val top1 = top5.firstOrNull() ?: return null
        mapImageNetLabel(top1.label)?.let { return top1 to it }

        for (candidate in top5.drop(1)) {
            if (candidate.confidence >= MIN_SECONDARY_CLOTHING_CONFIDENCE) {
                mapImageNetLabel(candidate.label)?.let { return candidate to it }
            }
        }
        return null
    }

    private fun mapImageNetLabel(label: String): ClothingMapping? {
        val trimmed = label.trim()
        // В ImageNet "Cardigan" с заглавной буквы — порода собак (вельш-корги), а не свитер
        if (trimmed == "Cardigan") return null

        return when (trimmed.lowercase()) {
            "fur coat" -> ClothingMapping(
                russianName = "Зимняя куртка / Парка",
                category = "Верхняя одежда (Зимняя)",
                minTemp = -25,
                maxTemp = 0
            )
            "trench coat", "cloak", "poncho", "lab coat",
            "suit", "bulletproof vest", "military uniform" -> ClothingMapping(
                russianName = "Пальто / Плащ / Куртка / Пиджак",
                category = "Верхняя одежда",
                minTemp = 4,
                maxTemp = 16
            )
            "sweatshirt", "cardigan", "wool", "pajama" -> ClothingMapping(
                russianName = "Худи / Свитшот / Свитер",
                category = "Верх (Тёплый верх)",
                minTemp = 8,
                maxTemp = 18
            )
            "jersey", "t-shirt", "tee shirt", "shirt", "polo shirt" -> ClothingMapping(
                russianName = "Футболка / Поло / Рубашка",
                category = "Верх (Лёгкий верх)",
                minTemp = 18,
                maxTemp = 35
            )
            "jean", "blue jean", "denim" -> ClothingMapping(
                russianName = "Джинсы / Брюки",
                category = "Низ (Джинсы / Брюки)",
                minTemp = -5,
                maxTemp = 22
            )
            "swimming trunks" -> ClothingMapping(
                russianName = "Мужские шорты",
                category = "Низ (Шорты)",
                minTemp = 20,
                maxTemp = 35
            )
            "running shoe", "loafer", "clog" -> ClothingMapping(
                russianName = "Кроссовки / Кеды / Лоферы",
                category = "Обувь",
                minTemp = 5,
                maxTemp = 25
            )
            "sandal" -> ClothingMapping(
                russianName = "Сандалии / Летняя обувь",
                category = "Обувь",
                minTemp = 20,
                maxTemp = 38
            )
            "cowboy boot", "boot" -> ClothingMapping(
                russianName = "Ботинки",
                category = "Обувь",
                minTemp = -15,
                maxTemp = 10
            )
            else -> null
        }
    }

    companion object {
        private const val TAG = "TFLiteClassifier"
        const val MODEL_ASSET = "efficientnet_lite0.tflite"
        const val LABELS_ASSET = "imagenet_labels.txt"
        const val ASSET_PREFIX = "asset://"
        private const val MIN_SECONDARY_CLOTHING_CONFIDENCE = 0.05f
    }
}
