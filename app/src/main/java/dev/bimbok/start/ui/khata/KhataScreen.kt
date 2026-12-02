package dev.bimbok.start.ui.khata

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.bimbok.start.data.local.entities.KhataDirection
import dev.bimbok.start.data.local.entities.KhataEntry
import dev.bimbok.start.data.local.models.CategoryTotal
import dev.bimbok.start.data.local.models.KhataLedger
import dev.bimbok.start.data.local.models.KhataPeriodFilter
import dev.bimbok.start.data.local.models.KhataSummary
import dev.bimbok.start.data.local.models.PersonSummary
import dev.bimbok.start.ui.components.AppIcons
import dev.bimbok.start.ui.components.EmptyStateView
import dev.bimbok.start.ui.components.FormatUtils
import dev.bimbok.start.ui.components.MetaBadge
import dev.bimbok.start.ui.components.StartCard
import dev.bimbok.start.ui.components.StartFab
import dev.bimbok.start.ui.components.StartSnackbarHost
import dev.bimbok.start.ui.components.StartTextField
import dev.bimbok.start.ui.components.StartTopBar
import dev.bimbok.start.ui.components.showUndoSnackbar
import dev.bimbok.start.ui.khata.viewmodel.KhataUiState
import dev.bimbok.start.ui.khata.viewmodel.KhataViewModel
import dev.bimbok.start.ui.khata.viewmodel.KhataViewTab
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KhataScreen(
    viewModel: KhataViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val entrySheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val personSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val splitSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var showEntrySheet by remember { mutableStateOf(false) }
    var editingEntry by remember { mutableStateOf<KhataEntry?>(null) }
    var isViewMode by remember { mutableStateOf(false) }
    var presetDirection by remember { mutableStateOf(KhataDirection.OUT) }
    var presetPersonName by remember { mutableStateOf("") }

    var selectedPersonKey by remember { mutableStateOf<String?>(null) }
    var showSplitSheet by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }

    val successState = uiState as? KhataUiState.Success

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            containerColor = Color.Transparent,
            snackbarHost = { StartSnackbarHost(snackbarHostState) },
            topBar = {
                StartTopBar(
                    title = "KHATA",
                    scrollBehavior = scrollBehavior,
                    subtitleContent = {
                        if (successState != null && successState.allEntries.isNotEmpty()) {
                            val peopleCount = successState.people.size
                            val subtitle = if (peopleCount > 0) {
                                "${successState.allEntries.size} entries • $peopleCount people"
                            } else {
                                "${successState.allEntries.size} entries"
                            }
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            }
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                when (val state = uiState) {
                    is KhataUiState.Loading -> {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }
                    is KhataUiState.Success -> {
                        if (state.allEntries.isEmpty()) {
                            EmptyStateView(
                                title = "NO KHATA ENTRIES",
                                subtitle = "TAP TO LOG SPEND, INCOME OR LEN-DEN",
                                onClick = {
                                    editingEntry = null
                                    isViewMode = false
                                    presetDirection = KhataDirection.OUT
                                    presetPersonName = ""
                                    showEntrySheet = true
                                }
                            )
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                KhataSummaryCard(
                                    summary = state.summary,
                                    currency = state.currency
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 20.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .weight(1f)
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        KhataViewTab.entries.forEach { tab ->
                                            FilterChip(
                                                selected = state.activeTab == tab,
                                                onClick = { viewModel.setTab(tab) },
                                                label = { Text(tab.label) }
                                            )
                                        }
                                    }
                                    IconButton(onClick = { showSplitSheet = true }) {
                                        Icon(
                                            imageVector = AppIcons.CallSplit,
                                            contentDescription = "Split expense",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (showSearch) viewModel.setSearchQuery("")
                                            showSearch = !showSearch
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (showSearch) Icons.Default.Close else Icons.Default.Search,
                                            contentDescription = "Search khata"
                                        )
                                    }
                                }

                                AnimatedVisibility(visible = showSearch) {
                                    Box(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
                                        StartTextField(
                                            value = state.searchQuery,
                                            onValueChange = viewModel::setSearchQuery,
                                            label = "Search note, person, category",
                                            singleLine = true,
                                            trailingIcon = if (state.searchQuery.isNotEmpty()) {
                                                {
                                                    IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                                                    }
                                                }
                                            } else null
                                        )
                                    }
                                }

                                if (state.activeTab != KhataViewTab.PEOPLE) {
                                    KhataFilterRow(
                                        periodFilter = state.periodFilter,
                                        selectedMonth = state.selectedMonth,
                                        directionFilter = state.directionFilter,
                                        showDirectionChips = state.activeTab == KhataViewTab.ENTRIES,
                                        onSelectPeriod = viewModel::setPeriodFilter,
                                        onShiftMonth = viewModel::shiftMonth,
                                        onSelectDirection = viewModel::setDirectionFilter
                                    )
                                }

                                LazyColumn(
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = 20.dp,
                                        end = 20.dp,
                                        top = 8.dp,
                                        bottom = 160.dp
                                    ),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    when (state.activeTab) {
                                        KhataViewTab.ENTRIES -> {
                                            if (state.filteredEntries.isEmpty()) {
                                                item {
                                                    MutedCenterMessage("No entries match this filter.")
                                                }
                                            } else {
                                                items(state.filteredEntries, key = { it.id }) { entry ->
                                                    KhataEntryRow(
                                                        entry = entry,
                                                        currency = state.currency,
                                                        onClick = {
                                                            editingEntry = entry
                                                            isViewMode = true
                                                            showEntrySheet = true
                                                        },
                                                        onDelete = {
                                                            viewModel.deleteEntry(entry)
                                                            showUndoSnackbar(
                                                                scope = scope,
                                                                snackbarHostState = snackbarHostState,
                                                                message = "Entry deleted",
                                                                onUndo = { viewModel.restoreEntry(entry) }
                                                            )
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        KhataViewTab.PEOPLE -> {
                                            if (state.people.isEmpty()) {
                                                item {
                                                    MutedCenterMessage("No person-wise entries yet. Add a person name when adding an entry or use Split Bill.")
                                                }
                                            } else {
                                                items(
                                                    items = state.people,
                                                    key = { it.displayName.lowercase(Locale.getDefault()) }
                                                ) { person ->
                                                    PersonSummaryRow(
                                                        person = person,
                                                        currency = state.currency,
                                                        onClick = { selectedPersonKey = person.displayName }
                                                    )
                                                }
                                            }
                                        }
                                        KhataViewTab.SUMMARY -> {
                                            item {
                                                CategoryBreakdownCard(
                                                    title = "SPENT BY CATEGORY (OUT)",
                                                    items = state.outCategories,
                                                    currency = state.currency,
                                                    accentColor = MaterialTheme.colorScheme.error
                                                )
                                            }
                                            item {
                                                CategoryBreakdownCard(
                                                    title = "RECEIVED BY CATEGORY (IN)",
                                                    items = state.inCategories,
                                                    currency = state.currency,
                                                    accentColor = MaterialTheme.colorScheme.tertiary
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        StartFab(
            contentDescription = "Add Khata Entry",
            onClick = {
                editingEntry = null
                isViewMode = false
                presetDirection = KhataDirection.OUT
                presetPersonName = ""
                showEntrySheet = true
            }
        )

        if (showEntrySheet && successState != null) {
            KhataEntryBottomSheet(
                entry = editingEntry,
                initialDirection = presetDirection,
                initialPersonName = presetPersonName,
                initialViewMode = isViewMode,
                knownPeople = successState.knownPeople,
                knownCategories = successState.knownCategories,
                currency = successState.currency,
                sheetState = entrySheetState,
                onDismiss = { showEntrySheet = false },
                onOpenSplit = {
                    showEntrySheet = false
                    showSplitSheet = true
                },
                onSave = { dir, paise, title, person, cat, ts, cashbook ->
                    val existing = editingEntry
                    if (existing != null) {
                        viewModel.updateEntry(
                            existing.copy(
                                direction = dir,
                                amountPaise = paise,
                                title = title,
                                personName = person,
                                category = cat,
                                timestamp = ts,
                                affectsCashbook = cashbook
                            )
                        )
                    } else {
                        viewModel.addEntry(dir, paise, title, person, cat, ts, cashbook)
                    }
                    showEntrySheet = false
                },
                onDelete = editingEntry?.let { target ->
                    {
                        viewModel.deleteEntry(target)
                        showEntrySheet = false
                        showUndoSnackbar(
                            scope = scope,
                            snackbarHostState = snackbarHostState,
                            message = "Entry deleted",
                            onUndo = { viewModel.restoreEntry(target) }
                        )
                    }
                }
            )
        }

        val currentPerson = selectedPersonKey?.let { key ->
            successState?.people?.firstOrNull { it.displayName.equals(key, ignoreCase = true) }
        }
        if (currentPerson != null && successState != null) {
            val personEntries = remember(successState.allEntries, currentPerson.displayName) {
                successState.allEntries.filter {
                    it.personName.trim().equals(currentPerson.displayName, ignoreCase = true)
                }
            }
            PersonLedgerSheet(
                person = currentPerson,
                entries = personEntries,
                currency = successState.currency,
                sheetState = personSheetState,
                onDismiss = { selectedPersonKey = null },
                onQuickAdd = { dir ->
                    selectedPersonKey = null
                    editingEntry = null
                    isViewMode = false
                    presetDirection = dir
                    presetPersonName = currentPerson.displayName
                    showEntrySheet = true
                },
                onSettleUp = {
                    viewModel.settlePerson(currentPerson) { settled ->
                        showUndoSnackbar(
                            scope = scope,
                            snackbarHostState = snackbarHostState,
                            message = "Settled with ${currentPerson.displayName}",
                            onUndo = { viewModel.deleteEntry(settled) }
                        )
                    }
                    selectedPersonKey = null
                },
                onShare = {
                    val shareText = KhataLedger.formatPersonShareText(
                        person = currentPerson,
                        entries = personEntries,
                        currency = successState.currency
                    )
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share Khata Summary"))
                },
                onEntryClick = { entry ->
                    selectedPersonKey = null
                    editingEntry = entry
                    isViewMode = true
                    showEntrySheet = true
                },
                onDeleteEntry = { entry ->
                    viewModel.deleteEntry(entry)
                    showUndoSnackbar(
                        scope = scope,
                        snackbarHostState = snackbarHostState,
                        message = "Entry deleted",
                        onUndo = { viewModel.restoreEntry(entry) }
                    )
                }
            )
        }

        if (showSplitSheet && successState != null) {
            SplitExpenseSheet(
                knownPeople = successState.knownPeople,
                knownCategories = successState.knownCategories,
                currency = successState.currency,
                sheetState = splitSheetState,
                onDismiss = { showSplitSheet = false },
                onCreateSplit = { totalPaise, title, cat, paidByMe, paidByOther, includeMe, friends, ts ->
                    viewModel.createSplitExpense(
                        totalPaise = totalPaise,
                        title = title,
                        category = cat,
                        paidByMe = paidByMe,
                        paidByOtherName = paidByOther,
                        includeMe = includeMe,
                        friends = friends,
                        timestamp = ts
                    )
                    showSplitSheet = false
                }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KhataSummaryCard(
    summary: KhataSummary,
    currency: String
) {
    StartCard(modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SummaryMetric(
                    label = "TOTAL IN",
                    value = KhataLedger.formatAmount(summary.totalInPaise, currency),
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
                SummaryMetric(
                    label = "TOTAL OUT",
                    value = KhataLedger.formatAmount(summary.totalOutPaise, currency),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
                SummaryMetric(
                    label = "NET BALANCE",
                    value = KhataLedger.formatAmount(summary.netCashPaise, currency, includeSign = true),
                    color = if (summary.netCashPaise >= 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
            }
            if (summary.receivablePaise > 0L || summary.payablePaise > 0L) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (summary.receivablePaise > 0L) {
                        MetaBadge(
                            text = "You'll Get ${KhataLedger.formatAmount(summary.receivablePaise, currency)}",
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                    if (summary.payablePaise > 0L) {
                        MetaBadge(
                            text = "You'll Give ${KhataLedger.formatAmount(summary.payablePaise, currency)}",
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryMetric(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Black,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun KhataFilterRow(
    periodFilter: KhataPeriodFilter,
    selectedMonth: YearMonth,
    directionFilter: KhataDirection?,
    showDirectionChips: Boolean,
    onSelectPeriod: (KhataPeriodFilter) -> Unit,
    onShiftMonth: (Long) -> Unit,
    onSelectDirection: (KhataDirection?) -> Unit
) {
    val monthFormatter = remember { DateTimeFormatter.ofPattern("MMM yy", Locale.getDefault()) }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            KhataPeriodFilter.entries.forEach { period ->
                FilterChip(
                    selected = periodFilter == period,
                    onClick = { onSelectPeriod(period) },
                    label = {
                        val label = if (period == KhataPeriodFilter.MONTH) {
                            selectedMonth.format(monthFormatter)
                        } else period.label
                        Text(label)
                    }
                )
            }
            if (periodFilter == KhataPeriodFilter.MONTH) {
                FilterChip(
                    selected = false,
                    onClick = { onShiftMonth(-1L) },
                    label = { Text("◀") }
                )
                FilterChip(
                    selected = false,
                    onClick = { onShiftMonth(1L) },
                    label = { Text("▶") }
                )
            }
            if (showDirectionChips) {
                FilterChip(
                    selected = directionFilter == KhataDirection.OUT,
                    onClick = {
                        onSelectDirection(if (directionFilter == KhataDirection.OUT) null else KhataDirection.OUT)
                    },
                    label = { Text("Out") }
                )
                FilterChip(
                    selected = directionFilter == KhataDirection.IN,
                    onClick = {
                        onSelectDirection(if (directionFilter == KhataDirection.IN) null else KhataDirection.IN)
                    },
                    label = { Text("In") }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun KhataEntryRow(
    entry: KhataEntry,
    currency: String,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else {
                false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            val isDelete = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
            val color by animateColorAsState(
                targetValue = if (isDelete) MaterialTheme.colorScheme.errorContainer else Color.Transparent,
                label = "khataSwipeBg"
            )
            val alpha by animateFloatAsState(targetValue = if (isDelete) 1f else 0f, label = "khataSwipeAlpha")
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(vertical = 2.dp)
                    .background(color, MaterialTheme.shapes.large)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = "Delete",
                    tint = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = alpha)
                )
            }
        }
    ) {
        val isIn = entry.direction == KhataDirection.IN
        val amountColor = if (isIn) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error
        val badgeBg = if (isIn) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
        }
        val badgeFg = if (isIn) {
            MaterialTheme.colorScheme.onTertiaryContainer
        } else {
            MaterialTheme.colorScheme.onErrorContainer
        }
        val displayTitle = entry.title.ifEmpty {
            when {
                entry.personName.isNotEmpty() -> if (isIn) "From ${entry.personName}" else "To ${entry.personName}"
                entry.category.isNotEmpty() -> entry.category
                else -> if (isIn) "Money In" else "Money Out"
            }
        }

        StartCard(onClick = onClick) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isIn) AppIcons.ArrowDown else AppIcons.ArrowUp,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = displayTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (entry.personName.isNotEmpty()) {
                            MetaBadge(
                                text = if (isIn) "From ${entry.personName}" else "To ${entry.personName}",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        if (entry.category.isNotEmpty()) {
                            MetaBadge(
                                text = entry.category,
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        if (!entry.affectsCashbook) {
                            MetaBadge(
                                text = "Credit",
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = FormatUtils.formatNoteDate(entry.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(Modifier.width(8.dp))

                Text(
                    text = KhataLedger.formatAmount(
                        if (isIn) entry.amountPaise else -entry.amountPaise,
                        currency = currency,
                        includeSign = true
                    ),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = amountColor
                )
            }
        }
    }
}

@Composable
private fun PersonSummaryRow(
    person: PersonSummary,
    currency: String,
    onClick: () -> Unit
) {
    val initial = person.displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val statusColor = when {
        person.netPaise > 0L -> MaterialTheme.colorScheme.tertiary
        person.netPaise < 0L -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val subStatus = when {
        person.netPaise > 0L -> "You'll get"
        person.netPaise < 0L -> "You'll give"
        else -> "Settled"
    }

    StartCard(onClick = onClick) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initial,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = person.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${person.entryCount} ${if (person.entryCount == 1) "entry" else "entries"} • ${FormatUtils.formatNoteDate(person.latestTimestamp)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = subStatus,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = KhataLedger.formatAmount(abs(person.netPaise), currency),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black,
                    color = statusColor
                )
            }
        }
    }
}

@Composable
private fun CategoryBreakdownCard(
    title: String,
    items: List<CategoryTotal>,
    currency: String,
    accentColor: Color
) {
    StartCard {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )
            if (items.isEmpty()) {
                Text(
                    text = "No entries in this period.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                items.forEach { cat ->
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = cat.category,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${KhataLedger.formatAmount(cat.amountPaise, currency)} (${cat.percentage}%)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(fraction = (cat.percentage / 100f).coerceIn(0.03f, 1f))
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MutedCenterMessage(text: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp, horizontal = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
