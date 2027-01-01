package com.rutamall.nucleo.datos

import java.time.Clock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/** La hora, al empezar a mirar y luego cada minuto. Al volver a la app se empieza a mirar otra vez. */
fun cadaMinuto(reloj: Clock, cada: Long = 60_000): Flow<Long> = flow {
    while (true) {
        emit(reloj.millis())
        delay(cada)
    }
}

/** Ofertas vigentes en todos los malls. Se revisa cada minuto cuáles empiezan y cuáles terminan. */
@OptIn(ExperimentalCoroutinesApi::class)
fun ofertasVigentes(q: Consultas, reloj: Clock, cada: Long = 60_000): Flow<List<Promo>> =
    cadaMinuto(reloj, cada)
        .flatMapLatest { q.promos(it) }
        .map { l -> l.filter { it.desde <= reloj.millis() } }
        .distinctUntilChanged()
