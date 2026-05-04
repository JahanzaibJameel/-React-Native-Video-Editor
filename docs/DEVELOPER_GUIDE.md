# Developer Guide

## Table of Contents

- [Environment Setup](#environment-setup)
- [Running the App](#running-the-app)
- [Debugging](#debugging)
- [Testing](#testing)
- [Building for Release](#building-for-release)
- [Project Conventions](#project-conventions)
- [Common Issues & Troubleshooting](#common-issues--troubleshooting)
- [Performance Optimization](#performance-optimization)
- [Native Module Development](#native-module-development)

## Environment Setup

### Prerequisites

#### Required Software
- **Node.js** 18.x or later
- **npm** 9.x or later
- **React Native CLI**
- **Watchman** (macOS) or **Windows Subsystem for Linux** (Windows)

#### Platform Requirements

**iOS Development:**
- **macOS** 13.0 or later
- **Xcode** 14.0 or later
- **iOS Simulator** 16.0 or later
- **CocoaPods** 1.12.0 or later

**Android Development:**
- **Android Studio** latest stable
- **Android SDK** API level 31 or later
- **Java Development Kit** 11 or later
- **Android Virtual Device** or physical device

### Installation Steps

1. **Clone the Repository**
   ```bash
   git clone https://github.com/JahanzaibJameel/-React-Native-Video-Editor.git
   cd React-Native-Video-Editor
   ```

2. **Install Dependencies**
   ```bash
   npm install
   ```

3. **iOS Setup**
   ```bash
   cd ios
   pod install
   cd ..
   ```

4. **Environment Variables**
   ```bash
   # Create .env file
   cp .env.example .env
   # Edit .env with your configuration
   ```

### Development Tools Setup

#### VS Code Extensions (Recommended)
- **ES7+ React/Redux/React-Native snippets**
- **TypeScript Importer**
- **Prettier - Code formatter**
- **ESLint**
- **React Native Tools**
- **GitLens**

#### Flipper Setup
```bash
# Install Flipper desktop app
brew install --cask flipper  # macOS
# Or download from https://fbflipper.com/

# Install Flipper plugins
npm install --save-dev flipper-plugin-redux-debugger
```

## Running the App

### Development Mode

#### Start Metro Bundler
```bash
npm start
```

#### Run on iOS Simulator
```bash
npm run ios
# Or specify simulator
npm run ios -- --simulator="iPhone 14 Pro"
```

#### Run on Android Emulator
```bash
npm run android
# Or specify device
npm run android -- --deviceId=your-device-id
```

### Development Workflow

1. **Start Metro** - `npm start`
2. **Run Platform** - `npm run ios` or `npm run android`
3. **Enable Fast Refresh** - Save files to see changes
4. **Debug with Flipper** - Connect for advanced debugging

### Hot Module Replacement

The app supports React Native's Fast Refresh:
- **Component Changes**: Instantly reflected
- **Style Changes**: Instantly reflected
- **Logic Changes**: May require app restart
- **Native Changes**: Requires full rebuild

## Debugging

### React Native Debugger

#### Using Flipper
```bash
# Start Flipper
open -a Flipper  # macOS
# Or launch from Applications

# Connect your app
# App will automatically connect to Flipper when running
```

**Flipper Plugins:**
- **React DevTools**: Component tree inspection
- **Redux Debugger**: State management debugging
- **Network Inspector**: API request monitoring
- **Layout Inspector**: UI layout debugging
- **Crash Reporter**: Error tracking

#### Console Debugging
```typescript
// Debug logging in components
console.log('Component rendered', { props, state });

// Debug logging in worklets
'worklet';
console.log('Worklet execution', frame);

// Conditional debugging
if (__DEV__) {
  console.debug('Debug info', data);
}
```

### Performance Debugging

#### React Native Performance Monitor
```bash
# Enable performance monitor
npm run start -- --performance
```

#### Flipper Performance Plugin
- **FPS Monitor**: Real-time framerate tracking
- **Memory Usage**: Heap size monitoring
- **CPU Usage**: Processor utilization
- **Network**: Request timing analysis

### Native Debugging

#### iOS (Xcode)
1. Open `ios/VideoEditor.xcodeproj`
2. Select your device/simulator
3. Click "Debug" button
4. Use Xcode debugger for native code

#### Android (Android Studio)
1. Open Android Studio
2. Import `android/` directory
3. Attach debugger to running app
4. Use Android Studio debugger

### Common Debugging Scenarios

#### State Management Issues
```typescript
// Debug Zustand store
const store = useVideoEditorStore.getState();
console.log('Current state:', store);

// Debug history
const history = store.history;
console.log('Command history:', history);
```

#### Animation Debugging
```typescript
// Debug Reanimated values
useAnimatedReaction(
  () => sharedValue.value,
  (value) => {
    console.log('Shared value changed:', value);
  }
);
```

#### Gesture Debugging
```typescript
// Debug gesture handlers
const gestureHandler = useGestureHandler((event) => {
  if (__DEV__) {
    console.log('Gesture event:', event);
  }
});
```

## Testing

### Unit Testing

#### Running Tests
```bash
# Run all tests
npm test

# Run with coverage
npm run test:coverage

# Watch mode
npm run test:watch

# Specific test file
npm test -- TimelineSolver.test.ts
```

#### Test Structure
```typescript
// src/__tests__/TimelineSolver.test.ts
describe('TimelineSolver', () => {
  test('should resolve clip overlaps', () => {
    const clips = [/* test data */];
    const result = TimelineSolver.resolveOverlaps(clips);
    expect(result).toEqual(/* expected result */);
  });

  test('should handle edge cases', () => {
    // Edge case testing
  });
});
```

#### Property-Based Testing
```typescript
// Using fast-check for property testing
import fc from 'fast-check';

test('should maintain timeline invariants', () => {
  fc.assert(fc.property(fc.array(fc.clip()), (clips) => {
    const resolved = TimelineSolver.resolveConstraints(clips);
    // Verify invariants
    return TimelineValidator.isValid(resolved);
  }));
});
```

### Integration Testing

#### Component Testing
```typescript
// src/components/__tests__/VideoEditor.test.tsx
import { render, fireEvent } from '@testing-library/react-native';
import { VideoEditor } from '../VideoEditor';

test('should handle clip addition', () => {
  const { getByTestId } = render(<VideoEditor />);
  const addButton = getByTestId('add-clip-button');
  
  fireEvent.press(addButton);
  
  // Verify clip was added
  expect(getByTestId('clip-1')).toBeTruthy();
});
```

### End-to-End Testing

#### Detox Setup
```bash
# Install Detox
npm install --save-dev detox

# Build test app
detox build --configuration ios.sim.debug

# Run E2E tests
detox test --configuration ios.sim.debug
```

#### E2E Test Example
```typescript
// e2e/videoEditing.e2e.ts
describe('Video Editing Flow', () => {
  test('should complete basic editing workflow', async () => {
    await element(by.id('video-editor')).waitFor();
    
    // Add clip
    await element(by.id('add-clip')).tap();
    await element(by.id('video-source')).tap();
    
    // Trim clip
    await element(by.id('clip-1')).longPress();
    await element(by.id('trim-handle')).swipe('left', 100);
    
    // Export
    await element(by.id('export-button')).tap();
    await element(by.id('confirm-export')).tap();
    
    // Verify export completed
    await expect(element(by.text('Export completed'))).toBeVisible();
  });
});
```

### Testing Best Practices

1. **Test Structure**: Arrange-Act-Assert pattern
2. **Mock Dependencies**: Use mocks for external services
3. **Test Coverage**: Aim for >80% coverage
4. **Performance Tests**: Include performance benchmarks
5. **Accessibility Tests**: Test screen reader compatibility

## Building for Release

### iOS Release Build

#### Configuration
```bash
# Update version in package.json
npm version patch  # or minor/major

# Update iOS version
cd ios
xcodebuild -workspace VideoEditor.xcworkspace -scheme VideoEditor -configuration Release
```

#### Build Process
```bash
# Build for App Store
cd ios
xcodebuild -workspace VideoEditor.xcworkspace \
  -scheme VideoEditor \
  -configuration Release \
  -destination generic/platform=iOS \
  -archivePath VideoEditor.xcarchive \
  archive

# Export IPA
xcodebuild -exportArchive \
  -archivePath VideoEditor.xcarchive \
  -exportPath ./build \
  -exportOptionsPlist ExportOptions.plist
```

#### App Store Connect
1. Upload IPA to App Store Connect
2. Complete metadata and screenshots
3. Submit for review

### Android Release Build

#### Configuration
```bash
# Update version in package.json
npm version patch

# Generate signing key
keytool -genkey -v -keystore video-editor-release.keystore \
  -alias video-editor -keyalg RSA -keysize 2048 -validity 10000
```

#### Build Process
```bash
# Build APK
cd android
./gradlew assembleRelease

# Build AAB (recommended for Play Store)
./gradlew bundleRelease
```

#### Play Store Console
1. Upload AAB to Play Store Console
2. Complete store listing
3. Submit for review

### Release Checklist

- [ ] Version numbers updated
- [ ] Changelog updated
- [ ] All tests passing
- [ ] Performance benchmarks met
- [ ] Security audit completed
- [ ] Accessibility testing done
- [ ] Documentation updated
- [ ] Release notes prepared

## Project Conventions

### Code Style

#### TypeScript Configuration
```json
// tsconfig.json
{
  "compilerOptions": {
    "strict": true,
    "noImplicitAny": true,
    "noImplicitReturns": true,
    "noUnusedLocals": true,
    "noUnusedParameters": true
  }
}
```

#### ESLint Rules
```json
// .eslintrc.js
{
  "extends": [
    "@react-native-community",
    "prettier"
  ],
  "rules": {
    "react-hooks/exhaustive-deps": "warn",
    "@typescript-eslint/no-unused-vars": "error",
    "prefer-const": "error"
  }
}
```

#### Prettier Configuration
```json
// .prettierrc.js
{
  "arrowParens": "avoid",
  "bracketSameLine": true,
  "jsxBracketSameLine": false,
  "printWidth": 80,
  "semi": true,
  "singleQuote": true,
  "trailingComma": "all"
}
```

### Naming Conventions

#### Files and Directories
- **Components**: `PascalCase.tsx` (e.g., `VideoEditor.tsx`)
- **Utilities**: `camelCase.ts` (e.g., `timelineHelpers.ts`)
- **Types**: `camelCase.ts` (e.g., `videoTypes.ts`)
- **Constants**: `UPPER_SNAKE_CASE.ts` (e.g., `EDITOR_CONSTANTS.ts`)

#### Variables and Functions
- **Variables**: `camelCase` (e.g., `currentFrame`)
- **Functions**: `camelCase` (e.g., `calculateDuration`)
- **Constants**: `UPPER_SNAKE_CASE` (e.g., `MAX_CLIPS_PER_TRACK`)
- **Types/Interfaces**: `PascalCase` (e.g., `VideoClip`)

#### Components
- **Props Interface**: `ComponentNameProps`
- **Component Name**: `PascalCase`
- **File Name**: Same as component name

### Git Conventions

#### Branch Naming
- `feature/description` - New features
- `bugfix/description` - Bug fixes
- `hotfix/description` - Critical fixes
- `release/version` - Release preparation

#### Commit Messages
```
type(scope): description

feat(timeline): add clip trimming functionality
fix(gestures): resolve pan gesture conflicts
docs(readme): update installation instructions
test(export): add export pipeline tests
```

#### Pull Request Template
```markdown
## Description
Brief description of changes

## Type of Change
- [ ] Bug fix
- [ ] New feature
- [ ] Breaking change
- [ ] Documentation update

## Testing
- [ ] Unit tests pass
- [ ] Integration tests pass
- [ ] Manual testing completed

## Checklist
- [ ] Code follows style guidelines
- [ ] Self-review completed
- [ ] Documentation updated
```

### Code Organization

#### Component Structure
```typescript
// VideoEditor.tsx
import React from 'react';
import { View } from 'react-native';
import { useVideoEditorStore } from '../store';

interface VideoEditorProps {
  width: number;
  height: number;
  initialProject?: Project;
}

export const VideoEditor: React.FC<VideoEditorProps> = ({
  width,
  height,
  initialProject
}) => {
  // Hooks
  const { project, addClip } = useVideoEditorStore();

  // Event handlers
  const handleClipAdd = useCallback(() => {
    // Implementation
  }, []);

  // Render
  return (
    <View style={{ width, height }}>
      {/* Component JSX */}
    </View>
  );
};
```

#### Utility Functions
```typescript
// utils/timelineHelpers.ts
export const calculateClipDuration = (
  startFrame: number,
  endFrame: number,
  fps: number
): number => {
  return (endFrame - startFrame) / fps;
};

export const validateClipBounds = (
  clip: Clip,
  projectDuration: number
): boolean => {
  return clip.timelineStartFrame >= 0 && 
         clip.timelineStartFrame + clip.durationFrames <= projectDuration;
};
```

## Common Issues & Troubleshooting

### Metro Bundler Issues

#### Cache Problems
```bash
# Clear Metro cache
npx react-native start --reset-cache

# Clear watchman cache
watchman watch-del-all

# Clear npm cache
npm start -- --reset-cache
```

#### Dependency Resolution
```bash
# Reinstall dependencies
rm -rf node_modules
npm install

# Clear pod cache (iOS)
cd ios && rm -rf Pods && pod install
```

### Build Issues

#### iOS Build Errors
```bash
# Clean build folder
cd ios && xcodebuild clean

# Reset simulator
xcrun simctl erase all

# Reinstall pods
pod deintegrate && pod install
```

#### Android Build Errors
```bash
# Clean gradle build
cd android && ./gradlew clean

# Reset Android Studio cache
./gradlew cleanBuildCache

# Rebuild
./gradlew assembleDebug
```

### Runtime Issues

#### White Screen on App Start
1. Check Metro bundler is running
2. Verify network connectivity
3. Check for JavaScript errors in Flipper
4. Ensure proper bundle loading

#### Gesture Recognition Issues
1. Check gesture handler configuration
2. Verify no conflicting gestures
3. Test on physical device
4. Check React Native Gesture Handler version

#### Performance Issues
1. Monitor memory usage in Flipper
2. Check for memory leaks
3. Optimize re-renders with React.memo
4. Use Hermes JavaScript engine

### Debugging Checklist

#### Before Debugging
- [ ] Check console for errors
- [ ] Verify Metro is running
- [ ] Test on different devices
- [ ] Check network connectivity
- [ ] Review recent changes

#### During Debugging
- [ ] Use Flipper for advanced debugging
- [ ] Check React DevTools for component issues
- [ ] Monitor performance metrics
- [ ] Test accessibility features
- [ ] Verify gesture interactions

## Performance Optimization

### React Performance

#### Component Optimization
```typescript
// Use React.memo for expensive components
export const VideoPreview = React.memo<VideoPreviewProps>(({
  project,
  currentFrame
}) => {
  // Component implementation
});

// Use useMemo for expensive calculations
const processedClips = useMemo(() => {
  return clips.map(processClip);
}, [clips]);

// Use useCallback for stable function references
const handleClipSelect = useCallback((clipId: string) => {
  setSelectedClip(clipId);
}, [setSelectedClip]);
```

#### State Optimization
```typescript
// Use shallow comparison for state selectors
const clips = useVideoEditorStore(
  state => state.clips,
  shallow
);

// Optimize Zustand store with immer
const useVideoEditorStore = create<VideoEditorState>()(
  immer((set, get) => ({
    // Store implementation
  }))
);
```

### Animation Performance

#### Reanimated Optimization
```typescript
// Use worklets for performance-critical animations
const animatedStyle = useAnimatedStyle(() => {
  'worklet';
  return {
    transform: [
      { translateX: translateX.value },
      { scale: scale.value }
    ]
  };
});

// Use shared values for cross-component animations
const sharedProgress = useSharedValue(0);
```

#### Gesture Performance
```typescript
// Optimize gesture handlers
const panGesture = useAnimatedGestureHandler({
  onStart: (_, context) => {
    'worklet';
    context.startX = translateX.value;
  },
  onActive: (event, context) => {
    'worklet';
    translateX.value = context.startX + event.translationX;
  }
});
```

### Memory Management

#### Memory Leaks Prevention
```typescript
// Cleanup effects properly
useEffect(() => {
  const subscription = someEventSource.subscribe();

  return () => {
    subscription.unsubscribe();
  };
}, []);

// Clear intervals and timeouts
useEffect(() => {
  const interval = setInterval(() => {
    // Update logic
  }, 1000);

  return () => clearInterval(interval);
}, []);
```

#### Asset Management
```typescript
// Optimize image loading
const optimizedImage = useMemo(() => {
  return ImageResizer.resizeImage(originalImage, {
    width: 300,
    height: 300,
    quality: 0.8
  });
}, [originalImage]);

// Cache video frames
const frameCache = new LRUCache<string, ImageFrame>({
  max: 100,
  ttl: 1000 * 60 * 5 // 5 minutes
});
```

## Native Module Development

### iOS Native Modules

#### Creating Native Module
```objc
// VideoExporter.h
#import <React/RCTBridgeModule.h>
#import <React/RCTEventEmitter.h>

@interface VideoExporter : RCTEventEmitter <RCTBridgeModule>
@end

// VideoExporter.m
@implementation VideoExporter

RCT_EXPORT_MODULE();

RCT_EXPORT_METHOD(exportAsync:(NSString *)projectJSON
                  outputPath:(NSString *)outputPath
                  options:(NSDictionary *)options
                  resolver:(RCTPromiseResolveBlock)resolve
                  rejecter:(RCTPromiseRejectBlock)reject) {
  // Native implementation
}

@end
```

#### Testing Native Module
```objc
// VideoExporterTests.m
- (void)testExportMethod {
  VideoExporter *exporter = [VideoExporter new];
  
  XCTestExpectation *expectation = [self expectationWithDescription:@"Export completes"];
  
  [exporter exportAsync:@"{}" outputPath:@"test.mp4" options:@{} resolver:^(id result) {
    XCTAssertNotNil(result);
    [expectation fulfill];
  } rejecter:^(NSError *error) {
    XCTFail(@"Export should not fail: %@", error);
  }];
  
  [self waitForExpectationsWithTimeout:10.0 handler:nil];
}
```

### Android Native Modules

#### Creating Native Module
```kotlin
// VideoExporterModule.kt
class VideoExporterModule(reactContext: ReactApplicationContext) : ReactContextBaseJavaModule(reactContext) {

  override fun getName() = "VideoExporter"

  @ReactMethod
  fun exportAsync(projectJSON: String, outputPath: String, options: ReadableMap, promise: Promise) {
    try {
      // Native implementation
      promise.resolve(result)
    } catch (e: Exception) {
      promise.reject("EXPORT_ERROR", e.message, e)
    }
  }
}
```

#### Testing Native Module
```kotlin
// VideoExporterModuleTest.kt
@Test
fun testExportMethod() {
  val module = VideoExporterModule(reactContext)
  val promise = MockPromise()
  
  module.exportAsync("{}", "test.mp4", Arguments.createMap(), promise)
  
  assertTrue(promise.resolved)
  assertNotNull(promise.result)
}
```

### Native Module Best Practices

1. **Error Handling**: Always handle errors gracefully
2. **Thread Safety**: Use proper threading for heavy operations
3. **Memory Management**: Avoid memory leaks in native code
4. **Documentation**: Document all native methods
5. **Testing**: Unit test all native functionality

### Performance Considerations

1. **Background Processing**: Use background queues for heavy operations
2. **Memory Efficiency**: Minimize memory allocations
3. **Threading**: Use appropriate threading model
4. **Caching**: Cache results when appropriate
5. **Profiling**: Profile native code regularly

This developer guide provides comprehensive information for working with the React Native Video Editor. Follow these guidelines to ensure consistent, high-quality development.
