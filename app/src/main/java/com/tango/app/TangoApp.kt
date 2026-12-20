package com.tango.app

import android.app.Application
import com.tango.app.data.Repository

class TangoApp : Application() {
    val repository by lazy { Repository(this) }
}
