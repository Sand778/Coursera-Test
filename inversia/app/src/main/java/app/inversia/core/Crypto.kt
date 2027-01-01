package app.inversia.core

import java.math.BigDecimal
import java.math.RoundingMode

/** La bolsa y las criptomonedas viven en cuentas distintas, con su propio efectivo. */
enum class Market {
    BOLSA, CRIPTO;

    companion object {
        /** Las monedas se nombran siempre como par, «BTC/USD»: así SOL nunca se confunde con una acción. */
        fun of(symbol: String): Market = if (symbol.endsWith(Crypto.SUFFIX)) CRIPTO else BOLSA
    }
}

/** Solo monedas grandes y antiguas: una lista corta también protege de las monedas creadas para estafar. */
object Crypto {
    const val SUFFIX = "/USD"

    private fun coin(code: String, name: String, what: String) = Instrument(code + SUFFIX, name, Kind.CRIPTO, what)

    val theme = Theme(
        ThemeId.CRYPTO, "Criptomonedas", "Bitcoin, Ethereum y otras: muy volátiles",
        "Son dinero digital que no controla ningún banco. Algunas personas guardan una parte muy pequeña de sus ahorros aquí.",
        "Pueden perder más de la mitad de su valor en meses, y ya pasó varias veces. No dan intereses ni ganancias propias: " +
            "solo valen lo que otra persona quiera pagar.",
        listOf(
            coin("BTC", "Bitcoin", "La primera y la más negociada; nunca habrá más de 21 millones"),
            coin("ETH", "Ethereum", "La red donde funcionan muchas otras monedas y contratos digitales"),
            coin("SOL", "Solana", "Red rápida y barata; ha tenido apagones"),
            coin("XRP", "XRP", "Pensada para enviar dinero entre países"),
            coin("ADA", "Cardano", "Red de contratos que avanza despacio"),
            coin("LTC", "Litecoin", "Copia temprana de Bitcoin, más rápida"),
            coin("LINK", "Chainlink", "Lleva datos del mundo real a otras redes"),
            coin("DOT", "Polkadot", "Conecta varias redes entre sí"),
        ),
    )

    val symbols: List<String> = theme.instruments.map { it.symbol }
    fun instrument(symbol: String): Instrument? = theme.instruments.firstOrNull { it.symbol == symbol }
    fun code(symbol: String): String = symbol.removeSuffix(SUFFIX)
    fun symbol(code: String): String = code + SUFFIX

    /** Por nombre o por código: «bit» y «btc» encuentran Bitcoin. */
    fun search(text: String): List<Instrument> = text.trim().let { q ->
        if (q.length < 2) emptyList() else theme.instruments.filter { it.name.contains(q, ignoreCase = true) || code(it.symbol).startsWith(q, ignoreCase = true) }
    }
}

data class CryptoContext(
    val positions: List<Position>,
    val cash: BigDecimal,
    /** Todo el dinero de la persona: bolsa, cripto y efectivo de las dos cuentas. */
    val wealth: BigDecimal,
    val budget: BigDecimal,
    val profile: RiskProfile,
    val tradable: Set<String>,
)

/**
 * Reglas fijas para cripto: la IA no elige monedas. Solo Bitcoin y Ethereum, con un tope
 * pequeño sobre todo el dinero de la persona y nunca más de una quinta parte de cada revisión.
 */
object CryptoPlanner {
    /** Por debajo de esto el mínimo de Kraken y la comisión se comen la compra. */
    val MIN_PROPOSAL: BigDecimal = BigDecimal("10")
    private val BUDGET_SHARE = BigDecimal("0.20")
    private val MIX = linkedMapOf("BTC/USD" to 0.7, "ETH/USD" to 0.3)

    /** Aunque el perfil no compre cripto, tener hasta este porcentaje no merece un aviso de venta. */
    private const val TOLERATED = 0.02

    fun cap(profile: RiskProfile): Double = when (profile) {
        RiskProfile.TRANQUILO -> 0.0
        RiskProfile.EQUILIBRADO -> 0.02
        RiskProfile.ATREVIDO -> 0.05
    }

    fun plan(ctx: CryptoContext): List<Draft> {
        if (ctx.wealth.signum() <= 0) return emptyList()
        val held = ctx.positions.sumOf { it.marketValue }
        val share = held.toDouble() / ctx.wealth.toDouble()
        return trim(ctx, held, share) ?: buy(ctx, held, share)
    }

    private fun buy(ctx: CryptoContext, held: BigDecimal, share: Double): List<Draft> {
        val cap = cap(ctx.profile)
        val amount = (ctx.wealth * BigDecimal.valueOf(cap) - held).min(ctx.cash).min(ctx.budget * BUDGET_SHARE).setScale(2, RoundingMode.DOWN)
        if (amount < MIN_PROPOSAL) return emptyList()
        val after = (held + amount).toDouble()
        val coin = MIX.entries.filter { it.key in ctx.tradable }.maxByOrNull { (symbol, weight) ->
            after * weight - (ctx.positions.firstOrNull { it.symbol == symbol }?.marketValue?.toDouble() ?: 0.0)
        }?.key ?: return emptyList()
        return listOf(
            Draft(
                coin, Side.COMPRAR, amount,
                reason = "Tu perfil deja hasta ${percent(cap)} % de todo tu dinero en cripto y hoy tienes ${percent(share)} %. " +
                    "Es una apuesta pequeña a propósito: si sale mal, casi no afecta tu plan.",
                risks = listOf(Crypto.theme.whatCanGoWrong),
            ),
        )
    }

    /** null si no hay nada que recortar. */
    private fun trim(ctx: CryptoContext, held: BigDecimal, share: Double): List<Draft>? {
        val limit = maxOf(cap(ctx.profile), TOLERATED)
        if (share <= limit * 2) return null
        val biggest = ctx.positions.filter { it.symbol in ctx.tradable }.maxByOrNull { it.marketValue } ?: return null
        val amount = (held - ctx.wealth * BigDecimal.valueOf(limit)).min(biggest.marketValue).setScale(2, RoundingMode.DOWN)
        if (amount < MIN_PROPOSAL) return null
        return listOf(
            Draft(
                biggest.symbol, Side.VENDER, amount,
                reason = "Las criptomonedas ya son ${percent(share)} % de todo tu dinero; para tu perfil, más de ${percent(limit)} % es mucho. " +
                    "Vender una parte te protege si caen de golpe.",
                risks = listOf("Si siguen subiendo, ganarás menos con ellas."),
            ),
        )
    }

    private fun percent(x: Double) = BigDecimal.valueOf(x * 100).setScale(1, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
}
