package com.cadentelite.cadence.core.permissions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

object AudioPermission {
    val required: String
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
}

fun hasAudioPermission(context: Context) =
    ContextCompat.checkSelfPermission(context, AudioPermission.required) == PackageManager.PERMISSION_GRANTED
