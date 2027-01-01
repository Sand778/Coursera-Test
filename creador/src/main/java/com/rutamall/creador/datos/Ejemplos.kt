package com.rutamall.creador.datos

import com.rutamall.nucleo.datos.Comentario
import com.rutamall.nucleo.datos.Consultas
import com.rutamall.nucleo.datos.Mall
import com.rutamall.nucleo.datos.Precio
import com.rutamall.nucleo.datos.Promo
import com.rutamall.nucleo.datos.Resena
import kotlin.random.Random

/**
 * Contenido de muestra, siempre marcado como EJEMPLO, para ver la app llena antes de tener usuarios y alianzas. Se
 * borra al apagarlo.
 */
object Ejemplos {
    private val opiniones =
        mapOf(
            "comida" to
                listOf(
                    5 to "Rápido y bien servido. Fui a las 12 y ya había fila.",
                    4 to "Buen sabor, porciones medianas.",
                    3 to "Rico, pero las mesas estaban llenas.",
                ),
            "moda" to
                listOf(
                    5 to "Mucha variedad y buenas tallas.",
                    4 to "Buen surtido; los probadores son pocos.",
                    3 to "Hay que buscar con calma, pero salen cosas buenas.",
                ),
            "tecnologia" to
                listOf(
                    5 to "Me explicaron bien las diferencias entre modelos.",
                    4 to "Buen servicio y garantía clara.",
                ),
            "*" to
                listOf(
                    5 to "Me atendieron muy bien.",
                    4 to "Encontré lo que buscaba.",
                    3 to "Bien, aunque había que esperar.",
                ),
        )
    private val productos =
        mapOf(
            "comida" to listOf("Combo del día" to 850L, "Bebida" to 200L, "Postre" to 350L),
            "cafe" to listOf("Café americano" to 250L, "Capuchino" to 375L, "Dona" to 175L),
            "moda" to listOf("Camiseta" to 1495L, "Jeans" to 3495L, "Vestido" to 3995L),
            "calzado" to listOf("Zapatillas" to 5995L, "Sandalias" to 2495L),
            "tecnologia" to listOf("Audífonos" to 2995L, "Cargador USB-C" to 1495L),
            "entretenimiento" to listOf("Entrada adulto" to 550L, "Combo palomitas" to 795L),
            "*" to listOf("Producto popular" to 1299L, "Producto en oferta" to 899L),
        )
    private val ofertas =
        listOf(
            Triple("20 % en tu primera compra", "PORCENTAJE", 20L),
            Triple("2x1 de lunes a jueves", "DOS_POR_UNO", 0L),
            Triple("$5 menos en compras de $30", "MONTO", 500L),
            Triple("Postre gratis con tu combo", "REGALO", 0L),
            Triple("15 % por pagar con la app", "PORCENTAJE", 15L),
        )

    suspend fun cargar(q: Consultas, mall: Mall, t: Long) {
        val r = Random(mall.id.hashCode())
        val dia = 86_400_000L
        val elegidos =
            mall.locales
                .filter {
                    !it.kiosk &&
                        it.cat in
                            setOf(
                                "comida",
                                "cafe",
                                "moda",
                                "calzado",
                                "tecnologia",
                                "entretenimiento",
                                "deportes",
                                "belleza",
                            )
                }
                .shuffled(r)
                .take(36)
        q.guardaResenas(
            elegidos.flatMap { l ->
                (opiniones[l.cat] ?: opiniones["*"]!!).shuffled(r).take(1 + r.nextInt(3)).mapIndexed { i, (e, tx) ->
                    Resena(
                        "demo-${l.id}-$i",
                        l.id,
                        mall.id,
                        "demo$i",
                        "Visitante de ejemplo ${i + 1}",
                        e,
                        tx,
                        t - r.nextInt(1, 60) * dia,
                        demo = true,
                    )
                }
            }
        )
        q.guardaComentarios(
            elegidos.take(12).map { l ->
                Comentario(
                    "demo-c-${l.id}",
                    l.id,
                    mall.id,
                    null,
                    "demo9",
                    "Visitante de ejemplo",
                    "¿Aceptan tarjeta Clave?",
                    t - r.nextInt(1, 20) * dia,
                    demo = true,
                )
            }
        )
        q.guardaPrecios(
            elegidos.flatMap { l ->
                (productos[l.cat] ?: productos["*"]!!).mapIndexed { i, (n, c) ->
                    Precio(
                        "demo-p-${l.id}-$i",
                        l.id,
                        mall.id,
                        n,
                        c + r.nextInt(-3, 6) * 25,
                        "demo",
                        "Ejemplo",
                        t - r.nextInt(1, 40) * dia,
                        demo = true,
                    )
                }
            }
        )
        q.guardaPromos(
            elegidos.shuffled(r).take(8).mapIndexed { i, l ->
                val (ti, tp, v) = ofertas[i % ofertas.size]
                Promo(
                    "demo-o-${l.id}",
                    l.id,
                    mall.id,
                    ti,
                    "Promoción de muestra. Así se verá cuando ${l.name} publique la suya.",
                    tp,
                    v,
                    if (tp == "MONTO") 3000 else 0,
                    t - dia,
                    t + r.nextInt(3, 25) * dia,
                    true,
                    "demo",
                    demo = true,
                )
            }
        )
    }
}
