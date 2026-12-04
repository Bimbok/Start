package dev.bimbok.start.ui.khata

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.bimbok.start.data.local.entities.KhataDirection
import dev.bimbok.start.data.local.entities.KhataEntry
import dev.bimbok.start.data.local.models.KhataLedger
import dev.bimbok.start.data.local.models.PersonAmountInput
import dev.bimbok.start.data.local.models.PersonSummary
import dev.bimbok.start.ui.components.AppIcons
import dev.bimbok.start.ui.components.ChipSelectorRow
import dev.bimbok.start.ui.components.FormatUtils
import dev.bimbok.start.ui.components.MetaBadge
import dev.bimbok.start.ui.components.StartBottomSheet
import dev.bimbok.start.ui.components.StartPrimaryButton
import dev.bimbok.start.ui.components.StartTextField
import dev.bimbok.start.ui.components.StringChipStrip
import kotlin.math.abs

private val AMOUNT_DRAFT_REGEX = Regex("^\\d*(\\.\\d{0,2})?$")

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun KhataEntryBottomSheet(
    entry: KhataEntry?,
    initialDirection: KhataDirection,
    initialPersonName: String,
    initialViewMode: Boolean,
    knownPeople: List<String>,
    knownCategories: List<String>,
    currency: String,
    sheetState: SheetState,
    onDismiss: () -> Unit,
    onOpenSplit: () -> Unit,
    onSave: (KhataDirection, Long, String, String, String, Long, Boolean) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val context = LocalContext.current
    var isViewMode by remember(entry?.id, initialViewMode) { mutableStateOf(initialViewMode && entry != null) }
    var direction by remember(entry?.id, initialDirection) {
        mutableStateOf(entry?.direction ?: initialDirection)
    }
    var amountText by remember(entry?.id) {
        mutableStateOf(entry?.let { KhataLedger.formatPaiseForInput(it.amountPaise) } ?: "")
    }
    var title by remember(entry?.id) { mutableStateOf(entry?.title ?: "") }
    var personName by remember(entry?.id, initialPersonName) {
        mutableStateOf(entry?.personName ?: initialPersonName)
    }
    var category by remember(entry?.id) { mutableStateOf(entry?.category ?: "") }
    var timestamp by remember(entry?.id) { mutableLongStateOf(entry?.timestamp ?: System.currentTimeMillis()) }
    var affectsCashbook by remember(entry?.id) { mutableStateOf(entry?.affectsCashbook ?: true) }

    val sheetTitle = when {
        isViewMode -> "ENTRY DETAILS"
        entry != null -> "EDIT ENTRY"
        else -> "NEW ENTRY"
    }

    StartBottomSheet(
        title = sheetTitle,
        isViewMode = isViewMode,
        useGradientTitle = entry == null || isViewMode,
        sheetState = sheetState,
        onDismiss = onDismiss,
        onEditMode = { isViewMode = false }
    ) {
        if (isViewMode && entry != null) {
            val amountColor = if (entry.direction == KhataDirection.IN) {
                MaterialTheme.colorScheme.tertiary
            } else {
                MaterialTheme.colorScheme.error
            }
            Text(
                text = KhataLedger.formatAmount(
                    if (entry.direction == KhataDirection.OUT) -entry.amountPaise else entry.amountPaise,
                    currency = currency,
                    includeSign = true
                ),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.Black,
                color = amountColor
            )
            if (entry.title.isNotEmpty()) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MetaBadge(
                    text = if (entry.direction == KhataDirection.IN) "Money In" else "Money Out",
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                )
                if (entry.personName.isNotEmpty()) {
                    MetaBadge(
                        text = if (entry.direction == KhataDirection.IN) "From ${entry.personName}" else "To ${entry.personName}",
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
                if (entry.category.isNotEmpty()) {
                    MetaBadge(
                        text = entry.category,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (entry.isSettlement) {
                    MetaBadge(
                        text = "Settled",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
                if (!entry.affectsCashbook) {
                    MetaBadge(
                        text = "Credit only",
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                text = FormatUtils.formatNoteDate(entry.timestamp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (onDelete != null) {
                TextButton(
                    onClick = onDelete,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("DELETE ENTRY", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            if (entry == null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    AssistChip(
                        onClick = onOpenSplit,
                        label = { Text("Split / Multi-person") },
                        leadingIcon = {
                            Icon(AppIcons.CallSplit, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    )
                }
            }

            SegmentedOptionRow(
                label = "TYPE",
                selected = direction,
                onSelect = { direction = it },
                options = listOf(
                    SegmentedOption(
                        value = KhataDirection.OUT,
                        title = "Money Out",
                        subtitle = "Spent / Gave",
                        icon = AppIcons.ArrowUp,
                        accentContainerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                        accentContentColor = MaterialTheme.colorScheme.onErrorContainer,
                        accentBorderColor = MaterialTheme.colorScheme.error
                    ),
                    SegmentedOption(
                        value = KhataDirection.IN,
                        title = "Money In",
                        subtitle = "Got / Took",
                        icon = AppIcons.ArrowDown,
                        accentContainerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f),
                        accentContentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        accentBorderColor = MaterialTheme.colorScheme.tertiary
                    )
                )
            )

            StartTextField(
                value = amountText,
                onValueChange = { if (isValidAmountDraft(it)) amountText = it },
                label = "Amount ($currency)",
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next
                )
            )

            StartTextField(
                value = title,
                onValueChange = { title = it },
                label = "Description / Note",
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next
                )
            )

            StartTextField(
                value = personName,
                onValueChange = { personName = it },
                label = "Person (Optional — who gave / took)",
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                )
            )

            if (knownPeople.isNotEmpty()) {
                StringChipStrip(
                    options = knownPeople,
                    selectedValue = personName,
                    onSelect = { personName = it }
                )
            }

            StartTextField(
                value = category,
                onValueChange = { category = it },
                label = "Category (Optional)",
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done
                )
            )

            StringChipStrip(
                options = knownCategories,
                selectedValue = category,
                onSelect = { category = it }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Date & Time",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = {
                        FormatUtils.showDateTimePicker(context, timestamp) { picked ->
                            timestamp = picked
                        }
                    }
                ) {
                    Text(FormatUtils.formatNoteDate(timestamp), fontWeight = FontWeight.Bold)
                }
            }

            if (personName.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Include in Cashbook In/Out",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Turn off for pure IOU / credit tracking",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = affectsCashbook,
                        onCheckedChange = { affectsCashbook = it }
                    )
                }
            }

            val parsedPaise = KhataLedger.parseAmountToPaise(amountText)
            StartPrimaryButton(
                text = if (entry != null) "SAVE CHANGES" else "ADD ENTRY",
                enabled = parsedPaise != null,
                onClick = {
                    val finalPaise = parsedPaise ?: return@StartPrimaryButton
                    val effectiveCashbook = if (personName.isBlank()) true else affectsCashbook
                    onSave(direction, finalPaise, title, personName, category, timestamp, effectiveCashbook)
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonLedgerSheet(
    person: PersonSummary,
    entries: List<KhataEntry>,
    currency: String,
    sheetState: SheetState,
    onDismiss: () -> Unit,
    onQuickAdd: (KhataDirection) -> Unit,
    onSettleUp: () -> Unit,
    onShare: () -> Unit,
    onEntryClick: (KhataEntry) -> Unit,
    onDeleteEntry: (KhataEntry) -> Unit
) {
    val netColor = when {
        person.netPaise > 0L -> MaterialTheme.colorScheme.tertiary
        person.netPaise < 0L -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusText = when {
        person.netPaise > 0L -> "You will get ${KhataLedger.formatAmount(person.netPaise, currency)}"
        person.netPaise < 0L -> "You will give ${KhataLedger.formatAmount(abs(person.netPaise), currency)}"
        else -> "Settled (${KhataLedger.formatAmount(0L, currency)})"
    }

    StartBottomSheet(
        title = person.displayName.uppercase(),
        isViewMode = true,
        useGradientTitle = true,
        sheetState = sheetState,
        onDismiss = onDismiss,
        onEditMode = {}
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = statusText,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Black,
                color = netColor
            )
            Text(
                text = "Gave: ${KhataLedger.formatAmount(person.gavePaise, currency)}  •  Took: ${KhataLedger.formatAmount(person.tookPaise, currency)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AssistChip(
                onClick = { onQuickAdd(KhataDirection.OUT) },
                label = { Text("+ Gave") },
                leadingIcon = { Icon(AppIcons.ArrowUp, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            AssistChip(
                onClick = { onQuickAdd(KhataDirection.IN) },
                label = { Text("+ Took") },
                leadingIcon = { Icon(AppIcons.ArrowDown, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
            if (person.netPaise != 0L) {
                AssistChip(
                    onClick = onSettleUp,
                    label = { Text("Settle Up") }
                )
            }
            AssistChip(
                onClick = onShare,
                label = { Text("Share") },
                leadingIcon = { Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp)) }
            )
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        if (entries.isEmpty()) {
            Text(
                text = "No entries recorded.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                entries.forEach { item ->
                    val isOut = item.direction == KhataDirection.OUT
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceContainer, MaterialTheme.shapes.medium)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = item.title.ifEmpty { if (isOut) "You gave" else "They gave" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = FormatUtils.formatNoteDate(item.timestamp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { onEntryClick(item) }) {
                            Text(
                                text = "${if (isOut) "Gave " else "Took "}${KhataLedger.formatAmount(item.amountPaise, currency)}",
                                color = if (isOut) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        IconButton(
                            onClick = { onDeleteEntry(item) },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
}

private enum class SplitMode(val label: String) {
    EQUAL("Equal Split"),
    MULTI_OUT("I Gave"),
    MULTI_IN("They Gave Me")
}

private data class MultiPersonDraft(
    val name: String = "",
    val amount: String = ""
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SplitExpenseSheet(
    knownPeople: List<String>,
    knownCategories: List<String>,
    currency: String,
    sheetState: SheetState,
    onDismiss: () -> Unit,
    onCreateSplit: (
        totalPaise: Long,
        title: String,
        category: String,
        paidByMe: Boolean,
        paidByOtherName: String,
        includeMe: Boolean,
        friends: List<String>,
        timestamp: Long
    ) -> Unit,
    onCreateMulti: (
        direction: KhataDirection,
        title: String,
        category: String,
        items: List<PersonAmountInput>,
        mySharePaise: Long,
        affectsCashbook: Boolean,
        timestamp: Long
    ) -> Unit
) {
    var mode by remember { mutableStateOf(SplitMode.EQUAL) }
    var totalText by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Food") }
    var paidByMe by remember { mutableStateOf(true) }
    var paidByOther by remember { mutableStateOf("") }
    var includeMe by remember { mutableStateOf(true) }
    val selectedFriends = remember { mutableStateListOf<String>() }
    var customFriendText by remember { mutableStateOf("") }

    var myShareText by remember { mutableStateOf("") }
    var inAffectsCashbook by remember { mutableStateOf(true) }
    val multiRows = remember { mutableStateListOf(MultiPersonDraft(), MultiPersonDraft()) }

    StartBottomSheet(
        title = "SPLIT & MULTI-PERSON",
        isViewMode = false,
        useGradientTitle = true,
        sheetState = sheetState,
        onDismiss = onDismiss,
        onEditMode = {}
    ) {
        ChipSelectorRow(
            label = "MODE",
            options = SplitMode.entries,
            selected = mode,
            optionLabel = { it.label },
            onSelect = { mode = it },
            scrollable = true
        )

        if (mode == SplitMode.EQUAL) {
            StartTextField(
                value = totalText,
                onValueChange = { if (isValidAmountDraft(it)) totalText = it },
                label = "Total Bill Amount ($currency)",
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next
                )
            )
        }

        StartTextField(
            value = title,
            onValueChange = { title = it },
            label = when (mode) {
                SplitMode.EQUAL -> "What was this for? (e.g. Dinner, Cab)"
                SplitMode.MULTI_OUT -> "Note (e.g. Trip spend, Market)"
                SplitMode.MULTI_IN -> "Note (e.g. Pool money, Repayments)"
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Next
            )
        )

        StringChipStrip(
            options = knownCategories,
            selectedValue = category,
            onSelect = { category = it },
            toggleOffOnReselect = false
        )

        if (mode == SplitMode.EQUAL) {
            SegmentedOptionRow(
                label = "PAID BY",
                selected = paidByMe,
                onSelect = {
                    paidByMe = it
                    if (!it) includeMe = true
                },
                options = listOf(
                    SegmentedOption(
                        value = true,
                        title = "Paid by Me",
                        subtitle = "Others owe me"
                    ),
                    SegmentedOption(
                        value = false,
                        title = "Someone Else",
                        subtitle = "I owe my share"
                    )
                )
            )

            if (!paidByMe) {
                StartTextField(
                    value = paidByOther,
                    onValueChange = { paidByOther = it },
                    label = "Who paid?",
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words)
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "PARTICIPANTS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = includeMe,
                        onClick = { if (paidByMe) includeMe = !includeMe },
                        label = { Text("Me") }
                    )
                    knownPeople.forEach { person ->
                        val isSelected = selectedFriends.any { it.equals(person, ignoreCase = true) }
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected) {
                                    selectedFriends.removeAll { it.equals(person, ignoreCase = true) }
                                } else {
                                    selectedFriends.add(person)
                                }
                                if (!paidByMe && paidByOther.isBlank()) {
                                    paidByOther = person
                                }
                            },
                            label = { Text(person) }
                        )
                    }
                    selectedFriends
                        .filter { friend -> knownPeople.none { it.equals(friend, ignoreCase = true) } }
                        .forEach { added ->
                            FilterChip(
                                selected = true,
                                onClick = { selectedFriends.remove(added) },
                                label = { Text(added) }
                            )
                        }
                }

                StartTextField(
                    value = customFriendText,
                    onValueChange = { customFriendText = it },
                    label = "Add person name",
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    trailingIcon = {
                        if (customFriendText.isNotBlank()) {
                            IconButton(onClick = {
                                val name = customFriendText.trim()
                                if (selectedFriends.none { it.equals(name, ignoreCase = true) }) {
                                    selectedFriends.add(name)
                                }
                                if (!paidByMe && paidByOther.isBlank()) paidByOther = name
                                customFriendText = ""
                            }) {
                                Icon(Icons.Default.Add, contentDescription = "Add person")
                            }
                        }
                    }
                )
            }

            val allFriendsForCount = if (!paidByMe && paidByOther.isNotBlank() &&
                selectedFriends.none { it.equals(paidByOther.trim(), ignoreCase = true) }
            ) {
                selectedFriends + paidByOther.trim()
            } else {
                selectedFriends.toList()
            }

            val totalPaise = KhataLedger.parseAmountToPaise(totalText)
            val count = (if (includeMe) 1 else 0) + allFriendsForCount.size
            if (totalPaise != null && count > 0) {
                val perPerson = totalPaise / count
                Text(
                    text = "Split across $count ${if (count == 1) "person" else "people"} (~${KhataLedger.formatAmount(perPerson, currency)} each)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            val isValid = totalPaise != null &&
                count >= 2 &&
                (paidByMe || (paidByOther.isNotBlank() && includeMe))

            StartPrimaryButton(
                text = "CREATE SPLIT",
                enabled = isValid,
                onClick = {
                    val finalTotal = totalPaise ?: return@StartPrimaryButton
                    onCreateSplit(
                        finalTotal,
                        title,
                        category,
                        paidByMe,
                        paidByOther,
                        includeMe,
                        allFriendsForCount,
                        System.currentTimeMillis()
                    )
                }
            )
        } else {
            val isOut = mode == SplitMode.MULTI_OUT

            if (isOut) {
                StartTextField(
                    value = myShareText,
                    onValueChange = { if (isValidAmountDraft(it)) myShareText = it },
                    label = "My share ($currency, optional)",
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    )
                )
            }

            MultiPersonAmountEditor(
                rows = multiRows,
                knownPeople = knownPeople,
                currency = currency
            )

            if (!isOut) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Add to Cashbook Total In",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (inAffectsCashbook) {
                                "Cash received by me (you will owe them back)"
                            } else {
                                "They paid on my behalf (I owe them, no Cash In)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = inAffectsCashbook,
                        onCheckedChange = { inAffectsCashbook = it }
                    )
                }
            }

            val validItems = multiRows.mapNotNull { row ->
                val cleanName = row.name.trim()
                val paise = KhataLedger.parseAmountToPaise(row.amount)
                if (cleanName.isNotEmpty() && paise != null) PersonAmountInput(cleanName, paise) else null
            }
            val mySharePaise = if (isOut) KhataLedger.parseAmountToPaise(myShareText) ?: 0L else 0L
            val totalGroupPaise = validItems.sumOf { it.amountPaise } + mySharePaise

            if (totalGroupPaise > 0L) {
                val summaryPrefix = when {
                    isOut -> "Total Out"
                    inAffectsCashbook -> "Total In"
                    else -> "Total Payable"
                }
                Text(
                    text = "$summaryPrefix: ${KhataLedger.formatAmount(totalGroupPaise, currency)} (${validItems.size} ${if (validItems.size == 1) "person" else "people"})",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            StartPrimaryButton(
                text = if (isOut) "SAVE MULTI OUT" else "SAVE MULTI IN",
                enabled = validItems.isNotEmpty() || (isOut && mySharePaise > 0L),
                onClick = {
                    onCreateMulti(
                        if (isOut) KhataDirection.OUT else KhataDirection.IN,
                        title,
                        category,
                        validItems,
                        mySharePaise,
                        if (isOut) true else inAffectsCashbook,
                        System.currentTimeMillis()
                    )
                }
            )
        }
    }
}

@Composable
private fun MultiPersonAmountEditor(
    rows: MutableList<MultiPersonDraft>,
    knownPeople: List<String>,
    currency: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "PEOPLE & AMOUNTS",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold
        )
        if (knownPeople.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                knownPeople.forEach { person ->
                    val alreadyAdded = rows.any { it.name.trim().equals(person, ignoreCase = true) }
                    FilterChip(
                        selected = alreadyAdded,
                        onClick = {
                            if (!alreadyAdded) {
                                val emptyIdx = rows.indexOfFirst { it.name.isBlank() }
                                if (emptyIdx >= 0) {
                                    rows[emptyIdx] = rows[emptyIdx].copy(name = person)
                                } else {
                                    rows.add(MultiPersonDraft(name = person))
                                }
                            }
                        },
                        label = { Text(if (alreadyAdded) person else "+ $person") }
                    )
                }
            }
        }

        rows.forEachIndexed { index, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StartTextField(
                    value = row.name,
                    onValueChange = { rows[index] = row.copy(name = it) },
                    label = "Person ${index + 1}",
                    singleLine = true,
                    modifier = Modifier.weight(1.25f),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    )
                )
                StartTextField(
                    value = row.amount,
                    onValueChange = { if (isValidAmountDraft(it)) rows[index] = row.copy(amount = it) },
                    label = currency,
                    singleLine = true,
                    modifier = Modifier.weight(0.9f),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Decimal,
                        imeAction = ImeAction.Next
                    )
                )
                if (rows.size > 1) {
                    IconButton(
                        onClick = { rows.removeAt(index) },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Remove row",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        TextButton(onClick = { rows.add(MultiPersonDraft()) }) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Add another person", fontWeight = FontWeight.Bold)
        }
    }
}

private fun isValidAmountDraft(input: String): Boolean =
    input.isEmpty() || AMOUNT_DRAFT_REGEX.matches(input)

private data class SegmentedOption<T>(
    val value: T,
    val title: String,
    val subtitle: String,
    val icon: ImageVector? = null,
    val accentContainerColor: Color? = null,
    val accentContentColor: Color? = null,
    val accentBorderColor: Color? = null
)

@Composable
private fun <T> SegmentedOptionRow(
    label: String,
    options: List<SegmentedOption<T>>,
    selected: T,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            options.forEach { option ->
                val isSelected = selected == option.value
                val containerColor = if (isSelected) {
                    option.accentContainerColor ?: MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                }
                val contentColor = if (isSelected) {
                    option.accentContentColor ?: MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
                val borderColor = if (isSelected) {
                    option.accentBorderColor ?: MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outlineVariant
                }
                Surface(
                    onClick = { onSelect(option.value) },
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.medium,
                    color = containerColor,
                    border = BorderStroke(1.dp, borderColor)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        option.icon?.let { icon ->
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = option.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = contentColor
                            )
                            Text(
                                text = option.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSelected) contentColor.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
