package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import com.example.data.dao.PlayerScore
import com.example.ui.theme.*
import com.example.ui.viewmodels.AnalyticsUiState
import com.example.ui.viewmodels.AnalyticsViewModel

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AnalyticsScreen(
    viewModel: AnalyticsViewModel,
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()

    var editingPlayer by remember { mutableStateOf<PlayerScore?>(null) }
    var overrideNameInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
    ) {
        // App Header (Long-press for Admin Mode)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .combinedClickable(
                    onClick = {},
                    onLongClick = { viewModel.toggleAdminMode() }
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onBack,
                modifier = Modifier
                    .background(Color(0xFF090912), RoundedCornerShape(100.dp))
                    .border(1.dp, CardBorder, RoundedCornerShape(100.dp))
                    .size(36.dp),
                contentPadding = PaddingValues(0.dp)
            ) {
                Text("←", color = TeamACyan, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = if (uiState.isAdminMode) "ADMIN MATRIX" else "DEEP ANALYTICS",
                color = if (uiState.isAdminMode) WicketRed else LightGray.copy(alpha = 0.4f),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = androidx.compose.ui.text.font.FontFamily.SansSerif,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 3.sp
                )
            )

            Spacer(modifier = Modifier.weight(1f))

            var menuExpanded by remember { mutableStateOf(false) }
            Box {
                IconButton(
                    onClick = { menuExpanded = true },
                    modifier = Modifier
                        .background(Color(0xFF090912), RoundedCornerShape(100.dp))
                        .border(1.dp, CardBorder, RoundedCornerShape(100.dp))
                        .size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "More Options",
                        tint = TeamACyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    containerColor = Color(0xFF090912),
                    modifier = Modifier.border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                ) {
                    DropdownMenuItem(
                        text = { Text("Edit Players", color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp) },
                        onClick = {
                            menuExpanded = false
                            viewModel.toggleEditPlayers()
                        },
                        trailingIcon = {
                            if (uiState.isEditPlayersActive) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = "Active",
                                    tint = TeamACyan,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    )
                }
            }
        }

        // Filters
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (!uiState.isOverallFilter) TeamACyan.copy(alpha = 0.12f) else Color(0xFF090912))
                    .border(1.dp, if (!uiState.isOverallFilter) TeamACyan.copy(alpha = 0.8f) else CardBorder, RoundedCornerShape(10.dp))
                    .clickable { viewModel.setFilterOverall(false) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Today's Stats",
                    color = if (!uiState.isOverallFilter) TeamACyan else LightGray,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (uiState.isOverallFilter) TeamACyan.copy(alpha = 0.12f) else Color(0xFF090912))
                    .border(1.dp, if (uiState.isOverallFilter) TeamACyan.copy(alpha = 0.8f) else CardBorder, RoundedCornerShape(10.dp))
                    .clickable { viewModel.setFilterOverall(true) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Overall Stats",
                    color = if (uiState.isOverallFilter) TeamACyan else LightGray,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            }
        }
        
        Spacer(modifier = Modifier.height(12.dp))

        // Category Tabs
        val categories = listOf("Overview", "Batting", "Bowling", "Nerd Stats")
        ScrollableTabRow(
            selectedTabIndex = uiState.selectedCategoryTab,
            containerColor = Color.Transparent,
            contentColor = TeamACyan,
            edgePadding = 16.dp,
            indicator = { tabPositions ->
                if (uiState.selectedCategoryTab < tabPositions.size) {
                    TabRowDefaults.SecondaryIndicator(
                        modifier = Modifier.tabIndicatorOffset(tabPositions[uiState.selectedCategoryTab]),
                        color = TeamACyan
                    )
                }
            },
            divider = {}
        ) {
            categories.forEachIndexed { index, title ->
                Tab(
                    selected = uiState.selectedCategoryTab == index,
                    onClick = { viewModel.setCategoryTab(index) },
                    text = { 
                        Text(
                            text = title, 
                            color = if (uiState.selectedCategoryTab == index) TeamACyan else LightGray.copy(alpha = 0.6f),
                            fontWeight = if (uiState.selectedCategoryTab == index) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 13.sp,
                            letterSpacing = 0.5.sp
                        ) 
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Grid Scorecard
        FrozenGridCard(
            players = uiState.playerStats,
            uiState = uiState,
            viewModel = viewModel,
            onPlayerClick = {
                if (uiState.isEditPlayersActive || uiState.isAdminMode) {
                    editingPlayer = it
                    overrideNameInput = it.displayOverride ?: it.playerName
                }
            },
            modifier = Modifier.weight(1f)
        )
        
        if (uiState.isAdminMode && uiState.matches.isNotEmpty()) {
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "MANAGE MATCHES (Swipe Left to Delete)",
                color = WicketRed,
                fontWeight = FontWeight.Bold,
                style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                modifier = Modifier.padding(horizontal = 20.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(uiState.matches, key = { it.matchId }) { match ->
                    val dismissState = rememberSwipeToDismissBoxState(
                        confirmValueChange = {
                            if (it == SwipeToDismissBoxValue.EndToStart) {
                                viewModel.deleteMatch(match.matchId)
                                true
                            } else false
                        }
                    )
                    
                    SwipeToDismissBox(
                        state = dismissState,
                        enableDismissFromEndToStart = true,
                        enableDismissFromStartToEnd = false,
                        backgroundContent = {
                            val color = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) WicketRed else Color.Transparent
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(color)
                                    .padding(end = 16.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Text("DELETE", color = PureWhite, fontWeight = FontWeight.Bold)
                            }
                        },
                        content = {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = Color(0xFF090912)),
                                border = BorderStroke(1.dp, CardBorder),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text("${match.teamAName} vs ${match.teamBName}", color = PureWhite, fontWeight = FontWeight.Bold)
                                    Text("${match.dateString} - ${match.totalOvers} Overs", color = LightGray, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    if (editingPlayer != null) {
        AlertDialog(
            onDismissRequest = { editingPlayer = null },
            modifier = Modifier.border(1.dp, CardBorder, RoundedCornerShape(20.dp)),
            title = { Text("Edit Player Name", color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
            text = {
                OutlinedTextField(
                    value = overrideNameInput,
                    onValueChange = { overrideNameInput = it },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = TeamACyan,
                        unfocusedBorderColor = CardBorder,
                        focusedTextColor = PureWhite,
                        unfocusedTextColor = PureWhite,
                        focusedContainerColor = Color(0xFF0F0F1A),
                        unfocusedContainerColor = Color(0xFF0F0F1A)
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updatePlayerName(editingPlayer!!.playerId, overrideNameInput)
                        editingPlayer = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TeamACyan.copy(alpha = 0.15f),
                        contentColor = TeamACyan
                    ),
                    border = BorderStroke(1.dp, TeamACyan.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingPlayer = null }) {
                    Text("Cancel", color = LightGray)
                }
            },
            containerColor = Color(0xFF090912)
        )
    }
}

@Composable
fun FrozenGridCard(
    players: List<PlayerScore>,
    uiState: AnalyticsUiState,
    viewModel: AnalyticsViewModel,
    onPlayerClick: (PlayerScore) -> Unit,
    modifier: Modifier = Modifier
) {
    val hScrollState = rememberScrollState()
    val isAdminMode = uiState.isAdminMode
    
    // Sort Logic
    val sortedPlayers = remember(players, uiState.sortColumn, uiState.sortDescending) {
        val comparator = compareBy<PlayerScore> { p ->
            when (uiState.sortColumn) {
                "Matches" -> p.matchesPlayed
                "Innings" -> p.inningsPlayed
                "Runs" -> p.runsScored
                "Wickets" -> p.wickets
                "HS" -> p.highestScore
                "Balls Faced" -> p.ballsFaced
                "SR" -> if (p.ballsFaced > 0) (p.runsScored.toFloat() / p.ballsFaced) else 0f
                "4s" -> p.fours
                "6s" -> p.sixes
                "1-D" -> p.onesDeclare
                "Overs" -> p.ballsBowled / 6f
                "Econ" -> if (p.ballsBowled > 0) (p.runsConceded.toFloat() / (p.ballsBowled / 6f)) else 0f
                "RC" -> p.runsConceded
                "Dot%" -> if (p.ballsBowled > 0) (p.dotBallsBowled.toFloat() / p.ballsBowled) else 0f
                "Maidens" -> p.maidens
                "Wicket Maidens" -> p.wicketMaidens
                "Total Ducks" -> p.goldenDucks + p.silverDucks
                "Golden Ducks" -> p.goldenDucks
                "Silver Ducks" -> p.silverDucks
                "Run Outs" -> p.runOuts
                "Free Hits Given" -> p.noBalls // rough proxy for free hits
                "Wides" -> p.wides
                "No Balls" -> p.noBalls
                else -> p.runsScored
            } as Comparable<*>
        }
        if (uiState.sortDescending) players.sortedWith(comparator.reversed()) else players.sortedWith(comparator)
    }
    
    val columns = when (uiState.selectedCategoryTab) {
        0 -> listOf("Matches", "Runs", "Wickets", "HS") // Overview
        1 -> listOf("Innings", "Runs", "HS", "SR", "4s", "6s", "1-D", "Balls Faced") // Batting
        2 -> listOf("Overs", "Wickets", "Econ", "RC", "Dot%", "Maidens", "Wicket Maidens") // Bowling
        3 -> listOf("Total Ducks", "Golden Ducks", "Silver Ducks", "Run Outs", "Free Hits Given", "Wides", "No Balls") // Nerd Stats
        else -> emptyList()
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF090912)),
        border = BorderStroke(1.dp, CardBorder), // Premium custom grid contrast border
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
             modifier = Modifier
                 .fillMaxWidth()
                 .verticalScroll(rememberScrollState())
        ) {
            // Locked First Column
            Column(
                modifier = Modifier
                    .width(110.dp)
                    .clip(RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp))
                    .background(Color.Transparent)
            ) {
                // Header
                GridCell(
                    text = "PLAYER",
                    isHeader = true,
                    alignment = Alignment.CenterStart,
                    isZebraDark = false,
                    width = 110.dp
                )
                
                // Rows
                sortedPlayers.forEachIndexed { index, player ->
                    val displayName = player.displayOverride ?: player.playerName
                    val isZebraDark = index % 2 != 0
                    val isEditActive = uiState.isEditPlayersActive || isAdminMode
                    GridCell(
                        text = if (isEditActive) "✎ $displayName" else displayName,
                        color = if (isEditActive) TeamBOrange else PureWhite,
                        alignment = Alignment.CenterStart,
                        isZebraDark = isZebraDark,
                        width = 110.dp,
                        maxLines = 2,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { onPlayerClick(player) }
                    )
                }
            }

            // Scrollable Remaining Columns
            Column(
                modifier = Modifier
                    .horizontalScroll(hScrollState)
            ) {
                // Header Row
                Row {
                    columns.forEach { col ->
                        GridCell(
                            text = if (uiState.sortColumn == col) (if(uiState.sortDescending) "$col ↓" else "$col ↑") else col,
                            isHeader = true,
                            isZebraDark = false,
                            modifier = Modifier.clickable { viewModel.setSortColumn(col) }
                        )
                    }
                }
                
                // Data Rows
                sortedPlayers.forEachIndexed { index, p ->
                    val isZebraDark = index % 2 != 0
                    Row {
                        columns.forEach { col ->
                            val valueStr = when (col) {
                                "Matches" -> p.matchesPlayed.toString()
                                "Innings" -> p.inningsPlayed.toString()
                                "Runs" -> p.runsScored.toString()
                                "Wickets" -> p.wickets.toString()
                                "HS" -> p.highestScore.toString()
                                "Balls Faced" -> p.ballsFaced.toString()
                                "SR" -> if(p.ballsFaced > 0) ((p.runsScored.toFloat() / p.ballsFaced) * 100).toInt().toString() else "0"
                                "4s" -> p.fours.toString()
                                "6s" -> p.sixes.toString()
                                "1-D" -> p.onesDeclare.toString()
                                "Overs" -> String.format(java.util.Locale.US, "%.1f", p.ballsBowled / 6f + (p.ballsBowled % 6) * 0.1f)
                                "Econ" -> if(p.ballsBowled > 0) String.format(java.util.Locale.US, "%.2f", p.runsConceded.toFloat() / (p.ballsBowled / 6f)) else "0.00"
                                "RC" -> p.runsConceded.toString()
                                "Dot%" -> if(p.ballsBowled > 0) "${((p.dotBallsBowled.toFloat() / p.ballsBowled) * 100).toInt()}%" else "0%"
                                "Maidens" -> p.maidens.toString()
                                "Wicket Maidens" -> p.wicketMaidens.toString()
                                "Total Ducks" -> (p.goldenDucks + p.silverDucks).toString()
                                "Golden Ducks" -> p.goldenDucks.toString()
                                "Silver Ducks" -> p.silverDucks.toString()
                                "Run Outs" -> p.runOuts.toString()
                                "Free Hits Given" -> p.noBalls.toString()
                                "Wides" -> p.wides.toString()
                                "No Balls" -> p.noBalls.toString()
                                "BB" -> "${p.wickets}/X" // Best Bowling proxy
                                else -> "-"
                            }
                            GridCell(valueStr, isZebraDark = isZebraDark)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GridCell(
    text: String,
    isHeader: Boolean = false,
    color: Color = PureWhite,
    alignment: Alignment = Alignment.Center,
    isZebraDark: Boolean = false,
    width: androidx.compose.ui.unit.Dp = 72.dp,
    maxLines: Int = 1,
    overflow: androidx.compose.ui.text.style.TextOverflow = androidx.compose.ui.text.style.TextOverflow.Clip,
    modifier: Modifier = Modifier
) {
    val bgColor = if (isHeader) Color(0xFF0F0F1A) else if (isZebraDark) Color(0xFF0C0C14) else Color(0xFF090912)
    Box(
        modifier = modifier
            .width(width)
            .height(48.dp)
            .background(bgColor)
            .border(0.5.dp, Color(0xFF1F1F2F))
            .padding(4.dp),
        contentAlignment = alignment
    ) {
        Text(
            text = text,
            color = if (isHeader) LightGray else color,
            fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
            fontSize = if (isHeader) 12.sp else 13.sp,
            maxLines = maxLines,
            overflow = overflow,
            textAlign = TextAlign.Center
        )
    }
}
