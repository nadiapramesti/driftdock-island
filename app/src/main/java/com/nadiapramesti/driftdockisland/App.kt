package com.nadiapramesti.driftdockisland

import android.app.Application
import com.nadiapramesti.driftdockisland.agenda.Agenda
import com.nadiapramesti.driftdockisland.data.Prefs
import com.nadiapramesti.driftdockisland.system.Notifs
import com.nadiapramesti.driftdockisland.timer.TimerEngine

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        Notifs.createChannels(this)
        TimerEngine.restore(this)
        com.nadiapramesti.driftdockisland.timer.Stopwatch.load(this)
        Agenda.load(this)
        Agenda.schedule(this)
        com.nadiapramesti.driftdockisland.widget.WidgetSync.start(this)
    }
}
