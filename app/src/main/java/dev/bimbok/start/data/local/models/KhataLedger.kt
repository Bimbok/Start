package dev.bimbok.start.data.local.models

import dev.bimbok.start.data.local.entities.KhataDirection
import dev.bimbok.start.data.local.entities.KhataEntry
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class KhataPeriodFilter(val label: String) {
    ALL("All"),
    TODAY("Today"),
    MONTH("Month")
}

data class KhataSummary(
    val totalInPaise: Long,
    val totalOutPaise: Long,
    val netCashPaise: Long,
    val receivablePaise: Long,
    val payablePaise: Long
)

data class PersonSummary(
    val displayName: String,
    val gavePaise: Long,
    val tookPaise: Long,
    val netPaise: Long,
    val entryCount: Int,
    val latestTimestamp: Long
)

data class CategoryTotal(
    val category: String,
    val amountPaise: Long,
    val percentage: Int
)

data class PersonAmountInput(
    val personName: String,
    val amountPaise: Long
)

object KhataLedger {

    val PRESET_CATEGORIES = listOf("Food", "Travel", "Bills", "Shopping", "Len-Den", "Salary", "Other")
    val CURRENCY_OPTIONS = listOf("₹", "৳", "$")

    private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("MMM d, HH:mm", Locale.getDefault())

    fun parseAmountToPaise(raw: String): Long? {
        val cleaned = raw.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        val dotCount = cleaned.count { it == '.' }
        if (dotCount > 1) return null
        val parts = cleaned.split('.')
        val wholeStr = parts[0].ifEmpty { "0" }
        val whole = wholeStr.toLongOrNull() ?: return null
        if (whole < 0L) return null
        val fracStr = parts.getOrNull(1) ?: ""
        if (fracStr.length > 2) return null
        if (fracStr.any { !it.isDigit() }) return null
        val paisePart = when (fracStr.length) {
            0 -> 0L
            1 -> (fracStr.toLongOrNull() ?: return null) * 10L
            else -> fracStr.toLongOrNull() ?: return null
        }
        val total = whole * 100L + paisePart
        return total.takeIf { it > 0L }
    }

    fun formatPaiseForInput(paise: Long): String {
        val absVal = abs(paise)
        val whole = absVal / 100L
        val frac = (absVal % 100L).toInt()
        return if (frac == 0) whole.toString() else String.format(Locale.US, "%d.%02d", whole, frac)
    }

    fun formatAmount(
        paise: Long,
        currency: String = "₹",
        includeSign: Boolean = false
    ): String {
        val sign = when {
            paise < 0L -> "-"
            includeSign && paise > 0L -> "+"
            else -> ""
        }
        val absVal = abs(paise)
        val whole = absVal / 100L
        val frac = (absVal % 100L).toInt()
        val grouped = formatGroupedNumber(whole)
        val numberStr = if (frac == 0) grouped else "$grouped.${String.format(Locale.US, "%02d", frac)}"
        return "$sign$currency$numberStr"
    }

    private fun formatGroupedNumber(whole: Long): String {
        val raw = whole.toString()
        if (raw.length <= 3) return raw
        val sb = StringBuilder(raw.length + raw.length / 3)
        var count = 0
        for (i in raw.length - 1 downTo 0) {
            if (count > 0 && count % 3 == 0) sb.append(',')
            sb.append(raw[i])
            count++
        }
        return sb.reverse().toString()
    }

    fun filterEntries(
        entries: List<KhataEntry>,
        query: String = "",
        directionFilter: KhataDirection? = null,
        periodFilter: KhataPeriodFilter = KhataPeriodFilter.ALL,
        selectedMonth: YearMonth = YearMonth.now(),
        zone: ZoneId = ZoneId.systemDefault(),
        now: Long = System.currentTimeMillis()
    ): List<KhataEntry> {
        val trimmedQuery = query.trim()
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        return entries.filter { entry ->
            val matchesDir = directionFilter == null || entry.direction == directionFilter
            if (!matchesDir) return@filter false

            val entryDate = Instant.ofEpochMilli(entry.timestamp).atZone(zone).toLocalDate()
            val matchesPeriod = when (periodFilter) {
                KhataPeriodFilter.ALL -> true
                KhataPeriodFilter.TODAY -> entryDate == today
                KhataPeriodFilter.MONTH -> YearMonth.from(entryDate) == selectedMonth
            }
            if (!matchesPeriod) return@filter false

            if (trimmedQuery.isNotEmpty()) {
                entry.title.contains(trimmedQuery, ignoreCase = true) ||
                    entry.personName.contains(trimmedQuery, ignoreCase = true) ||
                    entry.category.contains(trimmedQuery, ignoreCase = true)
            } else {
                true
            }
        }
    }

    fun summarize(
        cashbookEntries: List<KhataEntry>,
        peopleEntries: List<KhataEntry> = cashbookEntries
    ): KhataSummary {
        var totalIn = 0L
        var totalOut = 0L
        cashbookEntries.forEach { entry ->
            if (entry.affectsCashbook) {
                if (entry.direction == KhataDirection.IN) totalIn += entry.amountPaise
                else totalOut += entry.amountPaise
            }
        }

        val people = groupByPerson(peopleEntries)
        var receivable = 0L
        var payable = 0L
        people.forEach { person ->
            if (person.netPaise > 0L) receivable += person.netPaise
            else if (person.netPaise < 0L) payable += abs(person.netPaise)
        }

        return KhataSummary(
            totalInPaise = totalIn,
            totalOutPaise = totalOut,
            netCashPaise = totalIn - totalOut,
            receivablePaise = receivable,
            payablePaise = payable
        )
    }

    fun groupByPerson(entries: List<KhataEntry>): List<PersonSummary> {
        val grouped = linkedMapOf<String, MutableList<KhataEntry>>()
        entries.forEach { entry ->
            val clean = entry.personName.trim()
            if (clean.isNotEmpty()) {
                grouped.getOrPut(clean.lowercase(Locale.getDefault())) { mutableListOf() }.add(entry)
            }
        }
        return grouped.values.map { list ->
            val latest = list.maxBy { it.timestamp }
            var gave = 0L
            var took = 0L
            list.forEach { item ->
                if (item.direction == KhataDirection.OUT) gave += item.amountPaise
                else took += item.amountPaise
            }
            PersonSummary(
                displayName = latest.personName.trim(),
                gavePaise = gave,
                tookPaise = took,
                netPaise = gave - took,
                entryCount = list.size,
                latestTimestamp = latest.timestamp
            )
        }.sortedWith(
            compareByDescending<PersonSummary> { it.netPaise != 0L }
                .thenByDescending { abs(it.netPaise) }
                .thenByDescending { it.latestTimestamp }
        )
    }

    fun categoryBreakdown(
        entries: List<KhataEntry>,
        direction: KhataDirection
    ): List<CategoryTotal> {
        val matching = entries.filter { it.direction == direction && it.affectsCashbook }
        val total = matching.sumOf { it.amountPaise }
        if (total <= 0L) return emptyList()

        return matching
            .groupBy { it.category.trim().ifEmpty { "Uncategorized" } }
            .map { (cat, list) ->
                val sum = list.sumOf { it.amountPaise }
                val pct = ((sum.toDouble() / total.toDouble()) * 100.0).roundToInt().coerceIn(0, 100)
                CategoryTotal(category = cat, amountPaise = sum, percentage = pct)
            }
            .sortedByDescending { it.amountPaise }
    }

    fun buildSettlementEntry(
        person: PersonSummary,
        now: Long = System.currentTimeMillis()
    ): KhataEntry? {
        if (person.netPaise == 0L) return null
        val direction = if (person.netPaise > 0L) KhataDirection.IN else KhataDirection.OUT
        return KhataEntry(
            direction = direction,
            amountPaise = abs(person.netPaise),
            title = "Settled with ${person.displayName}",
            personName = person.displayName,
            category = "Len-Den",
            timestamp = now,
            isSettlement = true,
            affectsCashbook = true
        )
    }

    fun buildSplitEntries(
        totalPaise: Long,
        title: String,
        category: String,
        paidByMe: Boolean,
        paidByOtherName: String,
        includeMe: Boolean,
        friends: List<String>,
        timestamp: Long = System.currentTimeMillis()
    ): List<KhataEntry> {
        val cleanFriends = friends.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase(Locale.getDefault()) }
        val participantCount = (if (includeMe) 1 else 0) + cleanFriends.size
        if (totalPaise <= 0L || participantCount <= 0) return emptyList()

        val cleanTitle = title.trim().ifEmpty { "Shared expense" }
        val cleanCat = category.trim().ifEmpty { "Len-Den" }
        val baseShare = totalPaise / participantCount
        val remainder = (totalPaise % participantCount).toInt()

        if (paidByMe) {
            val result = mutableListOf<KhataEntry>()
            var remLeft = remainder
            if (includeMe) {
                val share = baseShare + if (remLeft-- > 0) 1L else 0L
                result += KhataEntry(
                    direction = KhataDirection.OUT,
                    amountPaise = share,
                    title = "$cleanTitle (My share)",
                    personName = "",
                    category = cleanCat,
                    timestamp = timestamp,
                    affectsCashbook = true
                )
            }
            cleanFriends.forEach { friend ->
                val share = baseShare + if (remLeft-- > 0) 1L else 0L
                result += KhataEntry(
                    direction = KhataDirection.OUT,
                    amountPaise = share,
                    title = "Split: $cleanTitle",
                    personName = friend,
                    category = cleanCat,
                    timestamp = timestamp,
                    affectsCashbook = true
                )
            }
            return result
        }

        // Paid by someone else: track what "Me" owes the payer (does not inflate cash income)
        val payer = paidByOtherName.trim()
        if (!includeMe || payer.isEmpty()) return emptyList()
        val myShare = baseShare + if (remainder > 0) 1L else 0L
        return listOf(
            KhataEntry(
                direction = KhataDirection.IN,
                amountPaise = myShare,
                title = "Split: $cleanTitle (Paid by $payer)",
                personName = payer,
                category = cleanCat,
                timestamp = timestamp,
                affectsCashbook = false
            )
        )
    }

    fun buildMultiPersonEntries(
        direction: KhataDirection,
        title: String,
        category: String,
        items: List<PersonAmountInput>,
        mySharePaise: Long = 0L,
        affectsCashbook: Boolean = true,
        timestamp: Long = System.currentTimeMillis()
    ): List<KhataEntry> {
        val validItems = items
            .mapNotNull { item ->
                val cleanName = item.personName.trim()
                if (cleanName.isNotEmpty() && item.amountPaise > 0L) {
                    PersonAmountInput(cleanName, item.amountPaise)
                } else {
                    null
                }
            }
        if (validItems.isEmpty() && (direction != KhataDirection.OUT || mySharePaise <= 0L)) {
            return emptyList()
        }

        val cleanTitle = title.trim().ifEmpty {
            when {
                direction == KhataDirection.OUT -> "Group spend"
                affectsCashbook -> "Received from group"
                else -> "Paid on my behalf"
            }
        }
        val cleanCat = category.trim().ifEmpty { "Len-Den" }
        val result = mutableListOf<KhataEntry>()

        if (direction == KhataDirection.OUT && mySharePaise > 0L) {
            result += KhataEntry(
                direction = KhataDirection.OUT,
                amountPaise = mySharePaise,
                title = "$cleanTitle (My share)",
                personName = "",
                category = cleanCat,
                timestamp = timestamp,
                affectsCashbook = true
            )
        }

        validItems.forEach { item ->
            result += KhataEntry(
                direction = direction,
                amountPaise = item.amountPaise,
                title = cleanTitle,
                personName = item.personName,
                category = cleanCat,
                timestamp = timestamp,
                affectsCashbook = affectsCashbook
            )
        }
        return result
    }

    fun formatPersonShareText(
        person: PersonSummary,
        entries: List<KhataEntry>,
        currency: String = "₹",
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        val statusLine = when {
            person.netPaise > 0L -> "Net due to receive: ${formatAmount(person.netPaise, currency)}"
            person.netPaise < 0L -> "Net to pay: ${formatAmount(abs(person.netPaise), currency)}"
            else -> "Account settled (${formatAmount(0L, currency)})"
        }
        val sb = StringBuilder()
        sb.appendLine("Khata Summary - ${person.displayName}")
        sb.appendLine("Gave: ${formatAmount(person.gavePaise, currency)} | Took: ${formatAmount(person.tookPaise, currency)}")
        sb.appendLine(statusLine)
        if (entries.isNotEmpty()) {
            sb.appendLine("---")
            entries.sortedByDescending { it.timestamp }.take(20).forEach { entry ->
                val date = Instant.ofEpochMilli(entry.timestamp).atZone(zone).toLocalDateTime().format(shortDateFormatter)
                val tag = if (entry.direction == KhataDirection.OUT) "Gave" else "Took"
                val note = entry.title.trim().ifEmpty { entry.category.ifEmpty { "-" } }
                sb.appendLine("$date • $tag ${formatAmount(entry.amountPaise, currency)} ($note)")
            }
        }
        return sb.toString().trim()
    }

    fun exportCsv(
        entries: List<KhataEntry>,
        currency: String = "₹",
        zone: ZoneId = ZoneId.systemDefault()
    ): String {
        val sb = StringBuilder()
        sb.appendLine("Date,Type,Amount ($currency),Title,Person,Category,Cashbook,Settlement")
        entries.sortedByDescending { it.timestamp }.forEach { entry ->
            val date = Instant.ofEpochMilli(entry.timestamp).atZone(zone).toLocalDateTime().format(dateTimeFormatter)
            val amount = formatPaiseForInput(entry.amountPaise)
            sb.appendLine(
                listOf(
                    csvCell(date),
                    csvCell(entry.direction.name),
                    csvCell(amount),
                    csvCell(entry.title),
                    csvCell(entry.personName),
                    csvCell(entry.category),
                    csvCell(if (entry.affectsCashbook) "Yes" else "No"),
                    csvCell(if (entry.isSettlement) "Yes" else "No")
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun csvCell(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
