package app.gestuberns

import android.app.Application
import app.gestuberns.core.Repo
import app.gestuberns.core.Updater
import app.gestuberns.service.Brain
import app.gestuberns.service.Keeper

class GestuApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Lang.init(this)
        Repo.init(this)
        Brain.init(this)
        Keeper.schedule(this)
        Updater.cleanup(this)
    }

    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        Lang.reset()
    }
}
