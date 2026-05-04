import * as fc from 'fast-check';
import { TimelineSolver } from '../engine/TimelineSolver';
import { Clip, Track } from '../types/timeline';

describe('TimelineSolver Property Tests', () => {
  const clipArbitrary = fc.record({
    id: fc.string(),
    sourceUri: fc.string(),
    sourceStartFrame: fc.nat(),
    sourceEndFrame: fc.nat(),
    timelineStartFrame: fc.nat(),
    durationFrames: fc.nat(),
    volume: fc.float(),
    disabled: fc.boolean(),
  }).filter((clip: any) => clip.sourceEndFrame > clip.sourceStartFrame && clip.durationFrames > 0);

  const trackArbitrary = fc.record({
    id: fc.string(),
    type: fc.constantFrom('video', 'audio', 'text'),
    clips: fc.array(clipArbitrary),
    volume: fc.float(),
  });

  describe('No overlap invariant', () => {
    it('should maintain no overlap after add operations', () => {
      fc.assert(fc.property(trackArbitrary, clipArbitrary, (track: any, newClip: any) => {
        // Add clip - TimelineSolver.addClip handles overlap resolution internally
        const trackAfterAdd = TimelineSolver.addClip(track, newClip, 0);
        
        // Should have no overlaps
        return hasNoOverlaps(trackAfterAdd.clips);
      }));
    });
  });

  describe('Duration preservation invariant', () => {
    it('should preserve total duration after move operations', () => {
      fc.assert(fc.property(trackArbitrary, fc.nat(), (track: any, clipIndex: number) => {
        if (track.clips.length === 0) return true;
        
        const actualIndex = clipIndex % track.clips.length;
        const clipToMove = track.clips[actualIndex];
        const originalDuration = track.clips.reduce((sum: number, clip: any) => sum + clip.durationFrames, 0);
        
        const trackAfterMove = TimelineSolver.moveClip(track, clipToMove.id, 100);
        const newDuration = trackAfterMove.clips.reduce((sum: number, clip: any) => sum + clip.durationFrames, 0);
        
        return originalDuration === newDuration;
      }));
    });
  });

  describe('Frame accuracy invariant', () => {
    it('should maintain frame accuracy in split operations', () => {
      fc.assert(fc.property(trackArbitrary, fc.nat(), (track: any, splitFrame: number) => {
        if (track.clips.length === 0) return true;
        
        const clipIndex = 0;
        const clipToSplit = track.clips[clipIndex];
        const originalDuration = clipToSplit.durationFrames;
        
        const trackAfterSplit = TimelineSolver.splitClip(track, clipToSplit.id, splitFrame);
        
        if (trackAfterSplit.clips.length === 2) {
          const totalSplitDuration = trackAfterSplit.clips.reduce((sum: number, clip: any, index: number) => {
            if (index >= track.clips.length - 1) {
              return sum + clip.durationFrames;
            }
            return sum;
          }, 0);
          
          return totalSplitDuration === originalDuration;
        }
        
        return true;
      }));
    });
  });

  describe('Deterministic operations invariant', () => {
    it('should produce same result for same inputs', () => {
      fc.assert(fc.property(trackArbitrary, (track: any) => {
        // Add the same clip twice
        const newClip = {
          id: 'test-clip',
          sourceUri: 'test://video.mp4',
          sourceStartFrame: 0,
          sourceEndFrame: 100,
          timelineStartFrame: 0,
          durationFrames: 100,
          volume: 1.0,
          disabled: false,
        };

        const result1 = TimelineSolver.addClip(track, newClip, 0);
        const result2 = TimelineSolver.addClip(track, newClip, 0);

        return JSON.stringify(result1) === JSON.stringify(result2);
      }));
    });
  });

  describe('Track duration calculation invariant', () => {
    it('should calculate duration correctly for any track', () => {
      fc.assert(fc.property(trackArbitrary, (track: any) => {
        const calculatedDuration = TimelineSolver.getTrackDuration(track);
        const expectedDuration = track.clips.reduce((max: number, clip: any) => {
          const clipEnd = clip.timelineStartFrame + clip.durationFrames;
          return Math.max(max, clipEnd);
        }, 0);

        return calculatedDuration === expectedDuration;
      }));
    });
  });

  // Helper function to check for overlaps
  function hasNoOverlaps(clips: Clip[]): boolean {
    const sortedClips = [...clips].sort((a, b) => a.timelineStartFrame - b.timelineStartFrame);
    
    for (let i = 0; i < sortedClips.length - 1; i++) {
      const current = sortedClips[i];
      const next = sortedClips[i + 1];
      
      const currentEnd = current.timelineStartFrame + current.durationFrames;
      if (next.timelineStartFrame < currentEnd) {
        return false;
      }
    }
    
    return true;
  }
});
