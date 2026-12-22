package com.milenote.android.ui.screens.annual

import com.milenote.android.i18n.I18n
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** 第二页按年里程单选一条类比的边界与文案形态。 */
class AnnualAnalogyTest {
    @Before
    fun setUp() = I18n.applyEnglish(false)

    @After
    fun tearDown() = I18n.applyEnglish(false)

    @Test
    fun `under 100 km hides the analogy line`() {
        assertNull(annualDistanceAnalogy(0.0))
        assertNull(annualDistanceAnalogy(99.9))
        assertNull(annualDistanceAnalogy(Double.NaN))
        assertNotNull(annualDistanceAnalogy(100.0))
    }

    @Test
    fun `each mileage band picks its own route and phrase`() {
        assertEquals("还不到绕青海湖一圈", annualDistanceAnalogy(100.0))
        assertEquals("差不多绕青海湖一圈", annualDistanceAnalogy(180.0))
        assertEquals("差不多刚好绕青海湖一圈", annualDistanceAnalogy(306.0))
        assertEquals("差不多绕青海湖一圈半", annualDistanceAnalogy(486.0))

        assertEquals("还不到一趟上海到北京", annualDistanceAnalogy(500.0))
        assertEquals("差不多从上海开到了北京", annualDistanceAnalogy(600.0))
        assertEquals("差不多从上海开到了北京", annualDistanceAnalogy(1248.0))

        assertEquals("差不多从成都开到了拉萨", annualDistanceAnalogy(1600.0))
        assertEquals("差不多从成都开到了拉萨", annualDistanceAnalogy(2100.0))
        assertEquals("差不多跑了一个半成都到拉萨", annualDistanceAnalogy(2835.0))
        assertEquals("差不多从成都开到拉萨 2 趟", annualDistanceAnalogy(3466.0))

        assertEquals("差不多走完了整条 G318", annualDistanceAnalogy(3800.0))
        assertEquals("差不多刚好走完了整条 G318", annualDistanceAnalogy(4590.0))
        assertEquals("差不多走完了整条 G318", annualDistanceAnalogy(6211.0))
        assertEquals("差不多把 G318 全程走了一趟半", annualDistanceAnalogy(7290.0))

        assertEquals("差不多在上海和北京之间来回 3 趟", annualDistanceAnalogy(7500.0))
        assertEquals("差不多在上海和北京之间来回 6 趟", annualDistanceAnalogy(13210.0))

        assertEquals("差不多沿中国陆地边境线走了一圈", annualDistanceAnalogy(18000.0))
        assertEquals("差不多刚好沿中国陆地边境线走了一圈", annualDistanceAnalogy(18700.0))

        assertEquals("差不多绕地球赤道一圈", annualDistanceAnalogy(28000.0))
        assertEquals("差不多刚好绕地球赤道一圈", annualDistanceAnalogy(34064.0))
        assertEquals("差不多绕地球赤道一圈", annualDistanceAnalogy(54000.0))
        assertEquals("差不多绕地球赤道一圈半", annualDistanceAnalogy(54102.0))
        assertEquals("差不多绕地球赤道 2 圈", annualDistanceAnalogy(66200.0))
    }

    @Test
    fun `analogies never show decimals or old wording`() {
        val samples = listOf(100.0, 306.0, 500.0, 1248.0, 2100.0, 3466.0, 6211.0, 13210.0, 22000.0, 54102.0)
        val decimal = Regex("""\d+\.\d+""")
        samples.forEach { km ->
            val text = annualDistanceAnalogy(km)!!
            assertFalse("$km -> $text", decimal.containsMatchIn(text))
            assertFalse(text.contains("约等于"))
            assertFalse(text.contains("相当于"))
            assertTrue("$km -> $text", text.startsWith("差不多") || text.startsWith("还不到"))
        }
    }

    @Test
    fun `english uses about wording`() {
        I18n.applyEnglish(true)
        assertEquals("About 6 Shanghai–Beijing round trips", annualDistanceAnalogy(13210.0))
        assertEquals("About the drive from Shanghai to Beijing", annualDistanceAnalogy(1248.0))
        assertTrue(annualDistanceAnalogy(28000.0)!!.startsWith("About"))
    }
}
