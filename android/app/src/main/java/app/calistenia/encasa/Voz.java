package app.calistenia.encasa;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import java.util.Locale;

/** Voz del teléfono en español. Baja el volumen de la música mientras habla. */
final class Voz {
    private final TextToSpeech tts;
    private final AudioManager audio;
    private final AudioFocusRequest foco;
    private boolean lista;
    private String pendiente;
    private int n;

    Voz(Context c) {
        audio = c.getSystemService(AudioManager.class);
        AudioAttributes a = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
        foco = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(a).build();
        tts = new TextToSpeech(c.getApplicationContext(), e -> prepara(e, a));
    }

    private synchronized void prepara(int estado, AudioAttributes a) {
        if (estado != TextToSpeech.SUCCESS) return;
        Locale mio = Locale.getDefault();
        for (Locale l : new Locale[]{"es".equals(mio.getLanguage()) ? mio : new Locale("es", "US"), new Locale("es", "ES"), new Locale("es")}) if (tts.setLanguage(l) >= TextToSpeech.LANG_AVAILABLE) { lista = true; break; }
        if (!lista) return;
        tts.setAudioAttributes(a);
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String id) {}
            @Override public void onDone(String id) { suelta(id); }
            @SuppressWarnings("deprecation") @Override public void onError(String id) { suelta(id); }
            @Override public void onStop(String id, boolean interrumpida) { suelta(id); }
        });
        if (pendiente != null) { String t = pendiente; pendiente = null; di(t); }
    }
    private synchronized void suelta(String id) { if (id.equals(String.valueOf(n))) audio.abandonAudioFocusRequest(foco); }

    synchronized void di(String t) {
        if (!lista) { pendiente = t; return; }
        audio.requestAudioFocus(foco);
        tts.speak(t, TextToSpeech.QUEUE_FLUSH, null, String.valueOf(++n));
    }
    synchronized void calla() { pendiente = null; if (lista) tts.stop(); }
    void cierra() { tts.shutdown(); audio.abandonAudioFocusRequest(foco); }
}
