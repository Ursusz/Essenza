import { describe, expect, it } from 'vitest';
import { MAX_SIDE, targetSize } from './resizeImage';

describe('targetSize', () => {
  it('keeps photos already within the limit', () => {
    expect(targetSize(800, 600)).toEqual({ width: 800, height: 600 });
    expect(targetSize(MAX_SIDE, 720)).toEqual({ width: MAX_SIDE, height: 720 });
  });

  it('scales the longest side down to 1280 px, keeping the aspect ratio', () => {
    expect(targetSize(4032, 3024)).toEqual({ width: 1280, height: 960 });
    expect(targetSize(3024, 4032)).toEqual({ width: 960, height: 1280 });
    expect(targetSize(1920, 1080)).toEqual({ width: 1280, height: 720 });
  });
});
