package app.calistenia.encasa;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

public class MedicionTest {
    @After public void limpia() { Registro.cierra(); Registro.alCambiar = null; }

    /** La misma señal se prueba en pruebas/recorrido.test.js: ambos contadores deben coincidir. */
    @Test public void podometroIgualQueEnJavaScript() throws Exception {
        List<String> l = Files.readAllLines(Path.of("../../pruebas/marcha.csv"));
        Podometro p = new Podometro(); int n = 0;
        for (String f : l.subList(1, l.size())) { String[] c = f.split(","); n += p.lee(Double.parseDouble(c[1]), Double.parseDouble(c[2]), Double.parseDouble(c[3]), Long.parseLong(c[0])); }
        assertEquals(Integer.parseInt(l.get(0)), n);
    }

    @Test public void bitacoraEsJsonValidoEnCualquierIdioma() {
        Locale antes = Locale.getDefault();
        try {
            Locale.setDefault(new Locale("es", "ES")); // usa coma decimal
            Registro.abre("{}");
            Registro.lugar(1000, 8.98, -79.52, 5.25, 12.5, null, Double.NaN); Registro.pasos(1100, 1, true); Registro.pausa(1200); Registro.sigue(1300);
            assertEquals("[[\"g\",1000,8.9800000,-79.5200000,5.3,12.50,null,null],[\"p\",1100,1],[\"c\",1200],[\"r\",1300]]", Registro.lee(0));
            assertEquals("[[\"r\",1300]]", Registro.lee(3)); assertEquals("[]", Registro.lee(4)); assertEquals("[]", Registro.lee(99));
        } finally { Locale.setDefault(antes); }
    }

    @Test public void soloAnotaDuranteUnaSalidaYAvisa() {
        int[] avisos = {0}; Registro.alCambiar = () -> avisos[0]++;
        Registro.pasos(1, 1, true); assertFalse(Registro.activo()); assertEquals("[]", Registro.lee(0)); assertEquals(0, avisos[0]);
        Registro.abre("{\"act\":\"correr\"}"); assertTrue(Registro.activo()); Registro.pasos(1, 1, false); assertEquals(0, avisos[0]); Registro.pasos(2, 1, true); assertEquals(1, avisos[0]);
        Registro.cierra(); assertFalse(Registro.activo()); assertEquals("[]", Registro.lee(0));
    }

    @Test public void lecturaPorPartes() {
        Registro.abre("{}"); for (int i = 0; i < 9001; i++) Registro.pausa(i);
        int n = 0, vueltas = 0; for (String s; !(s = Registro.lee(n)).equals("[]"); vueltas++) n += s.split("],").length;
        assertEquals(9001, n); assertEquals(3, vueltas);
    }
}
