import assert from 'node:assert/strict';
import fs from 'node:fs';
import test from 'node:test';
import {
  ANDROID_ZIP_BASE64,
  ANDROID_ZIP_FILE_COUNT,
  ANDROID_ZIP_SIZE_BYTES,
} from '../data/androidProjectZip.ts';
import { decodeBase64ToBytes, isZipMagicBytes } from './downloadAndroidProject.ts';

test('isZipMagicBytes accepts PK header and rejects HTML fallback', () => {
  assert.equal(isZipMagicBytes(new Uint8Array([0x50, 0x4b, 0x03, 0x04])), true);
  assert.equal(isZipMagicBytes(new TextEncoder().encode('<!doctype html>')), false);
  assert.equal(isZipMagicBytes(new Uint8Array([0x50])), false);
});

test('bundled Android ZIP base64 matches public/FocusDrive-Android-Studio.zip byte-for-byte', () => {
  const decoded = decodeBase64ToBytes(ANDROID_ZIP_BASE64);
  const disk = fs.readFileSync('public/FocusDrive-Android-Studio.zip');
  assert.equal(decoded.byteLength, ANDROID_ZIP_SIZE_BYTES);
  assert.equal(decoded.byteLength, disk.byteLength);
  assert.equal(isZipMagicBytes(decoded), true);
  assert.equal(ANDROID_ZIP_FILE_COUNT, 61);
  assert.equal(Buffer.compare(Buffer.from(decoded), disk), 0);
});
