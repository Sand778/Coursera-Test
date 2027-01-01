package com.rutamall.creador

import android.app.Application

class App : Application() {
    val taller by lazy { Taller(this) }
}
