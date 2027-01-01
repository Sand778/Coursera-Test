package com.rutamall.nucleo.ui.comun

import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import com.rutamall.nucleo.R
import com.rutamall.nucleo.textos.txt
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Calendario(fecha: LocalDate, cerrar: () -> Unit, elegir: (LocalDate) -> Unit) {
    val st = rememberDatePickerState(fecha.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli())
    DatePickerDialog(
        cerrar,
        {
            TextButton({
                st.selectedDateMillis?.let { elegir(Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate()) }
                cerrar()
            }) {
                Text(txt(R.string.cuenta_aceptar))
            }
        },
        dismissButton = { TextButton(cerrar) { Text(txt(R.string.comun_cancelar)) } },
    ) {
        DatePicker(st)
    }
}
