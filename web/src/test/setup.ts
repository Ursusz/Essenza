import { afterEach, vi } from 'vitest';
import { cleanup } from '@testing-library/react';

// Node >= 25 has its own global localStorage, undefined without --localstorage-file, which hides
// jsdom's. Tests then get a small in-memory Storage instead.
if (typeof globalThis.localStorage?.setItem !== 'function') {
  const data = new Map<string, string>();
  const storage: Storage = {
    get length() {
      return data.size;
    },
    clear: () => data.clear(),
    getItem: (key) => data.get(key) ?? null,
    key: (index) => [...data.keys()][index] ?? null,
    removeItem: (key) => void data.delete(key),
    setItem: (key, value) => void data.set(key, String(value)),
  };
  Object.defineProperty(globalThis, 'localStorage', { value: storage, configurable: true });
}

afterEach(() => {
  cleanup();
  localStorage.clear();
  vi.unstubAllGlobals();
});
