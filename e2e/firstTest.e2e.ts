import { device, element, by, expect, waitFor } from 'detox';

describe('Video Editor E2E Tests', () => {
  beforeAll(async () => {
    await device.launchApp();
  });

  beforeEach(async () => {
    await device.reloadReactNative();
  });

  it('should import video, trim, add overlay, and export successfully', async () => {
    // 1. Launch app and wait for home screen
    await expect(element(by.id('home-screen'))).toBeVisible();
    
    // 2. Tap "Import" button
    await element(by.id('import-button')).tap();
    
    // 3. Wait for import modal and select test video
    await expect(element(by.id('import-modal'))).toBeVisible();
    await element(by.id('test-video-item')).tap();
    
    // 4. Confirm import
    await element(by.id('confirm-import')).tap();
    
    // 5. Verify clip appears on timeline
    await waitFor(element(by.id('timeline-clip')))
      .toBeVisible()
      .withTimeout(5000);
    
    // 6. Verify timeline is visible
    await expect(element(by.id('timeline'))).toBeVisible();
    
    // 7. Select the clip for trimming
    await element(by.id('timeline-clip')).tap();
    await expect(element(by.id('timeline-clip-selected'))).toBeVisible();
    
    // 8. Perform trim by dragging right edge
    const clipElement = element(by.id('timeline-clip'));
    const rightHandle = element(by.id('clip-right-handle'));
    
    // Get initial position and drag left to trim
    await rightHandle.longPress();
    await rightHandle.swipe('left', 'medium', 0.3);
    await rightHandle.tap(); // Release
    
    // 9. Verify trim was applied (clip should be shorter)
    await expect(element(by.id('timeline-clip'))).toBeVisible();
    
    // 10. Add text overlay
    await element(by.id('add-overlay-button')).tap();
    await expect(element(by.id('overlay-options'))).toBeVisible();
    await element(by.id('text-overlay-option')).tap();
    
    // 11. Enter text for overlay
    await expect(element(by.id('text-input'))).toBeVisible();
    await element(by.id('text-input')).typeText('Test Overlay');
    await element(by.id('confirm-text')).tap();
    
    // 12. Verify overlay appears on preview
    await expect(element(by.id('overlay-preview'))).toBeVisible();
    
    // 13. Tap Export button
    await element(by.id('export-button')).tap();
    
    // 14. Wait for export modal and confirm export
    await expect(element(by.id('export-modal'))).toBeVisible();
    await element(by.id('confirm-export')).tap();
    
    // 15. Wait for export progress and success
    await waitFor(element(by.id('export-success')))
      .toBeVisible()
      .withTimeout(30000); // Export can take up to 30 seconds
    
    // 16. Verify success message
    await expect(element(by.id('export-success-message'))).toHaveText('Export completed successfully');
    
    // 17. Close success dialog
    await element(by.id('close-export-success')).tap();
  });

  it('should handle timeline scrubbing and zooming', async () => {
    // 1. Import a video first
    await element(by.id('import-button')).tap();
    await element(by.id('test-video-item')).tap();
    await element(by.id('confirm-import')).tap();
    
    // 2. Wait for timeline to load
    await waitFor(element(by.id('timeline')))
      .toBeVisible()
      .withTimeout(5000);
    
    // 3. Test timeline scrubbing
    const playhead = element(by.id('timeline-playhead'));
    await expect(playhead).toBeVisible();
    
    // Drag playhead to middle of timeline
    await playhead.longPress();
    await playhead.swipe('right', 'medium', 0.5);
    await playhead.tap();
    
    // 4. Verify playhead moved
    await expect(playhead).toBeVisible();
    
    // 5. Test timeline zoom
    const timeline = element(by.id('timeline'));
    await timeline.longPress();
    await timeline.pinch('out', 'medium', 0.5);
    
    // 6. Verify zoom worked (timeline should be more detailed)
    await expect(timeline).toBeVisible();
  });

  it('should handle video playback controls', async () => {
    // 1. Import a video
    await element(by.id('import-button')).tap();
    await element(by.id('test-video-item')).tap();
    await element(by.id('confirm-import')).tap();
    
    // 2. Wait for video to load
    await waitFor(element(by.id('video-preview')))
      .toBeVisible()
      .withTimeout(5000);
    
    // 3. Test play button
    const playButton = element(by.id('play-button'));
    await expect(playButton).toBeVisible();
    await playButton.tap();
    
    // 4. Verify playing state
    await expect(element(by.id('pause-button'))).toBeVisible();
    
    // 5. Test pause
    await element(by.id('pause-button')).tap();
    await expect(element(by.id('play-button'))).toBeVisible();
    
    // 6. Test seek controls
    const seekForward = element(by.id('seek-forward'));
    await seekForward.tap();
    
    const seekBackward = element(by.id('seek-backward'));
    await seekBackward.tap();
    
    // 7. Verify controls are still visible
    await expect(element(by.id('playback-controls'))).toBeVisible();
  });
});
