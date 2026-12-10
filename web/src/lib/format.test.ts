import { describe, expect, it } from 'vitest';
import { formatMatch, formatScore, longevityStep } from './format';

describe('format', () => {
  it('formats scores with a decimal comma', () => {
    expect(formatScore(4.2)).toBe('4,2');
    expect(formatScore(4)).toBe('4,0');
    expect(formatScore(null)).toBe('–');
  });

  it('shows similarity as a percentage', () => {
    expect(formatMatch(0.784)).toBe('78%');
    expect(formatMatch(1.2)).toBe('100%');
  });

  it('rounds longevity to the nearest step', () => {
    expect(longevityStep(4.4)).toBe(4);
    expect(longevityStep(4.5)).toBe(5);
    expect(longevityStep(0.2)).toBe(1);
    expect(longevityStep(null)).toBeNull();
  });
});
