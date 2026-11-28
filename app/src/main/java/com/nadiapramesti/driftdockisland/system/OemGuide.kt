package com.nadiapramesti.driftdockisland.system

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build

/** Brand-specific "please don't kill me" instructions. Text is best-effort; menus differ per OS version. */
data class OemGuide(val brand: String, val steps: List<String>, val intents: List<Intent>)

object OemGuides {
    private fun comp(pkg: String, cls: String) = Intent().setComponent(ComponentName(pkg, cls))

    fun forThisPhone(ctx: Context): OemGuide {
        val m = (Build.MANUFACTURER + " " + Build.BRAND).lowercase()
        val details = Perms.appDetails(ctx)
        return when {
            listOf("xiaomi", "redmi", "poco").any { it in m } -> OemGuide(
                "Xiaomi · Redmi · POCO (HyperOS/MIUI)",
                listOf(
                    "Info aplikasi Driftdock Island → Penghemat baterai → pilih “Tanpa batasan”.",
                    "Nyalakan “Mulai otomatis” (Autostart) buat Driftdock Island.",
                    "Di layar Terbaru, tahan kartu Driftdock Island → ketuk ikon gembok biar nggak ikut dibersihin.",
                ),
                listOf(
                    comp("com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"),
                ) + details,
            )
            listOf("oppo", "realme", "oneplus").any { it in m } -> OemGuide(
                "OPPO · realme · OnePlus (ColorOS)",
                listOf(
                    "Info aplikasi → Penggunaan baterai → nyalakan “Izinkan aktivitas latar belakang”.",
                    "Di menu yang sama, nyalakan “Izinkan mulai otomatis”.",
                    "Di layar Terbaru, kunci kartu Driftdock Island (ikon gembok / tarik ke bawah).",
                ),
                listOf(
                    comp("com.coloros.safecenter", "com.coloros.safecenter.startupapp.StartupAppListActivity"),
                    comp("com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"),
                    comp("com.oppo.safe", "com.oppo.safe.permission.startup.StartupAppListActivity"),
                ) + details,
            )
            listOf("vivo", "iqoo").any { it in m } -> OemGuide(
                "vivo · iQOO (Funtouch/OriginOS)",
                listOf(
                    "Pengaturan → Baterai → Konsumsi daya latar belakang tinggi → nyalakan Driftdock Island.",
                    "i Manager → Manajer aplikasi → Mulai otomatis → nyalakan Driftdock Island.",
                    "Di layar Terbaru, kunci kartu Driftdock Island.",
                ),
                listOf(
                    comp("com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"),
                    comp("com.iqoo.secure", "com.iqoo.secure.ui.phoneoptimize.BgStartUpManager"),
                ) + details,
            )
            "samsung" in m -> OemGuide(
                "Samsung (One UI)",
                listOf(
                    "Info aplikasi → Baterai → pilih “Tidak dibatasi”.",
                    "Pengaturan → Baterai → Batas penggunaan latar belakang → “Aplikasi yang tidak pernah tidur” → tambah Driftdock Island.",
                ),
                details + listOf(comp("com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity")),
            )
            else -> OemGuide(
                Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
                listOf(
                    "Info aplikasi → Baterai → pilih “Tidak dibatasi” / “Unrestricted”.",
                    "Kalau ada menu Autostart / Mulai otomatis, nyalakan buat Driftdock Island.",
                ),
                details,
            )
        }
    }
}
