import { describe, expect, it } from 'vitest';
import { formatCount, formatMatch, formatScore, longevityStep } from './format';

describe('format', () => {
  it('counts with the Romanian "de" from 20 on', () => {
    expect(formatCount(1, 'vot', 'voturi')).toBe('1 vot');
    expect(formatCount(5, 'vot', 'voturi')).toBe('5 voturi');
    expect(formatCount(119, 'vot', 'voturi')).toBe('119 voturi');
    expect(formatCount(154, 'vot', 'voturi')).toBe('154 de voturi');
    expect(formatCount(29858, 'vot', 'voturi')).toBe('29.858 de voturi');
  });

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
