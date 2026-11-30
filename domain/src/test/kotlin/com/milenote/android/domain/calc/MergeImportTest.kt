package com.milenote.android.domain.calc

import com.milenote.android.domain.evRecord
import com.milenote.android.domain.fuelRecord
import com.milenote.android.domain.importedItem
import com.milenote.android.domain.model.Record
import com.milenote.android.domain.testLedger
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 对应 Web core.test：判重、导入合并、跨源油费冲突、整批口径。 */
class MergeImportTest {

    @Test
    fun `cross source merge keeps liters and is idempotent`() {
        val qianji = Record(
            id = "q",
            date = "2026-01-01",
            category = "油费",
            amount = 300.0,
            source = "钱迹",
            sourceId = "k1",
        )
        val bear = fuelRecord("2026-01-01", 1000.0, 40.0, id = "b", source = "小熊油耗")

        var result = mergeImported(listOf(qianji), listOf(importedItem(bear)))
        assertEquals(1, result.records.size)
        assertEquals(40.0, result.records[0].liters!!, 1e-9)
        assertEquals(1, result.merged)

        result = mergeImported(result.records, listOf(importedItem(qianji), importedItem(bear)))
        assertEquals(1, result.records.size)
        assertEquals(0, result.added)
    }

    @Test
    fun `bear reimport after location alias fills old record instead of adding duplicate`() {
        // 1.0.1 之前「加油站名称 / 油号」没有映射，旧记录这两个字段为空；升级后重导同一份
        // 小熊文件，完整签名会因地点变化而不一致，不能因此新增一条重复记录。
        val old = fuelRecord(
            "2026-01-02",
            12345.0,
            30.0,
            amount = 220.0,
            id = "old",
            source = "小熊油耗",
        )
        val incoming = old.copy(id = "new", location = "示例加油站", fuelGrade = "92#")

        val result = mergeFuelBatch(listOf(old), listOf(importedItem(incoming)), "bear")

        assertEquals(0, result.added)
        assertEquals(1, result.records.size)
        assertEquals("示例加油站", result.records[0].location)
        assertEquals("92#", result.records[0].fuelGrade)
        assertEquals(1, result.merged)
    }

    @Test
    fun `bear reimport with blank location is skipped not merged`() {
        // 地点为空串时补字段逻辑不能把空串归一成 null，否则每次重导都会误报「合并」。
        val old = fuelRecord(
            "2026-01-02",
            12345.0,
            30.0,
            amount = 220.0,
            id = "old",
            source = "小熊油耗",
        ).copy(location = "", fuelGrade = "92#")
        val incoming = old.copy(id = "new")

        val result = mergeFuelBatch(listOf(old), listOf(importedItem(incoming)), "bear")

        assertEquals(0, result.added)
        assertEquals(0, result.merged)
        assertEquals(1, result.skipped)
        assertEquals("", result.records[0].location)
    }

    @Test
    fun `bear records with different non-empty locations stay separate`() {
        val first = fuelRecord(
            "2026-01-02",
            12345.0,
            30.0,
            amount = 220.0,
            id = "first",
            source = "小熊油耗",
        ).copy(location = "A 站")
        val second = first.copy(id = "second", location = "B 站")

        assertNull(duplicateOf(listOf(first), second))
    }

    @Test
    fun `same id import without the other energy column keeps the old unit`() {
        // 1.0 审查 #9：车改成纯电后导出的旧格式 CSV 没有加油量列，原样导回时
        // 那一列是空的——空不等于清空，历史升数不能被 null 覆盖。
        val old = Record(
            id = "r-1",
            date = "2026-11-01",
            category = "油费",
            amount = 200.0,
            liters = 25.0,
            fuelGrade = "95#",
            unitPrice = 8.0,
        )
        val imported = Record(
            id = "r-1",
            date = "2026-11-01",
            category = "油费",
            amount = 200.0,
            liters = null,
            kwh = null,
            fuelGrade = null,
            unitPrice = 8.0,
        )

        val result = mergeImported(listOf(old), listOf(importedItem(imported)))

        val kept = result.records.single()
        assertEquals(25.0, kept.liters!!, 1e-9)
        assertNull(kept.kwh)
        assertEquals("95#", kept.fuelGrade)
    }

    @Test
    fun `same id import with a new energy unit replaces the old one`() {
        val old = Record(
            id = "r-1",
            date = "2026-11-01",
            category = "油费",
            amount = 200.0,
            liters = 25.0,
            fuelGrade = "95#",
        )
        val imported = Record(
            id = "r-1",
            date = "2026-11-01",
            category = "油费",
            amount = 200.0,
            kwh = 30.0,
        )

        val kept = mergeImported(listOf(old), listOf(importedItem(imported))).records.single()

        assertEquals(30.0, kept.kwh!!, 1e-9)
        assertNull(kept.liters)
        assertNull(kept.fuelGrade)
    }

    @Test
    fun `csv write back updates the same record id in place`() {
        val existing = Record(
            id = "r1", date = "2026-01-01", category = "油费", amount = 300.0,
            liters = 40.0, full = true, source = "手动记录", fuelCounted = true,
            importedKeys = listOf("钱迹:k1"),
        )
        // 用户在 CSV 里改了金额与备注；导出不含 fuelCounted / importedKeys，更新时必须保留。
        val edited = existing.copy(amount = 310.0, note = "改过金额", fuelCounted = null, importedKeys = null)

        val result = mergeImported(listOf(existing), listOf(importedItem(edited, force = true)))

        assertEquals(1, result.records.size)
        val updated = result.records.single()
        assertEquals("r1", updated.id)
        assertEquals(310.0, updated.amount, 1e-9)
        assertEquals("改过金额", updated.note)
        assertEquals(true, updated.fuelCounted)
        assertEquals(listOf("钱迹:k1"), updated.importedKeys)
        assertEquals(0, result.added)
        assertEquals(1, result.merged)
    }

    @Test
    fun `csv write back adds rows whose id is unknown`() {
        val existing = Record(id = "r1", date = "2026-01-01", category = "停车费", amount = 10.0)
        val added = Record(id = "new-id", date = "2026-02-01", category = "停车费", amount = 12.0)

        val result = mergeImported(listOf(existing), listOf(importedItem(added)))

        assertEquals(2, result.records.size)
        assertEquals(1, result.added)
        assertTrue(result.records.any { it.id == "new-id" })
    }

    @Test
    fun `same day same amount with different qianji ids stays two records`() {
        val a = Record(
            id = "1", date = "2026-01-01", category = "过路费", amount = 25.0,
            source = "钱迹", sourceId = "a",
        )
        val b = a.copy(id = "2", sourceId = "b")
        assertNull(duplicateOf(listOf(a), b))
        assertEquals(2, mergeImported(listOf(a), listOf(importedItem(b))).records.size)
        // 「独立的一笔」可以跳过判重，但同一 id 永远原位更新：账本里不允许出现重复记录 id
        // （保养提醒与记录的关联靠 id，重复 id 会让删除 / 关联错乱）。
        val forced = mergeImported(listOf(a), listOf(importedItem(a, force = true)))
        assertEquals(1, forced.records.size)
        assertEquals(1, forced.merged)
    }

    @Test
    fun `duplicate detection by imported keys source id and signature`() {
        val existing = Record(
            id = "b", date = "2026-01-01", category = "油费", amount = 255.0,
            source = "小熊油耗", importedKeys = listOf("钱迹:k1"),
        )
        val incoming = Record(
            id = "q", date = "2026-01-01", category = "油费", amount = 255.0,
            source = "钱迹", sourceId = "k1",
        )
        assertNotNull(duplicateOf(listOf(existing), incoming))

        val signatureA = Record(id = "x", date = "2026-02-01", category = "停车费", amount = 10.0, projects = "A")
        val signatureB = Record(id = "y", date = "2026-02-01", category = "停车费", amount = 10.0, projects = "A")
        assertNotNull(duplicateOf(listOf(signatureA), signatureB))
        assertNull(duplicateOf(listOf(signatureA), signatureB.copy(projects = "B")))
    }

    @Test
    fun `fuel conflicts require choice per date and support split payments`() {
        val ledger = testLedger()
        val bear = Record(
            id = "b", source = "小熊油耗", sourceId = "1", category = "油费",
            date = "2026-05-01", amount = 255.0, liters = 40.0,
        )
        fun qianji(id: String, amount: Double, date: String = "2026-05-01") = importedItem(
            Record(id = id, source = "钱迹", sourceId = id, category = "油费", date = date, amount = amount),
        )
        val items = listOf(qianji("q1", 200.0), qianji("q2", 100.0))

        val conflicts = fuelImportConflicts(listOf(bear), items)
        assertEquals(1, conflicts.size)
        assertEquals("2026-05-01", conflicts[0].date)
        assertEquals(255.0, conflicts[0].bear, 1e-9)
        assertEquals(300.0, conflicts[0].qianji, 1e-9)
        assertThrows { mergeWithFuelChoices(listOf(bear), items) }

        for ((choice, expected) in listOf("bear" to 255.0, "qianji" to 300.0, "both" to 555.0)) {
            val result = mergeWithFuelChoices(listOf(bear), items, mapOf("2026-05-01" to choice))
            assertEquals(expected, result.records.sumOf { costOf(it, ledger) }, 1e-9)
            assertEquals(3, result.records.size)
            assertEquals(40.0, result.records[0].liters!!, 1e-9)
            assertEquals(0, fuelImportConflicts(result.records, items).size)
            assertEquals(0, mergeWithFuelChoices(result.records, items).added)
        }

        val noConflict = mergeWithFuelChoices(listOf(bear), listOf(qianji("q3", 300.0, "2026-05-02")))
        assertEquals(555.0, noConflict.records.sumOf { costOf(it, ledger) }, 1e-9)
        assertNull(bear.fuelCounted)

        val reverse = mergeWithFuelChoices(
            items.map { it.record },
            listOf(importedItem(bear)),
            mapOf("2026-05-01" to "bear"),
        )
        assertEquals(255.0, reverse.records.sumOf { costOf(it, ledger) }, 1e-9)
        assertEquals(0, fuelImportConflicts(listOf(bear), listOf(qianji("skip", 500.0).copy(exclude = true))).size)
    }

    @Test
    fun `fuel batch choice does not require same date and defaults to bear`() {
        val ledger = testLedger()
        val bear = Record(
            id = "b", category = "油费", source = "小熊油耗", sourceId = "b",
            date = "2026-10-01", amount = 255.0,
        )
        val qianji = importedItem(
            Record(
                id = "q", category = "油费", source = "钱迹", sourceId = "q",
                date = "2026-11-01", amount = 300.0,
            ),
        )
        assertNotNull(fuelBatchConflict(listOf(bear), listOf(qianji)))
        for ((choice, total) in listOf("bear" to 255.0, "qianji" to 300.0, "both" to 555.0)) {
            val merged = mergeFuelBatch(listOf(bear), listOf(qianji), choice)
            assertEquals(2, merged.records.size)
            assertEquals(total, merged.records.sumOf { costOf(it, ledger) }, 1e-9)
        }
        assertEquals(false, mergeFuelBatch(listOf(bear), listOf(qianji)).records.first { it.id == "q" }.fuelCounted)
        assertNull(fuelBatchConflict(listOf(bear), listOf(qianji.copy(exclude = true))))
        assertThrows { mergeFuelBatch(listOf(bear), listOf(qianji), "unknown") }
    }

    @Test
    fun `fuel import rewrites the same record id in place instead of skipping`() {
        // 导出 CSV → 改金额 → 再导回：油费分支必须认「记录编号」原位更新，
        // 不能静默跳过（金额改不回去），也不能写出同 id 的第二条。
        val existing = fuelRecord(
            "2026-10-01", 12_000.0, 40.0,
            amount = 255.0, id = "f1", source = "小熊油耗", sourceId = "b1", fuelCounted = true,
        )
        // 用户只改了金额；CSV 不含 fuelCounted（导出时不写），导回后必须保留原值。
        val edited = existing.copy(amount = 310.0, fuelCounted = null)

        val result = mergeWithFuelChoices(listOf(existing), listOf(importedItem(edited)))

        assertEquals(1, result.records.size)
        val updated = result.records.single()
        assertEquals("f1", updated.id)
        assertEquals(310.0, updated.amount, 1e-9)
        assertEquals(true, updated.fuelCounted)
        assertEquals(0, result.added)
        assertEquals(1, result.merged)
        assertEquals(0, result.skipped)
    }

    @Test
    fun `merge imported counts errors and skips`() {
        val result = mergeImported(
            emptyList(),
            listOf(
                importedItem(Record(id = "a", date = "2026-01-01", category = "停车费", amount = 1.0), error = "bad"),
                importedItem(Record(id = "b", date = "2026-01-01", category = "停车费", amount = 1.0), exclude = true),
                importedItem(Record(id = "c", date = "2026-01-01", category = "停车费", amount = 1.0)),
            ),
        )
        assertEquals(1, result.records.size)
        assertEquals(1, result.added)
        assertEquals(2, result.skipped)
        assertEquals(0, result.merged)
        assertTrue(result.records[0].id == "c")
    }

    @Test
    fun `charging records never enter fuel conflicts`() {
        // 混动车：账本里已有小熊加油记录，再导入一条钱迹充电记录 → 不应弹「油费口径」选择
        val existing = listOf(fuelRecord("2026-01-01", 1000.0, 40.0, source = "小熊油耗", sourceId = "b1"))
        val charging = evRecord("2026-01-01", 1100.0, 20.0, source = "钱迹", sourceId = "q1")
        val items = listOf(importedItem(charging))
        assertTrue(fuelImportConflicts(existing, items).isEmpty())
        assertNull(fuelBatchConflict(existing, items))

        // 对照：真正的钱迹加油记录仍触发冲突
        val fuelQianji = fuelRecord("2026-01-01", 1000.0, 40.0, source = "钱迹", sourceId = "q2")
        assertTrue(fuelImportConflicts(existing, listOf(importedItem(fuelQianji))).isNotEmpty())
    }

    @Test
    fun `apply import policy skips qianji fuel under bear basis`() {
        val items = listOf(
            importedItem(Record(id = "1", date = "2026-01-01", category = "油费", amount = 1.0, source = "钱迹")),
            importedItem(Record(id = "2", date = "2026-01-01", category = "停车费", amount = 1.0, source = "钱迹")),
            importedItem(Record(id = "3", date = "2026-01-01", category = "油费", amount = 1.0, source = "小熊油耗")),
        )
        val policy = applyImportPolicy(items, "bear")
        assertTrue(policy[0].error.isNotEmpty())
        assertEquals("", policy[1].error)
        assertEquals("", policy[2].error)
    }

    private fun assertThrows(block: () -> Unit) {
        try {
            block()
        } catch (e: IllegalArgumentException) {
            return
        }
        throw AssertionError("expected IllegalArgumentException")
    }
}
