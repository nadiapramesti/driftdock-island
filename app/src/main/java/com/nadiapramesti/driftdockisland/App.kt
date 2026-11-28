package com.nadiapramesti.driftdockisland

import android.app.Application
import com.nadiapramesti.driftdockisland.data.Prefs
import com.nadiapramesti.driftdockisland.system.Notifs

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        Notifs.createChannels(this)
    }
}
