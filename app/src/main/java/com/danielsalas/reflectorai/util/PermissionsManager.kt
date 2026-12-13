package com.danielsalas.reflectorai.util

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

object PermissionsManager {
    fun indexingPermissions(): Array<String> = buildList {
        if (Build.VERSION.SDK_INT >= 34) {
            add("android.permission.READ_MEDIA_IMAGES")
            add("android.permission.READ_MEDIA_VIDEO")
            add("android.permission.READ_MEDIA_VISUAL_USER_SELECTED")
        } else if (Build.VERSION.SDK_INT >= 33) {
            add("android.permission.READ_MEDIA_IMAGES")
            add("android.permission.READ_MEDIA_VIDEO")
        } else {
            add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        add(Manifest.permission.READ_CONTACTS)
        add(Manifest.permission.READ_SMS)
    }.toTypedArray()

    fun voicePermissions(): Array<String> = buildList {
        add(Manifest.permission.RECORD_AUDIO)
        if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
    }.toTypedArray()

    fun canReadContacts(context: Context): Boolean =
        hasPermission(context, Manifest.permission.READ_CONTACTS)

    fun canReadSms(context: Context): Boolean =
        hasPermission(context, Manifest.permission.READ_SMS)

    fun canReadMedia(context: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 34) {
            hasPermission(context, "android.permission.READ_MEDIA_IMAGES") ||
                hasPermission(context, "android.permission.READ_MEDIA_VIDEO") ||
                hasPermission(context, "android.permission.READ_MEDIA_VISUAL_USER_SELECTED")
        } else if (Build.VERSION.SDK_INT >= 33) {
            hasPermission(context, "android.permission.READ_MEDIA_IMAGES") ||
                hasPermission(context, "android.permission.READ_MEDIA_VIDEO")
        } else {
            hasPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE)
        }

    private fun hasPermission(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
}
