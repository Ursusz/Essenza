import { ChangeEvent, ReactNode, useRef } from 'react';
import { ACCEPTED_TYPES, resizeFile } from '../lib/resizeImage';

interface Props {
  onPhoto: (photo: Blob) => void;
  onError: (message: string) => void;
  className?: string;
  disabled?: boolean;
  children: ReactNode;
}

/** Opens the phone's file picker; the fallback when the camera is refused or unavailable. */
export function GalleryButton({ onPhoto, onError, className, disabled, children }: Props) {
  const input = useRef<HTMLInputElement>(null);

  const picked = async (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    e.target.value = '';
    if (!file) return;
    try {
      onPhoto(await resizeFile(file));
    } catch (err) {
      onError(err instanceof Error ? err.message : 'Poza nu poate fi citită.');
    }
  };

  return (
    <>
      <button type="button" className={className} disabled={disabled} onClick={() => input.current?.click()}>
        {children}
      </button>
      <input ref={input} type="file" accept={ACCEPTED_TYPES.join(',')} hidden onChange={picked} data-testid="gallery-input" />
    </>
  );
}
