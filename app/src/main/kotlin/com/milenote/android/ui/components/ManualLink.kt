package com.milenote.android.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent

internal const val MANUAL_URL = "https://selwiro.github.io/MileNoteAndroid/manual/"

/** 用 Custom Tabs 打开当前中文用户手册；没有可用的浏览器时退回一般的外部链接。 */
internal fun openManualInCustomTab(context: Context) {
    val uri = Uri.parse(MANUAL_URL)
    val customTabs = CustomTabsIntent.Builder()
        .setShowTitle(true)
        .build()
    runCatching { customTabs.launchUrl(context, uri) }
        .onFailure { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) } }
}
