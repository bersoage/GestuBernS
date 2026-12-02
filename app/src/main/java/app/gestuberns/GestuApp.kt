package app.gestuberns

import android.app.Application
import app.gestuberns.core.Repo
import app.gestuberns.core.Updater
import app.gestuberns.service.Keeper

class GestuApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Repo.init(this)
        Keeper.schedule(this)
        Updater.cleanup(this)
    }
}
