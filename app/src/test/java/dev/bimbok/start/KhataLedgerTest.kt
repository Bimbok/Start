package dev.bimbok.start

import dev.bimbok.start.data.local.entities.KhataDirection
import dev.bimbok.start.data.local.entities.KhataEntry
import dev.bimbok.start.data.local.models.KhataLedger
import dev.bimbok.start.data.local.models.KhataPeriodFilter
import dev.bimbok.start.data.local.models.PersonAmountInput
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

class KhataLedgerTest {

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0): Long =
        LocalDateTime.of(year, month, day, hour, minute)
            .atZone(ZoneId.systemDefault())
            .toInstant()
            .toEpochMilli()

    @Test
    fun parseAndFormatAmount_handlesDecimalsCommasAndSigns() {
        assertEquals(15000L, KhataLedger.parseAmountToPaise("150"))
        assertEquals(15050L, KhataLedger.parseAmountToPaise("150.5"))
        assertEquals(125075L, KhataLedger.parseAmountToPaise("1,250.75"))
        assertNull(KhataLedger.parseAmountToPaise("0"))
        assertNull(KhataLedger.parseAmountToPaise("12.345"))
        assertNull(KhataLedger.parseAmountToPaise("abc"))

        assertEquals("₹150", KhataLedger.formatAmount(15000L, "₹"))
        assertEquals("+₹1,250.50", KhataLedger.formatAmount(125050L, "₹", includeSign = true))
        assertEquals("-৳42.05", KhataLedger.formatAmount(-4205L, "৳", includeSign = true))
    }

    @Test
    fun summarizeAndGroupByPerson_tracksCashbookAndBalancesAccurately() {
        val t1 = millis(2026, 12, 1, 10)
        val t2 = millis(2026, 12, 2, 11)
        val t3 = millis(2026, 12, 2, 14)
        val t4 = millis(2026, 12, 2, 16)

        val entries = listOf(
            KhataEntry(id = 1, direction = KhataDirection.IN, amountPaise = 5000_00L, title = "Pocket money", timestamp = t1),
            KhataEntry(id = 2, direction = KhataDirection.OUT, amountPaise = 800_00L, title = "Paid mess", personName = "Rahul", timestamp = t2),
            KhataEntry(id = 3, direction = KhataDirection.IN, amountPaise = 300_00L, title = "Returned", personName = "rahul", timestamp = t3),
            KhataEntry(id = 4, direction = KhataDirection.IN, amountPaise = 200_00L, title = "Dinner share", personName = "Amit", timestamp = t4, affectsCashbook = false)
        )

        val summary = KhataLedger.summarize(entries)
        assertEquals(5300_00L, summary.totalInPaise)
        assertEquals(800_00L, summary.totalOutPaise)
        assertEquals(4500_00L, summary.netCashPaise)
        assertEquals(500_00L, summary.receivablePaise)
        assertEquals(200_00L, summary.payablePaise)

        val people = KhataLedger.groupByPerson(entries)
        assertEquals(2, people.size)
        val rahul = people.first { it.displayName.equals("Rahul", ignoreCase = true) }
        assertEquals(800_00L, rahul.gavePaise)
        assertEquals(300_00L, rahul.tookPaise)
        assertEquals(500_00L, rahul.netPaise)

        val settleRahul = KhataLedger.buildSettlementEntry(rahul, t4)
        assertNotNull(settleRahul)
        assertEquals(KhataDirection.IN, settleRahul!!.direction)
        assertEquals(500_00L, settleRahul.amountPaise)
        assertTrue(settleRahul.isSettlement)

        val settledPeople = KhataLedger.groupByPerson(entries + settleRahul)
        assertEquals(0L, settledPeople.first { it.displayName.equals("Rahul", ignoreCase = true) }.netPaise)
    }

    @Test
    fun splitExpense_distributesRemainderExactToPaise() {
        val paidByMeEntries = KhataLedger.buildSplitEntries(
            totalPaise = 100_00L,
            title = "Pizza",
            category = "Food",
            paidByMe = true,
            paidByOtherName = "",
            includeMe = true,
            friends = listOf("Rahul", "Amit")
        )
        assertEquals(3, paidByMeEntries.size)
        assertEquals(100_00L, paidByMeEntries.sumOf { it.amountPaise })
        assertTrue(paidByMeEntries.all { it.direction == KhataDirection.OUT && it.affectsCashbook })

        val paidByFriendEntries = KhataLedger.buildSplitEntries(
            totalPaise = 300_00L,
            title = "Cab",
            category = "Travel",
            paidByMe = false,
            paidByOtherName = "Rahul",
            includeMe = true,
            friends = listOf("Rahul", "Amit")
        )
        assertEquals(1, paidByFriendEntries.size)
        assertEquals(100_00L, paidByFriendEntries.first().amountPaise)
        assertEquals(KhataDirection.IN, paidByFriendEntries.first().direction)
        assertEquals("Rahul", paidByFriendEntries.first().personName)
        assertEquals(false, paidByFriendEntries.first().affectsCashbook)
    }

    @Test
    fun filtersBreakdownAndExportCsv_workCleanly() {
        val nov = millis(2026, 11, 15, 9)
        val dec1 = millis(2026, 12, 2, 10)
        val dec2 = millis(2026, 12, 2, 15)
        val entries = listOf(
            KhataEntry(id = 1, direction = KhataDirection.OUT, amountPaise = 100_00L, title = "Bus", category = "Travel", timestamp = nov),
            KhataEntry(id = 2, direction = KhataDirection.OUT, amountPaise = 300_00L, title = "Lunch, coffee", category = "Food", personName = "Amit", timestamp = dec1),
            KhataEntry(id = 3, direction = KhataDirection.OUT, amountPaise = 100_00L, title = "Tea", category = "Food", timestamp = dec2)
        )

        val monthOnly = KhataLedger.filterEntries(
            entries = entries,
            periodFilter = KhataPeriodFilter.MONTH,
            selectedMonth = YearMonth.of(2026, 12),
            now = dec2
        )
        assertEquals(2, monthOnly.size)

        val todayOnly = KhataLedger.filterEntries(
            entries = entries,
            query = "amit",
            periodFilter = KhataPeriodFilter.TODAY,
            now = dec2
        )
        assertEquals(1, todayOnly.size)
        assertEquals(2L, todayOnly.first().id)

        val breakdown = KhataLedger.categoryBreakdown(monthOnly, KhataDirection.OUT)
        assertEquals(1, breakdown.size)
        assertEquals("Food", breakdown.first().category)
        assertEquals(400_00L, breakdown.first().amountPaise)
        assertEquals(100, breakdown.first().percentage)

        val csv = KhataLedger.exportCsv(entries.take(2), "₹")
        assertTrue(csv.contains("\"Lunch, coffee\""))
        assertTrue(csv.contains("\"300\""))
    }

    @Test
    fun multiPersonEntries_handlesUnequalOutAndReverseInFlows() {
        val t = millis(2026, 12, 3, 19)
        val gaveOut = KhataLedger.buildMultiPersonEntries(
            direction = KhataDirection.OUT,
            title = "Trip",
            category = "Travel",
            items = listOf(
                PersonAmountInput("Bongaon", 120_00L),
                PersonAmountInput("Amit", 80_00L)
            ),
            mySharePaise = 100_00L,
            timestamp = t
        )
        assertEquals(3, gaveOut.size)
        val outSummary = KhataLedger.summarize(gaveOut)
        assertEquals(300_00L, outSummary.totalOutPaise)
        assertEquals(200_00L, outSummary.receivablePaise)

        val receivedIn = KhataLedger.buildMultiPersonEntries(
            direction = KhataDirection.IN,
            title = "Pool",
            category = "Len-Den",
            items = listOf(
                PersonAmountInput("Bongaon", 150_00L),
                PersonAmountInput("Amit", 50_00L)
            ),
            affectsCashbook = true,
            timestamp = t
        )
        assertEquals(2, receivedIn.size)
        val inSummary = KhataLedger.summarize(receivedIn)
        assertEquals(200_00L, inSummary.totalInPaise)
        assertEquals(200_00L, inSummary.payablePaise)

        val combinedSummary = KhataLedger.summarize(gaveOut + receivedIn)
        assertEquals(200_00L, combinedSummary.totalInPaise)
        assertEquals(300_00L, combinedSummary.totalOutPaise)
        val people = KhataLedger.groupByPerson(gaveOut + receivedIn)
        val bongaon = people.first { it.displayName == "Bongaon" }
        val amit = people.first { it.displayName == "Amit" }
        assertEquals(-30_00L, bongaon.netPaise) // gave 120, took 150 -> owe 30 to Bongaon
        assertEquals(30_00L, amit.netPaise) // gave 80, took 50 -> get 30 from Amit
    }
}
