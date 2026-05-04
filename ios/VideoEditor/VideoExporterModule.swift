import Foundation
import React
import AVFoundation
import CoreMedia
import CoreGraphics

@objc(VideoExporterModule)
class VideoExporterModule: NSObject, RCTBridgeModule {
    
    private let exportQueue = DispatchQueue(label: "com.videoeditor.export", qos: .userInitiated)
    private let progressQueue = DispatchQueue(label: "com.videoeditor.progress", qos: .utility)
    private var activeExports: [String: ExportJob] = [:]
    private var progressListeners: [ExportProgressListener] = []
    private var memoryListeners: [MemoryPressureListener] = []
    
    private var memoryConfig: MemoryPressureConfig = MemoryPressureConfig(
        maxMemoryUsage: 512,
        warningThreshold: 0.7,
        criticalThreshold: 0.9,
        enableMemoryMonitoring: true
    )
    
    @objc
    static func requiresMainQueueSetup() -> Bool {
        return false
    }
    
    @objc
    func constantsToExport() -> [AnyHashable: Any]! {
        return [:]
    }
    
    @objc
    func exportVideo(
        _ projectJSON: String,
        options: [String: Any],
        retryConfig: [String: Any]?,
        memoryConfig: [String: Any]?,
        resolver: @escaping RCTPromiseResolveBlock,
        rejecter: @escaping RCTPromiseRejectBlock
    ) {
        do {
            let exportId = generateExportId()
            let exportOptions = try parseExportOptions(options)
            let retryOptions = parseRetryConfig(retryConfig ?? [:])
            let memoryOptions = parseMemoryConfig(memoryConfig ?? [:])
            
            let job = ExportJob(
                id: exportId,
                projectJSON: projectJSON,
                options: exportOptions,
                retryConfig: retryOptions,
                memoryConfig: memoryOptions,
                resolver: resolver,
                rejecter: rejecter
            )
            
            activeExports[exportId] = job
            exportQueue.async { [weak self] in
                self?.performExport(job)
            }
            
        } catch {
            rejecter("EXPORT_INIT_ERROR", "Failed to initialize export: \(error.localizedDescription)", error)
        }
    }
    
    @objc
    func getExportProgress(
        _ exportId: String,
        resolver: @escaping RCTPromiseResolveBlock,
        rejecter: @escaping RCTPromiseRejectBlock
    ) {
        guard let job = activeExports[exportId] else {
            rejecter("EXPORT_NOT_FOUND", "Export job not found: \(exportId)", nil)
            return
        }
        
        resolver(createProgressDict(job.currentProgress))
    }
    
    @objc
    func cancelExport(
        _ exportId: String,
        resolver: @escaping RCTPromiseResolveBlock,
        rejecter: @escaping RCTPromiseRejectBlock
    ) {
        guard let job = activeExports[exportId] else {
            resolver(false)
            return
        }
        
        job.cancel()
        activeExports.removeValue(forKey: exportId)
        resolver(true)
    }
    
    @objc
    func generateWaveform(
        _ videoPath: String,
        targetSampleRate: Double?,
        downsampleFactor: Double?,
        resolver: @escaping RCTPromiseResolveBlock,
        rejecter: @escaping RCTPromiseRejectBlock
    ) {
        exportQueue.async {
            do {
                let waveform = try FFmpegWrapper.generateWaveform(
                    videoPath: videoPath,
                    targetSampleRate: targetSampleRate ?? 44100,
                    downsampleFactor: downsampleFactor ?? 100
                )
                resolver(createWaveformDict(waveform))
            } catch {
                rejecter("WAVEFORM_ERROR", "Failed to generate waveform: \(error.localizedDescription)", error)
            }
        }
    }
    
    @objc
    func extractFrame(
        _ videoPath: String,
        options: [String: Any],
        resolver: @escaping RCTPromiseResolveBlock,
        rejecter: @escaping RCTPromiseRejectBlock
    ) {
        exportQueue.async {
            do {
                let frameOptions = try parseFrameExtractionOptions(options)
                let outputPath = try FFmpegWrapper.extractFrame(
                    videoPath: videoPath,
                    options: frameOptions
                )
                resolver(outputPath)
            } catch {
                rejecter("FRAME_EXTRACTION_ERROR", "Failed to extract frame: \(error.localizedDescription)", error)
            }
        }
    }
    
    @objc
    func getVideoMetadata(
        _ videoPath: String,
        resolver: @escaping RCTPromiseResolveBlock,
        rejecter: @escaping RCTPromiseRejectBlock
    ) {
        exportQueue.async {
            do {
                let metadata = try FFmpegWrapper.getVideoMetadata(videoPath: videoPath)
                resolver(createMetadataDict(metadata))
            } catch {
                rejecter("METADATA_ERROR", "Failed to extract metadata: \(error.localizedDescription)", error)
            }
        }
    }
    
    @objc
    func setMemoryPressureConfig(
        _ config: [String: Any],
        resolver: @escaping RCTPromiseResolveBlock,
        rejecter: @escaping RCTPromiseRejectBlock
    ) {
        do {
            memoryConfig = try parseMemoryConfig(config)
            resolver(NSNull())
        } catch {
            rejecter("CONFIG_ERROR", "Failed to set memory config: \(error.localizedDescription)", error)
        }
    }
    
    @objc
    func getCurrentMemoryUsage(
        _ resolver: @escaping RCTPromiseResolveBlock,
        rejecter: @escaping RCTPromiseRejectBlock
    ) {
        let usedMemory = getCurrentMemoryUsageMB()
        resolver(usedMemory)
    }
    
    @objc
    func getHardwareCapabilities(
        _ resolver: @escaping RCTPromiseResolveBlock,
        rejecter: @escaping RCTPromiseRejectBlock
    ) {
        exportQueue.async {
            do {
                let capabilities = try HardwareCapabilities.getCapabilities()
                resolver(createCapabilitiesDict(capabilities))
            } catch {
                rejecter("CAPABILITIES_ERROR", "Failed to get hardware capabilities: \(error.localizedDescription)", error)
            }
        }
    }
    
    @objc
    func cleanupTempFiles(
        _ resolver: @escaping RCTPromiseResolveBlock,
        rejecter: @escaping RCTPromiseRejectBlock
    ) {
        exportQueue.async {
            do {
                let cleanedCount = try FileUtils.cleanupTempFiles()
                resolver(cleanedCount)
            } catch {
                rejecter("CLEANUP_ERROR", "Failed to cleanup temp files: \(error.localizedDescription)", error)
            }
        }
    }
    
    @objc
    func clearCaches(
        _ resolver: @escaping RCTPromiseResolveBlock,
        rejecter: @escaping RCTPromiseRejectBlock
    ) {
        exportQueue.async {
            do {
                try CacheManager.clearAllCaches()
                resolver(NSNull())
            } catch {
                rejecter("CACHE_ERROR", "Failed to clear caches: \(error.localizedDescription)", error)
            }
        }
    }
    
    private func performExport(_ job: ExportJob) {
        var retryCount = 0
        var lastError: Error?
        
        while retryCount <= job.retryConfig.maxRetries && !job.isCancelled {
            do {
                // Check memory pressure before starting
                if memoryConfig.enableMemoryMonitoring {
                    checkMemoryPressure()
                }
                
                // Start export
                let result = try FFmpegWrapper.exportVideo(
                    projectJSON: job.projectJSON,
                    options: job.options,
                    memoryConfig: job.memoryConfig,
                    progressCallback: { [weak self] progress in
                        job.currentProgress = progress
                        self?.notifyProgress(exportId: job.id, progress: progress)
                        
                        // Check memory during export
                        if self?.memoryConfig.enableMemoryMonitoring == true {
                            self?.checkMemoryPressure()
                        }
                    }
                )
                
                if job.isCancelled {
                    job.rejecter("EXPORT_CANCELLED", "Export was cancelled", nil)
                    return
                }
                
                activeExports.removeValue(forKey: job.id)
                job.resolver(createExportResultDict(result))
                return
                
            } catch {
                lastError = error
                retryCount += 1
                
                if retryCount <= job.retryConfig.maxRetries && !job.isCancelled {
                    let delay = min(
                        Double(job.retryConfig.retryDelay) * pow(job.retryConfig.backoffMultiplier, Double(retryCount - 1)),
                        Double(job.retryConfig.maxRetryDelay)
                    )
                    
                    Thread.sleep(forTimeInterval: delay / 1000.0)
                }
            }
        }
        
        // All retries failed
        activeExports.removeValue(forKey: job.id)
        let errorMessage = lastError?.localizedDescription ?? "Unknown error"
        job.rejecter("EXPORT_FAILED", "Export failed after \(retryCount) retries: \(errorMessage)", lastError)
    }
    
    private func checkMemoryPressure() {
        let usedMemory = getCurrentMemoryUsageMB()
        let maxMemory = ProcessInfo.processInfo.physicalMemory / (1024 * 1024)
        let usageRatio = Double(usedMemory) / Double(maxMemory)
        
        let pressure: String
        switch usageRatio {
        case let ratio where ratio >= memoryConfig.criticalThreshold:
            pressure = "critical"
        case let ratio where ratio >= memoryConfig.warningThreshold:
            pressure = "warning"
        default:
            pressure = "normal"
        }
        
        notifyMemoryPressure(usage: usedMemory, pressure: pressure)
        
        if pressure == "critical" {
            // Force garbage collection and clear caches
            // Note: Swift doesn't have explicit GC, but we can clear caches
            CacheManager.clearNonEssentialCaches()
        }
    }
    
    private func notifyProgress(exportId: String, progress: ExportProgress) {
        DispatchQueue.main.async { [weak self] in
            guard let self = self else { return }
            
            self.progressListeners.forEach { listener in
                listener.onExportProgress(exportId: exportId, progress: progress)
            }
            
            // Send to React Native event
            self.sendEvent(withName: "ExportProgress", body: [
                "exportId": exportId,
                "progress": self.createProgressDict(progress)
            ])
        }
    }
    
    private func notifyMemoryPressure(usage: Int, pressure: String) {
        DispatchQueue.main.async { [weak self] in
            guard let self = self else { return }
            
            self.memoryListeners.forEach { listener in
                listener.onMemoryPressure(usage: usage, pressure: pressure)
            }
            
            // Send to React Native event
            self.sendEvent(withName: "MemoryPressure", body: [
                "usage": usage,
                "pressure": pressure
            ])
        }
    }
    
    private func sendEvent(withName name: String, body: [String: Any]) {
        // This would be implemented with RCTEventEmitter
        // For now, placeholder implementation
        print("Event: \(name) - \(body)")
    }
    
    private func generateExportId() -> String {
        return "export_\(Date().timeIntervalSince1970 * 1000)_\(Int.random(in: 0..<999))"
    }
    
    private func getCurrentMemoryUsageMB() -> Int {
        var info = mach_task_basic_info()
        var count = mach_msg_type_number_t(MemoryLayout<mach_task_basic_info>.size)/4
        
        let kerr: kern_return_t = withUnsafeMutablePointer(to: &info) {
            $0.withMemoryRebound(to: integer_t.self, capacity: 1) {
                task_info(mach_task_self_,
                         task_flavor_t(MACH_TASK_BASIC_INFO),
                         $0,
                         &count)
            }
        }
        
        if kerr == KERN_SUCCESS {
            return Int(info.resident_size) / (1024 * 1024)
        }
        return 0
    }
}

// Data structures
class ExportJob {
    let id: String
    let projectJSON: String
    let options: ExportOptions
    let retryConfig: RetryConfig
    let memoryConfig: MemoryPressureConfig
    let resolver: RCTPromiseResolveBlock
    let rejecter: RCTPromiseRejectBlock
    
    var currentProgress: ExportProgress = ExportProgress()
    var isCancelled: Bool = false
    
    init(
        id: String,
        projectJSON: String,
        options: ExportOptions,
        retryConfig: RetryConfig,
        memoryConfig: MemoryPressureConfig,
        resolver: @escaping RCTPromiseResolveBlock,
        rejecter: @escaping RCTPromiseRejectBlock
    ) {
        self.id = id
        self.projectJSON = projectJSON
        self.options = options
        self.retryConfig = retryConfig
        self.memoryConfig = memoryConfig
        self.resolver = resolver
        self.rejecter = rejecter
    }
    
    func cancel() {
        isCancelled = true
    }
}

struct ExportProgress {
    var phase: String = "preparing"
    var progress: Double = 0.0
    var currentFrame: Int = 0
    var totalFrames: Int = 0
    var fps: Double = 0.0
    var estimatedTimeRemaining: TimeInterval = 0
    var error: String?
}

struct ExportOptions {
    let outputPath: String
    let resolution: Resolution
    let bitrate: Int
    let fps: Int
    let format: String
    let quality: String
    let enableHardwareAcceleration: Bool
    let maxMemoryUsage: Int
}

struct Resolution {
    let width: Int
    let height: Int
}

struct RetryConfig {
    let maxRetries: Int
    let retryDelay: Int
    let backoffMultiplier: Double
    let maxRetryDelay: Int
}

struct MemoryPressureConfig {
    let maxMemoryUsage: Int
    let warningThreshold: Double
    let criticalThreshold: Double
    let enableMemoryMonitoring: Bool
}

// Callback protocols
protocol ExportProgressListener {
    func onExportProgress(exportId: String, progress: ExportProgress)
}

protocol MemoryPressureListener {
    func onMemoryPressure(usage: Int, pressure: String)
}
