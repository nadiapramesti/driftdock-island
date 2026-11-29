package com.nadiapramesti.driftdockisland.system

import android.content.Context
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Flashlight toggle. No camera permission needed for torch mode. */
object Torch {
    private val _on = MutableStateFlow(false)
    val on: StateFlow<Boolean> = _on
    private var id: String? = null
    private var cm: CameraManager? = null
    private var registered = false

    private val callback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == id) _on.value = enabled
        }
    }

    fun init(ctx: Context) {
        if (registered) return
        val m = ctx.getSystemService(CameraManager::class.java) ?: return
        cm = m
        id = runCatching {
            m.cameraIdList.firstOrNull { m.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        }.getOrNull()
        if (id != null) {
            runCatching { m.registerTorchCallback(callback, Handler(Looper.getMainLooper())) }
            registered = true
        }
    }

    val available: Boolean get() = id != null

    fun toggle() {
        val m = cm ?: return
        val i = id ?: return
        runCatching { m.setTorchMode(i, !_on.value) }
    }

    fun release() {
        if (registered) runCatching { cm?.unregisterTorchCallback(callback) }
        registered = false
    }
}
