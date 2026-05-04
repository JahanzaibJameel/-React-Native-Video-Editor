package com.videoeditor

import android.util.Log
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min

class FFmpegWrapper {
    
    companion object {
        private const val TAG = "FFmpegWrapper"
        private const val PROGRESS_UPDATE_INTERVAL_MS = 500L
        
        fun exportVideo(
            projectJSON: String,
            options: ExportOptions,
            memoryConfig: MemoryPressureConfig,
            progressCallback: ExportProgressCallback
        ): ExportResult {
            
            val project = parseProjectJSON(projectJSON)
            val filterGraph = FilterGraphCompiler.compileProject(project, options)
            val ffmpegCommand = generateFFmpegCommand(filterGraph, options)
            
            return executeFFmpegCommand(
                command = ffmpegCommand,
                progressCallback = progressCallback,
                memoryConfig = memoryConfig
            )
        }
        
        fun generateWaveform(
            videoPath: String,
            targetSampleRate: Int,
            downsampleFactor: Int
        ): WaveformData {
            
            val command = buildString {
                append("-i \"$videoPath\" ")
                append("-vn ") // No video
                append("-ac 1 ") // Mono
                append("-ar $targetSampleRate ")
                append("-f f32le ") // 32-bit float
                append("- ") // Output to stdout
            }
            
            val process = ProcessBuilder("ffmpeg", command.split(" "))
                .redirectErrorStream(true)
                .start()
            
            val samples = mutableListOf<Float>()
            val buffer = ByteArray(4096)
            var totalSamples = 0
            
            process.inputStream.use { input ->
                while (true) {
                    val bytesRead = input.read(buffer)
                    if (bytesRead == -1) break
                    
                    // Convert bytes to float samples
                    for (i in 0 until bytesRead step 4) {
                        if (i + 3 < bytesRead) {
                            val float = bytesToFloat(buffer.sliceArray(i..i + 3))
                            samples.add(float)
                            totalSamples++
                        }
                    }
                }
            }
            
            val exitCode = process.waitFor()
            if (exitCode != 0) {
                throw RuntimeException("FFmpeg waveform generation failed with exit code $exitCode")
            }
            
            // Downsample for visualization
            val peaks = downsampleAudio(samples, downsampleFactor)
            
            return WaveformData(
                amplitudes = FloatArray(samples.size) { samples[it] },
                sampleRate = targetSampleRate,
                durationFrames = totalSamples / (targetSampleRate / 30), // Assuming 30fps
                durationSeconds = totalSamples.toDouble() / targetSampleRate,
                peaks = peaks
            )
        }
        
        fun extractFrame(videoPath: String, options: FrameExtractionOptions): String {
            val command = buildString {
                append("-ss ${options.frameNumber / 30.0} ") // Assuming 30fps
                append("-i \"$videoPath\" ")
                append("-frames:v 1 ")
                
                if (options.width != null && options.height != null) {
                    append("-vf \"scale=${options.width}:${options.height}\" ")
                }
                
                if (options.quality != null) {
                    val q = (100 - options.quality + 1) // Invert quality for JPEG
                    append("-q:v $q ")
                }
                
                append("-y \"${options.outputPath}\"")
            }
            
            val process = ProcessBuilder("ffmpeg", command.split(" "))
                .redirectErrorStream(true)
                .start()
            
            val exitCode = process.waitFor()
            if (exitCode != 0) {
                throw RuntimeException("FFmpeg frame extraction failed with exit code $exitCode")
            }
            
            return options.outputPath
        }
        
        fun getVideoMetadata(videoPath: String): VideoMetadata {
            val command = "-i \"$videoPath\" -hide_banner"
            val process = ProcessBuilder("ffmpeg", command.split(" "))
                .redirectErrorStream(true)
                .start()
            
            val output = process.inputStream.bufferedReader().use { it.readText() }
            process.waitFor()
            
            return parseMetadata(output)
        }
        
        private fun executeFFmpegCommand(
            command: String,
            progressCallback: ExportProgressCallback,
            memoryConfig: MemoryPressureConfig
        ): ExportResult {
            
            val isCancelled = AtomicBoolean(false)
            val startTime = System.currentTimeMillis()
            
            try {
                val process = ProcessBuilder("ffmpeg", command.split(" "))
                    .redirectErrorStream(true)
                    .start()
                
                val progressThread = Thread {
                    val reader = BufferedReader(InputStreamReader(process.errorStream))
                    var line: String?
                    
                    while (reader.readLine().also { line = it } != null && !isCancelled.get()) {
                        parseProgressLine(line ?: continue)?.let { progress ->
                            progressCallback.onProgress(progress)
                            
                            // Check memory usage
                            if (memoryConfig.enableMemoryMonitoring) {
                                checkMemoryUsage(memoryConfig)
                            }
                        }
                    }
                }
                
                progressThread.start()
                
                val exitCode = process.waitFor()
                progressThread.join()
                
                val endTime = System.currentTimeMillis()
                val duration = (endTime - startTime) / 1000.0
                
                if (exitCode == 0) {
                    val fileSize = File(getOutputPath(command)).length()
                    return ExportResult(
                        success = true,
                        outputPath = getOutputPath(command),
                        fileSize = fileSize,
                        duration = duration
                    )
                } else {
                    throw RuntimeException("FFmpeg failed with exit code $exitCode")
                }
                
            } catch (e: Exception) {
                return ExportResult(
                    success = false,
                    error = e.message
                )
            }
        }
        
        private fun parseProgressLine(line: String): ExportProgress? {
            // Parse FFmpeg progress output
            // Example: "frame=  123 fps= 25 q=28.0 size=    1024kB time=00:00:04.92 bitrate=1698.4kbits/s"
            
            val frameRegex = """frame=\s*(\d+)""".toRegex()
            val fpsRegex = """fps=\s*([\d.]+)""".toRegex()
            val timeRegex = """time=(\d+):(\d+):(\d+\.\d+)""".toRegex()
            val sizeRegex = """size=\s*(\d+)""".toRegex()
            
            val frameMatch = frameRegex.find(line)
            val fpsMatch = fpsRegex.find(line)
            val timeMatch = timeRegex.find(line)
            
            if (frameMatch != null && timeMatch != null) {
                val currentFrame = frameMatch.groupValues[1].toInt()
                val fps = fpsMatch?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
                
                val (hours, minutes, seconds) = timeMatch.destructured
                val currentTime = hours.toInt() * 3600 + minutes.toInt() * 60 + seconds.toDouble()
                
                return ExportProgress(
                    phase = "encoding",
                    progress = min(currentTime / 10.0 * 100, 100.0), // Assuming 10 second video
                    currentFrame = currentFrame,
                    fps = fps,
                    estimatedTimeRemaining = calculateEstimatedTimeRemaining(currentTime, fps, startTime = System.currentTimeMillis())
                )
            }
            
            return null
        }
        
        private fun calculateEstimatedTimeRemaining(
            currentTime: Double,
            fps: Double,
            startTime: Long
        ): Long {
            if (fps <= 0) return 0
            
            val elapsed = (System.currentTimeMillis() - startTime) / 1000.0
            val framesProcessed = currentTime * fps
            val processingRate = framesProcessed / elapsed
            
            if (processingRate <= 0) return 0
            
            val totalFrames = 10.0 * fps // Assuming 10 second video
            val remainingFrames = totalFrames - framesProcessed
            val estimatedTime = remainingFrames / processingRate
            
            return estimatedTime.toLong()
        }
        
        private fun checkMemoryUsage(memoryConfig: MemoryPressureConfig) {
            val runtime = Runtime.getRuntime()
            val usedMemory = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024)
            val maxMemory = runtime.maxMemory() / (1024 * 1024)
            val usageRatio = usedMemory.toDouble() / maxMemory
            
            if (usageRatio >= memoryConfig.criticalThreshold) {
                Log.w(TAG, "Critical memory usage: $usedMemory MB (${(usageRatio * 100).toInt()}%)")
                // Trigger garbage collection
                System.gc()
            }
        }
        
        private fun bytesToFloat(bytes: ByteArray): Float {
            return java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN).float
        }
        
        private fun downsampleAudio(samples: List<Float>, factor: Int): List<Float> {
            val peaks = mutableListOf<Float>()
            for (i in samples.indices step factor) {
                val end = min(i + factor, samples.size)
                val segment = samples.subList(i, end)
                peaks.add(segment.maxOrNull() ?: 0f)
            }
            return peaks
        }
        
        private fun parseMetadata(output: String): VideoMetadata {
            // Parse FFmpeg probe output
            val durationRegex = """Duration: (\d+):(\d+):(\d+\.\d+)""".toRegex()
            val resolutionRegex = """(\d+)x(\d+)""".toRegex()
            val fpsRegex = """(\d+(?:\.\d+)?) fps""".toRegex()
            val bitrateRegex = """bitrate: (\d+)""".toRegex()
            
            val durationMatch = durationRegex.find(output)
            val resolutionMatch = resolutionRegex.find(output)
            val fpsMatch = fpsRegex.find(output)
            val bitrateMatch = bitrateRegex.find(output)
            
            val duration = durationMatch?.let {
                val (h, m, s) = it.destructured
                h.toInt() * 3600 + m.toInt() * 60 + s.toDouble()
            } ?: 0.0
            
            val (width, height) = resolutionMatch?.let {
                val (w, h) = it.destructured
                w.toInt() to h.toInt()
            } ?: (0 to 0)
            
            val fps = fpsMatch?.groupValues?.get(1)?.toDoubleOrNull() ?: 0.0
            val bitrate = bitrateMatch?.groupValues?.get(1)?.toIntOrNull() ?: 0
            
            return VideoMetadata(
                duration = duration,
                width = width,
                height = height,
                fps = fps,
                bitrate = bitrate,
                format = "mp4", // Default
                hasAudio = output.contains("Audio:"),
                hasVideo = output.contains("Video:")
            )
        }
        
        private fun getOutputPath(command: String): String {
            val regex = """\s+"([^"]+)"\s*$""".toRegex()
            return regex.find(command)?.groupValues?.get(1) ?: ""
        }
        
        private fun parseProjectJSON(json: String): Project {
            // Parse project JSON into internal data structures
            return JSONObject(json).let { obj ->
                Project(
                    fps = obj.getDouble("fps").toInt(),
                    tracks = parseTracks(obj.getJSONArray("tracks")),
                    overlays = parseOverlays(obj.getJSONArray("overlays")),
                    durationFrames = obj.getInt("durationFrames")
                )
            }
        }
        
        private fun parseTracks(tracksArray: org.json.JSONArray): List<Track> {
            return (0 until tracksArray.length()).map { i ->
                val trackObj = tracksArray.getJSONObject(i)
                Track(
                    id = trackObj.getString("id"),
                    type = trackObj.getString("type"),
                    clips = parseClips(trackObj.getJSONArray("clips")),
                    volume = trackObj.getDouble("volume").toFloat()
                )
            }
        }
        
        private fun parseClips(clipsArray: org.json.JSONArray): List<Clip> {
            return (0 until clipsArray.length()).map { i ->
                val clipObj = clipsArray.getJSONObject(i)
                Clip(
                    id = clipObj.getString("id"),
                    sourceUri = clipObj.getString("sourceUri"),
                    sourceStartFrame = clipObj.getInt("sourceStartFrame"),
                    sourceEndFrame = clipObj.getInt("sourceEndFrame"),
                    timelineStartFrame = clipObj.getInt("timelineStartFrame"),
                    durationFrames = clipObj.getInt("durationFrames"),
                    volume = clipObj.getDouble("volume").toFloat(),
                    disabled = clipObj.getBoolean("disabled")
                )
            }
        }
        
        private fun parseOverlays(overlaysArray: org.json.JSONArray): List<Overlay> {
            return (0 until overlaysArray.length()).map { i ->
                val overlayObj = overlaysArray.getJSONObject(i)
                Overlay(
                    id = overlayObj.getString("id"),
                    type = overlayObj.getString("type"),
                    keyframeSegments = parseKeyframeSegments(overlayObj.getJSONArray("keyframeSegments")),
                    easing = parseEasing(overlayObj.getJSONObject("easing"))
                )
            }
        }
        
        private fun parseKeyframeSegments(segmentsArray: org.json.JSONArray): List<KeyframeSegment> {
            return (0 until segmentsArray.length()).map { i ->
                val segmentObj = segmentsArray.getJSONObject(i)
                KeyframeSegment(
                    start = parseKeyframe(segmentObj.getJSONObject("start")),
                    end = parseKeyframe(segmentObj.getJSONObject("end")),
                    easing = segmentObj.getString("easing") as EasingFunction
                )
            }
        }
        
        private fun parseKeyframe(keyframeObj: org.json.JSONObject): Keyframe {
            val transformObj = keyframeObj.getJSONObject("transform")
            return Keyframe(
                frame = keyframeObj.getInt("frame"),
                transform = TransformState(
                    x = transformObj.getDouble("x").toFloat(),
                    y = transformObj.getDouble("y").toFloat(),
                    scale = transformObj.getDouble("scale").toFloat(),
                    rotation = transformObj.getDouble("rotation").toFloat(),
                    opacity = transformObj.getDouble("opacity").toFloat()
                )
            )
        }
        
        private fun parseEasing(easingObj: org.json.JSONObject): EasingDescription {
            return EasingDescription(
                type = easingObj.getString("type") as EasingFunction,
                params = easingObj.optJSONArray("params")?.let { params ->
                    (0 until params.length()).map { params.getDouble(it).toFloat() }
                } ?: emptyList()
            )
        }
    }
}

// Data classes for internal use
data class Project(
    val fps: Int,
    val tracks: List<Track>,
    val overlays: List<Overlay>,
    val durationFrames: Int
)

data class Track(
    val id: String,
    val type: String,
    val clips: List<Clip>,
    val volume: Float
)

data class Clip(
    val id: String,
    val sourceUri: String,
    val sourceStartFrame: Int,
    val sourceEndFrame: Int,
    val timelineStartFrame: Int,
    val durationFrames: Int,
    val volume: Float,
    val disabled: Boolean
)

data class Overlay(
    val id: String,
    val type: String,
    val keyframeSegments: List<KeyframeSegment>,
    val easing: EasingDescription
)

data class KeyframeSegment(
    val start: Keyframe,
    val end: Keyframe,
    val easing: EasingFunction
)

data class Keyframe(
    val frame: Int,
    val transform: TransformState
)

data class TransformState(
    val x: Float,
    val y: Float,
    val scale: Float,
    val rotation: Float,
    val opacity: Float
)

data class EasingDescription(
    val type: EasingFunction,
    val params: List<Float>
)

enum class EasingFunction {
    LINEAR, EASE_IN, EASE_OUT, EASE_IN_OUT, CUBIC_BEZIER
}

data class ExportResult(
    val success: Boolean,
    val outputPath: String? = null,
    val fileSize: Long? = null,
    val duration: Double? = null,
    val error: String? = null,
    val metadata: VideoMetadata? = null
)

data class WaveformData(
    val amplitudes: FloatArray,
    val sampleRate: Int,
    val durationFrames: Int,
    val durationSeconds: Double,
    val peaks: List<Float>
)

data class VideoMetadata(
    val duration: Double,
    val width: Int,
    val height: Int,
    val fps: Double,
    val bitrate: Int,
    val format: String,
    val hasAudio: Boolean,
    val hasVideo: Boolean
)
