import { isLocalClipUri, type EditedClip } from './trimSession';

export type EditorRequest = {
  sourceUri: string;
  trimOnly: boolean;
  allowMusic: boolean;
};

type EditorOutput = { status: 'cancelled' } | { status: 'exported'; uri: string };
type FileInfo = { size: number; isDirectory: boolean };
export type EditorDriver = {
  open(request: EditorRequest): Promise<EditorOutput>;
  inspect(uri: string): Promise<FileInfo | null>;
};

/** Host-owned presentation and native encoding; the fork owns export admission. */
export async function openEmbeddedEditor(
  request: EditorRequest, driver: EditorDriver,
): Promise<{ status: 'cancelled' } | ({ status: 'exported' } & EditedClip)> {
  if (!isLocalClipUri(request.sourceUri)) throw new Error('Open a local video to use the editor.');
  const output = await driver.open(request);
  if (output.status === 'cancelled') return output;
  const uri = output.uri.startsWith('/') ? `file://${output.uri}` : output.uri;
  if (!isLocalClipUri(uri) || !/\.(mp4|mov|m4v)(?:[?#]|$)/i.test(uri))
    throw new Error('The editor did not return a local video.');
  const file = await driver.inspect(uri);
  if (!file || file.isDirectory || !Number.isSafeInteger(file.size) || file.size < 1)
    throw new Error('The editor did not produce a video file.');
  return { status: 'exported', uri, size: file.size, mimeType: /\.mov(?:[?#]|$)/i.test(uri) ? 'video/quicktime' : 'video/mp4' };
}
