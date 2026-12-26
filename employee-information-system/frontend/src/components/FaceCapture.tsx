import { useEffect, useRef, useState } from 'react';
import { Camera, CheckCircle2, RefreshCw, ShieldCheck, VideoOff } from 'lucide-react';
import { readLiveFaceDescriptor } from '@/lib/faceRecognition';
import { Button } from './ui/Button';

export function FaceCapture({
  onCapture,
  captured,
  requireConsent = false,
}: {
  onCapture: (descriptor: number[]) => void;
  captured: boolean;
  requireConsent?: boolean;
}) {
  const videoRef = useRef<HTMLVideoElement>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const [streaming, setStreaming] = useState(false);
  const [busy, setBusy] = useState(false);
  const [consent, setConsent] = useState(false);
  const [error, setError] = useState<string | null>(null);

  function stopCamera() {
    streamRef.current?.getTracks().forEach((track) => track.stop());
    streamRef.current = null;
    setStreaming(false);
  }

  useEffect(() => () => {
    streamRef.current?.getTracks().forEach((track) => track.stop());
  }, []);

  useEffect(() => {
    if (streaming && videoRef.current && streamRef.current) {
      videoRef.current.srcObject = streamRef.current;
      void videoRef.current.play();
    }
  }, [streaming]);

  async function startCamera() {
    setError(null);
    onCapture([]);
    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        audio: false,
        video: { facingMode: 'user', width: { ideal: 640 }, height: { ideal: 480 } },
      });
      streamRef.current = stream;
      setStreaming(true);
    } catch {
      setError('Camera access is unavailable. Allow camera permission and use HTTPS or localhost.');
    }
  }

  async function capture() {
    const video = videoRef.current;
    if (!video) return;
    setBusy(true);
    setError(null);
    try {
      const descriptor = await readLiveFaceDescriptor(video);
      onCapture(descriptor);
      stopCamera();
    } catch (ex) {
      setError(ex instanceof Error ? ex.message : 'Face capture failed. Try again.');
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="space-y-3 rounded-2xl border border-indigo-100 bg-indigo-50/60 p-4">
      <div className="flex items-start gap-2.5">
        <ShieldCheck className="mt-0.5 h-4 w-4 shrink-0 text-indigo-700" />
        <div>
          <p className="text-sm font-bold text-slate-900">{requireConsent ? 'Face enrollment' : 'Live face verification'}</p>
          <p className="mt-0.5 text-xs leading-relaxed text-slate-600">
            {requireConsent
              ? 'A face template is calculated in this browser and encrypted by EIS. The camera image is not uploaded or stored.'
              : 'Use the enrolled employee’s live camera capture. The image stays in this browser; EIS receives a face template for matching. Face matching is not full liveness detection, so the email code is still required.'}
          </p>
        </div>
      </div>
      {requireConsent && (
        <label className="flex cursor-pointer items-start gap-2 text-xs leading-relaxed text-slate-700">
          <input type="checkbox" className="mt-0.5 accent-indigo-600" checked={consent} onChange={(event) => setConsent(event.target.checked)} />
          <span>The employee has agreed to enroll a face template for password recovery.</span>
        </label>
      )}
      {streaming && <video ref={videoRef} autoPlay muted playsInline className="mx-auto aspect-[4/3] max-h-52 w-full rounded-xl bg-slate-950 object-cover" />}
      {error && <p role="alert" className="rounded-lg border border-rose-200 bg-white px-3 py-2 text-xs text-rose-700">{error}</p>}
      {captured && <p className="flex items-center gap-1.5 text-xs font-semibold text-emerald-700"><CheckCircle2 className="h-4 w-4" />Face template captured.</p>}
      <div className="flex flex-wrap gap-2">
        {!streaming ? (
          <Button type="button" size="sm" variant="secondary" disabled={requireConsent && !consent} onClick={() => void startCamera()}>
            {captured ? <RefreshCw className="h-3.5 w-3.5" /> : <Camera className="h-3.5 w-3.5" />}
            {captured ? 'Retake Face' : 'Start Camera'}
          </Button>
        ) : (
          <>
            <Button type="button" size="sm" onClick={() => void capture()} disabled={busy}>{busy ? 'Checking Face…' : 'Capture Face'}</Button>
            <Button type="button" size="sm" variant="secondary" onClick={stopCamera}><VideoOff className="h-3.5 w-3.5" />Stop Camera</Button>
          </>
        )}
      </div>
    </div>
  );
}
