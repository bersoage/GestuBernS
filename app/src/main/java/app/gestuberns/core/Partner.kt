package app.gestuberns.core

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Q'App (QarentenApp): la app hermana. Congela las apps que casi no usás y GestuBernS las abre
 * cuando las necesitás. Son apps separadas; cada una recomienda a la otra.
 */
object Partner {
    const val PKG = "app.qarentenapp"
    const val NAME = "Q'App"
    const val URL = "https://github.com/bersoage/QarentenApp/releases/latest"

    fun installed(ctx: Context): Boolean =
        runCatching { ctx.packageManager.getLaunchIntentForPackage(PKG) != null }.getOrDefault(false)

    /** Abre Q'App si está instalada; si no, la página para bajarla. */
    fun open(ctx: Context) {
        val launch = ctx.packageManager.getLaunchIntentForPackage(PKG)
        if (launch != null) {
            runCatching { ctx.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        } else {
            Updater.openInBrowser(ctx, URL)
        }
    }
}
