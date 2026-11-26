import { useEffect, useRef, useState } from 'react';
import { TopBar } from '../components/TopBar';
import { GalleryButton } from '../components/GalleryButton';
import { Spinner } from '../components/Spinner';
import { useSubmitScan } from '../hooks/useSubmitScan';
import { drawToJpeg } from '../lib/resizeImage';

type CameraState = 'starting' | 'ready' | 'unavailable';

/**
 * S03 Scanare: the camera opens in the page (getUserMedia, needs HTTPS) and the shutter sends the
 * photo right away, so the result is two taps from Home (NF-Q03). "Galerie" is the fallback.
 */
export default function ScanPage() {
  const video = useRef<HTMLVideoElement>(null);
  const stream = useRef<MediaStream | null>(null);
  const [camera, setCamera] = useState<CameraState>('starting');
  const [torchSupported, setTorchSupported] = useState(false);
  const [torchOn, setTorchOn] = useState(false);
  const { submit, sending, error, setError } = useSubmitScan();

  useEffect(() => {
    let cancelled = false;
    if (!navigator.mediaDevices?.getUserMedia) {
      setCamera('unavailable');
      return;
    }
    navigator.mediaDevices
      .getUserMedia({
        video: { facingMode: { ideal: 'environment' }, width: { ideal: 1920 }, height: { ideal: 1080 } },
        audio: false,
      })
      .then(async (media) => {
        if (cancelled) {
          media.getTracks().forEach((t) => t.stop());
          return;
        }
        stream.current = media;
        const track = media.getVideoTracks()[0];
        const capabilities = track?.getCapabilities?.() as MediaTrackCapabilities & { torch?: boolean };
        setTorchSupported(Boolean(capabilities?.torch));
        if (video.current) {
          video.current.srcObject = media;
          await video.current.play().catch(() => undefined);
        }
        setCamera('ready');
      })
      .catch(() => !cancelled && setCamera('unavailable'));

    return () => {
      cancelled = true;
      stream.current?.getTracks().forEach((t) => t.stop());
      stream.current = null;
    };
  }, []);

  const toggleTorch = async () => {
    const track = stream.current?.getVideoTracks()[0];
    if (!track) return;
    const next = !torchOn;
    try {
      await track.applyConstraints({ advanced: [{ torch: next } as MediaTrackConstraintSet] });
      setTorchOn(next);
    } catch {
      setTorchSupported(false);
    }
  };

  const capture = async () => {
    const v = video.current;
    if (!v || !v.videoWidth) return;
    try {
      const photo = await drawToJpeg(v, v.videoWidth, v.videoHeight);
      v.pause();
      await submit(photo);
    } catch (e) {
      v.play().catch(() => undefined);
      setError(e instanceof Error ? e.message : 'Poza nu a putut fi trimisă.');
    }
  };

  return (
    <div className="scan-screen">
      <TopBar title="Scanare" dark />
      <div className="viewfinder">
        <video ref={video} playsInline muted className={camera === 'ready' ? 'visible' : undefined} />
        {camera === 'starting' && <p className="viewfinder-hint">Se pornește camera…</p>}
        {camera === 'unavailable' && (
          <p className="viewfinder-hint">
            Camera nu este disponibilă sau accesul a fost refuzat. Alege o poză din galerie.
          </p>
        )}
        <span className="corner tl" />
        <span className="corner tr" />
        <span className="corner bl" />
        <span className="corner br" />
        {sending && (
          <div className="viewfinder-overlay">
            <Spinner label="Se trimite poza…" />
          </div>
        )}
      </div>

      <p className="scan-tip">
        Încadrează eticheta sau sticla în chenar
        <small>Poza se trimite automat după captură</small>
      </p>
      {error && (
        <p className="error-banner dark" role="alert">
          {error}
        </p>
      )}

      <div className="scan-controls">
        <GalleryButton className="side-button" onPhoto={submit} onError={setError} disabled={sending}>
          Galerie
        </GalleryButton>
        <button
          type="button"
          className="shutter"
          onClick={capture}
          disabled={camera !== 'ready' || sending}
          aria-label="Fă poza"
        />
        <button
          type="button"
          className={torchOn ? 'side-button on' : 'side-button'}
          onClick={toggleTorch}
          disabled={!torchSupported || sending}
          aria-pressed={torchOn}
        >
          Blitz
        </button>
      </div>
    </div>
  );
}
