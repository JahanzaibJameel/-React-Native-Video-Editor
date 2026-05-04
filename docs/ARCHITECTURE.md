# Architecture Documentation

## Overview

The React Native Ultra Video Editor is built with a modular, performance-first architecture that enables professional-grade video editing capabilities on mobile devices. The system is designed around deterministic operations, real-time performance, and extensible components.

## High-Level Architecture

```mermaid
graph TB
    subgraph "UI Layer"
        A[VideoEditor Component]
        B[VideoPreview]
        C[Timeline]
        D[PlaybackControls]
    end
    
    subgraph "State Management"
        E[Zustand Store]
        F[History Manager]
        G[Command Pattern]
    end
    
    subgraph "Core Engine"
        H[Timeline Solver]
        I[Keyframe Engine]
        J[Audio System]
        K[Export Pipeline]
    end
    
    subgraph "Native Bridge"
        L[Video Exporter]
        M[Audio Processor]
    end
    
    A --> E
    B --> H
    C --> I
    D --> J
    
    E --> F
    F --> G
    
    H --> K
    I --> K
    J --> K
    
    K --> L
    K --> M
```

## Core Principles

### 1. Frame-Based Timing
All timing operations use integer frames instead of milliseconds to prevent floating-point drift and ensure frame-accurate editing.

```typescript
// Instead of: time = 1500.5ms
// We use: frame = 45 (at 30fps)
const frame = Math.floor(timeMs * fps / 1000);
```

**Benefits:**
- Eliminates timing drift in long projects
- Ensures frame-accurate cuts and transitions
- Simplifies synchronization between audio and video

### 2. Deterministic Timeline Solver
The timeline engine uses pure functions and constraint solving to ensure predictable behavior.

```typescript
interface TimelineConstraint {
  type: 'no-overlap' | 'gap-minimum' | 'track-limit';
  enforce: (clips: Clip[]) => Clip[];
}
```

**Key Features:**
- Interval tree for efficient overlap detection
- Constraint-based conflict resolution
- Ripple editing with automatic gap management

### 3. Command Pattern for Undo/Redo
All state mutations go through a command system that enables unlimited undo/redo with checkpoints.

```typescript
interface Command {
  id: string;
  type: string;
  timestamp: number;
  execute: (project: Project) => Project;
  undo: (project: Project) => Project;
}
```

**Architecture Benefits:**
- Time-travel debugging
- Crash recovery with automatic checkpoints
- Efficient memory usage with diff-based storage

### 4. UI-Thread Interpolation
Animation calculations run on the UI thread using Reanimated worklets for 60fps performance.

```typescript
'worklet';
const interpolatePosition = (frame: number, keyframes: Keyframe[]) => {
  // GPU-accelerated interpolation
};
```

## Directory Structure

```
src/
├── components/           # UI Components
│   ├── VideoEditor.tsx     # Main editor container
│   ├── VideoPreview.tsx    # Real-time video preview
│   ├── Timeline.tsx        # Virtualized timeline
│   ├── PlaybackControls.tsx # Transport controls
│   └── GestureSystem.tsx   # Unified gesture handling
├── engine/              # Core Business Logic
│   ├── TimelineSolver.ts   # Constraint solving engine
│   ├── KeyframeInterpolation.ts # Animation calculations
│   ├── AudioSystem.ts      # Audio processing
│   └── ExportPipeline.ts   # FFmpeg integration
├── store/               # State Management
│   ├── VideoEditorStore.ts # Main Zustand store
│   └── HistoryManager.ts   # Undo/redo system
├── types/               # TypeScript Definitions
│   ├── timeline.ts        # Core data types
│   └── VideoExporter.ts   # Export configuration
├── utils/               # Utilities
│   ├── AccessibilityHelper.ts # A11y support
│   ├── MemoryPressureHandler.ts # Performance monitoring
│   └── SecurityHardening.ts   # Input validation
├── hooks/               # Custom React Hooks
│   ├── useFocusEngine.ts  # Keyboard navigation
│   └── useReduceMotion.ts # Accessibility
└── native/              # Native Module Bridge
    └── VideoExporterBridge.ts # FFmpeg interface
```

## State Management Flow

```mermaid
sequenceDiagram
    participant U as User Action
    participant C as Component
    participant S as Zustand Store
    participant H as History Manager
    participant P as Persistence
    
    U->>C: Drag clip
    C->>S: executeCommand(moveClip)
    S->>H: addToHistory(command)
    S->>S: updateState(project)
    S->>P: saveCheckpoint()
    S->>C: notifyChange()
    C->>U: re-render UI
```

### State Architecture

1. **Immutable State**: All state updates create new objects
2. **Shared Values**: Animation state uses Reanimated shared values
3. **Checkpoints**: Automatic snapshots every 20 commands
4. **Persistence**: Crash-safe storage with MMKV

## Rendering Pipeline

### Real-time Preview

```mermaid
graph LR
    A[Video Decoder] --> B[Native Texture]
    C[Skia Canvas] --> D[Overlay Layer]
    B --> E[GPU Compositor]
    D --> E
    E --> F[Screen]
```

**Components:**
- **Native Video**: Hardware-accelerated video playback
- **Skia Overlays**: GPU-rendered effects and text
- **Master Clock**: Synchronized timing across all layers
- **Thermal Management**: Dynamic quality scaling

### Export Pipeline

```mermaid
graph TB
    A[Project State] --> B[Filter Graph Compiler]
    B --> C[FFmpeg Command Generator]
    C --> D[Native FFmpeg]
    D --> E[Output File]
    
    F[Keyframes] --> G[Expression Generator]
    G --> C
    
    H[Overlays] --> I[Effect Compiler]
    I --> C
```

**Stages:**
1. **Filter Graph Compilation**: Convert project to FFmpeg filter graph
2. **Keyframe Expression**: Generate complex animation expressions
3. **Native Execution**: Run FFmpeg with optimized parameters
4. **Fallback Rendering**: Software rendering for complex effects

## Gesture System Design

### Gesture Hierarchy

```typescript
interface GestureConfig {
  type: 'pan' | 'pinch' | 'tap' | 'longPress';
  priority: number;
  conflictResolution: 'winner' | 'simultaneous' | 'sequential';
}
```

**Conflict Resolution:**
- Timeline pan vs. clip drag
- Pinch zoom vs. scroll
- Long press vs. tap

### Performance Optimizations

- **Hit Testing**: Spatial index for fast touch detection
- **Gesture Debouncing**: Prevent conflicting gestures
- **Haptic Feedback**: Tactile response for all interactions

## Accessibility Implementation

### Screen Reader Support

```typescript
const announceClipAction = (action: string, clip: Clip) => {
  AccessibilityInfo.announceForAccessibility(
    `${action} ${clip.id} at frame ${clip.timelineStartFrame}`
  );
};
```

**Features:**
- **Keyboard Navigation**: Full keyboard control with focus engine
- **Voice Over**: Comprehensive screen reader support
- **Reduce Motion**: Respect user motion preferences
- **High Contrast**: Automatic color adjustment

## Key Design Decisions (ADRs)

### ADR-001: Integer Frames vs. Milliseconds

**Decision**: Use integer frames for all internal timing

**Rationale**:
- Prevents floating-point drift in long projects
- Ensures frame-accurate editing
- Simplifies synchronization between audio/video
- Reduces computational complexity

**Consequences**:
- Conversion required for external APIs
- Frame rate locked at project creation
- More precise editing capabilities

### ADR-002: Command Pattern for State Management

**Decision**: Implement command pattern for all state mutations

**Rationale**:
- Unlimited undo/redo capability
- Time-travel debugging
- Crash recovery with checkpoints
- Clear audit trail of all changes

**Consequences**:
- Slightly more verbose state updates
- Additional memory overhead for history
- Complexity in async command handling

## Performance Characteristics

### Memory Management

- **Virtualized Timeline**: Only render visible clips
- **LRU Cache**: Cache decoded video frames
- **Pressure Handling**: Reduce quality under memory pressure
- **Garbage Collection**: Proactive cleanup of unused resources

### Thermal Management

- **Dynamic Quality**: Scale rendering quality based on device temperature
- **Background Processing**: Move intensive operations to background threads
- **Adaptive Framerate**: Reduce preview framerate under thermal pressure

### Rendering Performance

- **GPU Acceleration**: Use Skia for all overlay rendering
- **Smart Invalidation**: Only re-render changed regions
- **Batch Operations**: Group multiple updates into single render pass
- **Predictive Caching**: Pre-cache next frames during playback

## Security Considerations

### Input Validation

```typescript
const validateClipInput = (clip: Partial<Clip>): Clip => {
  // Validate all inputs before processing
  return SecurityHardening.sanitizeClip(clip);
};
```

**Measures:**
- **Input Sanitization**: Validate all user inputs
- **Path Traversal**: Prevent file system access outside project
- **Resource Limits**: Cap project size and complexity
- **Memory Safety**: Prevent buffer overflows in native code

## Native Module Architecture

### Video Exporter Bridge

```typescript
interface VideoExporterBridge {
  exportAsync(
    projectJSON: string,
    outputPath: string,
    options: ExportOptions
  ): Promise<string>;
}
```

**Implementation:**
- **Mock Fallback**: JavaScript implementation for development
- **Native Implementation**: FFmpeg integration for production
- **Error Handling**: Comprehensive error reporting
- **Progress Tracking**: Real-time export progress

## Testing Strategy

### Unit Tests

- **Timeline Solver**: Property-based testing for constraint solving
- **Keyframe Interpolation**: Test animation edge cases
- **State Management**: Verify command pattern behavior

### Integration Tests

- **Export Pipeline**: End-to-end export testing
- **Gesture System**: Multi-touch interaction testing
- **Performance**: Memory and thermal testing

### E2E Tests

- **User Workflows**: Complete editing scenarios
- **Cross-Platform**: iOS and Android compatibility
- **Accessibility**: Screen reader and keyboard navigation

## Future Extensibility

### Plugin System

```typescript
interface FilterPlugin {
  id: string;
  name: string;
  previewShader: Skia.RuntimeShaderBuilder;
  exportFilter: (params: any) => string;
}
```

**Extension Points:**
- **Custom Filters**: Plugin-based video effects
- **Export Formats**: Support for additional codecs
- **Import Sources**: Cloud storage integration
- **AI Features**: Smart editing assistance

### Scalability Considerations

- **Cloud Rendering**: Offload intensive operations to cloud
- **Collaborative Editing**: Multi-user project editing
- **Version Control**: Git-like project history
- **Asset Management**: Centralized media library
