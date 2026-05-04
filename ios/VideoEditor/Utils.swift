import Foundation

class Utils {
    
    static func createProgressDict(_ progress: ExportProgress) -> [String: Any] {
        return [
            "phase": progress.phase,
            "progress": progress.progress,
            "currentFrame": progress.currentFrame,
            "totalFrames": progress.totalFrames,
            "fps": progress.fps,
            "estimatedTimeRemaining": progress.estimatedTimeRemaining,
            "error": progress.error ?? ""
        ]
    }
    
    static func createWaveformDict(_ waveform: WaveformData) -> [String: Any] {
        return [
            "amplitudes": Array(waveform.amplitudes),
            "sampleRate": waveform.sampleRate,
            "durationFrames": waveform.durationFrames,
            "durationSeconds": waveform.durationSeconds,
            "peaks": waveform.peaks
        ]
    }
    
    static func createMetadataDict(_ metadata: VideoMetadata) -> [String: Any] {
        return [
            "duration": metadata.duration,
            "width": metadata.width,
            "height": metadata.height,
            "fps": metadata.fps,
            "bitrate": metadata.bitrate,
            "format": metadata.format,
            "hasAudio": metadata.hasAudio,
            "hasVideo": metadata.hasVideo
        ]
    }
    
    static func createCapabilitiesDict(_ capabilities: HardwareCapabilityResult) -> [String: Any] {
        return [
            "supportsHardwareEncoding": capabilities.supportsHardwareEncoding,
            "supportsHardwareDecoding": capabilities.supportsHardwareDecoding,
            "maxConcurrentExports": capabilities.maxConcurrentExports,
            "recommendedMaxResolution": [
                "width": capabilities.recommendedMaxResolution.width,
                "height": capabilities.recommendedMaxResolution.height
            ]
        ]
    }
    
    static func createExportResultDict(_ result: ExportResult) -> [String: Any] {
        var dict: [String: Any] = [
            "success": result.success,
            "outputPath": result.outputPath ?? "",
            "fileSize": result.fileSize ?? 0,
            "duration": result.duration ?? 0.0,
            "error": result.error ?? ""
        ]
        
        if let metadata = result.metadata {
            dict["metadata"] = createMetadataDict(metadata)
        }
        
        return dict
    }
    
    static func parseExportOptions(_ options: [String: Any]) -> ExportOptions {
        let resolutionDict = options["resolution"] as? [String: Any] ?? [:]
        let resolution = Resolution(
            width: resolutionDict["width"] as? Int ?? 1920,
            height: resolutionDict["height"] as? Int ?? 1080
        )
        
        return ExportOptions(
            outputPath: options["outputPath"] as? String ?? "",
            resolution: resolution,
            bitrate: options["bitrate"] as? Int ?? 2000,
            fps: options["fps"] as? Int ?? 30,
            format: options["format"] as? String ?? "mp4",
            quality: options["quality"] as? String ?? "medium",
            enableHardwareAcceleration: options["enableHardwareAcceleration"] as? Bool ?? true,
            maxMemoryUsage: options["maxMemoryUsage"] as? Int ?? 512
        )
    }
    
    static func parseRetryConfig(_ config: [String: Any]?) -> RetryConfig {
        guard let config = config else {
            return RetryConfig()
        }
        
        return RetryConfig(
            maxRetries: config["maxRetries"] as? Int ?? 3,
            retryDelay: config["retryDelay"] as? Int ?? 1000,
            backoffMultiplier: config["backoffMultiplier"] as? Double ?? 2.0,
            maxRetryDelay: config["maxRetryDelay"] as? Int ?? 10000
        )
    }
    
    static func parseMemoryConfig(_ config: [String: Any]?) -> MemoryPressureConfig {
        guard let config = config else {
            return MemoryPressureConfig(
                maxMemoryUsage: 512,
                warningThreshold: 0.7,
                criticalThreshold: 0.9,
                enableMemoryMonitoring: true
            )
        }
        
        return MemoryPressureConfig(
            maxMemoryUsage: config["maxMemoryUsage"] as? Int ?? 512,
            warningThreshold: config["warningThreshold"] as? Double ?? 0.7,
            criticalThreshold: config["criticalThreshold"] as? Double ?? 0.9,
            enableMemoryMonitoring: config["enableMemoryMonitoring"] as? Bool ?? true
        )
    }
    
    static func parseFrameExtractionOptions(_ options: [String: Any]) -> FrameExtractionOptions {
        return FrameExtractionOptions(
            frameNumber: options["frameNumber"] as? Int ?? 0,
            outputPath: options["outputPath"] as? String ?? "",
            width: options["width"] as? Int,
            height: options["height"] as? Int,
            quality: options["quality"] as? Int
        )
    }
    
    static func generateTimestamp() -> String {
        let formatter = DateFormatter()
        formatter.dateFormat = "yyyyMMdd_HHmmss"
        return formatter.string(from: Date())
    }
    
    static func getTempDirectory() -> URL {
        let tempDir = FileManager.default.temporaryDirectory.appendingPathComponent("video_editor_temp")
        
        do {
            try FileManager.default.createDirectory(at: tempDir, withIntermediateDirectories: true)
        } catch {
            print("Failed to create temp directory: \(error)")
        }
        
        return tempDir
    }
    
    static func cleanupTempFiles() -> Int {
        let tempDir = getTempDirectory()
        var cleanedCount = 0
        
        do {
            let files = try FileManager.default.contentsOfDirectory(at: tempDir)
            for file in files {
                do {
                    try FileManager.default.removeItem(at: file)
                    cleanedCount += 1
                } catch {
                    print("Failed to delete file: \(file)")
                }
            }
        } catch {
            print("Failed to list temp directory: \(error)")
        }
        
        return cleanedCount
    }
}
