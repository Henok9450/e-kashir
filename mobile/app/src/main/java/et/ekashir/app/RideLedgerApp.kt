package et.ekashir.app

import android.app.Application

class eKashirApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: eKashirApp
            private set
    }
}
