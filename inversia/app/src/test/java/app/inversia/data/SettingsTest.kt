package app.inversia.data

import org.junit.Assert.assertEquals
import org.junit.Test

class SettingsTest {
    @Test
    fun `la revision automatica empieza sola al terminar la bienvenida`() {
        assertEquals(ReviewEvery.NUNCA, Settings().scheduledReview)
        assertEquals(ReviewEvery.MES, Settings(onboarded = true).scheduledReview)
    }

    @Test
    fun `se respeta a quien la apaga`() {
        assertEquals(ReviewEvery.NUNCA, Settings(onboarded = true, reviewEvery = ReviewEvery.NUNCA).scheduledReview)
    }
}
