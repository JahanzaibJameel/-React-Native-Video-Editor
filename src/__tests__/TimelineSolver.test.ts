import { TimelineSolver } from '../engine/TimelineSolver';
import { Clip, Track } from '../types/timeline';

describe('TimelineSolver', () => {
  const mockClip: Clip = {
    id: 'clip-1',
    sourceUri: 'file://test.mp4',
    sourceStartFrame: 0,
    sourceEndFrame: 300,
    timelineStartFrame: 0,
    durationFrames: 300,
    volume: 1.0,
    disabled: false,
  };

  const mockTrack: Track = {
    id: 'track-1',
    type: 'video',
    clips: [],
    volume: 1.0,
  };

  describe('addClip', () => {
    it('should add clip at the beginning of empty track', () => {
      const result = TimelineSolver.addClip(mockTrack, mockClip, 0);
      expect(result.clips).toHaveLength(1);
      expect(result.clips[0]).toEqual(mockClip);
    });

    it('should add clip at specific position', () => {
      const trackWithClip = { ...mockTrack, clips: [mockClip] };
      const newClip = { ...mockClip, id: 'clip-2', timelineStartFrame: 300 };
      
      const result = TimelineSolver.addClip(trackWithClip, newClip, 300);
      expect(result.clips).toHaveLength(2);
      expect(result.clips[1]).toEqual(newClip);
    });

    it('should resolve overlaps when adding clip', () => {
      const trackWithClip = { ...mockTrack, clips: [mockClip] };
      const overlappingClip = { ...mockClip, id: 'clip-2', timelineStartFrame: 100 };
      
      const result = TimelineSolver.addClip(trackWithClip, overlappingClip, 100);
      expect(result.clips).toHaveLength(2);
      expect(result.clips[1].timelineStartFrame).toBeGreaterThan(300);
    });
  });

  describe('removeClip', () => {
    it('should remove clip by ID', () => {
      const trackWithClip = { ...mockTrack, clips: [mockClip] };
      const result = TimelineSolver.removeClip(trackWithClip, 'clip-1');
      expect(result.clips).toHaveLength(0);
    });

    it('should handle removing non-existent clip', () => {
      const trackWithClip = { ...mockTrack, clips: [mockClip] };
      const result = TimelineSolver.removeClip(trackWithClip, 'non-existent');
      expect(result.clips).toHaveLength(1);
    });
  });

  describe('trimClip', () => {
    it('should trim clip to new duration', () => {
      const trackWithClip = { ...mockTrack, clips: [mockClip] };
      const result = TimelineSolver.trimClip(trackWithClip, 'clip-1', 50, 250);
      
      const trimmedClip = result.clips[0];
      expect(trimmedClip.sourceStartFrame).toBe(50);
      expect(trimmedClip.sourceEndFrame).toBe(250);
      expect(trimmedClip.durationFrames).toBe(200);
    });

    it('should handle trimming non-existent clip', () => {
      const trackWithClip = { ...mockTrack, clips: [mockClip] };
      const result = TimelineSolver.trimClip(trackWithClip, 'non-existent', 50, 250);
      expect(result.clips[0]).toEqual(mockClip);
    });
  });

  describe('moveClip', () => {
    it('should move clip to new position', () => {
      const trackWithClip = { ...mockTrack, clips: [mockClip] };
      const result = TimelineSolver.moveClip(trackWithClip, 'clip-1', 100);
      
      expect(result.clips[0].timelineStartFrame).toBe(100);
    });

    it('should resolve overlaps when moving clip', () => {
      const secondClip = { ...mockClip, id: 'clip-2', timelineStartFrame: 300 };
      const trackWithClips = { ...mockTrack, clips: [mockClip, secondClip] };
      
      const result = TimelineSolver.moveClip(trackWithClips, 'clip-1', 250);
      expect(result.clips[0].timelineStartFrame).toBe(250);
      expect(result.clips[1].timelineStartFrame).toBeGreaterThan(550);
    });
  });

  describe('splitClip', () => {
    it('should split clip at specified frame', () => {
      const trackWithClip = { ...mockTrack, clips: [mockClip] };
      const result = TimelineSolver.splitClip(trackWithClip, 'clip-1', 150);
      
      expect(result.clips).toHaveLength(2);
      expect(result.clips[0].sourceEndFrame).toBe(150);
      expect(result.clips[0].durationFrames).toBe(150);
      expect(result.clips[1].sourceStartFrame).toBe(150);
      expect(result.clips[1].durationFrames).toBe(150);
    });

    it('should handle splitting at invalid frame', () => {
      const trackWithClip = { ...mockTrack, clips: [mockClip] };
      const result = TimelineSolver.splitClip(trackWithClip, 'clip-1', 500);
      
      expect(result.clips).toHaveLength(1);
    });
  });

  describe('rippleDelete', () => {
    it('should remove clip and shift subsequent clips', () => {
      const secondClip = { ...mockClip, id: 'clip-2', timelineStartFrame: 300 };
      const thirdClip = { ...mockClip, id: 'clip-3', timelineStartFrame: 600 };
      const trackWithClips = { ...mockTrack, clips: [mockClip, secondClip, thirdClip] };
      
      const result = TimelineSolver.rippleDelete(trackWithClips, 'clip-1');
      
      expect(result.clips).toHaveLength(2);
      expect(result.clips[0].timelineStartFrame).toBe(0);
      expect(result.clips[1].timelineStartFrame).toBe(300);
    });
  });

  describe('getTrackDuration', () => {
    it('should return 0 for empty track', () => {
      const duration = TimelineSolver.getTrackDuration(mockTrack);
      expect(duration).toBe(0);
    });

    it('should return correct duration for track with clips', () => {
      const trackWithClip = { ...mockTrack, clips: [mockClip] };
      const duration = TimelineSolver.getTrackDuration(trackWithClip);
      expect(duration).toBe(300);
    });

    it('should return correct duration for multiple clips', () => {
      const secondClip = { ...mockClip, id: 'clip-2', timelineStartFrame: 300 };
      const trackWithClips = { ...mockTrack, clips: [mockClip, secondClip] };
      const duration = TimelineSolver.getTrackDuration(trackWithClips);
      expect(duration).toBe(600);
    });
  });

  describe('getClipsInTimeRange', () => {
    it('should return clips in specified range', () => {
      const secondClip = { ...mockClip, id: 'clip-2', timelineStartFrame: 300 };
      const trackWithClips = { ...mockTrack, clips: [mockClip, secondClip] };
      
      const clips = TimelineSolver.getClipsInTimeRange(trackWithClips, 0, 150);
      expect(clips).toHaveLength(1);
      expect(clips[0].id).toBe('clip-1');
    });

    it('should return empty array for range with no clips', () => {
      const secondClip = { ...mockClip, id: 'clip-2', timelineStartFrame: 300 };
      const trackWithClips = { ...mockTrack, clips: [mockClip, secondClip] };
      
      const clips = TimelineSolver.getClipsInTimeRange(trackWithClips, 400, 500);
      expect(clips).toHaveLength(0);
    });
  });
});
