import React, { useRef, useEffect } from 'react';
import { View, StyleSheet } from 'react-native';
import Video from 'react-native-video';
import { Canvas, Group, Rect } from '@shopify/react-native-skia';
import { useSharedValue, useAnimatedReaction, runOnUI } from 'react-native-reanimated';
import { useVideoEditorStore } from '../store/VideoEditorStore';
import { interpolateKeyframes } from '../engine/KeyframeInterpolation';
import { TransformState } from '../types/timeline';

interface VideoPreviewProps {
  width: number;
  height: number;
}

export const VideoPreview: React.FC<VideoPreviewProps> = ({ width, height }) => {
  const videoRef = useRef<Video>(null);
  const {
    project,
    currentFrame,
    isPlaying,
    setCurrentFrame,
    setIsPlaying
  } = useVideoEditorStore();

  // Shared values for UI thread operations
  const scrubFrame = useSharedValue(0);
  const videoTime = useSharedValue(0);
  const isScrubbing = useSharedValue(false);

  // Sync store frame with UI thread
  useAnimatedReaction(
    () => currentFrame,
    (frame) => {
      scrubFrame.value = frame;
    },
    [currentFrame]
  );

  // Handle video time synchronization
  useAnimatedReaction(
    () => videoTime.value,
    (time) => {
      if (!isScrubbing.value && project) {
        const frame = Math.floor(time * project.fps / 1000);
        if (Math.abs(frame - scrubFrame.value) > 2) {
          // Drift correction - seek video to match scrub frame
          runOnUI(() => {
            const targetTime = (scrubFrame.value * 1000) / project.fps;
            // This would be handled by a native module call
          })();
        }
      }
    },
    [project, isScrubbing]
  );

  const onVideoProgress = (data: any) => {
    'worklet';
    videoTime.value = data.currentTime * 1000;
  };

  const onVideoEnd = () => {
    setIsPlaying(false);
    if (project) {
      setCurrentFrame(0);
    }
  };

  const renderOverlay = (overlayId: string) => {
    const overlay = project?.overlays.find(o => o.id === overlayId);
    if (!overlay) return null;

    const transform = useSharedValue<TransformState>({
      x: 0, y: 0, scale: 1, rotation: 0, opacity: 1
    });

    useAnimatedReaction(
      () => scrubFrame.value,
      (frame) => {
        transform.value = interpolateKeyframes(overlay.keyframeSegments, frame);
      },
      [overlay.keyframeSegments]
    );

    return (
      <Group
        transform={[
          { translateX: transform.value.x },
          { translateY: transform.value.y },
          { scale: transform.value.scale },
          { rotate: transform.value.rotation * Math.PI / 180 }
        ]}
        opacity={transform.value.opacity}
      >
        {overlay.type === 'text' && (
          <Rect
            x={0}
            y={0}
            width={100}
            height={50}
            color="rgba(255, 255, 255, 0.8)"
          />
        )}
        {overlay.type === 'sticker' && (
          <Rect
            x={0}
            y={0}
            width={80}
            height={80}
            color="rgba(255, 200, 0, 0.8)"
          />
        )}
        {overlay.type === 'drawing' && (
          <Rect
            x={0}
            y={0}
            width={120}
            height={60}
            color="rgba(0, 255, 255, 0.6)"
          />
        )}
      </Group>
    );
  };

  const getCurrentVideoClip = () => {
    if (!project) return null;

    for (const track of project.tracks) {
      if (track.type === 'video') {
        for (const clip of track.clips) {
          const clipStart = clip.timelineStartFrame;
          const clipEnd = clipStart + clip.durationFrames;
          
          if (currentFrame >= clipStart && currentFrame < clipEnd) {
            return clip;
          }
        }
      }
    }
    
    return null;
  };

  const currentClip = getCurrentVideoClip();

  return (
    <View style={[styles.container, { width, height }]}>
      {currentClip && (
        <Video
          ref={videoRef}
          source={{ uri: currentClip.sourceUri }}
          style={styles.video}
          resizeMode="contain"
          repeat={false}
          paused={!isPlaying}
          onProgress={onVideoProgress}
          onEnd={onVideoEnd}
          onLoad={(data) => {
            // Handle video load
            const duration = data.duration;
            // Calculate seek position based on current frame
            if (project) {
              const clipRelativeFrame = currentFrame - currentClip.timelineStartFrame;
              const sourceRelativeFrame = currentClip.sourceStartFrame + clipRelativeFrame;
              const seekTime = (sourceRelativeFrame * 1000) / project.fps;
              
              videoRef.current?.seek(seekTime / 1000);
            }
          }}
        />
      )}
      
      <Canvas style={styles.overlayCanvas}>
        {project?.overlays.map(overlay => (
          <View key={overlay.id}>
            {renderOverlay(overlay.id)}
          </View>
        ))}
      </Canvas>
    </View>
  );
};

const styles = StyleSheet.create({
  container: {
    backgroundColor: '#000',
    position: 'relative',
  },
  video: {
    position: 'absolute',
    top: 0,
    left: 0,
    width: '100%',
    height: '100%',
  },
  overlayCanvas: {
    position: 'absolute',
    top: 0,
    left: 0,
    width: '100%',
    height: '100%',
    pointerEvents: 'none',
  },
});
