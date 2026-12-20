// Lectura robusta de imágenes (galería del celular, cámara, archivos del PC).
// Las fotos de los celulares actuales tienen 12–200 megapíxeles: decodificarlas todas a la
// vez agota la memoria del WebView de Android ("The source image could not be decoded").
// Por eso cada foto se decodifica de a una, se reduce de inmediato y se libera el original.

const IMAGE_EXT = /\.(jpe?g|png|webp|gif|bmp|heic|heif|avif)$/i;

export function looksLikeImage(file) {
  return (file.type && file.type.startsWith('image/')) || IMAGE_EXT.test(file.name || '');
}

function friendlyError(file, err) {
  const name = file.name || 'imagen';
  if (/\.(heic|heif)$/i.test(name) || /hei[cf]/i.test(file.type || '')) return `«${name}» está en formato HEIC, que este dispositivo no puede leer. En la cámara elija formato JPG o comparta la foto como JPG.`;
  return `No se pudo leer «${name}» (${err?.message || 'formato no compatible'}).`;
}

/** Decodifica un archivo en algo que se pueda dibujar en un canvas. */
async function decode(file) {
  // 1) createImageBitmap (rápido, respeta la orientación EXIF)
  if (typeof createImageBitmap === 'function') {
    try {
      const bmp = await createImageBitmap(file, { imageOrientation: 'from-image' });
      return { src: bmp, w: bmp.width, h: bmp.height, release: () => bmp.close?.() };
    } catch {
      /* se intenta con <img> */
    }
  }
  // 2) <img> (otro decodificador; funciona con fotos que createImageBitmap rechaza)
  const url = URL.createObjectURL(file);
  const img = new Image();
  img.decoding = 'async';
  img.src = url;
  try {
    if (img.decode) await img.decode();
    else
      await new Promise((ok, ko) => {
        img.onload = ok;
        img.onerror = () => ko(new Error('no decodificable'));
      });
  } catch (e) {
    URL.revokeObjectURL(url);
    throw e;
  }
  return { src: img, w: img.naturalWidth, h: img.naturalHeight, release: () => URL.revokeObjectURL(url) };
}

function drawScaled(src, w, h, maxSide) {
  const s = Math.min(1, maxSide / Math.max(w, h));
  const c = document.createElement('canvas');
  c.width = Math.max(1, Math.round(w * s));
  c.height = Math.max(1, Math.round(h * s));
  const g = c.getContext('2d');
  g.imageSmoothingQuality = 'high';
  g.drawImage(src, 0, 0, c.width, c.height);
  return c;
}

/**
 * Procesa una imagen: versión reducida en JPEG (para Claude), miniatura y versión pequeña
 * para el análisis local. Lanza un Error con mensaje en español si no se puede leer.
 */
export async function processImage(file, { maxSide = 1568, quality = 0.85, thumbSide = 220, smallSide = 320 } = {}) {
  let d;
  try {
    d = await decode(file);
  } catch (e) {
    throw new Error(friendlyError(file, e));
  }
  try {
    // reducir en dos pasos si la foto es enorme (evita lienzos gigantes y mejora la calidad)
    let base = d.src;
    let bw = d.w;
    let bh = d.h;
    if (Math.max(bw, bh) > maxSide * 2.5) {
      const mid = drawScaled(d.src, bw, bh, maxSide * 2);
      base = mid;
      bw = mid.width;
      bh = mid.height;
    }
    const big = drawScaled(base, bw, bh, maxSide);
    const dataUrl = big.toDataURL('image/jpeg', quality);
    const thumbUrl = drawScaled(big, big.width, big.height, thumbSide).toDataURL('image/jpeg', 0.7);
    const small = drawScaled(big, big.width, big.height, smallSide);
    const out = { mediaType: 'image/jpeg', data: dataUrl.split(',')[1], dataUrl, width: big.width, height: big.height, thumbUrl, small, label: file.name || '' };
    big.width = big.height = 0; // liberar memoria del lienzo grande
    if (base !== d.src) base.width = base.height = 0;
    return out;
  } finally {
    d.release();
  }
}

/** Color promedio de una imagen (para teñir el modelo 3D de un objeto fotografiado). */
export function averageColor(canvas) {
  const c = document.createElement('canvas');
  c.width = c.height = 8;
  const g = c.getContext('2d');
  g.drawImage(canvas, 0, 0, 8, 8);
  const d = g.getImageData(0, 0, 8, 8).data;
  let r = 0;
  let gg = 0;
  let b = 0;
  for (let i = 0; i < d.length; i += 4) {
    r += d[i];
    gg += d[i + 1];
    b += d[i + 2];
  }
  const n = d.length / 4;
  return `#${[r / n, gg / n, b / n].map((v) => Math.round(v).toString(16).padStart(2, '0')).join('')}`;
}
