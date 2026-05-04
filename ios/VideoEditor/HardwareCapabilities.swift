import Foundation
import AVFoundation
import UIKit

class HardwareCapabilities {
    
    static func getCapabilities() throws -> HardwareCapabilityResult {
        do {
            let capabilities = HardwareCapabilityResult(
                supportsHardwareEncoding: checkHardwareEncodingSupport(),
                supportsHardwareDecoding: checkHardwareDecodingSupport(),
                maxConcurrentExports: calculateMaxConcurrentExports(),
                recommendedMaxResolution: getRecommendedResolution()
            )
            
            print("Hardware capabilities: \(capabilities)")
            return capabilities
            
        } catch {
            print("Failed to get hardware capabilities: \(error)")
            return getDefaultCapabilities()
        }
    }
    
    private static func checkHardwareEncodingSupport() -> Bool {
        // Check for VideoToolbox hardware encoder support
        guard VTIsHardwareEncodeSupported(kCMVideoCodecType_H264) else {
            return false
        }
        
        // Check for HEVC hardware encoder support
        return VTIsHardwareEncodeSupported(kCMVideoCodecType_HEVC)
    }
    
    private static func checkHardwareDecodingSupport() -> Bool {
        // Check for hardware video decoder support
        let spec: [NSString: Any] = [
            kCVPixelBufferPixelFormatTypeKey: kCVPixelFormatType_420YpCbCr8BiPlanarFullRange
        ]
        
        return VTDecompressionSession.canAcceptFormat(
            AVVideoSettings(codec: .h264).asDictionary(for: .video) as! [String: Any],
            outputSettings: spec,
            attributes: nil
        )
    }
    
    private static func calculateMaxConcurrentExports() -> Int {
        let processInfo = ProcessInfo.processInfo
        let physicalMemory = processInfo.physicalMemory
        let processorCount = ProcessInfo.processInfo.processorCount
        
        // Calculate based on CPU cores and available memory
        let cpuBasedLimit = max(1, processorCount / 2)
        let memoryBasedLimit = max(1, Int(physicalMemory / (512 * 1024 * 1024))) // 512MB per export
        
        return min(cpuBasedLimit, memoryBasedLimit, 4) // Max 4 concurrent exports
    }
    
    private static func getRecommendedResolution() -> Resolution {
        if isHighEndDevice() {
            return Resolution(width: 3840, height: 2160) // 4K
        } else if isMidRangeDevice() {
            return Resolution(width: 1920, height: 1080) // 1080p
        } else {
            return Resolution(width: 1280, height: 720) // 720p
        }
    }
    
    private static func isHighEndDevice() -> Bool {
        let processInfo = ProcessInfo.processInfo
        let physicalMemory = processInfo.physicalMemory
        let processorCount = ProcessInfo.processInfo.processorCount
        
        // High-end criteria: 6GB+ RAM, 6+ CPU cores
        return physicalMemory >= 6 * 1024 * 1024 * 1024 && processorCount >= 6
    }
    
    private static func isMidRangeDevice() -> Bool {
        let processInfo = ProcessInfo.processInfo
        let physicalMemory = processInfo.physicalMemory
        let processorCount = ProcessInfo.processInfo.processorCount
        
        // Mid-range criteria: 3GB+ RAM, 4+ CPU cores
        return physicalMemory >= 3 * 1024 * 1024 * 1024 && processorCount >= 4
    }
    
    private static func getDefaultCapabilities() -> HardwareCapabilityResult {
        return HardwareCapabilityResult(
            supportsHardwareEncoding: false,
            supportsHardwareDecoding: false,
            maxConcurrentExports: 1,
            recommendedMaxResolution: Resolution(width: 1920, height: 1080)
        )
    }
}

struct HardwareCapabilityResult {
    let supportsHardwareEncoding: Bool
    let supportsHardwareDecoding: Bool
    let maxConcurrentExports: Int
    let recommendedMaxResolution: Resolution
}

struct Resolution {
    let width: Int
    let height: Int
}
