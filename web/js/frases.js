// Las frases de una ruta, iguales a las de la app (Indicaciones.kt).
import { Giro } from "./rutas.js";

export const distancia = (m) => (m < 20 ? `${m} m` : `${Math.round(m / 5) * 5} m`);

function conArticulo(n) {
  if (n.startsWith("Terrazas")) return "las terrazas";
  return ["Plaza", "Entrada", "Salida"].some((p) => n.startsWith(p)) ? `la ${n}` : `el ${n}`;
}

export class Frases {
  constructor(mall, ruta) {
    this.mall = mall;
    this.ruta = ruta;
  }

  #nuevo(p) {
    return this.mall.nombrePiso(p.pisoNuevo ?? p.piso);
  }

  /** Solo la maniobra: la distancia va aparte. */
  corta(p) {
    const { origen, destino, lado } = this.ruta;
    const escaleras = p.medio === "ESCALERA_FIJA" ? "las escaleras" : "las escaleras eléctricas";
    switch (p.giro) {
      case Giro.SALIDA:
        if (p.metros < 2) return "Ya estás muy cerca";
        return origen.nombre.startsWith("Entrada") ? "Entra" : "Sigue recto";
      case Giro.RECTO: return "Sigue recto";
      case Giro.DERECHA:
        return p.deEspaldas ? `Con ${origen.nombre} a tu espalda, ve a la derecha` : "Gira a la derecha";
      case Giro.IZQUIERDA:
        return p.deEspaldas ? `Con ${origen.nombre} a tu espalda, ve a la izquierda` : "Gira a la izquierda";
      case Giro.LEVE_DERECHA: return "Mantente a la derecha";
      case Giro.LEVE_IZQUIERDA: return "Mantente a la izquierda";
      case Giro.VUELTA: return "Da la vuelta";
      case Giro.ELEVADOR: return `Toma el elevador hasta ${this.#nuevo(p)}`;
      case Giro.ESCALERA_SUBE: return `Sube ${escaleras} a ${this.#nuevo(p)}`;
      case Giro.ESCALERA_BAJA: return `Baja ${escaleras} a ${this.#nuevo(p)}`;
      default: {
        const de = lado === Giro.IZQUIERDA ? ", a tu izquierda" : lado === Giro.DERECHA ? ", a tu derecha" : "";
        return `Llegaste a ${destino.nombre}${de}`;
      }
    }
  }

  completa(p) {
    if (p.medio || p.giro === Giro.LLEGADA || p.metros < 2) return this.corta(p);
    const por = p.pasillo ? ` por ${conArticulo(p.pasillo)}` : "";
    return `${this.corta(p)} y camina ${distancia(p.metros)}${por}`;
  }

  detalle(p) {
    if (p.medio) return `Confirma cuando estés en ${this.#nuevo(p)}`;
    if (p.giro === Giro.LLEGADA) return this.mall.nombrePiso(p.piso);
    return p.referencia ? `Pasarás por ${p.referencia}` : "";
  }
}
