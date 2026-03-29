package com.raptor.fishai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.android.gms.tflite.java.TfLite
import org.tensorflow.lite.DataType
import org.tensorflow.lite.InterpreterApi
import java.io.FileInputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import kotlin.math.roundToInt

class TFLiteClassifier(private val context: Context) {

    var lastInferenceTimeMs: Long = 0L
        private set

    private var interpreter: InterpreterApi? = null
    var initializationError: String? = null
        private set
    var lastInferenceError: String? = null
        private set

    init {
        try {
            loadModel("fishClassificationModel.tflite")
        } catch (e: Exception) {
            initializationError = e.message ?: e.javaClass.simpleName
            interpreter = null
        }
    }

    private fun loadModel(modelName: String) {
        // Ensure Play Services runtime is ready before creating an interpreter from system runtime.
        Tasks.await(TfLite.initialize(context))
        val modelBuffer = loadModelFile(modelName)
        val options = InterpreterApi.Options().setRuntime(
            InterpreterApi.Options.TfLiteRuntime.FROM_SYSTEM_ONLY
        )
        interpreter = InterpreterApi.create(modelBuffer, options)
    }

    private fun loadModelFile(modelName: String): ByteBuffer {
        return try {
            context.assets.openFd(modelName).use { assetFd ->
                FileInputStream(assetFd.fileDescriptor).channel.use { channel ->
                    channel.map(FileChannel.MapMode.READ_ONLY, assetFd.startOffset, assetFd.declaredLength)
                }
            }
        } catch (_: IOException) {
            // Fallback path for compressed assets where openFd() cannot provide a file descriptor.
            context.assets.open(modelName).use { input ->
                val modelBytes = input.readBytes()
                ByteBuffer.allocateDirect(modelBytes.size).order(ByteOrder.nativeOrder()).apply {
                    put(modelBytes)
                    rewind()
                }
            }
        }
    }

    /**
     * Resize the bitmap to model input shape and fill a ByteBuffer matching tensor type.
     */
    private fun preprocessImage(
        bitmap: Bitmap,
        inputHeight: Int,
        inputWidth: Int,
        inputChannels: Int,
        inputType: DataType,
        inputScale: Float,
        inputZeroPoint: Int,
        isNchw: Boolean
    ): ByteBuffer {
        if (inputChannels != 3) {
            throw IllegalArgumentException("Unsupported input channels: $inputChannels")
        }

        val resizedBitmap = Bitmap.createScaledBitmap(bitmap, inputWidth, inputHeight, true)
        val bytesPerChannel = when (inputType) {
            DataType.FLOAT32 -> 4
            DataType.UINT8 -> 1
            else -> throw IllegalArgumentException("Unsupported input tensor type: $inputType")
        }
        val inputBuffer = ByteBuffer.allocateDirect(inputHeight * inputWidth * inputChannels * bytesPerChannel)
        inputBuffer.order(ByteOrder.nativeOrder())

        val pixels = IntArray(inputHeight * inputWidth)
        resizedBitmap.getPixels(pixels, 0, inputWidth, 0, 0, inputWidth, inputHeight)

        fun putChannel(channel: Int) {
            when (inputType) {
                // FIXED FOR EFFICIENTNET: Pass raw pixel values (0.0 - 255.0) instead of scaling to (0.0 - 1.0)
                DataType.FLOAT32 -> inputBuffer.putFloat(channel.toFloat())
                DataType.UINT8 -> inputBuffer.put(channel.toByte())
                DataType.INT8 -> {
                    val quantized = if (inputScale > 0f) {
                        ((channel.toFloat()) / inputScale + inputZeroPoint).roundToInt()
                    } else {
                        channel - 128
                    }
                    inputBuffer.put(quantized.coerceIn(-128, 127).toByte())
                }
                else -> throw IllegalArgumentException("Unsupported input tensor type: $inputType")
            }
        }

        if (isNchw) {
            for (channelIndex in 0 until 3) {
                for (pixelValue in pixels) {
                    val channelValue = when (channelIndex) {
                        0 -> (pixelValue shr 16) and 0xFF
                        1 -> (pixelValue shr 8) and 0xFF
                        else -> pixelValue and 0xFF
                    }
                    putChannel(channelValue)
                }
            }
        } else {
            for (pixelValue in pixels) {
                val r = (pixelValue shr 16) and 0xFF
                val g = (pixelValue shr 8) and 0xFF
                val b = pixelValue and 0xFF
                putChannel(r)
                putChannel(g)
                putChannel(b)
            }
        }

        inputBuffer.rewind()
        return inputBuffer
    }

    /**
     * Load source bitmap from URI.
     */
    private fun loadImage(uri: Uri): Bitmap? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()
            bitmap
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * Run inference and flatten output to probabilities.
     */
    private fun runInference(inputBuffer: ByteBuffer): FloatArray? {
        val modelInterpreter = interpreter ?: return null
        val outputTensor = modelInterpreter.getOutputTensor(0)
        val outputShape = outputTensor.shape()
        val outputType = outputTensor.dataType()

        // Use the last dimension as the class count. This safely avoids
        // issues if the first dimension (batch size) is set to -1 dynamically.
        val classCount = outputShape.last()

        return try {
            if (outputType == DataType.FLOAT32) {
                val output = Array(1) { FloatArray(classCount) }
                modelInterpreter.run(inputBuffer, output)
                output[0]
            } else if (outputType == DataType.UINT8) {
                val outputQuantization = outputTensor.quantizationParams()
                val outputScale = outputQuantization.scale
                val outputZeroPoint = outputQuantization.zeroPoint

                val output = Array(1) { ByteArray(classCount) }
                modelInterpreter.run(inputBuffer, output)

                FloatArray(classCount) { i ->
                    val raw = output[0][i].toInt() and 0xFF
                    if (outputScale > 0f) (raw - outputZeroPoint) * outputScale else raw / 255f
                }
            } else if (outputType == DataType.INT8) {
                val outputQuantization = outputTensor.quantizationParams()
                val outputScale = outputQuantization.scale
                val outputZeroPoint = outputQuantization.zeroPoint

                val output = Array(1) { ByteArray(classCount) }
                modelInterpreter.run(inputBuffer, output)

                FloatArray(classCount) { i ->
                    val raw = output[0][i].toInt()
                    if (outputScale > 0f) (raw - outputZeroPoint) * outputScale else raw / 127f
                }
            } else {
                lastInferenceError = "Unsupported output type: $outputType"
                null
            }
        } catch (e: Exception) {
            lastInferenceError = e.message ?: e.javaClass.simpleName
            Log.e("TFLiteClassifier", "Inference run failed: ${e.message}", e)
            null
        }
    }

    /**
     * Get top prediction from output and return class number
     */
    private fun getTopPrediction(outputArray: FloatArray): Pair<Int, Float>? {
        var maxScore = Float.MIN_VALUE
        var maxIndex = -1

        for ((index, score) in outputArray.withIndex()) {
            if (score > maxScore) {
                maxScore = score
                maxIndex = index
            }
        }

        return if (maxIndex != -1) {
            Pair(maxIndex, maxScore)
        } else {
            null
        }
    }

    /**
     * Complete pipeline: load image, preprocess, and classify
     */
    fun classifyImageFromUri(uri: Uri): Pair<Int, Float>? {
        lastInferenceError = null
        val modelInterpreter = interpreter ?: return null
        val inputTensor = modelInterpreter.getInputTensor(0)
        val inputShape = inputTensor.shape()

        // Loosened shape check: models converted via Python often retain a '-1' for dynamic batch size
        if (inputShape.size != 4) {
            lastInferenceError = "Expected 4D input, got ${inputShape.size}D shape: ${inputShape.contentToString()}"
            return null
        }

        val isNchw = inputShape[1] == 3 || inputShape[1] == -1 && inputShape[3] != 3
        val isNhwc = inputShape[3] == 3 || inputShape[3] == -1 && inputShape[1] != 3

        // Extract height and width safely, defaulting to 224 if dynamic (-1)
        val hIndex = if (isNchw) 2 else 1
        val wIndex = if (isNchw) 3 else 2
        val inputHeight = if (inputShape[hIndex] > 0) inputShape[hIndex] else 224
        val inputWidth = if (inputShape[wIndex] > 0) inputShape[wIndex] else 224
        val inputChannels = 3

        val inputQuantization = inputTensor.quantizationParams()

        // If the model shape is entirely dynamic (e.g., [-1, -1, -1, 3]), explicitly resize it before inference
        if (inputShape.contains(-1)) {
            try {
                val newShape = intArrayOf(1, if (isNchw) 3 else inputHeight, if (isNchw) inputHeight else inputWidth, if (isNchw) inputWidth else 3)
                modelInterpreter.resizeInput(0, newShape)
                modelInterpreter.allocateTensors()
            } catch (e: Exception) {
                Log.w("TFLiteClassifier", "Failed to resize dynamic input tensors, inference might fail", e)
            }
        }

        val bitmap = loadImage(uri) ?: return null
        val inputBuffer = try {
            preprocessImage(
                bitmap = bitmap,
                inputHeight = inputHeight,
                inputWidth = inputWidth,
                inputChannels = inputChannels,
                inputType = inputTensor.dataType(),
                inputScale = inputQuantization.scale,
                inputZeroPoint = inputQuantization.zeroPoint,
                isNchw = isNchw
            )
        } catch (e: Exception) {
            lastInferenceError = e.message ?: e.javaClass.simpleName
            Log.e("TFLiteClassifier", "Preprocess failed", e)
            return null
        }

        val startTime = System.nanoTime()
        val output = runInference(inputBuffer) ?: return null
        lastInferenceTimeMs = (System.nanoTime() - startTime) / 1_000_000L

        return getTopPrediction(output)
    }

    fun close() {
        interpreter?.close()
    }
}