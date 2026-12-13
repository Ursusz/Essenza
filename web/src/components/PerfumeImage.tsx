import { useState } from 'react';
import { API_BASE } from '../api/client';

interface Props {
  perfumeId: number;
  size?: 'small' | 'medium' | 'large';
}

/** Catalog photo of the perfume; falls back to the placeholder when the ingest job didn't upload one. */
export function PerfumeImage({ perfumeId, size = 'medium' }: Props) {
  const [failed, setFailed] = useState(false);
  const sizeClass = size === 'medium' ? '' : ` ${size}`;
  if (failed) return <span className={`photo-placeholder${sizeClass}`} aria-hidden="true" />;
  return (
    <img
      className={`perfume-image${sizeClass}`}
      src={`${API_BASE}/perfumes/${perfumeId}/image`}
      alt=""
      loading="lazy"
      decoding="async"
      onError={() => setFailed(true)}
    />
  );
}
