// Guardar o compartir un archivo generado por la app (Word, CSV…): en Android se escribe en la
// memoria de la app y se abre el menú «Compartir» (Word, Drive, WhatsApp, correo, Archivos);
// en Windows y en el navegador se descarga.
import { download } from './dom.js';

function blobToBase64(blob) {
  return new Promise((resolve, reject) => {
    const r = new FileReader();
    r.onload = () => resolve(String(r.result).split(',')[1]);
    r.onerror = reject;
    r.readAsDataURL(blob);
  });
}

export async function saveBlob(ctl, name, blob, mime = 'application/octet-stream') {
  if (ctl?.platform?.isCapacitor) {
    const { Filesystem, Directory } = await import('@capacitor/filesystem');
    const { Share } = await import('@capacitor/share');
    const res = await Filesystem.writeFile({ path: name, data: await blobToBase64(blob), directory: Directory.Cache });
    await Share.share({ title: name, url: res.uri, dialogTitle: 'Guardar o enviar el documento' });
    return 'share';
  }
  download(name, blob, mime);
  return 'download';
}
