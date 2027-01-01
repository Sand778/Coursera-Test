package app.inversia.core

enum class Kind { FONDO, EMPRESA, CRIPTO }

data class Instrument(
    val symbol: String,
    val name: String,
    val kind: Kind,
    val what: String,
)

/** [CORE] y [BONDS] son la base del plan; los demás son apuestas temáticas con tope. */
enum class ThemeId { CORE, BONDS, MAGNETS, CHIPS, POWER, ROBOTS, NUCLEAR, COPPER, GOLD, CRYPTO }

data class Theme(
    val id: ThemeId,
    val title: String,
    val tagline: String,
    val why: String,
    val whatCanGoWrong: String,
    /** El primero es siempre el fondo que usa el plan por reglas. */
    val instruments: List<Instrument>,
) {
    val isSatellite: Boolean get() = id != ThemeId.CORE && id != ThemeId.BONDS
}

private fun fund(symbol: String, name: String, what: String) = Instrument(symbol, name, Kind.FONDO, what)
private fun company(symbol: String, name: String, what: String) = Instrument(symbol, name, Kind.EMPRESA, what)

object Catalog {
    /** Solo lo que se compra en la bolsa; las criptomonedas están en [Crypto]. */
    val themes: List<Theme> = listOf(
        Theme(
            ThemeId.CORE, "S&P 500 y mercado amplio", "Cientos de empresas en una sola compra",
            "Es la base de un plan a largo plazo: si una empresa fracasa, otras cientos siguen. No hay que adivinar cuál va a ganar.",
            "Cuando cae todo el mercado, también cae. Entre 2007 y 2009 perdió más de la mitad y tardó años en recuperarse.",
            listOf(
                fund("VOO", "Vanguard S&P 500", "Las 500 empresas más grandes de EE. UU."),
                fund("VTI", "Vanguard Total Stock Market", "Casi todas las empresas de EE. UU., grandes y pequeñas"),
                fund("VT", "Vanguard Total World Stock", "Miles de empresas de todo el mundo"),
                fund("QQQ", "Invesco QQQ", "Las 100 mayores del Nasdaq, con mucho peso en tecnología"),
            ),
        ),
        Theme(
            ThemeId.BONDS, "Bonos", "La parte que frena las caídas",
            "Le prestas dinero a gobiernos y empresas grandes a cambio de intereses. Suelen moverse mucho menos que las acciones.",
            "Si suben las tasas de interés, los bonos bajan de precio. En 2022 cayeron junto con las acciones.",
            listOf(
                fund("BND", "Vanguard Total Bond Market", "Miles de bonos de EE. UU. de buena calidad"),
                fund("SGOV", "iShares 0-3 Month Treasury", "Deuda del gobierno de EE. UU. a muy corto plazo"),
            ),
        ),
        Theme(
            ThemeId.MAGNETS, "Imanes y tierras raras", "Lo que hace girar motores y robots",
            "Los imanes potentes llevan tierras raras como el neodimio. Los usan robots, autos eléctricos, turbinas y discos duros.",
            "Son empresas pequeñas y muy volátiles. China domina el procesamiento: un cambio de precios o de permisos puede hundirlas.",
            listOf(
                fund("REMX", "VanEck Rare Earth and Strategic Metals", "Mineras de tierras raras y metales estratégicos"),
                company("MP", "MP Materials", "Mina de tierras raras en EE. UU. y fabricación de imanes"),
                company("USAR", "USA Rare Earth", "Proyecto de mina e imanes en EE. UU., aún en etapa temprana"),
                company("UUUU", "Energy Fuels", "Uranio y procesamiento de tierras raras"),
            ),
        ),
        Theme(
            ThemeId.CHIPS, "Chips y tarjetas gráficas", "El cerebro de la inteligencia artificial",
            "Entrenar y usar IA exige muchísimos chips. Este grupo reúne a quienes los diseñan y los fabrican.",
            "Ya subieron mucho y el precio supone que seguirán creciendo. Es un negocio de ciclos: ha caído 40 % o más varias veces.",
            listOf(
                fund("SMH", "VanEck Semiconductor", "Las mayores empresas de chips del mundo"),
                company("NVDA", "NVIDIA", "Tarjetas gráficas y chips para IA"),
                company("AMD", "AMD", "Procesadores y tarjetas gráficas"),
                company("TSM", "TSMC", "Fabrica los chips de casi todas las demás"),
                company("AVGO", "Broadcom", "Chips a medida y redes para centros de datos"),
            ),
        ),
        Theme(
            ThemeId.POWER, "Electricidad y redes", "La luz que piden los centros de datos",
            "Los centros de datos, los autos eléctricos y el aire acondicionado piden cada vez más electricidad, y hay que ampliar la red.",
            "Las eléctricas son reguladas y cargan mucha deuda. Si la demanda de IA se enfría, las que más subieron pueden caer fuerte.",
            listOf(
                fund("XLU", "Utilities Select Sector", "Las grandes compañías eléctricas de EE. UU."),
                fund("GRID", "First Trust Smart Grid", "Redes eléctricas, cables y equipos"),
                company("GEV", "GE Vernova", "Turbinas y equipos para la red"),
                company("ETN", "Eaton", "Equipos eléctricos para edificios y centros de datos"),
                company("NEE", "NextEra Energy", "Electricidad solar y eólica"),
            ),
        ),
        Theme(
            ThemeId.ROBOTS, "Robots y automatización", "Máquinas que trabajan solas",
            "Fábricas, hospitales y almacenes usan cada vez más robots, y la IA los hace más capaces.",
            "Muchas empresas todavía venden más promesa que producto. Puede tardar años en dar ganancias.",
            listOf(
                fund("BOTZ", "Global X Robotics & AI", "Empresas de robots y automatización"),
                company("ISRG", "Intuitive Surgical", "Robots para cirugía"),
                company("ROK", "Rockwell Automation", "Automatización de fábricas"),
                company("TER", "Teradyne", "Robots colaborativos y pruebas de chips"),
            ),
        ),
        Theme(
            ThemeId.NUCLEAR, "Uranio y energía nuclear", "Electricidad constante sin carbón",
            "Varios países y empresas tecnológicas vuelven a apostar por reactores para tener luz las 24 horas.",
            "Un accidente, un retraso o un cambio político puede frenar todo el sector de golpe.",
            listOf(
                fund("URA", "Global X Uranium", "Mineras de uranio y empresas nucleares"),
                company("CCJ", "Cameco", "Una de las mayores productoras de uranio"),
                company("CEG", "Constellation Energy", "La mayor operadora nuclear de EE. UU."),
            ),
        ),
        Theme(
            ThemeId.COPPER, "Cobre", "El metal de los cables",
            "Todo lo eléctrico lleva cobre: cables, motores, autos y centros de datos. Abrir una mina nueva toma muchos años.",
            "El precio depende mucho de China y de la economía mundial. En una recesión suele caer rápido.",
            listOf(
                fund("COPX", "Global X Copper Miners", "Mineras de cobre de todo el mundo"),
                company("FCX", "Freeport-McMoRan", "Una de las mayores mineras de cobre"),
            ),
        ),
        Theme(
            ThemeId.GOLD, "Oro", "Un refugio en épocas malas",
            "No produce nada, pero mucha gente lo compra cuando hay miedo o inflación. A veces sube cuando las acciones caen.",
            "No paga intereses ni dividendos, y ha pasado más de diez años seguidos sin recuperar su precio.",
            listOf(
                fund("GLD", "SPDR Gold Shares", "Oro físico guardado en bóvedas"),
                fund("IAU", "iShares Gold Trust", "Oro físico, con comisión más baja"),
            ),
        ),
    )

    private val bySymbol: Map<String, Pair<Theme, Instrument>> =
        themes.flatMap { t -> t.instruments.map { it.symbol to (t to it) } }.toMap()

    val symbols: List<String> = bySymbol.keys.toList()
    fun theme(id: ThemeId): Theme = if (id == ThemeId.CRYPTO) Crypto.theme else themes.first { it.id == id }
    fun themeOf(symbol: String): Theme? = if (Market.of(symbol) == Market.CRIPTO) Crypto.theme else bySymbol[symbol]?.first
    fun instrument(symbol: String): Instrument? = bySymbol[symbol]?.second ?: Crypto.instrument(symbol)
}
