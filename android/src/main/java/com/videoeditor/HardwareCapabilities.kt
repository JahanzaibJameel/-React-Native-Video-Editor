package com.videoeditor

import android.content.Context
import android.os.Build
import android.util.Log

object HardwareCapabilities {
    
    fun getCapabilities(): HardwareCapabilityResult {
        return try {
            val capabilities = HardwareCapabilityResult(
                supportsHardwareEncoding = checkHardwareEncodingSupport(),
                supportsHardwareDecoding = checkHardwareDecodingSupport(),
                maxConcurrentExports = calculateMaxConcurrentExports(),
                recommendedMaxResolution = getRecommendedResolution()
            )
            
            Log.d(TAG, "Hardware capabilities: $capabilities")
            capabilities
            
        } catch (e: Exception) {
            Log.e(TAG, "Failed to get hardware capabilities", e)
            getDefaultCapabilities()
        }
    }
    
    private fun checkHardwareEncodingSupport(): Boolean {
        return try {
            // Check for MediaCodec hardware encoder support
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                // Check for H.264 hardware encoder
                android.media.MediaCodecList(MediaCodecList.ALL_CODECS)
                    .find { codecInfo ->
                        codecInfo.supportedTypes.contains("video/avc") && 
                        codecInfo.isEncoder
                    }?.let { codecInfo ->
                        !codecInfo.name.startsWith("OMX.google.") && 
                        !codecInfo.name.startsWith("OMX.ffmpeg.")
                    } != null
            } else {
                false
            }
        } catch (e: Exception) {
            Log.w(TAG, "Hardware encoding check failed", e)
            false
        }
    }
    
    private fun checkHardwareDecodingSupport(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                android.media.MediaCodecList(MediaCodecList.ALL_CODECS)
                    .any { codecInfo ->
                        codecInfo.supportedTypes.contains("video/avc") && 
                        !codecInfo.isEncoder
                    }
            } else {
                false
            }
        } catch (e: Exception) {
            Log.w(TAG, "Hardware decoding check failed", e)
            false
        }
    }
    
    private fun calculateMaxConcurrentExports(): Int {
        return try {
            val runtime = Runtime.getRuntime()
            val availableProcessors = runtime.availableProcessors()
            val maxMemory = runtime.maxMemory() / (1024 * 1024) // MB
            
            // Calculate based on CPU cores and available memory
            val cpuBasedLimit = maxOf(1, availableProcessors / 2)
            val memoryBasedLimit = maxOf(1, (maxMemory / 512).toInt()) // 512MB per export
            
            min(cpuBasedLimit, memoryBasedLimit, 4) // Max 4 concurrent exports
        } catch (e: Exception) {
            Log.w(TAG, "Failed to calculate max concurrent exports", e)
            1
        }
    }
    
    private fun getRecommendedResolution(): Resolution {
        return try {
            when {
                isHighEndDevice() -> Resolution(width = 3840, height = 2160) // 4K
                isMidRangeDevice() -> Resolution(width = 1920, height = 1080) // 1080p
                else -> Resolution(width = 1280, height = 720) // 720p
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to get recommended resolution", e)
            Resolution(width = 1920, height = 1080)
        }
    }
    
    private fun isHighEndDevice(): Boolean {
        return try {
            val runtime = Runtime.getRuntime()
            val maxMemory = runtime.maxMemory() / (1024 * 1024) // MB
            val availableProcessors = runtime.availableProcessors()
            
            // High-end criteria: 6GB+ RAM, 8+ CPU cores
            maxMemory >= 6144 && availableProcessors >= 8
        } catch (e: Exception) {
            false
        }
    }
    
    private fun isMidRangeDevice(): Boolean {
        return try {
            val runtime = Runtime.getRuntime()
            val maxMemory = runtime.maxMemory() / (1024 * 1024) // MB
            val availableProcessors = runtime.availableProcessors()
            
            // Mid-range criteria: 3GB+ RAM, 4+ CPU cores
            maxMemory >= 3072 && availableProcessors >= 4
        } catch (e: Exception) {
            false
        }
    }
    
    private fun getDefaultCapabilities(): HardwareCapabilityResult {
        return HardwareCapabilityResult(
            supportsHardwareEncoding = false,
            supportsHardwareDecoding = false,
            maxConcurrentExports = 1,
            recommendedMaxResolution = Resolution(width = 1920, height = 1080)
        )
    }
    
    private const val TAG = "HardwareCapabilities"
}

data class HardwareCapabilityResult(
    val supportsHardwareEncoding: Boolean,
    val supportsHardwareDecoding: Boolean,
    val maxConcurrentExports: Int,
    val recommendedMaxResolution: Resolution
)

data class Resolution(
    val width: Int,
    val height: Int
)
