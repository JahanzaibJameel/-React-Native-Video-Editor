import { FilterGraphCompiler } from '../engine/ExportPipeline';
import { Project, Overlay } from '../types/timeline';

describe('FilterGraphCompiler', () => {
  const mockProject: Project = {
    fps: 30,
    tracks: [
      {
        id: 'video-track-1',
        type: 'video',
        clips: [
          {
            id: 'clip-1',
            sourceUri: 'file://video1.mp4',
            sourceStartFrame: 0,
            sourceEndFrame: 300,
            timelineStartFrame: 0,
            durationFrames: 300,
            volume: 1.0,
            disabled: false,
          },
        ],
        volume: 1.0,
      },
      {
        id: 'audio-track-1',
        type: 'audio',
        clips: [
          {
            id: 'audio-clip-1',
            sourceUri: 'file://audio1.mp3',
            sourceStartFrame: 0,
            sourceEndFrame: 600,
            timelineStartFrame: 0,
            durationFrames: 600,
            volume: 0.8,
            disabled: false,
          },
        ],
        volume: 1.0,
      },
    ],
    overlays: [],
    durationFrames: 300,
  };

  const mockOptions = {
    outputPath: '/tmp/output.mp4',
    resolution: { width: 1920, height: 1080 },
    bitrate: 2000,
    fps: 30,
    format: 'mp4' as const,
    quality: 'medium' as const,
  };

  describe('compileProject', () => {
    it('should compile basic project without overlays', () => {
      const graph = FilterGraphCompiler.compileProject(mockProject, mockOptions);
      
      expect(graph.inputs).toHaveLength(2); // video and audio inputs
      expect(graph.outputs).toHaveLength(1);
      expect(graph.outputs[0]).toBe('output');
      expect(graph.filters.length).toBeGreaterThan(0);
    });

    it('should handle project with overlays', () => {
      const projectWithOverlay = {
        ...mockProject,
        overlays: [
          {
            id: 'overlay-1',
            type: 'text',
            keyframeSegments: [
              {
                start: {
                  frame: 0,
                  transform: { x: 100, y: 100, scale: 1, rotation: 0, opacity: 1 },
                },
                end: {
                  frame: 30,
                  transform: { x: 200, y: 200, scale: 2, rotation: 180, opacity: 0 },
                },
                easing: 'linear',
              },
            ],
            easing: { type: 'linear' },
          },
        ],
      };

      const graph = FilterGraphCompiler.compileProject(projectWithOverlay, mockOptions);
      expect(graph.filters.length).toBeGreaterThan(mockProject.overlays.length);
    });

    it('should generate valid filter descriptions', () => {
      const graph = FilterGraphCompiler.compileProject(mockProject, mockOptions);
      
      graph.filters.forEach(filter => {
        expect(filter.name).toBeTruthy();
        expect(filter.parameters).toBeDefined();
        expect(typeof filter.parameters).toBe('object');
      });
    });
  });

  describe('generateFFmpegCommand', () => {
    it('should generate complete FFmpeg command', () => {
      const graph = FilterGraphCompiler.compileProject(mockProject, mockOptions);
      const command = FilterGraphCompiler.generateFFmpegCommand(graph, mockOptions);
      
      expect(command).toContain('ffmpeg');
      expect(command).toContain('-i');
      expect(command).toContain('-filter_complex');
      expect(command).toContain('-map');
      expect(command).toContain(mockOptions.outputPath);
      expect(command).toContain(`-r ${mockOptions.fps}`);
    });

    it('should include correct quality settings', () => {
      const highQualityOptions = { ...mockOptions, quality: 'high' as const };
      const graph = FilterGraphCompiler.compileProject(mockProject, highQualityOptions);
      const command = FilterGraphCompiler.generateFFmpegCommand(graph, highQualityOptions);
      
      expect(command).toContain('-crf 18');
    });
  });
});
