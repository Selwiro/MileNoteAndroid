package com.milenote.android.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import com.milenote.android.i18n.I18n

internal const val MANUAL_URL = "https://selwiro.github.io/MileNoteAndroid/manual/"
internal const val MANUAL_URL_EN = "https://selwiro.github.io/MileNoteAndroid/manual/en/"

/** 按当前界面语言取用户手册地址：中文 → 中文手册，英文 → 英文手册。 */
internal fun manualUrl(english: Boolean): String = if (english) MANUAL_URL_EN else MANUAL_URL

/** 用 Custom Tabs 打开与当前界面语言对应的用户手册；没有可用的浏览器时退回一般的外部链接。 */
internal fun openManualInCustomTab(context: Context) {
    val uri = Uri.parse(manualUrl(I18n.english))
    val customTabs = CustomTabsIntent.Builder()
        .setShowTitle(true)
        .build()
    runCatching { customTabs.launchUrl(context, uri) }
        .onFailure { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) } }
}
