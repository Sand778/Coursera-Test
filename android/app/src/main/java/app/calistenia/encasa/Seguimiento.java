package app.calistenia.encasa;

import android.Manifest;
import android.annotation.SuppressLint;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.IBinder;
import android.os.PowerManager;
import android.os.SystemClock;

import org.json.JSONObject;

/** Servicio en primer plano: sigue midiendo con la pantalla bloqueada. Solo existe durante una salida. */
public final class Seguimiento extends Service implements LocationListener, SensorEventListener {
    static final String PAUSA = "pausa", SIGUE = "sigue", TERMINA = "termina";
    private static final String CANAL = "salida";
    private static final int AVISO = 1;
    static volatile Seguimiento vivo;

    private LocationManager lugares;
    private SensorManager sensores;
    private PowerManager.WakeLock despierto;
    private Podometro podometro;
    private String titulo = "Salida", texto = "Buscando señal GPS";
    private boolean enPausa;
    private double presion = Double.NaN, base = Double.NaN;
    private long ultimoAviso;

    static boolean tiene(Context c, String permiso) { return c.checkSelfPermission(permiso) == PackageManager.PERMISSION_GRANTED; }
    static boolean puedeContar(Context c) { return Build.VERSION.SDK_INT < 29 || tiene(c, Manifest.permission.ACTIVITY_RECOGNITION); }

    @Override public IBinder onBind(Intent i) { return null; }

    @SuppressLint("MissingPermission") // se comprueba en «preciso»
    @Override public int onStartCommand(Intent i, int banderas, int id) {
        String accion = i == null ? null : i.getAction();
        if (PAUSA.equals(accion) || SIGUE.equals(accion)) { if (vivo != null) cambia(PAUSA.equals(accion)); return START_NOT_STICKY; }
        suelta();
        if (TERMINA.equals(accion)) { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(id); return START_NOT_STICKY; }
        boolean gps = true, pasos = false; enPausa = false; texto = "Buscando señal GPS";
        try { JSONObject c = new JSONObject(Registro.config()); titulo = c.optString("nombre", titulo); gps = c.optBoolean("gps", true); pasos = c.optBoolean("pasos"); } catch (Exception e) { /* valores por defecto */ }
        if (!gps) texto = "Contando pasos";
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel canal = new NotificationChannel(CANAL, "Salida en curso", NotificationManager.IMPORTANCE_LOW);
        canal.setDescription("Se muestra mientras medimos un recorrido"); canal.setShowBadge(false); nm.createNotificationChannel(canal);
        boolean preciso = tiene(this, Manifest.permission.ACCESS_FINE_LOCATION);
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(AVISO, aviso(), gps ? ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION : ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH);
            else if (Build.VERSION.SDK_INT >= 29 && gps) startForeground(AVISO, aviso(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION);
            else startForeground(AVISO, aviso());
        } catch (RuntimeException e) { Registro.cierra(); stopSelf(id); Runnable r = Registro.alCambiar; if (r != null) r.run(); return START_NOT_STICKY; }
        // Terminaron la salida antes de que el servicio alcanzara a arrancar.
        if (!Registro.activo()) { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf(id); return START_NOT_STICKY; }
        vivo = this;
        despierto = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "calistenia:salida");
        despierto.acquire(16 * 3600 * 1000L);
        sensores = getSystemService(SensorManager.class);
        if (gps && preciso) {
            lugares = getSystemService(LocationManager.class);
            if (lugares.getAllProviders().contains(LocationManager.GPS_PROVIDER)) lugares.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this);
            escucha(Sensor.TYPE_PRESSURE, SensorManager.SENSOR_DELAY_NORMAL);
        }
        if (pasos && puedeContar(this) && !escucha(Sensor.TYPE_STEP_DETECTOR, SensorManager.SENSOR_DELAY_NORMAL)) { podometro = new Podometro(); escucha(Sensor.TYPE_ACCELEROMETER, SensorManager.SENSOR_DELAY_GAME); }
        return START_NOT_STICKY;
    }

    private boolean escucha(int tipo, int ritmo) {
        Sensor s = sensores.getDefaultSensor(tipo);
        return s != null && sensores.registerListener(this, s, ritmo, 0);
    }

    // La hora se calcula con el reloj de arranque para que GPS y pasos compartan escala.
    private static long hora(long nanosArranque) {
        long ahora = System.currentTimeMillis(), hace = (SystemClock.elapsedRealtimeNanos() - nanosArranque) / 1_000_000;
        return hace < 0 || hace > 20_000 ? ahora : ahora - hace;
    }

    @Override public void onLocationChanged(Location l) {
        Double alt = null, altAcc = null;
        if (l.hasAltitude()) { alt = l.getAltitude(); altAcc = l.hasVerticalAccuracy() ? (double) l.getVerticalAccuracyMeters() : null; }
        if (Build.VERSION.SDK_INT >= 34 && l.hasMslAltitude()) alt = l.getMslAltitudeMeters();
        // El barómetro distingue subidas de pocos metros, algo que el GPS no logra. El GPS solo fija el punto de partida.
        if (!Double.isNaN(presion)) {
            double b = SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, (float) presion);
            if (Double.isNaN(base)) base = alt == null ? 0 : alt - b;
            alt = b + base; altAcc = 2.0;
        }
        Registro.lugar(hora(l.getElapsedRealtimeNanos()), l.getLatitude(), l.getLongitude(), l.hasAccuracy() ? l.getAccuracy() : 50, alt, altAcc, l.hasSpeed() ? (double) l.getSpeed() : null);
    }
    @Override public void onProviderDisabled(String p) {}
    @Override public void onProviderEnabled(String p) {}
    @SuppressWarnings("deprecation") @Override public void onStatusChanged(String p, int e, Bundle b) {}

    @Override public void onSensorChanged(SensorEvent e) {
        int tipo = e.sensor.getType();
        if (tipo == Sensor.TYPE_PRESSURE) { presion = Double.isNaN(presion) ? e.values[0] : presion + (e.values[0] - presion) * 0.15; return; }
        long t = hora(e.timestamp);
        int n = tipo == Sensor.TYPE_STEP_DETECTOR ? 1 : podometro == null ? 0 : podometro.lee(e.values[0], e.values[1], e.values[2], t);
        if (n == 0) return;
        boolean avisa = SystemClock.elapsedRealtime() - ultimoAviso > 900; if (avisa) ultimoAviso = SystemClock.elapsedRealtime();
        Registro.pasos(t, n, avisa);
    }
    @Override public void onAccuracyChanged(Sensor s, int a) {}

    void cambia(boolean pausa) {
        if (pausa == enPausa) return;
        enPausa = pausa; long t = System.currentTimeMillis();
        if (pausa) Registro.pausa(t); else Registro.sigue(t);
        pinta();
    }
    void escribe(String t) { if (!t.equals(texto)) { texto = t; pinta(); } }
    private void pinta() { getSystemService(NotificationManager.class).notify(AVISO, aviso()); }

    private Notification aviso() {
        int f = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent abre = PendingIntent.getActivity(this, 0, new Intent(this, Principal.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP), f);
        PendingIntent boton = PendingIntent.getService(this, 1, new Intent(this, Seguimiento.class).setAction(enPausa ? SIGUE : PAUSA), f);
        Notification.Builder b = new Notification.Builder(this, CANAL).setSmallIcon(R.drawable.aviso).setColor(getColor(R.color.azul)).setContentTitle(enPausa ? titulo + ", en pausa" : titulo).setContentText(texto)
            .setContentIntent(abre).setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false).setVisibility(Notification.VISIBILITY_PUBLIC).setCategory(Notification.CATEGORY_SERVICE)
            .addAction(new Notification.Action.Builder(null, enPausa ? "Seguir" : "Pausar", boton).build());
        if (Build.VERSION.SDK_INT >= 31) b.setForegroundServiceBehavior(Notification.FOREGROUND_SERVICE_IMMEDIATE);
        return b.build();
    }

    /** Deja de medir. Se puede volver a arrancar en el mismo servicio. */
    private void suelta() {
        if (lugares != null) lugares.removeUpdates(this);
        if (sensores != null) sensores.unregisterListener(this);
        if (despierto != null && despierto.isHeld()) despierto.release();
        lugares = null; despierto = null; podometro = null; presion = base = Double.NaN;
        if (vivo == this) vivo = null;
    }
    @Override public void onDestroy() { suelta(); super.onDestroy(); }
}
