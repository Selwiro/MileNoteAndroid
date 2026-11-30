package com.milenote.android.domain.import.file

import com.milenote.android.domain.import.normalizeImport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * 小熊油耗 xlsx 多表导出的端到端读取：工作簿里每辆车一张「-油耗记录」表，
 * 另有「-费用记录」表；两张表走同一套 xlsx 读取器，但导入口径不同。
 *
 * 样本全部合成，不使用真实账单内容。
 */
class BearXlsxImportTest {

    @Test
    fun `bear multi sheet xlsx imports fuel and expense sheets`() {
        val bytes = XlsxFixture.build(
            listOf(
                XlsxFixture.Sheet("示例车-油耗记录", fuelSheetXml()),
                XlsxFixture.Sheet("示例车-费用记录", expenseSheetXml()),
            ),
        )
        val files = SpreadsheetFiles()

        assertEquals(
            listOf("示例车-油耗记录", "示例车-费用记录"),
            files.sheetNames(bytes, "bear.xlsx"),
        )

        val fuel = files.readSheet(bytes, "bear.xlsx", "示例车-油耗记录")
        assertEquals("示例车-油耗记录", fuel.activeSheet)
        val fuelItems = normalizeImport(fuel, "bear")
        assertEquals(1, fuelItems.size)
        val fuelRecord = fuelItems[0].record
        assertEquals("", fuelItems[0].error)
        assertEquals("油费", fuelRecord.category)
        assertEquals(220.0, fuelRecord.amount, 1e-9)
        assertEquals(30.0, fuelRecord.liters!!, 1e-9)
        assertEquals("92#", fuelRecord.fuelGrade)
        assertEquals("示例加油站", fuelRecord.location)
        assertEquals(true, fuelRecord.full)

        val expense = files.readSheet(bytes, "bear.xlsx", "示例车-费用记录")
        assertEquals("示例车-费用记录", expense.activeSheet)
        val expenseItems = normalizeImport(expense, "bear", defaultCategory = "汽车用品")
        assertEquals(2, expenseItems.size)
        assertEquals("保险", expenseItems[0].record.category)
        assertEquals(600.0, expenseItems[0].record.amount, 1e-9)
        // 未识别的费用类型落到默认分类，而不是被当成油费。
        assertEquals("汽车用品", expenseItems[1].record.category)
        assertNull(expenseItems[0].record.liters)
        assertNull(expenseItems[1].record.liters)
    }

    private fun fuelSheetXml(): String {
        val header = listOf("日期时间", "总里程", "加油量", "实付金额", "油号", "加满", "加油站名称")
        val row = listOf("2026-01-02 08:30:00", "12345", "30.00", "220.00", "92#", "是", "示例加油站")
        return XlsxFixture.row(1, *inlineRow(1, header)) +
            XlsxFixture.row(2, *inlineRow(2, row))
    }

    private fun expenseSheetXml(): String {
        val header = listOf("日期时间", "费用类型名称", "金额", "备注")
        val first = listOf("2026-01-03 10:00:00", "保险和交通规费", "600.00", null)
        val second = listOf("2026-01-05 12:00:00", "其它", "80.00", "年检")
        return XlsxFixture.row(1, *inlineRow(1, header)) +
            XlsxFixture.row(2, *inlineRow(2, first)) +
            XlsxFixture.row(3, *inlineRow(3, second))
    }

    private fun inlineRow(index: Int, values: List<String?>): Array<String> =
        values.mapIndexedNotNull { column, value ->
            value?.let { XlsxFixture.inline("${'A' + column}$index", it) }
        }.toTypedArray()
}
