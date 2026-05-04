# Contributing to React Native Ultra Video Editor

Thank you for your interest in contributing to the React Native Ultra Video Editor! This document provides guidelines and information for contributors.

## Table of Contents

- [Code of Conduct](#code-of-conduct)
- [Getting Started](#getting-started)
- [How to Contribute](#how-to-contribute)
- [Development Workflow](#development-workflow)
- [Pull Request Process](#pull-request-process)
- [Commit Message Guidelines](#commit-message-guidelines)
- [Code Style and Standards](#code-style-and-standards)
- [Testing Guidelines](#testing-guidelines)
- [Documentation](#documentation)
- [Issue Reporting](#issue-reporting)
- [Feature Requests](#feature-requests)
- [Community](#community)

## Code of Conduct

Our project is committed to fostering a welcoming and inclusive environment. Please read and follow our [Code of Conduct](CODE_OF_CONDUCT.md).

### Our Pledge

- **Be respectful**: Treat all contributors with respect and professionalism
- **Be inclusive**: Welcome contributors from all backgrounds and experience levels
- **Be constructive**: Provide helpful feedback and guidance
- **Be patient**: Understand that contributors have varying levels of experience

## Getting Started

### Prerequisites

Before contributing, ensure you have:

- Read the [Developer Guide](docs/DEVELOPER_GUIDE.md)
- Set up your development environment
- Familiarized yourself with the project structure
- Reviewed existing issues and pull requests

### Environment Setup

1. **Fork the Repository**
   ```bash
   # Fork on GitHub, then clone your fork
   git clone https://github.com/your-username/-React-Native-Video-Editor.git
   cd -React-Native-Video-Editor
   ```

2. **Add Upstream Remote**
   ```bash
   git remote add upstream https://github.com/JahanzaibJameel/-React-Native-Video-Editor.git
   ```

3. **Install Dependencies**
   ```bash
   npm install
   cd ios && pod install && cd ..
   ```

4. **Create Development Branch**
   ```bash
   git checkout -b feature/your-feature-name
   ```

## How to Contribute

### Types of Contributions

We welcome various types of contributions:

#### 🐛 Bug Fixes
- Fix existing issues reported in the issue tracker
- Ensure tests are added for the fix
- Update documentation if needed

#### ✨ New Features
- Implement features requested in issues
- Follow the existing architecture patterns
- Include comprehensive tests and documentation

#### 📚 Documentation
- Improve existing documentation
- Add examples and tutorials
- Translate documentation to other languages

#### 🧪 Testing
- Add unit tests for existing code
- Improve test coverage
- Add integration and E2E tests

#### 🎨 Design and UX
- Improve UI/UX design
- Add accessibility improvements
- Enhance visual design

#### ⚡ Performance
- Optimize performance bottlenecks
- Reduce memory usage
- Improve rendering performance

### Finding Issues to Work On

1. **Good First Issues**: Look for issues labeled `good first issue`
2. **Help Wanted**: Issues labeled `help wanted` need community help
3. **Bug Reports**: Fix reported bugs with proper testing
4. **Feature Requests**: Implement requested features

## Development Workflow

### 1. Create an Issue

Before starting work:

- Check if an issue already exists for your idea
- Create a new issue if needed
- Discuss your approach in the issue comments
- Wait for approval from maintainers

### 2. Set Up Your Branch

```bash
# Sync with upstream
git fetch upstream
git checkout main
git merge upstream/main

# Create feature branch
git checkout -b feature/description-of-your-change
```

### 3. Make Your Changes

#### Code Development

1. **Follow the existing code style**
2. **Write tests for your changes**
3. **Update documentation**
4. **Ensure all tests pass**

#### Development Commands

```bash
# Start development server
npm start

# Run tests
npm test

# Run linting
npm run lint

# Type checking
npm run type-check

# Build for testing
npm run build
```

### 4. Test Your Changes

#### Local Testing

```bash
# Run unit tests
npm test

# Run with coverage
npm run test:coverage

# Run E2E tests
npm run test:e2e

# Test on iOS simulator
npm run ios

# Test on Android emulator
npm run android
```

#### Quality Checklist

Before submitting a PR, ensure:

- [ ] All tests pass
- [ ] Code follows style guidelines
- [ ] No TypeScript errors
- [ ] No ESLint warnings
- [ ] Documentation is updated
- [ ] Accessibility is considered
- [ ] Performance impact is assessed

## Pull Request Process

### 1. Prepare Your Pull Request

#### Before Submitting

1. **Update Branch**
   ```bash
   git fetch upstream
   git rebase upstream/main
   ```

2. **Resolve Conflicts**
   - Resolve any merge conflicts
   - Ensure tests still pass
   - Update documentation if needed

3. **Clean Commits**
   ```bash
   # Interactive rebase to clean up commits
   git rebase -i upstream/main
   ```

### 2. Create Pull Request

#### PR Template

```markdown
## Description
Brief description of your changes and why they're needed.

## Type of Change
- [ ] Bug fix (non-breaking change that fixes an issue)
- [ ] New feature (non-breaking change that adds functionality)
- [ ] Breaking change (fix or feature that would cause existing functionality to not work as expected)
- [ ] Documentation update

## Testing
- [ ] Unit tests pass
- [ ] Integration tests pass
- [ ] E2E tests pass
- [ ] Manual testing completed

## Checklist
- [ ] My code follows the project's style guidelines
- [ ] I have performed a self-review of my own code
- [ ] I have commented my code, particularly in hard-to-understand areas
- [ ] I have made corresponding changes to the documentation
- [ ] My changes generate no new warnings
- [ ] I have added tests that prove my fix is effective or that my feature works
- [ ] New and existing unit tests pass locally with my changes
- [ ] Any dependent changes have been merged and published in downstream modules

## Screenshots (if applicable)
Add screenshots to help explain your changes.

## Additional Context
Add any other context about the problem or feature here.
```

### 3. PR Review Process

#### Review Requirements

1. **Automated Checks**
   - All CI/CD checks must pass
   - Code coverage requirements met
   - No security vulnerabilities

2. **Code Review**
   - At least one maintainer approval required
   - Address all review comments
   - Update code based on feedback

3. **Testing Review**
   - Verify test coverage
   - Check for edge cases
   - Validate performance impact

#### Review Guidelines

- **Be constructive**: Provide helpful, specific feedback
- **Be thorough**: Check for bugs, performance issues, and edge cases
- **Be respectful**: Maintain professional communication
- **Be timely**: Respond to reviews promptly

## Commit Message Guidelines

We follow [Conventional Commits](https://www.conventionalcommits.org/) specification.

### Format

```
<type>[optional scope]: <description>

[optional body]

[optional footer(s)]
```

### Types

- `feat`: New features
- `fix`: Bug fixes
- `docs`: Documentation changes
- `style`: Code style changes (formatting, etc.)
- `refactor`: Code refactoring
- `test`: Adding or updating tests
- `chore`: Maintenance tasks
- `perf`: Performance improvements
- `ci`: CI/CD changes
- `build`: Build system changes

### Examples

#### Good Commits

```
feat(timeline): add clip trimming functionality

Implement clip trimming with gesture-based controls.
Users can now trim clips by dragging handles on the timeline.

Closes #123
```

```
fix(gestures): resolve pan gesture conflicts

Fixed issue where pan gestures were conflicting with scroll gestures.
Added proper gesture priority handling and conflict resolution.

Fixes #456
```

```
docs(readme): update installation instructions

Updated installation steps for React Native 0.85+.
Added troubleshooting section for common setup issues.
```

#### Bad Commits

```
fix stuff
added new feature
update
wip
```

### Commit Message Tips

1. **Use present tense**: "Add feature" not "Added feature"
2. **Be concise**: Keep the subject line under 50 characters
3. **Be descriptive**: Explain what and why, not how
4. **Reference issues**: Link to relevant issue numbers
5. **Break changes**: Use multiple commits for logical changes

## Code Style and Standards

### TypeScript Guidelines

#### Type Definitions

```typescript
// Use interfaces for object shapes
interface VideoClip {
  id: string;
  duration: number;
  source: string;
}

// Use types for unions, primitives, and utility types
type ClipType = 'video' | 'audio' | 'text';
type Optional<T> = T | null | undefined;
```

#### Component Props

```typescript
interface VideoEditorProps {
  width: number;
  height: number;
  onClipSelect?: (clip: VideoClip) => void;
  children?: React.ReactNode;
}

export const VideoEditor: React.FC<VideoEditorProps> = ({
  width,
  height,
  onClipSelect,
  children
}) => {
  // Component implementation
};
```

#### Error Handling

```typescript
// Use Result pattern for operations that can fail
type Result<T, E = Error> = {
  success: true;
  data: T;
} | {
  success: false;
  error: E;
};

const exportVideo = async (project: Project): Promise<Result<string>> => {
  try {
    const outputPath = await VideoExporter.export(project);
    return { success: true, data: outputPath };
  } catch (error) {
    return { success: false, error: error as Error };
  }
};
```

### React Guidelines

#### Component Structure

```typescript
// 1. Imports
import React, { useCallback, useMemo } from 'react';
import { View } from 'react-native';

// 2. Types
interface Props {
  // prop definitions
}

// 3. Component
export const Component: React.FC<Props> = ({ prop1, prop2 }) => {
  // 4. Hooks (state, effects, etc.)
  const [state, setState] = useState(initialState);
  
  // 5. Event handlers
  const handleEvent = useCallback(() => {
    // handler logic
  }, [dependencies]);
  
  // 6. Computed values
  const computedValue = useMemo(() => {
    // computation logic
  }, [dependencies]);
  
  // 7. Render
  return (
    <View>
      {/* JSX content */}
    </View>
  );
};
```

#### Performance Optimization

```typescript
// Use React.memo for expensive components
export const VideoPreview = React.memo<VideoPreviewProps>((props) => {
  // Component implementation
});

// Use useMemo for expensive calculations
const processedClips = useMemo(() => {
  return clips.map(processClip);
}, [clips]);

// Use useCallback for stable function references
const handleClipSelect = useCallback((clip: VideoClip) => {
  onClipSelect?.(clip);
}, [onClipSelect]);
```

### File Organization

#### Naming Conventions

- **Components**: `PascalCase.tsx` (e.g., `VideoEditor.tsx`)
- **Utilities**: `camelCase.ts` (e.g., `timelineHelpers.ts`)
- **Types**: `camelCase.ts` (e.g., `videoTypes.ts`)
- **Constants**: `UPPER_SNAKE_CASE.ts` (e.g., `EDITOR_CONSTANTS.ts`)
- **Tests**: `ComponentName.test.tsx` or `utilityName.test.ts`

#### Directory Structure

```
src/
├── components/
│   ├── VideoEditor/
│   │   ├── VideoEditor.tsx
│   │   ├── VideoEditor.test.tsx
│   │   └── index.ts
│   └── VideoPreview/
├── utils/
│   ├── timeline/
│   │   ├── timelineHelpers.ts
│   │   └── timelineHelpers.test.ts
│   └── video/
├── types/
│   ├── timeline.ts
│   └── video.ts
└── __tests__/
    └── integration/
```

## Testing Guidelines

### Unit Testing

#### Test Structure

```typescript
describe('TimelineSolver', () => {
  describe('resolveOverlaps', () => {
    test('should resolve simple clip overlaps', () => {
      // Arrange
      const clips = [/* test data */];
      
      // Act
      const result = TimelineSolver.resolveOverlaps(clips);
      
      // Assert
      expect(result).toEqual(expectedResult);
    });

    test('should handle edge cases', () => {
      // Edge case testing
    });
  });
});
```

#### Testing Best Practices

1. **AAA Pattern**: Arrange-Act-Assert
2. **Descriptive Tests**: Test names should describe behavior
3. **Test Coverage**: Aim for high coverage but focus on important paths
4. **Mock Dependencies**: Mock external dependencies
5. **Test Edge Cases**: Test boundary conditions and error cases

### Integration Testing

```typescript
describe('VideoEditor Integration', () => {
  test('should complete basic editing workflow', async () => {
    const { getByTestId, queryByTestId } = render(<VideoEditor />);
    
    // Add clip
    fireEvent.press(getByTestId('add-clip-button'));
    await waitFor(() => expect(getByTestId('clip-1')).toBeTruthy());
    
    // Trim clip
    fireEvent.longPress(getByTestId('clip-1'));
    fireEvent(getByTestId('trim-handle'), 'gesture', 'pan', { dx: -50 });
    
    // Export
    fireEvent.press(getByTestId('export-button'));
    await waitFor(() => expect(getByTestId('export-complete')).toBeTruthy());
  });
});
```

### E2E Testing

```typescript
describe('Video Editing E2E', () => {
  test('should handle complete video editing workflow', async () => {
    await element(by.id('video-editor')).waitFor();
    
    // Complete workflow testing
    await element(by.id('add-clip')).tap();
    await element(by.id('video-source')).tap();
    await element(by.id('clip-1')).longPress();
    await element(by.id('trim-handle')).swipe('left', 100);
    await element(by.id('export-button')).tap();
    
    await expect(element(by.text('Export completed'))).toBeVisible();
  });
});
```

## Documentation

### Code Documentation

#### JSDoc Comments

```typescript
/**
 * Calculates the duration of a video clip in seconds
 * @param startFrame - The starting frame number
 * @param endFrame - The ending frame number
 * @param fps - Frames per second
 * @returns Duration in seconds
 * @throws {Error} When fps is zero or negative
 * @example
 * ```typescript
 * const duration = calculateClipDuration(0, 900, 30);
 * console.log(duration); // 30
 * ```
 */
export const calculateClipDuration = (
  startFrame: number,
  endFrame: number,
  fps: number
): number => {
  if (fps <= 0) {
    throw new Error('FPS must be positive');
  }
  return (endFrame - startFrame) / fps;
};
```

#### Component Documentation

```typescript
interface VideoEditorProps {
  /** Width of the video editor in pixels */
  width: number;
  /** Height of the video editor in pixels */
  height: number;
  /** Initial project to load */
  initialProject?: Project;
  /** Callback when a clip is selected */
  onClipSelect?: (clip: VideoClip) => void;
}

/**
 * A comprehensive video editor component with timeline, preview, and controls
 * 
 * @example
 * ```tsx
 * <VideoEditor 
 *   width={400} 
 *   height={700}
 *   onClipSelect={(clip) => console.log('Selected:', clip)}
 * />
 * ```
 */
export const VideoEditor: React.FC<VideoEditorProps> = (props) => {
  // Implementation
};
```

### README Documentation

When adding new features:

1. **Update README.md** with feature description
2. **Add usage examples** in the documentation
3. **Include screenshots/GIFs** for visual features
4. **Update API documentation** for public APIs

### API Documentation

For public APIs and modules:

```typescript
// @module VideoEditor
// @description Main video editor module

/**
 * Video editor store for state management
 * @namespace VideoEditorStore
 */
export const useVideoEditorStore = create<VideoEditorState>((set, get) => ({
  /**
   * Adds a video clip to the specified track
   * @param trackId - ID of the track to add clip to
   * @param clip - Video clip to add
   * @example
   * ```typescript
   * addClip('video-track-1', {
   *   id: 'clip-1',
   *   sourceUri: 'file://video.mp4',
   *   // ... other properties
   * });
   * ```
   */
  addClip: (trackId: string, clip: VideoClip) => {
    // Implementation
  }
}));
```

## Issue Reporting

### Bug Reports

When reporting bugs, please include:

1. **Environment Information**
   - React Native version
   - Platform (iOS/Android)
   - Device/emulator details
   - Node.js version

2. **Reproduction Steps**
   - Clear steps to reproduce the issue
   - Expected vs. actual behavior
   - Screenshots/videos if applicable

3. **Code Examples**
   - Minimal reproducible example
   - Relevant code snippets
   - Error messages/stack traces

#### Bug Report Template

```markdown
## Bug Description
Brief description of the bug

## Environment
- React Native version: [e.g., 0.85.0]
- Platform: [iOS/Android]
- Device: [e.g., iPhone 14 Pro, Pixel 7]
- Node.js version: [e.g., 18.17.0]

## Reproduction Steps
1. Go to '...'
2. Click on '....'
3. Scroll down to '....'
4. See error

## Expected Behavior
What you expected to happen

## Actual Behavior
What actually happened

## Screenshots
Add screenshots to help explain your problem

## Additional Context
Add any other context about the problem here
```

### Feature Requests

When requesting features:

1. **Use Case**: Explain why you need this feature
2. **Proposed Solution**: Describe your ideal implementation
3. **Alternatives**: Consider alternative approaches
4. **Additional Context**: Provide any relevant context

#### Feature Request Template

```markdown
## Feature Description
Brief description of the feature

## Use Case
Explain why this feature would be useful

## Proposed Solution
Describe how you envision this feature working

## Alternatives
Are there alternative solutions or features that would meet your needs?

## Additional Context
Add any other context or screenshots about the feature request here
```

## Community

### Getting Help

- **GitHub Issues**: For bug reports and feature requests
- **GitHub Discussions**: For general questions and discussions
- **Discord Community**: For real-time chat and support
- **Stack Overflow**: For technical questions (use `react-native-video-editor` tag)

### Contributing Beyond Code

We welcome contributions in many forms:

- **Documentation**: Improve docs and examples
- **Design**: Help with UI/UX design
- **Testing**: Write and improve tests
- **Translation**: Help translate documentation
- **Community Support**: Help others in discussions
- **Blog Posts**: Write about your experiences

### Recognition

Contributors are recognized in:

- **README.md**: Hall of fame section
- **Release Notes**: Mentioned in relevant releases
- **Contributor Stats**: GitHub contributor statistics
- **Community Highlights**: Featured in community posts

## Release Process

### Version Management

We follow [Semantic Versioning](https://semver.org/):

- **Major**: Breaking changes
- **Minor**: New features (backward compatible)
- **Patch**: Bug fixes (backward compatible)

### Release Checklist

Before releasing:

1. **Code Quality**
   - [ ] All tests pass
   - [ ] Code coverage meets requirements
   - [ ] No critical security issues
   - [ ] Documentation is updated

2. **Performance**
   - [ ] Performance benchmarks pass
   - [ ] Memory usage is acceptable
   - [ ] No regressions detected

3. **Compatibility**
   - [ ] iOS compatibility tested
   - [ ] Android compatibility tested
   - [ ] React Native version compatibility

4. **Documentation**
   - [ ] Changelog updated
   - [ ] API docs updated
   - [ ] Migration guide if needed

## Security

### Security Policy

For security issues:

1. **Do not open public issues**
2. **Email security@project.com** with details
3. **Wait for response from maintainers**
4. **Follow responsible disclosure**

### Security Best Practices

- Validate all user inputs
- Use secure coding practices
- Keep dependencies updated
- Regular security audits
- Follow OWASP guidelines

## License

By contributing to this project, you agree that your contributions will be licensed under the same license as the project.

## Questions?

If you have any questions about contributing:

- Check the [Developer Guide](docs/DEVELOPER_GUIDE.md)
- Search existing issues and discussions
- Ask in GitHub Discussions
- Contact maintainers

---

Thank you for contributing to the React Native Ultra Video Editor! Your contributions help make this project better for everyone. 🚀
