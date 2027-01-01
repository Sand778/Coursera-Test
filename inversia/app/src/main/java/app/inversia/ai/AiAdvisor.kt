package app.inversia.ai

import app.inversia.core.Draft
import app.inversia.core.PastFacts
import app.inversia.core.PlanContext

data class AiPlan(val summary: String, val drafts: List<Draft>)

data class AiIdea(val explanation: String, val risk: String, val assets: List<AiAsset>)

data class AiAsset(val symbol: String, val isFund: Boolean, val what: String)

interface AiAdvisor {
    suspend fun plan(ctx: PlanContext, facts: Map<String, PastFacts>): AiPlan

    /** Traduce un concepto ("agua", "litio") a fondos y empresas que cotizan en EE. UU. */
    suspend fun explore(topic: String): AiIdea

    /** Comprueba que la clave funciona sin gastar en una revisión completa. */
    suspend fun check()
}

class AiException(val userMessage: String, cause: Throwable? = null) : Exception(userMessage, cause)
