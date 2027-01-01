package app.inversia.data

import app.inversia.core.Mode
import app.inversia.core.Proposal
import app.inversia.core.RiskProfile
import app.inversia.core.ThemeId
import kotlinx.serialization.Serializable

@Serializable
enum class ReviewEvery(val label: String, val days: Long) {
    NUNCA("Solo cuando yo lo pida", 0),
    SEMANA("Cada semana", 7),
    QUINCENA("Cada 15 días", 15),
    MES("Cada mes", 30),
}

@Serializable
data class Settings(
    val onboarded: Boolean = false,
    val mode: Mode = Mode.EJEMPLO,
    val profile: RiskProfile = RiskProfile.EQUILIBRADO,
    val themes: Set<ThemeId> = setOf(ThemeId.MAGNETS, ThemeId.CHIPS, ThemeId.POWER),
    val budgetUsd: Int = 100,
    val reviewEvery: ReviewEvery = ReviewEvery.MES,
    val aiEnabled: Boolean = true,
    val cryptoIdeas: Boolean = true,
    /** Pedir huella, cara o PIN al abrir; solo actúa si el teléfono tiene bloqueo de pantalla. */
    val appLock: Boolean = true,
    /** Ocultar la app en capturas de pantalla, grabaciones y la vista de apps recientes. */
    val hideScreen: Boolean = true,
    /** Máximo que se puede comprar con dinero real en un día, sumando bolsa y cripto. */
    val dailyLimitUsd: Int = 500,
) {
    /** Cada cuánto debe revisar sola la app; nunca antes de terminar la bienvenida. */
    val scheduledReview: ReviewEvery get() = if (onboarded) reviewEvery else ReviewEvery.NUNCA
}

/** Topes diarios que se ofrecen en Seguridad. */
val DAILY_LIMITS = listOf(100, 500, 2_000, 10_000)

@Serializable
data class ProposalBook(val items: List<Proposal> = emptyList(), val lastNote: String? = null)
