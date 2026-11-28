package com.nadiapramesti.driftdockisland

import android.content.Context

/** Version string without enabling the BuildConfig generator. */
object BuildConfigLite {
    fun versionName(ctx: Context): String = runCatching {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: ""
    }.getOrDefault("")
}
