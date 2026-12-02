package app.gestuberns.core

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings

/** Atajos a los ajustes de HyperOS/MIUI que suelen matar a las apps de gestos. */
object HyperOs {

    val isXiaomi: Boolean get() = android.os.Build.MANUFACTURER.equals("Xiaomi", ignoreCase = true)

    private fun tryStart(ctx: Context, vararg intents: Intent): Boolean {
        for (i in intents) {
            if (runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true }.getOrDefault(false)) return true
        }
        return false
    }

    private fun appDetails(ctx: Context) =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}"))

    /** "Inicio automático": sin esto HyperOS no deja que el servicio arranque solo al prender el celular. */
    fun autostart(ctx: Context) = tryStart(
        ctx,
        Intent().setComponent(ComponentName("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity")),
        appDetails(ctx),
    )

    /** "Otros permisos": ahí está "Mostrar ventanas emergentes mientras se ejecuta en segundo plano". */
    fun otherPermissions(ctx: Context) = tryStart(
        ctx,
        Intent("miui.intent.action.APP_PERM_EDITOR")
            .setClassName("com.miui.securitycenter", "com.miui.permcenter.permissions.PermissionsEditorActivity")
            .putExtra("extra_pkgname", ctx.packageName),
        appDetails(ctx),
    )

    /** Ahorro de batería: hay que ponerlo en "Sin restricciones". */
    fun battery(ctx: Context) = tryStart(
        ctx,
        Intent("miui.intent.action.HIDDEN_APPS_CONFIG_ACTIVITY")
            .putExtra("package_name", ctx.packageName)
            .putExtra("package_label", "GestuBernS"),
        appDetails(ctx),
    )

    /** Info de la app (desde el menú ⋮ se permiten los "ajustes restringidos"). */
    fun appInfo(ctx: Context) = tryStart(ctx, appDetails(ctx))
}
