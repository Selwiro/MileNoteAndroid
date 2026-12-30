package com.milenote.android.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** 「我的 → 应用 → 使用手册」按界面语言打开对应语言的手册。 */
class ManualLinkTest {

    @Test
    fun chineseOpensChineseManual() {
        assertEquals("https://selwiro.github.io/MileNoteAndroid/manual/", manualUrl(english = false))
    }

    @Test
    fun englishOpensEnglishManual() {
        assertEquals("https://selwiro.github.io/MileNoteAndroid/manual/en/", manualUrl(english = true))
    }
}
