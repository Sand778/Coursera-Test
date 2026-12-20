// Dictado por voz:
//  - Android (APK): reconocimiento nativo del teléfono (plugin de Capacitor).
//  - Navegador / Windows: Web Speech API si está disponible.
//  - Si no hay reconocimiento disponible en Windows, se sugiere el dictado del sistema
//    (tecla Windows + H), que escribe en el cuadro de comandos.

import { platform } from '../core/state.js';

let webRec = null;

function lang() {
  const l = (navigator.language || 'es-ES').toLowerCase();
  return l.startsWith('es') ? navigator.language : 'es-ES';
}

export function voiceSupport() {
  if (platform.isCapacitor) return 'native';
  if (globalThis.SpeechRecognition || globalThis.webkitSpeechRecognition) return 'web';
  return 'none';
}

/**
 * Inicia el dictado. Devuelve una promesa con el texto reconocido.
 * onPartial(texto) recibe resultados parciales cuando el motor los ofrece.
 */
export async function dictate({ onPartial } = {}) {
  if (platform.isCapacitor) {
    const { SpeechRecognition } = await import('@capacitor-community/speech-recognition');
    const { available } = await SpeechRecognition.available();
    if (!available) throw new Error('El reconocimiento de voz no está disponible en este teléfono (instale/active "Servicios de voz de Google").');
    let perm = await SpeechRecognition.checkPermissions();
    if (perm.speechRecognition !== 'granted') perm = await SpeechRecognition.requestPermissions();
    if (perm.speechRecognition !== 'granted') throw new Error('Permiso de micrófono denegado.');
    const r = await SpeechRecognition.start({ language: 'es-ES', maxResults: 1, prompt: 'Diga su orden…', partialResults: false, popup: true });
    return (r.matches && r.matches[0]) || '';
  }
  const SR = globalThis.SpeechRecognition || globalThis.webkitSpeechRecognition;
  if (!SR) throw Object.assign(new Error('no-support'), { code: 'no-support' });
  return new Promise((resolve, reject) => {
    const rec = new SR();
    webRec = rec;
    rec.lang = lang();
    rec.interimResults = true;
    rec.maxAlternatives = 1;
    rec.continuous = false;
    let finalText = '';
    rec.onresult = (e) => {
      let interim = '';
      for (let i = e.resultIndex; i < e.results.length; i++) {
        const tr = e.results[i][0].transcript;
        if (e.results[i].isFinal) finalText += tr;
        else interim += tr;
      }
      onPartial?.(finalText + interim);
    };
    rec.onerror = (e) => {
      webRec = null;
      reject(Object.assign(new Error(e.error || 'error'), { code: e.error }));
    };
    rec.onend = () => {
      webRec = null;
      resolve(finalText.trim());
    };
    try {
      rec.start();
    } catch (err) {
      reject(err);
    }
  });
}

export function stopDictation() {
  try {
    webRec?.stop();
  } catch {
    /* nada */
  }
}

export function voiceHelp(err) {
  const code = err?.code || err?.message;
  if (platform.isElectron || platform.isWindows) {
    return 'El dictado del navegador no está disponible aquí. Use el dictado de Windows: haga clic en el cuadro de comandos y presione la tecla Windows + H, luego hable.';
  }
  if (code === 'not-allowed' || code === 'service-not-allowed') return 'Permita el uso del micrófono para dictar.';
  if (code === 'no-speech') return 'No se escuchó nada. Intente de nuevo, más cerca del micrófono.';
  if (code === 'network') return 'El dictado necesita conexión a internet en este dispositivo.';
  return err?.message && err.message !== 'no-support' ? err.message : 'Este dispositivo no tiene reconocimiento de voz disponible. Escriba la orden.';
}
