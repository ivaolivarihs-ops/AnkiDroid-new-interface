// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.compose.ui.redesign

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ichi2.anki.CollectionManager
import com.ichi2.anki.deckpicker.DeckPickerViewModel
import com.ichi2.anki.deckpicker.DisplayDeckNode
import com.ichi2.anki.libanki.DeckId
import com.ichi2.compose.theme.AnkiDroidTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Full AnkiBattleDragon Glassmorphic Card-Grid Deck Browser wired to [DeckPickerViewModel]
 * and Anki's synced collection config (`dcProgress`, `dcFavorites`, `dcConfig`).
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun ModernDeckPickerScreen(
    viewModel: DeckPickerViewModel,
    onAddNote: () -> Unit,
    modifier: Modifier = Modifier,
    showFab: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val soundManager = remember(context) { BattleSoundManager(context) }
    DisposableEffect(soundManager) {
        onDispose { soundManager.release() }
    }

    val flattened by viewModel.flowOfDeckList.collectAsStateWithLifecycle()
    val totalCardsDue by viewModel.flowOfCardsDue.collectAsStateWithLifecycle(initialValue = null)
    val studiedToday by viewModel.flowOfStudiedTodayStats.collectAsStateWithLifecycle()
    val hasNoCards by viewModel.flowOfCollectionHasNoCards.collectAsStateWithLifecycle()

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var currentPrefix by rememberSaveable { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(DeckSortMode.DEFAULT) }
    var config by remember { mutableStateOf(BattleDragonConfig()) }
    var gamify by remember { mutableStateOf(GamifySnapshot()) }
    var favorites by remember { mutableStateOf(emptySet<DeckId>()) }
    var heatmap by remember { mutableStateOf<YearHeatmapSnapshot?>(null) }

    var showStatsDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var reparentTarget by remember { mutableStateOf<DisplayDeckNode?>(null) }
    var inspectDeck by remember { mutableStateOf<DisplayDeckNode?>(null) }
    var activeCelebration by remember { mutableStateOf<MilestoneCelebration?>(null) }

    suspend fun reloadGamifyAndConfig() {
        val result =
            withContext(Dispatchers.IO) {
                CollectionManager.withCol {
                    val loadedCfg = BattleDragonConfig.load(this)
                    val snap = GamifyEngine.refresh(this, defaultGoal = loadedCfg.dailyGoal, quick = false, modalEveryLevel = loadedCfg.modalEveryLevel)
                    val favs = GamifyEngine.getFavorites(this)
                    Triple(loadedCfg, snap, favs)
                }
            }
        config = result.first
        sortMode = result.first.deckSortMode
        gamify = result.second
        favorites = result.third
        if (result.second.celebrations.isNotEmpty()) {
            activeCelebration = result.second.celebrations.first()
            soundManager.play("milestone", config.soundEnabled, config.soundVolume)
        } else if (result.second.celebrateGoal) {
            soundManager.play("goal", config.soundEnabled, config.soundVolume)
        } else if (result.second.toasts.any { it.kind == "ach" }) {
            soundManager.play("achievement", config.soundEnabled, config.soundVolume)
        } else if (result.second.toasts.any { it.kind == "level" }) {
            soundManager.play("levelup", config.soundEnabled, config.soundVolume)
        }
    }

    LaunchedEffect(flattened.data.size, studiedToday) {
        runCatching { reloadGamifyAndConfig() }
    }

    val visibleDecks =
        remember(flattened.data, currentPrefix, favorites, sortMode, searchQuery) {
            val baseList =
                if (searchQuery.isNotBlank()) {
                    flattened.data
                } else if (currentPrefix.isEmpty()) {
                    flattened.data.filter { it.depth == 0 }
                } else {
                    val prefixDot = "$currentPrefix::"
                    flattened.data.filter { node ->
                        node.fullDeckName.startsWith(prefixDot) &&
                            !node.fullDeckName.removePrefix(prefixDot).contains("::")
                    }
                }

            val comparator =
                when (sortMode) {
                    DeckSortMode.DEFAULT -> compareBy<DisplayDeckNode> { it.did !in favorites }
                    DeckSortMode.NAME -> compareBy<DisplayDeckNode> { it.did !in favorites }.thenBy { it.lastDeckNameComponent.lowercase() }
                    DeckSortMode.DUE -> compareBy<DisplayDeckNode> { it.did !in favorites }.thenByDescending { it.newCount + it.lrnCount + it.revCount }
                    DeckSortMode.SIZE -> compareBy<DisplayDeckNode> { it.did !in favorites }.thenByDescending { it.revCount + it.newCount }
                }
            baseList.sortedWith(comparator)
        }

    AnkiDroidTheme {
        val tokens = rememberRedesignTokens()
        Surface(
            modifier = modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0x183B82F6), Color.Transparent),
                            ),
                        ),
            ) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = Color.Transparent,
                ) { innerPadding ->
                    Column(
                        modifier =
                            Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .padding(horizontal = 14.dp),
                    ) {
                        // Search + Sort + Stats/Settings Toolbar
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { query ->
                                    searchQuery = query
                                    viewModel.updateDeckFilter(query)
                                },
                                modifier = Modifier.weight(1f),
                                placeholder = { Text("Search decks") },
                                singleLine = true,
                                shape = RoundedCornerShape(999.dp),
                            )
                            OutlinedButton(
                                onClick = {
                                    showStatsDialog = true
                                    scope.launch {
                                        heatmap =
                                            withContext(Dispatchers.IO) {
                                                CollectionManager.withCol { GamifyEngine.yearView(this, defaultGoal = config.dailyGoal) }
                                            }
                                    }
                                },
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Text("Stats")
                            }
                            OutlinedButton(
                                onClick = { showSettingsDialog = true },
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Text("Arena")
                            }
                        }

                        // Subdeck Breadcrumbs + Sort Chips
                        Row(
                            modifier =
                                Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilterChip(
                                selected = currentPrefix.isEmpty(),
                                onClick = { currentPrefix = "" },
                                label = { Text("All Decks") },
                            )
                            if (currentPrefix.isNotEmpty()) {
                                val parts = currentPrefix.split("::")
                                parts.forEachIndexed { idx, part ->
                                    val path = parts.take(idx + 1).joinToString("::")
                                    FilterChip(
                                        selected = idx == parts.lastIndex,
                                        onClick = { currentPrefix = path },
                                        label = { Text(part) },
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.weight(1f, fill = false))
                            DeckSortMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = sortMode == mode,
                                    onClick = {
                                        sortMode = mode
                                        scope.launch(Dispatchers.IO) {
                                            CollectionManager.withCol {
                                                BattleDragonConfig.save(this, config.copy(deckSortMode = mode))
                                            }
                                        }
                                    },
                                    label = { Text(mode.label) },
                                )
                            }
                        }

                        // Toasts Banner
                        if (gamify.toasts.isNotEmpty()) {
                            Surface(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0x333B82F6),
                                border = BorderStroke(1.dp, tokens.glassBorder),
                            ) {
                                Text(
                                    text = gamify.toasts.joinToString("  •  ") { "${it.icon} ${it.text}".trim() },
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                )
                            }
                        }

                        // Glassmorphic Card Grid
                        val stage = DragonStage.forLevel(gamify.level)
                        val xpFraction =
                            if (gamify.xpNeededForNext > 0) {
                                (gamify.xpIntoLevel.toFloat() / gamify.xpNeededForNext).coerceIn(0f, 1f)
                            } else {
                                1f
                            }

                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 165.dp),
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            item(span = { GridItemSpan(maxLineSpan) }, key = "hero_banner") {
                                DailyGoalHeroCard(
                                    totalCardsDue = totalCardsDue,
                                    studiedTodayCount = gamify.todayCards,
                                    dailyGoal = gamify.goal,
                                    level = gamify.level,
                                    xpProgress = xpFraction,
                                    studiedTodaySummary = "${stage.displayName} • Streak ${gamify.streak}d • ${gamify.xp} XP",
                                    tokens = tokens,
                                    onStudyNextClick = { viewModel.requestStudySelectedDeck() },
                                )
                            }

                            if (hasNoCards && visibleDecks.isEmpty()) {
                                item(span = { GridItemSpan(maxLineSpan) }, key = "empty_state") {
                                    EmptyCollectionCard(tokens = tokens, onAddNoteClick = onAddNote)
                                }
                            } else {
                                items(
                                    items = visibleDecks,
                                    key = { it.did },
                                ) { deck ->
                                    GlassDeckGridCard(
                                        deck = deck,
                                        isFavorite = deck.did in favorites,
                                        tokens = tokens,
                                        onStudyClick = {
                                            viewModel.selectDeck(deck.did)
                                            viewModel.requestStudySelectedDeck()
                                        },
                                        onOpenSubdecks = { currentPrefix = deck.fullDeckName },
                                        onToggleFavorite = {
                                            scope.launch {
                                                favorites =
                                                    withContext(Dispatchers.IO) {
                                                        CollectionManager.withCol { GamifyEngine.toggleFavorite(this, deck.did) }
                                                    }
                                            }
                                        },
                                        onInspectCards = { inspectDeck = deck },
                                        onLongPress = { reparentTarget = deck },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStatsDialog) {
        GamifyStatsDialog(
            snapshot = gamify,
            heatmap = heatmap,
            tokens = tokens,
            onSelectYear = { yr ->
                scope.launch {
                    heatmap =
                        withContext(Dispatchers.IO) {
                            CollectionManager.withCol { GamifyEngine.yearView(this, requestedYear = yr, defaultGoal = config.dailyGoal) }
                        }
                }
            },
            onDismiss = { showStatsDialog = false },
        )
    }

    if (showSettingsDialog) {
        BattleDragonSettingsDialog(
            initialConfig = config,
            onSave = { updated ->
                config = updated
                showSettingsDialog = false
                scope.launch {
                    withContext(Dispatchers.IO) {
                        CollectionManager.withCol { BattleDragonConfig.save(this, updated) }
                    }
                    reloadGamifyAndConfig()
                }
            },
            onDismiss = { showSettingsDialog = false },
        )
    }

    activeCelebration?.let { cel ->
        ConfettiMilestoneDialog(
            celebration = cel,
            onDismiss = { activeCelebration = null },
        )
    }

    reparentTarget?.let { target ->
        ReparentOrOptionsDialog(
            deck = target,
            allDecks = flattened.data,
            onReparent = { newParent ->
                reparentTarget = null
                scope.launch {
                    val moved =
                        withContext(Dispatchers.IO) {
                            CollectionManager.withCol { GamifyEngine.reparentDeck(this, target.did, newParent) }
                        }
                    if (moved) viewModel.updateDeckList()
                }
            },
            onOpenContextMenu = {
                reparentTarget = null
                viewModel.requestContextMenu(target.did)
            },
            onDismiss = { reparentTarget = null },
        )
    }

    inspectDeck?.let { deck ->
        DeckCardsInspectorDialog(
            deck = deck,
            tokens = tokens,
            onDismiss = { inspectDeck = null },
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GlassDeckGridCard(
    deck: DisplayDeckNode,
    isFavorite: Boolean,
    tokens: RedesignTokens,
    onStudyClick: () -> Unit,
    onOpenSubdecks: () -> Unit,
    onToggleFavorite: () -> Unit,
    onInspectCards: () -> Unit,
    onLongPress: () -> Unit,
) {
    Surface(
        modifier =
            Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onStudyClick,
                    onLongClick = onLongPress,
                ),
        shape = RoundedCornerShape(tokens.cardCornerRadius),
        color = if (deck.isSelected) tokens.glassSurfaceElevated else tokens.glassSurface,
        border = BorderStroke(if (deck.isSelected) 1.5.dp else 1.dp, tokens.glassBorder),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = deck.lastDeckNameComponent,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (isFavorite) "★" else "☆",
                    color = if (isFavorite) Color(0xFFE0A100) else MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.clickable(onClick = onToggleFavorite).padding(start = 4.dp),
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                StatPill(label = "N", count = deck.newCount, accentColor = tokens.newBadgeColor)
                StatPill(label = "L", count = deck.lrnCount, accentColor = tokens.learnBadgeColor)
                StatPill(label = "R", count = deck.revCount, accentColor = tokens.reviewBadgeColor)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Button(
                    onClick = onStudyClick,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = tokens.accentPrimary),
                ) {
                    Text("Study", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = onInspectCards,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                ) {
                    Text("Cards", style = MaterialTheme.typography.labelSmall)
                }
                if (deck.canCollapse) {
                    OutlinedButton(
                        onClick = onOpenSubdecks,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text("Sub", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReparentOrOptionsDialog(
    deck: DisplayDeckNode,
    allDecks: List<DisplayDeckNode>,
    onReparent: (String?) -> Unit,
    onOpenContextMenu: () -> Unit,
    onDismiss: () -> Unit,
) {
    val candidates =
        remember(deck.did, allDecks) {
            allDecks.filter { it.did != deck.did && !it.fullDeckName.startsWith("${deck.fullDeckName}::") }
        }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(deck.lastDeckNameComponent, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Move under parent deck (or top-level):", style = MaterialTheme.typography.labelMedium)
                LazyColumn(modifier = Modifier.height(200.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    item {
                        TextButton(onClick = { onReparent(null) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Top Level (No Parent)")
                        }
                    }
                    items(candidates, key = { it.did }) { parent ->
                        TextButton(onClick = { onReparent(parent.fullDeckName) }, modifier = Modifier.fillMaxWidth()) {
                            Text(parent.fullDeckName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onOpenContextMenu) { Text("More Deck Options") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun DeckCardsInspectorDialog(
    deck: DisplayDeckNode,
    tokens: RedesignTokens,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var rows by remember { mutableStateOf<List<DeckCardRow>>(emptyList()) }
    var limit by remember { mutableIntStateOf(50) }

    LaunchedEffect(deck.did, query, limit) {
        rows =
            withContext(Dispatchers.IO) {
                CollectionManager.withCol { GamifyEngine.searchCardsInDeck(this, deck.did, query, limit = limit) }
            }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cards in ${deck.lastDeckNameComponent}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        limit = 50
                    },
                    placeholder = { Text("Filter cards...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(999.dp),
                )
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(rows, key = { it.cardId }) { card ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = tokens.glassSurface,
                            border = BorderStroke(1.dp, tokens.glassBorder),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = card.frontText,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = if (card.intervalDays > 0) "${card.intervalDays}d" else "New",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.accentPrimary,
                                    modifier = Modifier.padding(start = 8.dp),
                                )
                            }
                        }
                    }
                    if (rows.size >= limit) {
                        item {
                            TextButton(
                                onClick = { limit += 50 },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Load more cards...")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}
