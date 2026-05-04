#import <React/RCTBridgeModule.h>
#import <React/RCTEventEmitter.h>
#import <Foundation/Foundation.h>

@interface VideoExporter : NSObject <RCTBridgeModule, RCTEventEmitter>

@property (nonatomic, strong) NSTask *currentTask;
@property (nonatomic, strong) dispatch_queue_t exportQueue;

@end

@implementation VideoExporter

RCT_EXPORT_MODULE();

- (NSArray<NSString *> *)supportedEvents {
    return @[@"onExportProgress"];
}

- (instancetype)init {
    self = [super init];
    if (self) {
        _exportQueue = dispatch_queue_create("com.videoeditor.export", DISPATCH_QUEUE_SERIAL);
    }
    return self;
}

RCT_EXPORT_METHOD(exportVideo:(NSString *)projectJson
                  outputPath:(NSString *)outputPath
                  options:(NSDictionary *)options
                  resolver:(RCTPromiseResolveBlock)resolve
                  rejecter:(RCTPromiseRejectBlock)reject) {
    
    // Cancel any existing export
    if (self.currentTask && self.currentTask.isRunning) {
        [self.currentTask terminate];
    }
    
    dispatch_async(self.exportQueue, ^{
        @try {
            // Parse project and options
            NSData *projectData = [projectJson dataUsingEncoding:NSUTF8StringEncoding];
            NSError *jsonError;
            NSDictionary *project = [NSJSONSerialization JSONObjectWithData:projectData options:0 error:&jsonError];
            
            if (jsonError) {
                reject(@"INVALID_JSON", @"Invalid project JSON", jsonError);
                return;
            }
            
            // Check disk space
            NSString *outputDir = [outputPath stringByDeletingLastPathComponent];
            if (![self hasEnoughDiskSpace:outputDir requiredBytes:1024*1024*1024]) {
                reject(@"DISK_FULL", @"Not enough disk space for export", nil);
                return;
            }
            
            // Perform export with retry logic
            NSString *result = [self performExportWithRetry:project
                                               outputPath:outputPath
                                                  options:options];
            
            resolve(result);
            
        } @catch (NSException *exception) {
            reject(@"EXPORT_ERROR", [NSString stringWithFormat:@"Export failed: %@", exception.reason], nil);
        }
    });
}

RCT_EXPORT_METHOD(cancelExport:(RCTPromiseResolveBlock)resolve
                  rejecter:(RCTPromiseRejectBlock)reject) {
    
    if (self.currentTask && self.currentTask.isRunning) {
        [self.currentTask terminate];
        self.currentTask = nil;
        resolve(@"Export cancelled");
    } else {
        reject(@"NO_ACTIVE_EXPORT", @"No active export to cancel", nil);
    }
}

RCT_EXPORT_METHOD(generateWaveform:(NSString *)videoPath
                  resolver:(RCTPromiseResolveBlock)resolve
                  rejecter:(RCTPromiseRejectBlock)reject) {
    
    dispatch_async(self.exportQueue, ^{
        @try {
            NSDictionary *waveform = [self generateWaveformForVideo:videoPath];
            resolve(waveform);
        } @catch (NSException *exception) {
            reject(@"WAVEFORM_ERROR", [NSString stringWithFormat:@"Failed to generate waveform: %@", exception.reason], nil);
        }
    });
}

RCT_EXPORT_METHOD(extractFrame:(NSString *)videoPath
                  frameNumber:(NSInteger)frameNumber
                  outputPath:(NSString *)outputPath
                  resolver:(RCTPromiseResolveBlock)resolve
                  rejecter:(RCTPromiseRejectBlock)reject) {
    
    dispatch_async(self.exportQueue, ^{
        @try {
            NSString *framePath = [self extractFrameFromVideo:videoPath frameNumber:frameNumber outputPath:outputPath];
            resolve(framePath);
        } @catch (NSException *exception) {
            reject(@"FRAME_EXTRACTION_ERROR", [NSString stringWithFormat:@"Failed to extract frame: %@", exception.reason], nil);
        }
    });
}

- (NSString *)performExportWithRetry:(NSDictionary *)project
                           outputPath:(NSString *)outputPath
                              options:(NSDictionary *)options {
    
    NSMutableDictionary *currentOptions = [options mutableCopy];
    NSError *lastError = nil;
    
    for (int attempt = 1; attempt <= 3; attempt++) {
        @try {
            NSString *result = [self exportVideoWithProject:project
                                                outputPath:outputPath
                                                   options:currentOptions];
            return result;
        } @catch (NSException *exception) {
            lastError = exception;
            if (attempt < 3) {
                // Reduce quality on retry
                if (attempt > 1) {
                    currentOptions[@"bitrate"] = @([currentOptions[@"bitrate"] intValue] * 0.7);
                    NSDictionary *resolution = currentOptions[@"resolution"];
                    currentOptions[@"resolution"] = @{
                        @"width": @([resolution[@"width"] intValue] * 0.8),
                        @"height": @([resolution[@"height"] intValue] * 0.8)
                    };
                    currentOptions[@"quality"] = @"medium";
                }
                
                // Exponential backoff
                NSTimeInterval delay = 1.0 * attempt;
                [NSThread sleepForTimeInterval:delay];
            }
        }
    }
    
    @throw lastError;
}

- (NSString *)exportVideoWithProject:(NSDictionary *)project
                          outputPath:(NSString *)outputPath
                             options:(NSDictionary *)options {
    
    // Get FFmpeg path
    NSString *ffmpegPath = [self getFFmpegPath];
    if (![[NSFileManager defaultManager] fileExistsAtPath:ffmpegPath]) {
        @throw [NSException exceptionWithName:@"FFMPEG_NOT_FOUND"
                                       reason:[NSString stringWithFormat:@"FFmpeg not found at %@", ffmpegPath]
                                     userInfo:nil];
    }
    
    // Build FFmpeg command
    NSMutableArray *command = [NSMutableArray arrayWithObjects:ffmpegPath, nil];
    
    // Add video inputs
    NSArray *tracks = project[@"tracks"];
    NSInteger videoInputIndex = 0;
    NSInteger audioInputIndex = 0;
    
    for (NSDictionary *track in tracks) {
        if ([track[@"type"] isEqualToString:@"video"]) {
            NSArray *clips = track[@"clips"];
            for (NSDictionary *clip in clips) {
                [command addObject:@"-i"];
                [command addObject:clip[@"sourceUri"]];
                videoInputIndex++;
            }
        }
    }
    
    // Add audio inputs
    for (NSDictionary *track in tracks) {
        if ([track[@"type"] isEqualToString:@"audio"]) {
            NSArray *clips = track[@"clips"];
            for (NSDictionary *clip in clips) {
                [command addObject:@"-i"];
                [command addObject:clip[@"sourceUri"]];
                audioInputIndex++;
            }
        }
    }
    
    // Build filter complex
    NSString *filterComplex = [self buildFilterComplex:project options:options];
    [command addObject:@"-filter_complex"];
    [command addObject:filterComplex];
    
    // Map outputs
    [command addObject:@"-map"];
    [command addObject:@"[video_out]"];
    [command addObject:@"-map"];
    [command addObject:@"[audio_out]"];
    
    // Output options
    [command addObject:@"-c:v"];
    [command addObject:@"libx264"];
    [command addObject:@"-preset"];
    [command addObject:@"medium"];
    [command addObject:@"-crf"];
    [command addObject:[self getCRFValue:options[@"quality"]]];
    [command addObject:@"-c:a"];
    [command addObject:@"aac"];
    [command addObject:@"-b:a"];
    [command addObject:[NSString stringWithFormat:@"%@k", options[@"bitrate"]]];
    [command addObject:@"-r"];
    [command addObject:[NSString stringWithFormat:@"%@", options[@"fps"]]];
    [command addObject:@"-s"];
    [command addObject:[NSString stringWithFormat:@"%@x%@", options[@"resolution"][@"width"], options[@"resolution"][@"height"]]];
    [command addObject:@"-y"];
    [command addObject:outputPath];
    
    // Execute FFmpeg with progress tracking
    [self executeFFmpegCommand:command];
    
    return outputPath;
}

- (NSString *)buildFilterComplex:(NSDictionary *)project options:(NSDictionary *)options {
    NSMutableArray *filters = [NSMutableArray array];
    NSInteger videoInputIndex = 0;
    NSInteger audioInputIndex = 0;
    
    // Process video tracks
    NSArray *tracks = project[@"tracks"];
    for (NSDictionary *track in tracks) {
        if ([track[@"type"] isEqualToString:@"video"]) {
            NSArray *clips = track[@"clips"];
            for (NSDictionary *clip in clips) {
                NSString *inputLabel = [NSString stringWithFormat:@"[%ld:v]", (long)videoInputIndex];
                
                double startTime = [clip[@"sourceStartFrame"] doubleValue] / 30.0;
                double duration = [clip[@"durationFrames"] doubleValue] / 30.0;
                
                NSString *filter = [NSString stringWithFormat:@"%@ trim=start=%.2f:duration=%.2f,setsar=1:1[v%ld]",
                                   inputLabel, startTime, duration, (long)videoInputIndex];
                [filters addObject:filter];
                videoInputIndex++;
            }
        }
    }
    
    // Concat video
    if (videoInputIndex > 0) {
        NSMutableArray *videoInputs = [NSMutableArray array];
        for (NSInteger i = 0; i < videoInputIndex; i++) {
            [videoInputs addObject:[NSString stringWithFormat:@"[v%ld]", (long)i]];
        }
        NSString *videoInputStr = [videoInputs componentsJoinedByString:@""];
        NSString *concatFilter = [NSString stringWithFormat:@"%@ concat=n=%ld:v=1:a=0[video_concat]",
                                 videoInputStr, (long)videoInputIndex];
        [filters addObject:concatFilter];
    }
    
    // Process audio tracks
    for (NSDictionary *track in tracks) {
        if ([track[@"type"] isEqualToString:@"audio"]) {
            NSArray *clips = track[@"clips"];
            for (NSDictionary *clip in clips) {
                NSString *inputLabel = [NSString stringWithFormat:@"[%ld:a]", (long)videoInputIndex];
                
                double startTime = [clip[@"sourceStartFrame"] doubleValue] / 30.0;
                double duration = [clip[@"durationFrames"] doubleValue] / 30.0;
                double volume = [clip[@"volume"] doubleValue] * [track[@"volume"] doubleValue];
                
                NSString *filter = [NSString stringWithFormat:@"%@ atrim=start=%.2f:duration=%.2f,volume=%.2f[a%ld]",
                                   inputLabel, startTime, duration, volume, (long)audioInputIndex];
                [filters addObject:filter];
                audioInputIndex++;
            }
        }
    }
    
    // Mix audio
    if (audioInputIndex > 0) {
        NSMutableArray *audioInputs = [NSMutableArray array];
        for (NSInteger i = 0; i < audioInputIndex; i++) {
            [audioInputs addObject:[NSString stringWithFormat:@"[a%ld]", (long)i]];
        }
        NSString *audioInputStr = [audioInputs componentsJoinedByString:@""];
        NSString *mixFilter = [NSString stringWithFormat:@"%@ amix=inputs=%ld:duration=longest[audio_mix]",
                               audioInputStr, (long)audioInputIndex];
        [filters addObject:mixFilter];
    }
    
    // Add overlays (simplified)
    NSArray *overlays = project[@"overlays"];
    NSString *currentVideo = @"[video_concat]";
    for (NSInteger i = 0; i < overlays.count; i++) {
        NSDictionary *overlay = overlays[i];
        NSString *overlayFilter = [self buildOverlayFilter:overlay videoInput:currentVideo index:i];
        [filters addObject:overlayFilter];
        currentVideo = [NSString stringWithFormat:@"[video_with_overlay_%ld]", (long)i];
    }
    
    // Scale to output resolution
    NSString *scaleFilter = [NSString stringWithFormat:@"%@ scale=%@x%@[video_out]",
                              currentVideo, options[@"resolution"][@"width"], options[@"resolution"][@"height"]];
    [filters addObject:scaleFilter];
    
    // Map audio output
    if (audioInputIndex > 0) {
        [filters addObject:@"[audio_mix][audio_out]"];
    } else {
        [filters addObject:@"[video_concat][audio_out]"];
    }
    
    return [filters componentsJoinedByString:@";"];
}

- (NSString *)buildOverlayFilter:(NSDictionary *)overlay videoInput:(NSString *)videoInput index:(NSInteger)index {
    // Simplified overlay filter
    return [NSString stringWithFormat:@"%@ overlay=10:10:enable='between(t,0,10)':alpha=1.0[video_with_overlay_%ld]", videoInput, (long)index];
}

- (NSString *)getCRFValue:(NSString *)quality {
    if ([quality isEqualToString:@"low"]) return @"28";
    if ([quality isEqualToString:@"medium"]) return @"23";
    if ([quality isEqualToString:@"high"]) return @"18";
    if ([quality isEqualToString:@"ultra"]) return @"15";
    return @"23";
}

- (void)executeFFmpegCommand:(NSArray *)command {
    self.currentTask = [[NSTask alloc] init];
    self.currentTask.launchPath = @"/bin/sh";
    self.currentTask.arguments = @[@"-c", [command componentsJoinedByString:@" "]];
    
    NSPipe *pipe = [NSPipe pipe];
    self.currentTask.standardOutput = pipe;
    self.currentTask.standardError = pipe;
    
    // Progress parsing
    NSRegularExpression *progressPattern = [NSRegularExpression regularExpressionWithPattern:@"frame=(\\d+).*fps=(\\d+\\.\\d+).*bitrate=(\\d+).*size=(\\d+).*time=(\\d+:\\d+:\\d+\\.\\d+)" options:0 error:nil];
    
    [self.currentTask launch];
    
    NSFileHandle *handle = pipe.fileHandleForReading;
    NSData *data = nil;
    while ((data = handle.availableData) && data.length > 0) {
        NSString *output = [[NSString alloc] initWithData:data encoding:NSUTF8StringEncoding];
        
        NSArray *lines = [output componentsSeparatedByString:@"\n"];
        for (NSString *line in lines) {
            NSRange range = [progressPattern rangeOfFirstMatchInString:line options:0 range:NSMakeRange(0, line.length)];
            if (range.location != NSNotFound) {
                NSTextCheckingResult *match = [progressPattern firstMatchInString:line options:0 range:NSMakeRange(0, line.length)];
                
                NSInteger frame = [[match substringWithRange:[match rangeAtIndex:1]] integerValue];
                double fps = [[match substringWithRange:[match rangeAtIndex:2]] doubleValue];
                NSInteger bitrate = [[match substringWithRange:[match rangeAtIndex:3]] integerValue];
                NSInteger size = [[match substringWithRange:[match rangeAtIndex:4]] integerValue];
                double time = [self parseTime:[match substringWithRange:[match rangeAtIndex:5]]];
                
                [self sendProgressEvent:frame totalFrames:1000 fps:fps bitrate:bitrate size:size time:time];
            }
        }
    }
    
    [self.currentTask waitUntilExit];
    
    if (self.currentTask.terminationStatus != 0) {
        @throw [NSException exceptionWithName:@"FFMPEG_ERROR"
                                       reason:[NSString stringWithFormat:@"FFmpeg failed with exit code %d", self.currentTask.terminationStatus]
                                     userInfo:nil];
    }
    
    self.currentTask = nil;
}

- (void)sendProgressEvent:(NSInteger)frame totalFrames:(NSInteger)totalFrames fps:(double)fps bitrate:(NSInteger)bitrate size:(NSInteger)size time:(double)time {
    [self sendEventWithName:@"onExportProgress" body:@{
        @"frame": @(frame),
        @"totalFrames": @(totalFrames),
        @"fps": @(fps),
        @"bitrate": @(bitrate),
        @"size": @(size),
        @"time": @(time)
    }];
}

- (double)parseTime:(NSString *)timeStr {
    NSArray *components = [timeStr componentsSeparatedByString:@":"];
    if (components.count == 3) {
        double hours = [components[0] doubleValue];
        double minutes = [components[1] doubleValue];
        double seconds = [components[2] doubleValue];
        return hours * 3600 + minutes * 60 + seconds;
    }
    return 0.0;
}

- (NSDictionary *)generateWaveformForVideo:(NSString *)videoPath {
    // Mock waveform data - in real implementation, use FFmpeg to generate actual waveform
    NSInteger frameCount = 900; // 30 seconds at 30fps
    NSMutableArray *amplitudes = [NSMutableArray arrayWithCapacity:frameCount];
    
    for (NSInteger i = 0; i < frameCount; i++) {
        [amplitudes addObject:@((arc4random_uniform(2000) - 1000) / 1000.0)];
    }
    
    return @{
        @"amplitudes": amplitudes,
        @"sampleRate": @44100,
        @"durationFrames": @(frameCount)
    };
}

- (NSString *)extractFrameFromVideo:(NSString *)videoPath frameNumber:(NSInteger)frameNumber outputPath:(NSString *)outputPath {
    NSString *ffmpegPath = [self getFFmpegPath];
    NSArray *command = @[
        ffmpegPath,
        @"-i", videoPath,
        @"-vf", [NSString stringWithFormat:@"select=eq(n\\,%ld)", (long)frameNumber],
        @"-vframes", @"1",
        @"-y",
        outputPath
    ];
    
    NSTask *task = [[NSTask alloc] init];
    task.launchPath = @"/bin/sh";
    task.arguments = @[@"-c", [command componentsJoinedByString:@" "]];
    
    NSPipe *pipe = [NSPipe pipe];
    task.standardOutput = pipe;
    task.standardError = pipe;
    
    [task launch];
    [task waitUntilExit];
    
    if (task.terminationStatus != 0) {
        @throw [NSException exceptionWithName:@"FRAME_EXTRACTION_ERROR"
                                       reason:[NSString stringWithFormat:@"Frame extraction failed with exit code %d", task.terminationStatus]
                                     userInfo:nil];
    }
    
    return outputPath;
}

- (BOOL)hasEnoughDiskSpace:(NSString *)directory requiredBytes:(unsigned long long)requiredBytes {
    NSError *error;
    NSDictionary *attributes = [[NSFileManager defaultManager] attributesOfFileSystemForPath:directory error:&error];
    
    if (error) {
        return NO;
    }
    
    unsigned long long freeSpace = [attributes[NSFileSystemFreeSize] unsignedLongLongValue];
    return freeSpace >= requiredBytes;
}

- (NSString *)getFFmpegPath {
    NSArray *possiblePaths = @[
        @"/usr/bin/ffmpeg",
        @"/usr/local/bin/ffmpeg",
        @"/opt/homebrew/bin/ffmpeg"
    ];
    
    for (NSString *path in possiblePaths) {
        if ([[NSFileManager defaultManager] fileExistsAtPath:path]) {
            return path;
        }
    }
    
    return @"ffmpeg"; // Assume ffmpeg is in PATH
}

@end
