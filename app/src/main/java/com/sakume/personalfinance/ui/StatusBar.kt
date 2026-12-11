package com.sakume.personalfinance.ui

import android.app.Activity
import android.os.Build
import android.view.View
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat

private const val STATUS_DARK = 0xFF1C1C1E.toInt()  // Ink
private const val STATUS_LIGHT = 0xFFF2F2F2.toInt() // Paper

/**
 * Mode andal untuk Samsung One UI:
 * - JANGAN edge-to-edge di status bar (decorFitsSystemWindows = true)
 * - Status bar solid dikontrol window.statusBarColor
 * - Icon lewat isAppearanceLightStatusBars + legacy flag
 *
 * overDark=true  → bar gelap + icon putih (Home)
 * overDark=false → bar terang + icon gelap (screen lain)
 */
fun Activity.applyStatusBarOverDark(overDark: Boolean) {
    val window = window ?: return
    val decor = window.decorView
    val color = if (overDark) STATUS_DARK else STATUS_LIGHT
    val lightIcons = !overDark

    // Konten JANGAN digambar di bawah status bar — biar warna solid yang terlihat
    WindowCompat.setDecorFitsSystemWindows(window, true)

    window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
    window.clearFlags(WindowManager.LayoutParams.FLAG_TRANSLUCENT_STATUS)
    window.clearFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)

    window.statusBarColor = color
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        window.isStatusBarContrastEnforced = false
    }

    val controller = WindowInsetsControllerCompat(window, decor)
    controller.isAppearanceLightStatusBars = lightIcons
    // Navigation bar biarkan transparan / default
    controller.isAppearanceLightNavigationBars = true

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        decor.windowInsetsController?.setSystemBarsAppearance(
            if (lightIcons) android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS else 0,
            android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS,
        )
    }

    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
        @Suppress("DEPRECATION")
        var flags = decor.systemUiVisibility
        flags = flags or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        flags = flags and View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN.inv()
        flags = if (lightIcons) {
            flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        } else {
            flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
        }
        @Suppress("DEPRECATION")
        decor.systemUiVisibility = flags
    }

    val again = Runnable {
        window.statusBarColor = color
        controller.isAppearanceLightStatusBars = lightIcons
    }
    decor.post(again)
    decor.postDelayed(again, 50)
}
