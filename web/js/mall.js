// El mapa de un mall, tal como viene en data/v1, y las ayudas que comparten la búsqueda, las rutas y el plano.

/** Minúsculas, sin acentos ni signos: «Leños & Carbón» → «lenos carbon». Igual que en la app. */
export const normalizado = (s) =>
  s.normalize("NFD").replace(/\p{M}+/gu, "").toLowerCase()
    .replace(/['’`´.]/g, "").replace(/[^a-z0-9]+/g, " ").trim();

/** [título, color, palabras con las que también se busca] */
export const CATEGORIAS = {
  comida: ["Restaurantes", "#F25F5C", "comida restaurante almuerzo cena hamburguesa pizza pollo sushi food"],
  cafe: ["Café y postres", "#B9783F", "cafe postre helado dulce panaderia chocolate donas"],
  moda: ["Ropa", "#E84A8A", "ropa moda camisa vestido pantalon jeans boutique"],
  calzado: ["Zapatos", "#EF7F2D", "zapatos calzado zapatillas tenis botas maletas"],
  deportes: ["Deportes", "#2FAE66", "deporte gimnasio gym ejercicio futbol"],
  tecnologia: ["Tecnología", "#3B82F6", "celular telefono computadora tecnologia electronica audifonos"],
  belleza: ["Belleza", "#B65CE0", "belleza perfume maquillaje salon unas spa cosmeticos"],
  joyeria: ["Joyería", "#D9A400", "joyeria reloj anillo oro plata"],
  accesorios: ["Accesorios y ópticas", "#E2A21B", "accesorios lentes optica bolsos carteras"],
  departamentos: ["Tiendas por departamento", "#6366E8", "departamentos almacen variedades"],
  hogar: ["Hogar y ferretería", "#7FB800", "hogar ferreteria herramientas muebles decoracion cocina construccion"],
  supermercado: ["Supermercado", "#10A37F", "supermercado mercado viveres abarrotes"],
  ninos: ["Niños y juguetes", "#FF6B6B", "ninos juguetes bebe infantil"],
  entretenimiento: ["Diversión y cine", "#8B5CF6", "cine diversion juegos boliche entretenimiento peliculas"],
  salud: ["Salud", "#14B8A6", "salud farmacia clinica dentista medico vitaminas"],
  bancos: ["Bancos y dinero", "#64748B", "banco cajero dinero atm remesas"],
  servicios: ["Servicios", "#7A8CA5", "servicios viajes hotel tintoreria"],
  regalos: ["Regalos y libros", "#F472A0", "regalos libros libreria flores fiesta tarjetas"],
  automotriz: ["Autos", "#6B7280", "auto carro motos lavado"],
  mascotas: ["Mascotas", "#65B741", "mascotas perro gato veterinaria"],
};

export const SERVICIOS = {
  wc: ["Baños", "#2563EB"],
  atm: ["Cajeros", "#14804A"],
  elevator: ["Elevadores", "#6D28D9"],
  escalator: ["Escaleras eléctricas", "#B4460A"],
  stairs: ["Escaleras", "#7A4B12"],
  exit: ["Entradas", "#0F766E"],
  info: ["Información", "#1D4ED8"],
  chapel: ["Capilla", "#7A4B12"],
};

export class Mall {
  constructor(datos) {
    Object.assign(this, datos);
    for (const l of this.stores) {
      l.alt ??= [];
      l.unit ??= "";
      l.zone ??= "";
      l.conf ??= 1;
      if (!(l.cat in CATEGORIAS)) l.cat = "servicios";
    }
    this.porId = new Map(this.stores.map((l) => [l.id, l]));
    this.puntoPorId = new Map(this.pois.map((p) => [p.id, p]));
  }

  nombrePiso(id) {
    return this.floors.find((f) => f.id === id)?.name ?? `Piso ${id}`;
  }
}

/** Un extremo de la ruta. Una tienda ancla puede tener entrada en varios pisos: por eso `nodos` es una lista. */
export const lugarDeLocal = (l) => ({
  nombre: l.name, nodos: [l.node, ...l.alt.map((a) => a.node)], x: l.x, y: l.y, piso: l.floor, localId: l.id,
});

export const lugarDePunto = (p) => ({ nombre: p.name, nodos: [p.node], x: p.x, y: p.y, piso: p.floor, localId: null });
