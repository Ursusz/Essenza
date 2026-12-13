/** Longest side sent to the API (design report, 5.1); keeps uploads small on mobile data. */
export const MAX_SIDE = 1280;
export const ACCEPTED_TYPES = ['image/jpeg', 'image/png', 'image/webp'];
export const MAX_BYTES = 8 * 1024 * 1024;

export function targetSize(width: number, height: number, maxSide = MAX_SIDE): { width: number; height: number } {
  const longest = Math.max(width, height);
  if (longest <= maxSide) return { width, height };
  const scale = maxSide / longest;
  return { width: Math.round(width * scale), height: Math.round(height * scale) };
}

/** Draws a video frame or decoded image at most MAX_SIDE px wide/high and encodes it as JPEG. */
export function drawToJpeg(source: CanvasImageSource, width: number, height: number, quality = 0.9): Promise<Blob> {
  const size = targetSize(width, height);
  const canvas = document.createElement('canvas');
  canvas.width = size.width;
  canvas.height = size.height;
  const context = canvas.getContext('2d');
  if (!context) return Promise.reject(new Error('Canvas indisponibil'));
  context.drawImage(source, 0, 0, size.width, size.height);
  return new Promise((resolve, reject) =>
    canvas.toBlob((blob) => (blob ? resolve(blob) : reject(new Error('Poza nu a putut fi procesată'))), 'image/jpeg', quality),
  );
}

/**
 * A gallery file: checks type and size, then re-encodes it (also drops EXIF data such as the location).
 * Throws an Error with a message for the user.
 */
export async function resizeFile(file: File): Promise<Blob> {
  if (!ACCEPTED_TYPES.includes(file.type)) {
    throw new Error('Alege o poză JPEG, PNG sau WebP.');
  }
  if (file.size > MAX_BYTES) {
    throw new Error('Poza depășește 8 MB.');
  }
  let bitmap: ImageBitmap;
  try {
    bitmap = await createImageBitmap(file, { imageOrientation: 'from-image' });
  } catch {
    throw new Error('Poza nu poate fi citită.');
  }
  try {
    return await drawToJpeg(bitmap, bitmap.width, bitmap.height);
  } finally {
    bitmap.close();
  }
}
