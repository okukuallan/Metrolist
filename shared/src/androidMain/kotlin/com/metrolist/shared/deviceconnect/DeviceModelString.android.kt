/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.metrolist.shared.deviceconnect

import android.os.Build

actual fun getDeviceModelString(): String = "${Build.MANUFACTURER} ${Build.MODEL}"

internal actual fun getDefaultDeviceName(): String = getDeviceModelString()

internal actual fun getUserDeviceName(): String =
    runCatching {
        android.provider.Settings.Global.getString(
            com.metrolist.shared.youtube.playback.AndroidContextProvider.applicationContext.contentResolver,
            android.provider.Settings.Global.DEVICE_NAME,
        )
    }.getOrNull()?.takeIf { it.isNotBlank() } ?: Build.MODEL
