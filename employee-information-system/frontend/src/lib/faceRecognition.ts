type FaceApiModule = typeof import('@vladmandic/face-api');
let apiLoad: Promise<FaceApiModule> | null = null;
let modelLoad: Promise<void> | null = null;

async function ensureModelsLoaded() {
  if (!apiLoad) apiLoad = import('@vladmandic/face-api');
  const faceapi = await apiLoad;
  if (!modelLoad) {
    modelLoad = Promise.all([
      faceapi.nets.tinyFaceDetector.loadFromUri('/models'),
      faceapi.nets.faceLandmark68Net.loadFromUri('/models'),
      faceapi.nets.faceRecognitionNet.loadFromUri('/models'),
    ]).then(() => undefined).catch((error) => {
      modelLoad = null;
      throw error;
    });
  }
  return modelLoad;
}

export async function readLiveFaceDescriptor(video: HTMLVideoElement): Promise<number[]> {
  await ensureModelsLoaded();
  const faceapi = await apiLoad!;
  const result = await faceapi
    .detectSingleFace(video, new faceapi.TinyFaceDetectorOptions({ inputSize: 320, scoreThreshold: 0.55 }))
    .withFaceLandmarks()
    .withFaceDescriptor();
  if (!result) throw new Error('No clear face was found. Face the camera with good lighting and try again.');
  return Array.from(result.descriptor);
}
