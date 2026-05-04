// Export all main components and utilities
export { VideoEditor } from './components/VideoEditor';
export { VideoPreview } from './components/VideoPreview';
export { Timeline } from './components/Timeline';
export { PlaybackControls } from './components/PlaybackControls';
export { GestureSystem } from './components/GestureSystem';

// Export store
export { useVideoEditorStore } from './store/VideoEditorStore';

// Export types
export * from './types/timeline';

// Export engine modules
export { TimelineSolver } from './engine/TimelineSolver';
export { interpolateKeyframes, useKeyframeAnimation, createKeyframeSegment } from './engine/KeyframeInterpolation';
export { AudioProcessor, useWaveformRenderer, useAudioVolumeControl } from './engine/AudioSystem';
export { FilterGraphCompiler, VideoExporter } from './engine/ExportPipeline';
