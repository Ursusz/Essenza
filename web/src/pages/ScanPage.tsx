import { useEffect, useRef, useState } from 'react';
import { TopBar } from '../components/TopBar';
import { GalleryButton } from '../components/GalleryButton';
import { Spinner } from '../components/Spinner';
import { createScan, discardScan } from '../api/scans';
import type { ScanCreated } from '../api/types';
import { errorMessage, useSubmitScan } from '../hooks/useSubmitScan';
import { drawToJpeg } from '../lib/resizeImage';

type CameraState = 'starting' | 'ready' | 'unavailable';

/**
 * S03 Scanare: the camera opens in the page (getUserMedia, needs HTTPS). The shutter (or "Galerie",
 * the fallback) freezes the photo in the viewfinder and uploads it as a DRAFT while the user looks at it;
 * "Trimite" starts the analysis, "Refă poza" deletes the draft and goes back to the live camera.
 */
export default function ScanPage() {
  const video = useRef<HTMLVideoElement>(null);
  const stream = useRef<MediaStream | null>(null);
  const [camera, setCamera] = useState<CameraState>('starting');
  const [torchSupported, setTorchSupported] = useState(false);
  const [torchOn, setTorchOn] = useState(false);
  const [photo, setPhoto] = useState<Blob | null>(null);
  const [preview, setPreview] = useState<string | null>(null);
  // The draft upload of the photo on screen; null once it failed, was discarded or sent.
  const draft = useRef<Promise<ScanCreated> | null>(null);
  const { send, sending, error, setError } = useSubmitScan();

  useEffect(() => {
    if (!photo) {
      setPreview(null);
      return;
    }
    const url = URL.createObjectURL(photo);
    setPreview(url);
    return () => URL.revokeObjectURL(url);
  }, [photo]);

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
      // Leaving the page with a photo not sent: the server would also delete it later.
      discard(draft.current);
      draft.current = null;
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

  const upload = (taken: Blob) => {
    const pending = createScan(taken);
    draft.current = pending;
    // A photo the server refuses (format, size) is reported while the user still looks at it.
    pending.catch((e) => {
      if (draft.current !== pending) return;
      draft.current = null;
      setError(errorMessage(e));
    });
    return pending;
  };

  const review = (taken: Blob) => {
    video.current?.pause();
    setError(null);
    setPhoto(taken);
    upload(taken);
  };

  const capture = async () => {
    const v = video.current;
    if (!v || !v.videoWidth) return;
    try {
      review(await drawToJpeg(v, v.videoWidth, v.videoHeight));
    } catch (e) {
      setError(e instanceof Error ? e.message : 'Poza nu a putut fi făcută.');
    }
  };

  const retake = () => {
    discard(draft.current);
    draft.current = null;
    setPhoto(null);
    setError(null);
    if (stream.current) video.current?.play().catch(() => undefined);
  };

  const confirm = () => {
    if (!photo) return;
    // After a failed upload the photo is uploaded again; after a failed send, a new draft is made.
    const pending = draft.current ?? upload(photo);
    draft.current = null;
    void send(pending);
  };

  return (
    <div className="scan-screen">
      <TopBar title="Scanare" dark />
      <div className="viewfinder">
        <video ref={video} playsInline muted className={camera === 'ready' ? 'visible' : undefined} />
        {preview ? (
          <img src={preview} alt="Poza făcută" className="viewfinder-photo" />
        ) : (
          <>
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
          </>
        )}
        {sending && (
          <div className="viewfinder-overlay">
            <Spinner label="Se trimite poza…" />
          </div>
        )}
      </div>

      {preview ? (
        <p className="scan-tip">
          Verifică poza înainte să o trimiți
          <small>Sticla trebuie să se vadă clar, în întregime</small>
        </p>
      ) : (
        <p className="scan-tip">
          Încadrează sticla în chenar
          <small>Vei vedea poza înainte să o trimiți</small>
        </p>
      )}
      {error && (
        <p className="error-banner dark" role="alert">
          {error}
        </p>
      )}

      {photo ? (
        <div className="scan-controls review">
          <button type="button" className="review-button" onClick={retake} disabled={sending}>
            Refă poza
          </button>
          <button type="button" className="review-button primary" onClick={confirm} disabled={sending}>
            Trimite
          </button>
        </div>
      ) : (
        <div className="scan-controls">
          <GalleryButton className="side-button" onPhoto={review} onError={setError}>
            Galerie
          </GalleryButton>
          <button
            type="button"
            className="shutter"
            onClick={capture}
            disabled={camera !== 'ready'}
            aria-label="Fă poza"
          />
          <button
            type="button"
            className={torchOn ? 'side-button on' : 'side-button'}
            onClick={toggleTorch}
            disabled={!torchSupported}
            aria-pressed={torchOn}
          >
            Blitz
          </button>
        </div>
      )}
    </div>
  );
}

function discard(draft: Promise<ScanCreated> | null) {
  draft?.then((d) => discardScan(d.scanId)).catch(() => undefined);
}
