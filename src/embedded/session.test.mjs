import assert from 'node:assert/strict';
import { test } from 'node:test';
const { adjustTrim, finishTrim, openEmbeddedEditor } = await import(process.env.EDITOR_TEST_ENTRY);

test('uses the timeline engine and bounds a trim to the available clip', () => {
  assert.deepEqual(adjustTrim(9000, { startMs: 2000, endMs: 6000 }, 'start', 99999), { startMs: 5750, endMs: 6000 });
  assert.deepEqual(adjustTrim(9000, { startMs: 2000, endMs: 6000 }, 'end', 99999), { startMs: 2000, endMs: 9000 });
});

test('never accepts an unchanged source or empty output when a trim was requested', async () => {
  const source = 'file:///input.mp4';
  const selection = { startMs: 1000, endMs: 3000 };
  await assert.rejects(finishTrim(source, selection, 5000, async () => ({ uri: source, size: 10 })), /did not apply/);
  await assert.rejects(finishTrim(source, selection, 5000, async () => ({ uri: 'file:///output.mp4', size: 0 })), /did not produce/);
  await assert.rejects(finishTrim(source, selection, 5000, async () => assert.fail(), 1000), /seconds or less/);
});

test('the embedded contract normalizes a nonempty local export and preserves cancellation', async () => {
  const request = { sourceUri: 'file:///input.mp4', trimOnly: true, allowMusic: false };
  const inspect = async (uri) => { assert.equal(uri, 'file:///output.mov'); return { size: 27, isDirectory: false }; };
  assert.deepEqual(await openEmbeddedEditor(request, {
    open: async (input) => { assert.deepEqual(input, request); return { status: 'exported', uri: '/output.mov' }; }, inspect,
  }), { status: 'exported', uri: 'file:///output.mov', size: 27, mimeType: 'video/quicktime' });
  assert.deepEqual(await openEmbeddedEditor(request, { open: async () => ({ status: 'cancelled' }), inspect: () => assert.fail() }), { status: 'cancelled' });
  await assert.rejects(openEmbeddedEditor(request, {
    open: async () => ({ status: 'exported', uri: '/output.mov' }), inspect: async () => null,
  }), /did not produce/);
});
