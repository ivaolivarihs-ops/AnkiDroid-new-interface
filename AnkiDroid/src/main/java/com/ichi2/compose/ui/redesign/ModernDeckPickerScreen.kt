// SPDX-License-Identifier: GPL-3.0-or-later

package com.ichi2.compose.ui.redesign

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ichi2.anki.deckpicker.DeckPickerViewModel
import com.ichi2.anki.deckpicker.DisplayDeckNode
import com.ichi2.compose.theme.AnkiDroidTheme
import com.ichi2.compose.ui.components.AnkiDroidExtendedFab

/**
 * Blue-glass Home Dashboard & Deck Selection screen wired to [DeckPickerViewModel].
 */
@Composable
fun ModernDeckPickerScreen(
    viewModel: DeckPickerViewModel,
    onAddNote: () -> Unit,
    modifier: Modifier = Modifier,
    showFab: Boolean = false,
    dailyGoal: Int = 250,
    studiedTodayCount: Int = 0,
    level: Int = 1,
    xpProgress: Float = 0.25f,
) {
    val flattened by viewModel.flowOfDeckList.collectAsStateWithLifecycle()
    val totalCardsDue by viewModel.flowOfCardsDue.collectAsStateWithLifecycle(initialValue = null)
    val studiedToday by viewModel.flowOfStudiedTodayStats.collectAsStateWithLifecycle()
    val hasNoCards by viewModel.flowOfCollectionHasNoCards.collectAsStateWithLifecycle()
    var searchQuery by rememberSaveable { mutableStateOf("") }

    AnkiDroidTheme {
        val tokens = rememberRedesignTokens()
        Surface(
            modifier = modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                floatingActionButton = {
                    if (showFab) {
                        AnkiDroidExtendedFab(
                            onClick = onAddNote,
                            icon = { Text("+", style = MaterialTheme.typography.titleLarge) },
                            text = { Text("Add") },
                        )
                    }
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 16.dp),
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { query ->
                            searchQuery = query
                            viewModel.updateDeckFilter(query)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        placeholder = { Text("Search decks") },
                        singleLine = true,
                        shape = RoundedCornerShape(999.dp),
                    )

                    DeckListContent(
                        decks = flattened.data,
                        totalCardsDue = totalCardsDue,
                        studiedTodayCount = studiedTodayCount,
                        dailyGoal = dailyGoal,
                        level = level,
                        xpProgress = xpProgress,
                        studiedToday = studiedToday,
                        hasNoCards = hasNoCards,
                        tokens = tokens,
                        onStudyNext = { viewModel.requestStudySelectedDeck() },
                        onDeckClick = { deck ->
                            viewModel.selectDeck(deck.did)
                            viewModel.requestStudySelectedDeck()
                        },
                        onDeckLongClick = { deck -> viewModel.requestContextMenu(deck.did) },
                        onToggleExpand = { deck -> viewModel.toggleDeckExpand(deck.did) },
                        onAddNote = onAddNote,
                    )
                }
            }
        }
    }
}

@Composable
private fun DeckListContent(
    decks: List<DisplayDeckNode>,
    totalCardsDue: Int?,
    studiedTodayCount: Int,
    dailyGoal: Int,
    level: Int,
    xpProgress: Float,
    studiedToday: String,
    hasNoCards: Boolean,
    tokens: RedesignTokens,
    onStudyNext: () -> Unit,
    onDeckClick: (DisplayDeckNode) -> Unit,
    onDeckLongClick: (DisplayDeckNode) -> Unit,
    onToggleExpand: (DisplayDeckNode) -> Unit,
    onAddNote: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "hero_banner", contentType = "banner") {
            DailyGoalHeroCard(
                totalCardsDue = totalCardsDue,
                studiedTodayCount = studiedTodayCount,
                dailyGoal = dailyGoal,
                level = level,
                xpProgress = xpProgress,
                studiedTodaySummary = studiedToday,
                tokens = tokens,
                onStudyNextClick = onStudyNext,
            )
        }

        if (hasNoCards && decks.isEmpty()) {
            item(key = "empty_state", contentType = "empty") {
                EmptyCollectionCard(tokens = tokens, onAddNoteClick = onAddNote)
            }
        } else {
            items(
                items = decks,
                key = { it.did },
                contentType = { "deck_row" },
            ) { deck ->
                DeckCard(
                    deck = deck,
                    tokens = tokens,
                    onDeckClick = { onDeckClick(deck) },
                    onDeckLongClick = { onDeckLongClick(deck) },
                    onToggleExpand = { onToggleExpand(deck) },
                )
            }
        }
    }
}
