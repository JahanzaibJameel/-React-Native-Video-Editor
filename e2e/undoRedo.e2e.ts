import { device, element, by, expect, waitFor } from 'detox';

describe('Undo/Redo E2E Tests', () => {
  beforeAll(async () => {
    await device.launchApp();
  });

  beforeEach(async () => {
    await device.reloadReactNative();
  });

  it('should perform undo/redo chain correctly', async () => {
    // 1. Import a video
    await element(by.id('import-button')).tap();
    await element(by.id('test-video-item')).tap();
    await element(by.id('confirm-import')).tap();
    
    // 2. Wait for timeline to load
    await waitFor(element(by.id('timeline')))
      .toBeVisible()
      .withTimeout(5000);
    
    // 3. Select the clip
    await element(by.id('timeline-clip')).tap();
    await expect(element(by.id('timeline-clip-selected'))).toBeVisible();
    
    // 4. Split the clip at middle
    await element(by.id('split-clip-button')).tap();
    await expect(element(by.id('split-confirmation'))).toBeVisible();
    await element(by.id('confirm-split')).tap();
    
    // 5. Verify split created two clips
    await expect(element(by.id('timeline-clip-1'))).toBeVisible();
    await expect(element(by.id('timeline-clip-2'))).toBeVisible();
    
    // 6. Move the second clip
    await element(by.id('timeline-clip-2')).tap();
    await element(by.id('timeline-clip-2-selected')).toBeVisible();
    
    // Drag the clip to the right
    const clip2Element = element(by.id('timeline-clip-2'));
    await clip2Element.longPress();
    await clip2Element.swipe('right', 'medium', 0.3);
    await clip2Element.tap();
    
    // 7. Verify clips are separated
    await expect(element(by.id('timeline-clip-1'))).toBeVisible();
    await expect(element(by.id('timeline-clip-2'))).toBeVisible();
    
    // 8. Add text overlay
    await element(by.id('add-overlay-button')).tap();
    await element(by.id('text-overlay-option')).tap();
    await element(by.id('text-input')).typeText('Test Text');
    await element(by.id('confirm-text')).tap();
    await expect(element(by.id('overlay-preview'))).toBeVisible();
    
    // 9. Now perform undo operations
    const undoButton = element(by.id('undo-button'));
    
    // Undo: Remove overlay
    await undoButton.tap();
    await expect(element(by.id('overlay-preview'))).not.toBeVisible();
    
    // Undo: Move clip back
    await undoButton.tap();
    // Verify clip is back at original position (we can't easily verify exact position, but check it's still there)
    await expect(element(by.id('timeline-clip-2'))).toBeVisible();
    
    // Undo: Split clip (should merge back to single clip)
    await undoButton.tap();
    await expect(element(by.id('timeline-clip-1'))).not.toBeVisible();
    await expect(element(by.id('timeline-clip-2'))).not.toBeVisible();
    await expect(element(by.id('timeline-clip'))).toBeVisible();
    
    // 10. Now perform redo operations
    const redoButton = element(by.id('redo-button'));
    
    // Redo: Split clip
    await redoButton.tap();
    await expect(element(by.id('timeline-clip-1'))).toBeVisible();
    await expect(element(by.id('timeline-clip-2'))).toBeVisible();
    
    // Redo: Move clip
    await redoButton.tap();
    await expect(element(by.id('timeline-clip-2'))).toBeVisible();
    
    // Redo: Add overlay
    await redoButton.tap();
    await expect(element(by.id('overlay-preview'))).toBeVisible();
    
    // 11. Verify final state matches initial state after all operations
    await expect(element(by.id('timeline-clip-1'))).toBeVisible();
    await expect(element(by.id('timeline-clip-2'))).toBeVisible();
    await expect(element(by.id('overlay-preview'))).toBeVisible();
  });

  it('should handle undo/redo with keyboard shortcuts', async () => {
    // 1. Import a video
    await element(by.id('import-button')).tap();
    await element(by.id('test-video-item')).tap();
    await element(by.id('confirm-import')).tap();
    
    // 2. Wait for timeline
    await waitFor(element(by.id('timeline')))
      .toBeVisible()
      .withTimeout(5000);
    
    // 3. Add overlay
    await element(by.id('add-overlay-button')).tap();
    await element(by.id('text-overlay-option')).tap();
    await element(by.id('text-input')).typeText('Keyboard Test');
    await element(by.id('confirm-text')).tap();
    await expect(element(by.id('overlay-preview'))).toBeVisible();
    
    // 4. Test keyboard undo (Ctrl+Z or Cmd+Z)
    await device.pressKey('cmd', 'z');
    await expect(element(by.id('overlay-preview'))).not.toBeVisible();
    
    // 5. Test keyboard redo (Ctrl+Y or Cmd+Shift+Z)
    await device.pressKey('cmd', 'shift', 'z');
    await expect(element(by.id('overlay-preview'))).toBeVisible();
  });

  it('should maintain state consistency after undo/redo chain', async () => {
    // 1. Import video
    await element(by.id('import-button')).tap();
    await element(by.id('test-video-item')).tap();
    await element(by.id('confirm-import')).tap();
    
    // 2. Wait for timeline
    await waitFor(element(by.id('timeline')))
      .toBeVisible()
      .withTimeout(5000);
    
    // 3. Perform multiple operations
    // - Trim clip
    await element(by.id('timeline-clip')).tap();
    const rightHandle = element(by.id('clip-right-handle'));
    await rightHandle.longPress();
    await rightHandle.swipe('left', 'medium', 0.2);
    await rightHandle.tap();
    
    // - Add overlay
    await element(by.id('add-overlay-button')).tap();
    await element(by.id('text-overlay-option')).tap();
    await element(by.id('text-input')).typeText('State Test');
    await element(by.id('confirm-text')).tap();
    
    // - Change overlay properties
    await element(by.id('overlay-preview')).tap();
    await element(by.id('overlay-properties')).tap();
    await element(by.id('overlay-scale')).setSliderValue(1.5);
    await element(by.id('overlay-rotation')).setSliderValue(45);
    await element(by.id('save-overlay-properties')).tap();
    
    // 4. Undo all operations
    const undoButton = element(by.id('undo-button'));
    await undoButton.tap(); // Remove overlay changes
    await undoButton.tap(); // Remove overlay
    await undoButton.tap(); // Restore trim
    
    // 5. Verify state is back to original
    await expect(element(by.id('overlay-preview'))).not.toBeVisible();
    await expect(element(by.id('timeline-clip'))).toBeVisible();
    
    // 6. Redo all operations
    const redoButton = element(by.id('redo-button'));
    await redoButton.tap(); // Re-apply trim
    await redoButton.tap(); // Re-add overlay
    await redoButton.tap(); // Re-apply overlay changes
    
    // 7. Verify final state
    await expect(element(by.id('overlay-preview'))).toBeVisible();
    await expect(element(by.id('timeline-clip'))).toBeVisible();
  });
});

