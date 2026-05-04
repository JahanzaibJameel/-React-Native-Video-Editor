package com.videoeditor

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

object Utils {
    
    fun createProgressMap(progress: com.videoeditor.ExportProgress): Map<String, Any> {
        return mapOf(
            "phase" to progress.phase,
            "progress" to progress.progress,
            "currentFrame" to progress.currentFrame,
            "totalFrames" to progress.totalFrames,
            "fps" to progress.fps,
            "estimatedTimeRemaining" to progress.estimatedTimeRemaining,
            "error" to (progress.error ?: "")
        )
    }
    
    fun createWaveformData(waveform: com.videoeditor.WaveformData): Map<String, Any> {
        return mapOf(
            "amplitudes" to waveform.amplitudes.toList(),
            "sampleRate" to waveform.sampleRate,
            "durationFrames" to waveform.durationFrames,
            "durationSeconds" to waveform.durationSeconds,
            "peaks" to waveform.peaks
        )
    }
    
    fun createMetadataDict(metadata: com.videoeditor.VideoMetadata): Map<String, Any> {
        return mapOf(
            "duration" to metadata.duration,
            "width" to metadata.width,
            "height" to metadata.height,
            "fps" to metadata.fps,
            "bitrate" to metadata.bitrate,
            "format" to metadata.format,
            "hasAudio" to metadata.hasAudio,
            "hasVideo" to metadata.hasVideo
        )
    }
    
    fun createCapabilitiesMap(capabilities: com.videoeditor.HardwareCapabilityResult): Map<String, Any> {
        return mapOf(
            "supportsHardwareEncoding" to capabilities.supportsHardwareEncoding,
            "supportsHardwareDecoding" to capabilities.supportsHardwareDecoding,
            "maxConcurrentExports" to capabilities.maxConcurrentExports,
            "recommendedMaxResolution" to mapOf(
                "width" to capabilities.recommendedMaxResolution.width,
                "height" to capabilities.recommendedMaxResolution.height
            )
        )
    }
    
    fun createExportResultMap(result: com.videoeditor.ExportResult): Map<String, Any> {
        return mapOf(
            "success" to result.success,
            "outputPath" to (result.outputPath ?: ""),
            "fileSize" to (result.fileSize ?: 0),
            "duration" to (result.duration ?: 0.0),
            "error" to (result.error ?: ""),
            "metadata" to (result.metadata?.let { createMetadataDict(it) } ?: mapOf<String, Any>())
        )
    }
    
    fun parseExportOptions(options: com.facebook.react.bridge.ReadableMap): com.videoeditor.ExportOptions {
        val resolutionMap = options.getMap("resolution")
        val resolution = com.videoeditor.Resolution(
            width = resolutionMap?.getInt("width") ?: 1920,
            height = resolutionMap?.getInt("height") ?: 1080
        )
        
        return com.videoeditor.ExportOptions(
            outputPath = options.getString("outputPath") ?: "",
            resolution = resolution,
            bitrate = options.getInt("bitrate") ?: 2000,
            fps = options.getInt("fps") ?: 30,
            format = options.getString("format") ?: "mp4",
            quality = options.getString("quality") ?: "medium",
            enableHardwareAcceleration = options.getBoolean("enableHardwareAcceleration") ?: true,
            maxMemoryUsage = options.getInt("maxMemoryUsage") ?: 512
        )
    }
    
    fun parseRetryConfig(config: com.facebook.react.bridge.ReadableMap?): com.videoeditor.RetryConfig {
        if (config == null) {
            return com.videoeditor.RetryConfig()
        }
        
        return com.videoeditor.RetryConfig(
            maxRetries = config.getInt("maxRetries") ?: 3,
            retryDelay = config.getInt("retryDelay") ?: 1000,
            backoffMultiplier = config.getDouble("backoffMultiplier") ?: 2.0,
            maxRetryDelay = config.getInt("maxRetryDelay") ?: 10000
        )
    }
    
    fun parseMemoryConfig(config: com.facebook.react.bridge.ReadableMap?): com.videoeditor.MemoryPressureConfig {
        if (config == null) {
            return com.videoeditor.MemoryPressureConfig(
                maxMemoryUsage = 512,
                warningThreshold = 0.7,
                criticalThreshold = 0.9,
                enableMemoryMonitoring = true
            )
        }
        
        return com.videoeditor.MemoryPressureConfig(
            maxMemoryUsage = config.getInt("maxMemoryUsage") ?: 512,
            warningThreshold = config.getDouble("warningThreshold") ?: 0.7,
            criticalThreshold = config.getDouble("criticalThreshold") ?: 0.9,
            enableMemoryMonitoring = config.getBoolean("enableMemoryMonitoring") ?: true
        )
    }
    
    fun parseFrameExtractionOptions(options: com.facebook.react.bridge.ReadableMap): com.videoeditor.FrameExtractionOptions {
        return com.videoeditor.FrameExtractionOptions(
            frameNumber = options.getInt("frameNumber") ?: 0,
            outputPath = options.getString("outputPath") ?: "",
            width = options.getInt("width"),
            height = options.getInt("height"),
            quality = options.getInt("quality")
        )
    }
    
    fun generateTimestamp(): String {
        val sdf = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
        return sdf.format(Date())
    }
    
    fun getTempDirectory(context: Context): File {
        val tempDir = File(context.cacheDir, "video_editor_temp")
        if (!tempDir.exists()) {
            tempDir.mkdirs()
        }
        return tempDir
    }
    
    fun cleanupTempFiles(context: Context): Int {
        val tempDir = getTempDirectory(context)
        var cleanedCount = 0
        
        if (tempDir.exists()) {
            tempDir.listFiles()?.forEach { file ->
                if (file.delete()) {
                    cleanedCount++
                }
            }
        }
        
        return cleanedCount
    }
}
