import { interpolateKeyframes, lerp, lerpTransform } from '../engine/KeyframeInterpolation';
import { KeyframeSegment, TransformState, EasingFunction } from '../types/timeline';

describe('KeyframeEngine', () => {
  const mockKeyframeSegment: KeyframeSegment = {
    start: {
      frame: 0,
      transform: { x: 0, y: 0, scale: 1, rotation: 0, opacity: 1 },
    },
    end: {
      frame: 30,
      transform: { x: 100, y: 100, scale: 2, rotation: 180, opacity: 0 },
    },
    easing: 'linear',
  };

  describe('interpolateKeyframes', () => {
    it('should interpolate at start frame', () => {
      const result = interpolateKeyframes([mockKeyframeSegment], 0);
      expect(result).toEqual(mockKeyframeSegment.start.transform);
    });

    it('should interpolate at end frame', () => {
      const result = interpolateKeyframes([mockKeyframeSegment], 30);
      expect(result).toEqual(mockKeyframeSegment.end.transform);
    });

    it('should interpolate at middle frame', () => {
      const result = interpolateKeyframes([mockKeyframeSegment], 15);
      expect(result.x).toBeCloseTo(50, 1);
      expect(result.y).toBeCloseTo(50, 1);
      expect(result.scale).toBeCloseTo(1.5, 1);
      expect(result.rotation).toBeCloseTo(90, 1);
      expect(result.opacity).toBeCloseTo(0.5, 1);
    });

    it('should handle multiple segments', () => {
      const secondSegment: KeyframeSegment = {
        start: {
          frame: 30,
          transform: { x: 100, y: 100, scale: 2, rotation: 180, opacity: 0 },
        },
        end: {
          frame: 60,
          transform: { x: 200, y: 200, scale: 1, rotation: 360, opacity: 1 },
        },
        easing: 'linear',
      };

      const result = interpolateKeyframes([mockKeyframeSegment, secondSegment], 45);
      expect(result.x).toBeCloseTo(150, 1);
      expect(result.y).toBeCloseTo(150, 1);
    });

    it('should handle ease-in easing', () => {
      const easeInSegment = { ...mockKeyframeSegment, easing: 'ease-in' as EasingFunction };
      const result = interpolateKeyframes([easeInSegment], 15);
      expect(result.x).toBeLessThan(50); // Should be less than linear
    });

    it('should handle ease-out easing', () => {
      const easeOutSegment = { ...mockKeyframeSegment, easing: 'ease-out' as EasingFunction };
      const result = interpolateKeyframes([easeOutSegment], 15);
      expect(result.x).toBeGreaterThan(50); // Should be more than linear
    });
  });

  describe('lerp', () => {
    it('should linearly interpolate numbers', () => {
      expect(lerp(0, 100, 0.5)).toBe(50);
      expect(lerp(0, 100, 0)).toBe(0);
      expect(lerp(0, 100, 1)).toBe(100);
    });

    it('should handle edge cases', () => {
      expect(lerp(50, 100, -0.5)).toBe(25);
      expect(lerp(50, 100, 1.5)).toBe(125);
    });
  });

  describe('lerpTransform', () => {
    const start: TransformState = { x: 0, y: 0, scale: 1, rotation: 0, opacity: 1 };
    const end: TransformState = { x: 100, y: 200, scale: 2, rotation: 180, opacity: 0 };

    it('should interpolate all transform properties', () => {
      const result = lerpTransform(start, end, 0.5);
      expect(result.x).toBe(50);
      expect(result.y).toBe(100);
      expect(result.scale).toBe(1.5);
      expect(result.rotation).toBe(90);
      expect(result.opacity).toBe(0.5);
    });
  });

  describe('easing functions', () => {
    it('should handle cubic-bezier easing', () => {
      const cubicSegment = {
        ...mockKeyframeSegment,
        easing: 'cubic-bezier' as EasingFunction,
      };

      const result = interpolateKeyframes([cubicSegment], 15);
      expect(typeof result.x).toBe('number');
      expect(typeof result.y).toBe('number');
    });
  });
});
