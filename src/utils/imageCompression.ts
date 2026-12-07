export const MAX_SELFIE_BYTES = 150 * 1024;
export const TARGET_SELFIE_WIDTH = 480;

function canvasToJpegBlob(canvas: HTMLCanvasElement, quality: number): Promise<Blob> {
  return new Promise((resolve, reject) => {
    canvas.toBlob(
      (blob) => {
        if (!blob) {
          reject(new Error('Failed to encode selfie JPEG.'));
        } else {
          resolve(blob);
        }
      },
      'image/jpeg',
      quality,
    );
  });
}

export async function captureAndCompressSelfie(
  video: HTMLVideoElement,
  mirror: boolean = true,
): Promise<{ blob: Blob; previewUrl: string }> {
  const vw = video.videoWidth || 640;
  const vh = video.videoHeight || 480;

  let targetW = TARGET_SELFIE_WIDTH;
  let targetH = Math.max(1, Math.round((vh / vw) * targetW));
  if (vw < targetW) {
    targetW = vw;
    targetH = vh;
  }

  const canvas = document.createElement('canvas');
  canvas.width = targetW;
  canvas.height = targetH;
  const ctx = canvas.getContext('2d');
  if (!ctx) {
    throw new Error('Camera canvas context is unavailable.');
  }

  if (mirror) {
    ctx.translate(targetW, 0);
    ctx.scale(-1, 1);
  }
  ctx.drawImage(video, 0, 0, targetW, targetH);

  let quality = 0.8;
  let blob = await canvasToJpegBlob(canvas, quality);

  while (blob.size > MAX_SELFIE_BYTES && quality > 0.25) {
    quality = Math.max(0.25, quality - 0.12);
    blob = await canvasToJpegBlob(canvas, quality);
  }

  const previewUrl = URL.createObjectURL(blob);
  return { blob, previewUrl };
}
