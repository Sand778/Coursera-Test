package app.calistenia.encasa;

/** Cuenta pasos con el acelerómetro cuando el teléfono no trae sensor de pasos. Mismo método que js/recorrido.js. */
final class Podometro {
    private double g = Double.NaN, s = 0, pico = 2;
    private long t = 0, ult = 0, d = 0;
    private int cola = 0;
    private boolean sube = false;

    /** Devuelve cuántos pasos se confirmaron con esta lectura. */
    int lee(double x, double y, double z, long ms) {
        double m = Math.sqrt(x * x + y * y + z * z);
        if (Double.isNaN(g)) { g = m; t = ms; return 0; }
        double dt = Math.min(0.2, Math.max(0.001, (ms - t) / 1000.0)); t = ms;
        g += (m - g) * Math.min(1, dt / 0.9);
        s += (m - g - s) * Math.min(1, dt / 0.055);
        pico = Math.max(1.4, pico * (1 - dt * 0.35));
        pico = Math.max(pico, Math.min(12, s));
        double u = Math.max(0.75, pico * 0.42);
        if (!sube && s > u) {
            sube = true;
            long e = ms - ult;
            if (e < 240) return 0;
            boolean regular = e < 1500 && (d == 0 || Math.abs(e - d) < d * 0.5);
            cola = regular ? cola + 1 : e < 1500 ? Math.min(cola, 2) : 1;
            d = e < 1500 ? e : 0;
            ult = ms;
            return cola == 5 ? 5 : cola > 5 ? 1 : 0;
        }
        if (s < u * 0.35) sube = false;
        return 0;
    }
}
