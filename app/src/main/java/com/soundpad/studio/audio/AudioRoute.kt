package com.soundpad.studio.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager

data class RouteInfo(
    val hasExternal: Boolean = false,
    val bluetooth: Boolean = false,
    val label: String = "Alto-falante do celular"
)

/** Descobre para onde o áudio vai sair (Bluetooth A2DP / LE Audio, fone com fio, USB ou alto-falante). */
object AudioRoute {
    private val btTypes = setOf(
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET,
        AudioDeviceInfo.TYPE_BLE_SPEAKER, AudioDeviceInfo.TYPE_BLE_BROADCAST
    )
    private val wiredTypes = setOf(
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_HEARING_AID
    )

    fun current(ctx: Context): RouteInfo {
        val am = ctx.getSystemService(AudioManager::class.java) ?: return RouteInfo()
        val outs = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        outs.firstOrNull { it.type in btTypes }?.let {
            val name = it.productName?.toString().orEmpty().ifBlank { "dispositivo" }
            return RouteInfo(true, true, "Bluetooth: $name")
        }
        outs.firstOrNull { it.type in wiredTypes }?.let {
            return RouteInfo(true, false, "Saída externa: ${it.productName}")
        }
        return RouteInfo()
    }

    /** Prefere mic com fio/USB ou o mic do aparelho; evita o mic Bluetooth (SCO), que derruba a qualidade para 8–16 kHz. */
    fun pickInput(ctx: Context): AudioDeviceInfo? {
        val am = ctx.getSystemService(AudioManager::class.java) ?: return null
        val ins = am.getDevices(AudioManager.GET_DEVICES_INPUTS)
        return ins.firstOrNull {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET || it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_DEVICE
        } ?: ins.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_MIC }
    }
}
