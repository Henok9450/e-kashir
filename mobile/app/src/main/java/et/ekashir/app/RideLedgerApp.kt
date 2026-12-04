package et.ekashir.app

import android.app.Application

class RideLedgerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        instance = this
    }

    companion object {
        lateinit var instance: RideLedgerApp
            private set
    }
}
