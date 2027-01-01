package app.inversia.ui.screens

import app.inversia.core.ValuePoint
import org.junit.Assert.assertEquals
import org.junit.Test

class EndingNowTest {
    private val day = 86_400L

    @Test
    fun `la grafica termina en el total de la cuenta sin repetir el dia`() {
        val now = 10 * day + 5_000
        val points = listOf(ValuePoint(8 * day, 90.0), ValuePoint(9 * day, 95.0), ValuePoint(10 * day, 96.0))
        assertEquals(
            listOf(ValuePoint(8 * day, 90.0), ValuePoint(9 * day, 95.0), ValuePoint(now, 100.0)),
            endingNow(points, 100.0, now),
        )
        assertEquals(listOf(ValuePoint(now, 100.0)), endingNow(emptyList(), 100.0, now))
    }
}
