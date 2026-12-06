import { TimelineSolver } from '../engine/TimelineSolver';
import type { Track } from '../types/timeline';

export type TrimRange = { startMs: number; endMs: number };
export type TrimRequest = TrimRange & { sourceUri: string };
export type EditedClip = { uri: string; size: number; mimeType: 'video/mp4' | 'video/quicktime' };
export type TrimExporter = (request: TrimRequest) => Promise<EditedClip>;

export function isLocalClipUri(uri: string) {
  return /^file:\/\/\/[^/]|^content:\/\/[^/]/i.test(uri);
}

function oneClip(durationMs: number): Track {
  return {
    id: 'video', type: 'video', volume: 1,
    clips: [{ id: 'source', sourceUri: '', sourceStartFrame: 0, sourceEndFrame: durationMs,
      durationFrames: durationMs, timelineStartFrame: 0, volume: 1, disabled: false }],
  };
}

/** Reuse the fork's timeline engine at 1,000 ticks/sec for precise trim bounds. */
export function adjustTrim(durationMs: number, range: TrimRange, edge: 'start' | 'end', deltaMs: number): TrimRange {
  if (!Number.isSafeInteger(durationMs) || durationMs < 1 ||
    !Number.isSafeInteger(range.startMs) || !Number.isSafeInteger(range.endMs) ||
    range.startMs < 0 || range.endMs > durationMs || range.startMs >= range.endMs ||
    !Number.isSafeInteger(deltaMs)) throw new Error('Invalid video duration or trim range.');
  const minimum = Math.min(250, durationMs);
  const startMs = edge === 'start' ? Math.max(0, Math.min(range.endMs - minimum, range.startMs + deltaMs)) : range.startMs;
  const endMs = edge === 'end' ? Math.min(durationMs, Math.max(range.startMs + minimum, range.endMs + deltaMs)) : range.endMs;
  const [clip] = TimelineSolver.trimClip(oneClip(durationMs), 'source', startMs, endMs).clips;
  return { startMs: clip.sourceStartFrame, endMs: clip.sourceEndFrame };
}

/** Only the app's real native exporter can complete an embedded edit. */
export async function finishTrim(
  sourceUri: string, range: TrimRange, durationMs: number, exportClip: TrimExporter, maxDurationMs?: number,
): Promise<EditedClip> {
  if (!isLocalClipUri(sourceUri) || !Number.isSafeInteger(durationMs) ||
    !Number.isSafeInteger(range.startMs) || !Number.isSafeInteger(range.endMs) ||
    range.startMs < 0 || range.endMs > durationMs || range.startMs >= range.endMs)
    throw new Error('Select a valid, local video range.');
  if (maxDurationMs !== undefined && range.endMs - range.startMs > maxDurationMs)
    throw new Error(`Keep the clip to ${Math.floor(maxDurationMs / 1000)} seconds or less.`);
  const output = await exportClip({ ...range, sourceUri });
  if (!isLocalClipUri(output.uri) || !Number.isSafeInteger(output.size) || output.size < 1)
    throw new Error('The editor did not produce a video file.');
  if ((range.startMs > 0 || range.endMs < durationMs) && output.uri === sourceUri)
    throw new Error('The editor did not apply the trim.');
  return output;
}
