package com.videoeditor

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.facebook.react.bridge.*
import com.facebook.react.modules.core.DeviceEventManagerModule
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min

class VideoExporterModule(reactContext: ReactApplicationContext) : ReactContextBaseJavaModule(reactContext) {

    private val executor = Executors.newFixedThreadPool(2)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val activeExports = ConcurrentHashMap<String, ExportJob>()
    private val progressListeners = mutableListOf<ExportProgressListener>()
    private val memoryListeners = mutableListOf<MemoryPressureListener>()
    
    private var memoryConfig = MemoryPressureConfig(
        maxMemoryUsage = 512,
        warningThreshold = 0.7,
        criticalThreshold = 0.9,
        enableMemoryMonitoring = true
    )
    
    override fun getName() = "VideoExporter"

    @ReactMethod
    fun exportVideo(
        projectJSON: String,
        options: ReadableMap,
        retryConfig: ReadableMap?,
        memoryConfig: ReadableMap?,
        promise: Promise
    ) {
        try {
            val exportId = generateExportId()
            val exportOptions = parseExportOptions(options)
            val retryOptions = parseRetryConfig(retryConfig)
            val memoryOptions = parseMemoryConfig(memoryConfig)
            
            val job = ExportJob(
                id = exportId,
                projectJSON = projectJSON,
                options = exportOptions,
                retryConfig = retryOptions,
                memoryConfig = memoryOptions,
                promise = promise
            )
            
            activeExports[exportId] = job
            executor.execute { performExport(job) }
            
        } catch (e: Exception) {
            Log.e(TAG, "Export initialization failed", e)
            promise.reject("EXPORT_INIT_ERROR", "Failed to initialize export: ${e.message}")
        }
    }

    @ReactMethod
    fun getExportProgress(exportId: String, promise: Promise) {
        val job = activeExports[exportId]
        if (job != null) {
            val progress = createProgressMap(job.currentProgress)
            promise.resolve(progress)
        } else {
            promise.reject("EXPORT_NOT_FOUND", "Export job not found: $exportId")
        }
    }

    @ReactMethod
    fun cancelExport(exportId: String, promise: Promise) {
        val job = activeExports[exportId]
        if (job != null) {
            job.cancel()
            activeExports.remove(exportId)
            promise.resolve(true)
        } else {
            promise.resolve(false)
        }
    }

    @ReactMethod
    fun generateWaveform(
        videoPath: String,
        targetSampleRate: Double?,
        downsampleFactor: Double?,
        promise: Promise
    ) {
        executor.execute {
            try {
                val waveform = FFmpegWrapper.generateWaveform(
                    videoPath,
                    targetSampleRate?.toInt() ?: 44100,
                    downsampleFactor?.toInt() ?: 100
                )
                promise.resolve(createWaveformData(waveform))
            } catch (e: Exception) {
                Log.e(TAG, "Waveform generation failed", e)
                promise.reject("WAVEFORM_ERROR", "Failed to generate waveform: ${e.message}")
            }
        }
    }

    @ReactMethod
    fun extractFrame(
        videoPath: String,
        options: ReadableMap,
        promise: Promise
    ) {
        executor.execute {
            try {
                val frameOptions = parseFrameExtractionOptions(options)
                val outputPath = FFmpegWrapper.extractFrame(videoPath, frameOptions)
                promise.resolve(outputPath)
            } catch (e: Exception) {
                Log.e(TAG, "Frame extraction failed", e)
                promise.reject("FRAME_EXTRACTION_ERROR", "Failed to extract frame: ${e.message}")
            }
        }
    }

    @ReactMethod
    fun getVideoMetadata(videoPath: String, promise: Promise) {
        executor.execute {
            try {
                val metadata = FFmpegWrapper.getVideoMetadata(videoPath)
                promise.resolve(createMetadataMap(metadata))
            } catch (e: Exception) {
                Log.e(TAG, "Metadata extraction failed", e)
                promise.reject("METADATA_ERROR", "Failed to extract metadata: ${e.message}")
            }
        }
    }

    @ReactMethod
    fun setMemoryPressureConfig(config: ReadableMap, promise: Promise) {
        try {
            memoryConfig = parseMemoryConfig(config)
            promise.resolve(null)
        } catch (e: Exception) {
            promise.reject("CONFIG_ERROR", "Failed to set memory config: ${e.message}")
        }
    }

    @ReactMethod
    fun getCurrentMemoryUsage(promise: Promise) {
        val runtime = Runtime.getRuntime()
        val usedMemory = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
        promise.resolve(usedMemory)
    }

    @ReactMethod
    fun getHardwareCapabilities(promise: Promise) {
        executor.execute {
            try {
                val capabilities = HardwareCapabilities.getCapabilities()
                promise.resolve(createCapabilitiesMap(capabilities))
            } catch (e: Exception) {
                promise.reject("CAPABILITIES_ERROR", "Failed to get hardware capabilities: ${e.message}")
            }
        }
    }

    @ReactMethod
    fun cleanupTempFiles(promise: Promise) {
        executor.execute {
            try {
                val cleanedCount = FileUtils.cleanupTempFiles(reactApplicationContext)
                promise.resolve(cleanedCount)
            } catch (e: Exception) {
                promise.reject("CLEANUP_ERROR", "Failed to cleanup temp files: ${e.message}")
            }
        }
    }

    @ReactMethod
    fun clearCaches(promise: Promise) {
        executor.execute {
            try {
                CacheManager.clearAllCaches()
                promise.resolve(null)
            } catch (e: Exception) {
                promise.reject("CACHE_ERROR", "Failed to clear caches: ${e.message}")
            }
        }
    }

    private fun performExport(job: ExportJob) {
        var retryCount = 0
        var lastError: Exception? = null
        
        while (retryCount <= job.retryConfig.maxRetries && !job.isCancelled.get()) {
            try {
                // Check memory pressure before starting
                if (memoryConfig.enableMemoryMonitoring) {
                    checkMemoryPressure()
                }
                
                // Start export
                val result = FFmpegWrapper.exportVideo(
                    job.projectJSON,
                    job.options,
                    job.memoryConfig,
                    object : ExportProgressCallback {
                        override fun onProgress(progress: ExportProgress) {
                            job.currentProgress = progress
                            notifyProgress(job.id, progress)
                            
                            // Check memory during export
                            if (memoryConfig.enableMemoryMonitoring) {
                                checkMemoryPressure()
                            }
                        }
                    }
                )
                
                if (job.isCancelled.get()) {
                    job.promise.reject("EXPORT_CANCELLED", "Export was cancelled")
                    return
                }
                
                activeExports.remove(job.id)
                job.promise.resolve(createExportResultMap(result))
                return
                
            } catch (e: Exception) {
                lastError = e
                retryCount++
                
                if (retryCount <= job.retryConfig.maxRetries && !job.isCancelled.get()) {
                    val delay = min(
                        job.retryConfig.retryDelay * Math.pow(job.retryConfig.backoffMultiplier.toDouble(), retryCount - 1.0),
                        job.retryConfig.maxRetryDelay.toDouble()
                    ).toLong()
                    
                    Thread.sleep(delay)
                }
            }
        }
        
        // All retries failed
        activeExports.remove(job.id)
        job.promise.reject("EXPORT_FAILED", "Export failed after $retryCount retries: ${lastError?.message}")
    }

    private fun checkMemoryPressure() {
        val runtime = Runtime.getRuntime()
        val usedMemory = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
        val maxMemory = runtime.maxMemory() / (1024 * 1024)
        val usageRatio = usedMemory.toDouble() / maxMemory
        
        val pressure = when {
            usageRatio >= memoryConfig.criticalThreshold -> "critical"
            usageRatio >= memoryConfig.warningThreshold -> "warning"
            else -> "normal"
        }
        
        notifyMemoryPressure(usedMemory, pressure)
        
        if (pressure == "critical") {
            // Force garbage collection and clear caches
            System.gc()
            CacheManager.clearNonEssentialCaches()
        }
    }

    private fun notifyProgress(exportId: String, progress: ExportProgress) {
        mainHandler.post {
            progressListeners.forEach { listener ->
                listener.onExportProgress(exportId, progress)
            }
            
            // Send to React Native event
            reactApplicationContext
                .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter::class.java)
                .emit("ExportProgress", mapOf(
                    "exportId" to exportId,
                    "progress" to createProgressMap(progress)
                ))
        }
    }

    private fun notifyMemoryPressure(usage: Int, pressure: String) {
        mainHandler.post {
            memoryListeners.forEach { listener ->
                listener.onMemoryPressure(usage, pressure)
            }
            
            // Send to React Native event
            reactApplicationContext
                .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter::class.java)
                .emit("MemoryPressure", mapOf(
                    "usage" to usage,
                    "pressure" to pressure
                ))
        }
    }

    private fun generateExportId(): String = "export_${System.currentTimeMillis()}_${(0..999).random()}"

    companion object {
        private const val TAG = "VideoExporterModule"
    }
}

// Data classes for internal use
data class ExportJob(
    val id: String,
    val projectJSON: String,
    val options: ExportOptions,
    val retryConfig: RetryConfig,
    val memoryConfig: MemoryPressureConfig,
    val promise: Promise,
    var currentProgress: ExportProgress = ExportProgress(),
    val isCancelled: AtomicBoolean = AtomicBoolean(false)
) {
    fun cancel() {
        isCancelled.set(true)
    }
}

data class ExportProgress(
    var phase: String = "preparing",
    var progress: Double = 0.0,
    var currentFrame: Int = 0,
    var totalFrames: Int = 0,
    var fps: Double = 0.0,
    var estimatedTimeRemaining: Long = 0,
    var error: String? = null
)

data class ExportOptions(
    val outputPath: String,
    val resolution: Resolution,
    val bitrate: Int,
    val fps: Int,
    val format: String,
    val quality: String,
    val enableHardwareAcceleration: Boolean = true,
    val maxMemoryUsage: Int = 512
)

data class Resolution(val width: Int, val height: Int)
data class RetryConfig(
    val maxRetries: Int = 3,
    val retryDelay: Long = 1000,
    val backoffMultiplier: Double = 2.0,
    val maxRetryDelay: Long = 10000
)

data class MemoryPressureConfig(
    val maxMemoryUsage: Int,
    val warningThreshold: Double,
    val criticalThreshold: Double,
    val enableMemoryMonitoring: Boolean
)

// Callback interfaces
interface ExportProgressCallback {
    fun onProgress(progress: ExportProgress)
}

interface ExportProgressListener {
    fun onExportProgress(exportId: String, progress: ExportProgress)
}

interface MemoryPressureListener {
    fun onMemoryPressure(usage: Int, pressure: String)
}
