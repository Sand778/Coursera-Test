package app.calistenia.encasa;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Bitácora de la salida en curso. El servicio anota y la interfaz lee por posición, así que
 * si la pantalla estaba apagada o la interfaz se reinició, puede reconstruir todo desde cero.
 */
final class Registro {
    private static final List<String> lineas = new ArrayList<>();
    private static String config = "";
    static volatile Runnable alCambiar;

    private Registro() {}

    static synchronized void abre(String cfg) { lineas.clear(); config = cfg; }
    static synchronized void cierra() { lineas.clear(); config = ""; }
    static synchronized String config() { return config; }
    static synchronized boolean activo() { return !config.isEmpty(); }

    static void lugar(long t, double lat, double lng, double acc, Double alt, Double altAcc, Double vel) {
        anota(String.format(Locale.ROOT, "[\"g\",%d,%.7f,%.7f,%.1f,%s,%s,%s]", t, lat, lng, acc, n(alt), n(altAcc), n(vel)), true);
    }
    static void pasos(long t, int cuantos, boolean avisa) { anota("[\"p\"," + t + "," + cuantos + "]", avisa); }
    static void pausa(long t) { anota("[\"c\"," + t + "]", true); }
    static void sigue(long t) { anota("[\"r\"," + t + "]", true); }

    private static String n(Double x) { return x == null || x.isNaN() || x.isInfinite() ? "null" : String.format(Locale.ROOT, "%.2f", x); }

    private static void anota(String linea, boolean avisa) {
        synchronized (Registro.class) { if (config.isEmpty()) return; lineas.add(linea); }
        Runnable r = alCambiar;
        if (avisa && r != null) r.run();
    }

    static synchronized String lee(int desde) {
        StringBuilder s = new StringBuilder("[");
        // De a 4000 por lectura para no bloquear la interfaz al reconstruir una salida larga.
        for (int i = Math.max(0, desde), fin = Math.min(lineas.size(), i + 4000), a = i; i < fin; i++) { if (i > a) s.append(','); s.append(lineas.get(i)); }
        return s.append(']').toString();
    }
}
