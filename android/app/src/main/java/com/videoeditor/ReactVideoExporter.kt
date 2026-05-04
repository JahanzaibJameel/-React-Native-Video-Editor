package com.videoeditor

import com.facebook.react.bridge.*
import com.facebook.react.modules.core.DeviceEventManagerModule
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

class ReactVideoExporter(reactContext: ReactApplicationContext) : ReactContextBaseJavaModule(reactContext) {

    private val coroutineScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private var currentJob: Job? = null

    override fun getName() = "ReactVideoExporter"

    @ReactMethod
    fun exportVideo(projectJson: String, outputPath: String, options: ReadableMap, promise: Promise) {
        try {
            // Cancel any existing export
            currentJob?.cancel()
            
            currentJob = coroutineScope.launch {
                try {
                    val ffmpegWrapper = FFmpegWrapper(reactApplicationContext)
                    
                    // Parse project and options
                    val project = JSONObject(projectJson)
                    val exportOptions = parseExportOptions(options)
                    
                    // Check disk space
                    val outputDir = File(outputPath).parentFile
                    if (outputDir != null && !hasEnoughDiskSpace(outputDir, 1024 * 1024 * 1024)) { // 1GB minimum
                        promise.reject("DISK_FULL", "Not enough disk space for export")
                        return@launch
                    }
                    
                    // Start export with retry logic
                    val result = performExportWithRetry(ffmpegWrapper, project, outputPath, exportOptions)
                    
                    promise.resolve(result)
                    
                } catch (e: CancellationException) {
                    promise.reject("CANCELLED", "Export was cancelled")
                } catch (e: Exception) {
                    promise.reject("EXPORT_ERROR", "Export failed: ${e.message}")
                }
            }
            
        } catch (e: Exception) {
            promise.reject("INVALID_INPUT", "Invalid input parameters: ${e.message}")
        }
    }

    @ReactMethod
    fun cancelExport(promise: Promise) {
        try {
            currentJob?.cancel()
            promise.resolve("Export cancelled")
        } catch (e: Exception) {
            promise.reject("CANCEL_ERROR", "Failed to cancel export: ${e.message}")
        }
    }

    @ReactMethod
    fun addListener(eventName: String) {
        // Required for event emitter
    }

    @ReactMethod
    fun removeListeners(count: Int) {
        // Required for event emitter
    }

    private fun parseExportOptions(options: ReadableMap): ExportOptions {
        return ExportOptions(
            resolution = Resolution(
                width = options.getInt("width"),
                height = options.getInt("height")
            ),
            bitrate = options.getInt("bitrate"),
            fps = options.getInt("fps"),
            format = options.getString("format") ?: "mp4",
            quality = options.getString("quality") ?: "medium"
        )
    }

    private suspend fun performExportWithRetry(
        ffmpegWrapper: FFmpegWrapper,
        project: JSONObject,
        outputPath: String,
        options: ExportOptions
    ): String {
        var lastException: Exception? = null
        
        for (attempt in 1..3) {
            try {
                val currentOptions = if (attempt > 1) {
                    // Reduce quality on retry
                    options.copy(
                        bitrate = (options.bitrate * 0.7).toInt(),
                        resolution = options.resolution.copy(
                            width = (options.resolution.width * 0.8).toInt(),
                            height = (options.resolution.height * 0.8).toInt()
                        ),
                        quality = "medium"
                    )
                } else {
                    options
                }
                
                return ffmpegWrapper.exportVideo(project, outputPath, currentOptions) { progress ->
                    sendProgressEvent(progress)
                }
                
            } catch (e: Exception) {
                lastException = e
                if (attempt < 3) {
                    // Exponential backoff
                    delay(1000L * attempt)
                }
            }
        }
        
        throw lastException ?: Exception("Export failed after 3 attempts")
    }

    private fun sendProgressEvent(progress: ExportProgress) {
        reactApplicationContext
            .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter::class.java)
            .emit("onExportProgress", Arguments.makeNativeMap(
                mapOf(
                    "frame" to progress.frame,
                    "totalFrames" to progress.totalFrames,
                    "fps" to progress.fps,
                    "bitrate" to progress.bitrate,
                    "size" to progress.size,
                    "time" to progress.time
                )
            ))
    }

    private fun hasEnoughDiskSpace(directory: File, requiredBytes: Long): Boolean {
        return try {
            val stat = directory.stat
            stat.freeSpace >= requiredBytes
        } catch (e: Exception) {
            false
        }
    }

    @ReactMethod
    fun generateWaveform(videoPath: String, promise: Promise) {
        coroutineScope.launch {
            try {
                val ffmpegWrapper = FFmpegWrapper(reactApplicationContext)
                val waveform = ffmpegWrapper.generateWaveform(videoPath)
                
                val result = Arguments.makeNativeMap(
                    mapOf(
                        "amplitudes" to Arguments.fromArray(waveform.amplitudes.toDoubleArray()),
                        "sampleRate" to waveform.sampleRate,
                        "durationFrames" to waveform.durationFrames
                    )
                )
                
                promise.resolve(result)
            } catch (e: Exception) {
                promise.reject("WAVEFORM_ERROR", "Failed to generate waveform: ${e.message}")
            }
        }
    }

    @ReactMethod
    fun extractFrame(videoPath: String, frameNumber: Int, outputPath: String, promise: Promise) {
        coroutineScope.launch {
            try {
                val ffmpegWrapper = FFmpegWrapper(reactApplicationContext)
                val framePath = ffmpegWrapper.extractFrame(videoPath, frameNumber, outputPath)
                promise.resolve(framePath)
            } catch (e: Exception) {
                promise.reject("FRAME_EXTRACTION_ERROR", "Failed to extract frame: ${e.message}")
            }
        }
    }
}

data class ExportOptions(
    val resolution: Resolution,
    val bitrate: Int,
    val fps: Int,
    val format: String,
    val quality: String
)

data class Resolution(
    val width: Int,
    val height: Int
)

data class ExportProgress(
    val frame: Int,
    val totalFrames: Int,
    val fps: Double,
    val bitrate: Int,
    val size: Long,
    val time: Double
)

data class WaveformData(
    val amplitudes: FloatArray,
    val sampleRate: Int,
    val durationFrames: Int
)
