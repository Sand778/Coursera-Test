package app.inversia.core

import java.math.BigDecimal
import java.math.RoundingMode

/** Reparto objetivo y topes de cada perfil, como fracción de lo que quedará invertido. */
data class Targets(
    val core: Double,
    val bonds: Double,
    val satellites: Double,
    val maxPerTheme: Double,
    val maxPerCompany: Double,
)

/** Propuesta sin estadísticas ni validar: lo que sale de las reglas o de la IA. */
data class Draft(
    val symbol: String,
    val side: Side,
    val amount: BigDecimal,
    val reason: String,
    val risks: List<String>,
)

data class PlanContext(
    val positions: List<Position>,
    val cash: BigDecimal,
    /** Lo máximo que la persona quiere invertir en esta revisión. */
    val budget: BigDecimal,
    val profile: RiskProfile,
    val themes: Set<ThemeId>,
    /** Símbolos que el bróker confirmó que se pueden negociar. */
    val tradable: Set<String>,
) {
    val spendable: BigDecimal = budget.min(cash).max(BigDecimal.ZERO)
    val invested: BigDecimal = positions.sumOf { it.marketValue }
    /** Tamaño de la cartera si se invierte todo el presupuesto; base de todos los topes. */
    val base: BigDecimal = invested + spendable

    fun held(symbol: String): BigDecimal =
        positions.firstOrNull { it.symbol == symbol }?.marketValue ?: BigDecimal.ZERO

    fun heldIn(predicate: (String) -> Boolean): BigDecimal =
        positions.filter { predicate(it.symbol) }.sumOf { it.marketValue }
}

object Planner {
    /** Por debajo de esto una propuesta es ruido. El mínimo del bróker es $1. */
    val MIN_PROPOSAL: BigDecimal = BigDecimal("5")

    /** Una posición se propone recortar solo cuando supera su tope por la mitad. */
    private const val TRIM_TRIGGER = 1.5
    private const val TRIM_FLOOR = 0.05

    fun targets(profile: RiskProfile): Targets = when (profile) {
        RiskProfile.TRANQUILO -> Targets(0.60, 0.30, 0.10, maxPerTheme = 0.10, maxPerCompany = 0.0)
        RiskProfile.EQUILIBRADO -> Targets(0.70, 0.10, 0.20, maxPerTheme = 0.10, maxPerCompany = 0.05)
        RiskProfile.ATREVIDO -> Targets(0.65, 0.0, 0.35, maxPerTheme = 0.15, maxPerCompany = 0.08)
    }

    private fun isCompany(symbol: String) = Catalog.instrument(symbol)?.kind != Kind.FONDO
    private fun isSatellite(symbol: String) = Catalog.themeOf(symbol)?.isSatellite ?: true

    /**
     * Plan sin IA: reparte el presupuesto hacia lo que más lejos está de su objetivo.
     * Usa solo fondos, nunca empresas sueltas.
     */
    fun ruleBased(ctx: PlanContext): List<Draft> {
        val t = targets(ctx.profile)
        val sells = trims(ctx, t)
        if (ctx.spendable < MIN_PROPOSAL) return sells

        val chosen = Catalog.themes.filter { it.isSatellite && it.id in ctx.themes }
        val perTheme = if (chosen.isEmpty()) 0.0 else minOf(t.satellites / chosen.size, t.maxPerTheme)
        // Lo que los temas no usan vuelve a la base amplia, no se queda sin destino.
        val coreWeight = t.core + (t.satellites - perTheme * chosen.size)

        val goals = buildList {
            add(Catalog.theme(ThemeId.CORE) to coreWeight)
            if (t.bonds > 0) add(Catalog.theme(ThemeId.BONDS) to t.bonds)
            chosen.forEach { add(it to perTheme) }
        }
        val gaps = goals.mapNotNull { (theme, weight) ->
            val instrument = theme.instruments.firstOrNull { it.kind == Kind.FONDO && it.symbol in ctx.tradable }
                ?: return@mapNotNull null
            val current = ctx.heldIn { Catalog.themeOf(it)?.id == theme.id }
            val gap = ctx.base * BigDecimal.valueOf(weight) - current
            if (gap.signum() > 0) Triple(theme, instrument, gap) else null
        }
        val kept = dropTooSmall(gaps, ctx.spendable)
        val totalGap = kept.sumOf { it.third }
        if (totalGap.signum() <= 0) return sells

        val buys = kept.map { (theme, instrument, gap) ->
            val amount = ctx.spendable.multiply(gap).divide(totalGap, 2, RoundingMode.DOWN)
            val weight = goals.first { it.first.id == theme.id }.second
            Draft(
                instrument.symbol, Side.COMPRAR, amount,
                reason = ruleReason(theme, weight),
                risks = listOf(theme.whatCanGoWrong),
            )
        }
        return sells + spareToCore(ctx, buys)
    }

    /** Lo que los topes recortan de los temas va a la base amplia: el presupuesto no se queda a medias. */
    private fun spareToCore(ctx: PlanContext, buys: List<Draft>): List<Draft> {
        val allowed = enforce(ctx, buys)
        val spare = ctx.spendable - allowed.sumOf { it.amount }
        if (spare < MIN_PROPOSAL) return allowed
        val core = Catalog.theme(ThemeId.CORE)
        val fund = core.instruments.firstOrNull { it.symbol in ctx.tradable } ?: return allowed
        val current = allowed.firstOrNull { it.symbol == fund.symbol }
            ?: Draft(
                fund.symbol, Side.COMPRAR, BigDecimal.ZERO,
                reason = "Tus temas ya llegaron a su tope, así que el resto va a la base de tu plan. ${core.why}",
                risks = listOf(core.whatCanGoWrong),
            )
        return listOf(current.copy(amount = current.amount + spare)) + (allowed - current)
    }

    /** Quita de menor a mayor los destinos que recibirían menos del mínimo. */
    private fun <T> dropTooSmall(gaps: List<Triple<Theme, T, BigDecimal>>, spendable: BigDecimal): List<Triple<Theme, T, BigDecimal>> {
        var current = gaps.sortedByDescending { it.third }
        while (current.size > 1) {
            val total = current.sumOf { it.third }
            val smallest = spendable.multiply(current.last().third).divide(total, 2, RoundingMode.DOWN)
            if (smallest >= MIN_PROPOSAL) break
            current = current.dropLast(1)
        }
        return current
    }

    private fun ruleReason(theme: Theme, weight: Double): String {
        val pct = Math.round(weight * 100)
        return when (theme.id) {
            ThemeId.CORE -> "Tu meta es tener $pct % aquí y todavía te falta. ${theme.why}"
            ThemeId.BONDS -> "Tu perfil reserva $pct % para frenar las caídas y todavía te falta. ${theme.why}"
            else -> "Elegiste este tema y tu plan le da hasta $pct %. ${theme.why}"
        }
    }

    private fun trims(ctx: PlanContext, t: Targets): List<Draft> = ctx.positions.mapNotNull { p ->
        if (!isSatellite(p.symbol) || ctx.base.signum() <= 0) return@mapNotNull null
        val cap = maxOf(if (isCompany(p.symbol)) t.maxPerCompany else t.maxPerTheme, TRIM_FLOOR)
        val weight = p.marketValue.toDouble() / ctx.base.toDouble()
        if (weight <= cap * TRIM_TRIGGER) return@mapNotNull null
        val excess = (p.marketValue - ctx.base * BigDecimal.valueOf(cap)).setScale(2, RoundingMode.DOWN)
        if (excess < MIN_PROPOSAL) return@mapNotNull null
        Draft(
            p.symbol, Side.VENDER, excess,
            reason = "Ya pesa ${Math.round(weight * 100)} % de lo que tienes invertido y el tope de tu plan es " +
                "${Math.round(cap * 100)} %. Vender una parte evita depender de una sola apuesta.",
            risks = listOf(
                "Si sigue subiendo, ganarás menos con ella.",
                "Vender con ganancia puede generar impuestos en tu país.",
            ),
        )
    }

    /**
     * Última barrera antes de mostrar algo a la persona. Aplica igual a las reglas y a la IA:
     * lo que diga el modelo nunca puede pasar por encima de estos topes.
     */
    fun enforce(ctx: PlanContext, drafts: List<Draft>): List<Draft> {
        val t = targets(ctx.profile)
        val base = ctx.base
        fun cap(weight: Double) = base * BigDecimal.valueOf(weight)

        val seen = mutableSetOf<String>()
        val bought = mutableMapOf<String, BigDecimal>()
        var left = ctx.spendable

        return drafts.mapNotNull { d ->
            if (d.symbol !in ctx.tradable || !seen.add(d.symbol)) return@mapNotNull null
            val amount = when (d.side) {
                Side.VENDER -> d.amount.min(ctx.held(d.symbol))

                Side.COMPRAR -> {
                    val theme = Catalog.themeOf(d.symbol) ?: return@mapNotNull null
                    fun after(predicate: (String) -> Boolean) =
                        ctx.heldIn(predicate) + bought.filterKeys(predicate).values.sumOf { it }

                    var room = left
                    if (theme.isSatellite) {
                        room = room.min(cap(t.satellites) - after(::isSatellite))
                        room = room.min(cap(t.maxPerTheme) - after { Catalog.themeOf(it)?.id == theme.id })
                        if (isCompany(d.symbol)) room = room.min(cap(t.maxPerCompany) - after { it == d.symbol })
                    }
                    d.amount.min(room)
                }
            }.setScale(2, RoundingMode.DOWN)

            if (amount < MIN_PROPOSAL) {
                // Una venta pequeña solo tiene sentido si cierra la posición completa.
                if (d.side == Side.COMPRAR || amount.signum() <= 0 || amount < ctx.held(d.symbol).setScale(2, RoundingMode.DOWN)) {
                    return@mapNotNull null
                }
            }
            if (d.side == Side.COMPRAR) {
                left -= amount
                bought.merge(d.symbol, amount, BigDecimal::add)
            }
            d.copy(amount = amount)
        }
    }
}
