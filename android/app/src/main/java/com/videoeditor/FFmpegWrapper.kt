package com.videoeditor

import android.content.Context
import org.json.JSONObject
import java.io.*
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

class FFmpegWrapper(private val context: Context) {

    private val ffmpegPath: String by lazy {
        getFFmpegPath()
    }

    suspend fun exportVideo(
        project: JSONObject,
        outputPath: String,
        options: ExportOptions,
        onProgress: (ExportProgress) -> Unit
    ): String = withContext(Dispatchers.IO) {
        
        // Validate FFmpeg binary exists
        if (!File(ffmpegPath).exists()) {
            throw Exception("FFmpeg binary not found at $ffmpegPath")
        }

        // Generate FFmpeg command from project
        val command = buildFFmpegCommand(project, outputPath, options)
        
        // Execute FFmpeg with progress tracking
        executeFFmpegWithProgress(command, onProgress)
        
        outputPath
    }

    suspend fun generateWaveform(videoPath: String): WaveformData = withContext(Dispatchers.IO) {
        val tempFile = File(context.cacheDir, "waveform_${System.currentTimeMillis()}.dat")
        
        try {
            // FFmpeg command to generate waveform data
            val command = listOf(
                ffmpegPath,
                "-i", videoPath,
                "-filter:a", "aformat=channel_layouts=mono:sample_rates=44100",
                "-filter:a", "showwavespic=s=640x120:colors=white",
                "-frames:v", "1",
                "-y",
                tempFile.absolutePath
            )

            val process = ProcessBuilder(command)
                .redirectErrorStream(true)
                .start()

            val exitCode = process.waitFor(30, TimeUnit.SECONDS)
            if (exitCode.not()) {
                throw Exception("Waveform generation timeout")
            }

            if (process.exitValue() != 0) {
                val error = process.inputStream.bufferedReader().readText()
                throw Exception("Waveform generation failed: $error")
            }

            // Generate mock waveform data (in real implementation, parse the generated image)
            val duration = getVideoDuration(videoPath)
            val frameCount = (duration * 30).toInt() // Assume 30fps
            val amplitudes = FloatArray(frameCount) { (Math.random() * 2 - 1).toFloat() }

            WaveformData(amplitudes, 44100, frameCount)

        } finally {
            tempFile.delete()
        }
    }

    suspend fun extractFrame(videoPath: String, frameNumber: Int, outputPath: String): String = withContext(Dispatchers.IO) {
        val command = listOf(
            ffmpegPath,
            "-i", videoPath,
            "-vf", "select=eq(n\\,$frameNumber)",
            "-vframes", "1",
            "-y",
            outputPath
        )

        val process = ProcessBuilder(command)
            .redirectErrorStream(true)
            .start()

        val exitCode = process.waitFor(30, TimeUnit.SECONDS)
        if (exitCode.not()) {
            throw Exception("Frame extraction timeout")
        }

        if (process.exitValue() != 0) {
            val error = process.inputStream.bufferedReader().readText()
            throw Exception("Frame extraction failed: $error")
        }

        outputPath
    }

    private fun buildFFmpegCommand(project: JSONObject, outputPath: String, options: ExportOptions): List<String> {
        val command = mutableListOf<String>()
        command.add(ffmpegPath)

        // Add video inputs
        val videoTracks = project.getJSONArray("tracks")
        for (i in 0 until videoTracks.length()) {
            val track = videoTracks.getJSONObject(i)
            if (track.getString("type") == "video") {
                val clips = track.getJSONArray("clips")
                for (j in 0 until clips.length()) {
                    val clip = clips.getJSONObject(j)
                    command.add("-i")
                    command.add(clip.getString("sourceUri"))
                }
            }
        }

        // Add audio inputs
        for (i in 0 until videoTracks.length()) {
            val track = videoTracks.getJSONObject(i)
            if (track.getString("type") == "audio") {
                val clips = track.getJSONArray("clips")
                for (j in 0 until clips.length()) {
                    val clip = clips.getJSONObject(j)
                    command.add("-i")
                    command.add(clip.getString("sourceUri"))
                }
            }
        }

        // Build filter complex
        val filterComplex = buildFilterComplex(project, options)
        command.add("-filter_complex")
        command.add(filterComplex)

        // Map outputs
        command.add("-map")
        command.add("[video_out]")
        command.add("-map")
        command.add("[audio_out]")

        // Output options
        command.add("-c:v")
        command.add("libx264")
        command.add("-preset")
        command.add("medium")
        command.add("-crf")
        command.add(getCRFValue(options.quality))
        command.add("-c:a")
        command.add("aac")
        command.add("-b:a")
        command.add("${options.bitrate}k")
        command.add("-r")
        command.add(options.fps.toString())
        command.add("-s")
        command.add("${options.resolution.width}x${options.resolution.height}")
        command.add("-y")
        command.add(outputPath)

        return command
    }

    private fun buildFilterComplex(project: JSONObject, options: ExportOptions): String {
        val filters = mutableListOf<String>()
        var videoInputIndex = 0
        var audioInputIndex = 0

        // Process video tracks
        val videoTracks = project.getJSONArray("tracks")
        for (i in 0 until videoTracks.length()) {
            val track = videoTracks.getJSONObject(i)
            if (track.getString("type") == "video") {
                val clips = track.getJSONArray("clips")
                for (j in 0 until clips.length()) {
                    val clip = clips.getJSONObject(j)
                    val inputLabel = "[$videoInputIndex:v]"
                    
                    // Trim filter
                    val startTime = clip.getDouble("sourceStartFrame") / 30.0
                    val duration = clip.getDouble("durationFrames") / 30.0
                    
                    filters.add("$inputLabel trim=start=$startTime:duration=$duration,setsar=1:1[v${videoInputIndex}]")
                    videoInputIndex++
                }
            }
        }

        // Concat video
        if (videoInputIndex > 0) {
            val videoInputs = (0 until videoInputIndex).map { "[v$it]" }.joinToString("")
            filters.add("$videoInputs concat=n=${videoInputIndex}:v=1:a=0[video_concat]")
        }

        // Process audio tracks
        for (i in 0 until videoTracks.length()) {
            val track = videoTracks.getJSONObject(i)
            if (track.getString("type") == "audio") {
                val clips = track.getJSONArray("clips")
                for (j in 0 until clips.length()) {
                    val clip = clips.getJSONObject(j)
                    val inputLabel = "[$videoInputIndex:a]"
                    
                    val startTime = clip.getDouble("sourceStartFrame") / 30.0
                    val duration = clip.getDouble("durationFrames") / 30.0
                    val volume = clip.optDouble("volume", 1.0) * track.optDouble("volume", 1.0)
                    
                    filters.add("$inputLabel atrim=start=$startTime:duration=$duration,volume=$volume[a${audioInputIndex}]")
                    audioInputIndex++
                }
            }
        }

        // Mix audio
        if (audioInputIndex > 0) {
            val audioInputs = (0 until audioInputIndex).map { "[a$it]" }.joinToString("")
            filters.add("$audioInputs amix=inputs=${audioInputIndex}:duration=longest[audio_mix]")
        }

        // Add overlays
        val overlays = project.getJSONArray("overlays")
        var currentVideo = "[video_concat]"
        for (i in 0 until overlays.length()) {
            val overlay = overlays.getJSONObject(i)
            val overlayFilter = buildOverlayFilter(overlay, currentVideo, i)
            filters.add(overlayFilter)
            currentVideo = "[video_with_overlay_$i]"
        }

        // Scale to output resolution
        filters.add("$currentVideo scale=${options.resolution.width}:${options.resolution.height}[video_out]")
        
        // Map audio output
        if (audioInputIndex > 0) {
            filters.add("[audio_mix][audio_out]")
        } else {
            filters.add("[video_concat][audio_out]")
        }

        return filters.joinToString(";")
    }

    private fun buildOverlayFilter(overlay: JSONObject, videoInput: String, index: Int): String {
        val keyframeSegments = overlay.getJSONArray("keyframeSegments")
        val positionExpr = generatePositionExpression(keyframeSegments)
        val opacityExpr = generateOpacityExpression(keyframeSegments)
        
        return "$videoInput[overlay_$index] overlay=$positionExpr:enable='between(t,0,10)':alpha=$opacityExpr[video_with_overlay_$index]"
    }

    private fun generatePositionExpression(keyframeSegments: org.json.JSONArray): String {
        if (keyframeSegments.length() == 0) return "0"
        
        // Simplified position expression
        val firstSegment = keyframeSegments.getJSONObject(0)
        val start = firstSegment.getJSONObject("start")
        val transform = start.getJSONObject("transform")
        val x = transform.getInt("x")
        val y = transform.getInt("y")
        
        return "$x:$y"
    }

    private fun generateOpacityExpression(keyframeSegments: org.json.JSONArray): String {
        if (keyframeSegments.length() == 0) return "1"
        
        val firstSegment = keyframeSegments.getJSONObject(0)
        val start = firstSegment.getJSONObject("start")
        val transform = start.getJSONObject("transform")
        val opacity = transform.getDouble("opacity")
        
        return opacity.toString()
    }

    private fun getCRFValue(quality: String): String {
        return when (quality) {
            "low" -> "28"
            "medium" -> "23"
            "high" -> "18"
            "ultra" -> "15"
            else -> "23"
        }
    }

    private suspend fun executeFFmpegWithProgress(
        command: List<String>,
        onProgress: (ExportProgress) -> Unit
    ) = withContext(Dispatchers.IO) {
        
        val process = ProcessBuilder(command)
            .redirectErrorStream(true)
            .start()

        val progressPattern = Pattern.compile("frame=(\\d+).*fps=(\\d+\\.\\d+).*bitrate=(\\d+).*size=(\\d+).*time=(\\d+:\\d+:\\d+\\.\\d+)")

        try {
            process.inputStream.bufferedReader().use { reader ->
                val lineIterator = reader.lineSequence().iterator()
                
                while (lineIterator.hasNext()) {
                    val line = lineIterator.next()
                    
                    // Parse progress
                    val matcher = progressPattern.matcher(line)
                    if (matcher.find()) {
                        val frame = matcher.group(1).toInt()
                        val fps = matcher.group(2).toDouble()
                        val bitrate = matcher.group(3).toInt()
                        val size = matcher.group(4).toLong()
                        val time = parseTime(matcher.group(5))
                        
                        onProgress(ExportProgress(frame, 1000, fps, bitrate, size, time))
                    }
                }
            }

            val exitCode = process.waitFor(300, TimeUnit.SECONDS)
            if (!exitCode) {
                process.destroy()
                throw Exception("FFmpeg execution timeout")
            }

            if (process.exitValue() != 0) {
                val error = process.inputStream.bufferedReader().readText()
                throw Exception("FFmpeg execution failed: $error")
            }

        } finally {
            process.destroy()
        }
    }

    private fun parseTime(timeStr: String): Double {
        val parts = timeStr.split(":")
        return parts[0].toDouble() * 3600 + parts[1].toDouble() * 60 + parts[2].toDouble()
    }

    private fun getVideoDuration(videoPath: String): Double {
        val command = listOf(
            ffmpegPath,
            "-i", videoPath,
            "-f", "null",
            "-"
        )

        val process = ProcessBuilder(command)
            .redirectErrorStream(true)
            .start()

        try {
            val output = process.inputStream.bufferedReader().readText()
            val durationPattern = Pattern.compile("Duration: (\\d+:\\d+:\\d+\\.\\d+)")
            val matcher = durationPattern.matcher(output)
            
            if (matcher.find()) {
                return parseTime(matcher.group(1))
            }
        } catch (e: Exception) {
            // Return default duration
        } finally {
            process.destroy()
        }

        return 10.0 // Default 10 seconds
    }

    private fun getFFmpegPath(): String {
        // Try to find FFmpeg in common locations
        val possiblePaths = listOf(
            "/system/bin/ffmpeg",
            "/usr/bin/ffmpeg",
            "/usr/local/bin/ffmpeg",
            "${context.applicationInfo.nativeLibraryDir}/ffmpeg"
        )

        for (path in possiblePaths) {
            if (File(path).exists()) {
                return path
            }
        }

        // Fallback: assume ffmpeg is in PATH
        return "ffmpeg"
    }
}
