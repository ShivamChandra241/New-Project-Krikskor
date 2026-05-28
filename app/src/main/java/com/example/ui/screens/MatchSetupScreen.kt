package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.entities.PlayerEntity

import com.example.data.entities.formattedName
import com.example.data.entities.unformattedFullName
import com.example.ui.theme.*
import androidx.compose.ui.unit.sp
import com.example.ui.viewmodels.MatchSetupUiState
import com.example.ui.viewmodels.MatchSetupViewModel
import java.util.UUID

private fun androidx.compose.ui.focus.FocusManager.tryClear() {
    try {
        clearFocus()
    } catch (e: Throwable) {
        // Safe check
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchSetupScreen(
    viewModel: MatchSetupViewModel,
    onMatchCreated: (String) -> Unit = {},
    onNavigateToAnalytics: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()
    val commonPlayerId by viewModel.commonPlayerId.collectAsState()
    val scrollState = rememberScrollState()
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

    var showTossDialog by remember { mutableStateOf(false) }
    var tossStep by remember { mutableStateOf(0) } // 0 = Guess, 1 = Flipping, 2 = Preference Selection
    var teamAGuessIsHeads by remember { mutableStateOf(true) } // true for Heads, false for Tails
    var flipResultIsHeads by remember { mutableStateOf(true) }
    var tossWinnerName by remember { mutableStateOf("") }

    LaunchedEffect(showTossDialog, tossStep) {
        if (showTossDialog && tossStep == 1) {
            kotlinx.coroutines.delay(1200) // Beautiful 1.2 second dramatic delay
            flipResultIsHeads = java.util.Random().nextBoolean()
            val teamAGuessCorrect = teamAGuessIsHeads == flipResultIsHeads
            tossWinnerName = if (teamAGuessCorrect) uiState.teamAName else uiState.teamBName
            tossStep = 2
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(bottom = 120.dp) // Space for bottom content
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "KRIKSKOR SETUP",
                    color = LightGray.copy(alpha = 0.4f),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.SansSerif,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 4.sp
                    )
                )
                TextButton(
                    onClick = onNavigateToAnalytics,
                    modifier = Modifier
                        .background(TeamACyan.copy(alpha = 0.08f), RoundedCornerShape(100.dp))
                        .border(1.dp, TeamACyan.copy(alpha = 0.25f), RoundedCornerShape(100.dp))
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text("Analytics 📊", color = TeamACyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }

            // Option to configure last match teams
            val context = androidx.compose.ui.platform.LocalContext.current
            Button(
                onClick = {
                    viewModel.configureLastMatchTeams(onNoMatchFound = {
                        android.widget.Toast.makeText(context, "No previous match found to configure!", android.widget.Toast.LENGTH_SHORT).show()
                    })
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SoftGlowCyan,
                    contentColor = TeamACyan
                ),
                border = BorderStroke(1.dp, TeamACyan.copy(alpha = 0.3f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("🔄 Configure last match teams", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
            }

            // Team A Card
            TeamInputCard(
                teamNameLabel = "Team A Name",
                teamName = uiState.teamAName,
                onTeamNameChange = { viewModel.updateTeamAName(it) },
                borderColor = TeamACyan,
                players = uiState.teamAPlayers,
                isTeamA = true,
                onRemove = { viewModel.removePlayerFromTeamA(it) },
                onSwap = { viewModel.swapToTeamBA(it) },
                onQuickAdd = { name -> viewModel.quickAddPlayer(name, "A") },
                availablePlayers = uiState.availablePlayers.filter { 
                    !uiState.teamAPlayers.contains(it) && !uiState.teamBPlayers.contains(it) 
                },
                onAddExisting = { viewModel.addPlayerToTeamA(it) },
                commonPlayerId = commonPlayerId,
                onLongPressPlayer = { player -> viewModel.setCommonPlayer(player.id) }
            )

            // Team B Card
            TeamInputCard(
                teamNameLabel = "Team B Name",
                teamName = uiState.teamBName,
                onTeamNameChange = { viewModel.updateTeamBName(it) },
                borderColor = TeamBOrange,
                players = uiState.teamBPlayers,
                isTeamA = false,
                onRemove = { viewModel.removePlayerFromTeamB(it) },
                onSwap = { viewModel.swapToTeamAB(it) },
                onQuickAdd = { name -> viewModel.quickAddPlayer(name, "B") },
                availablePlayers = uiState.availablePlayers.filter { 
                    !uiState.teamAPlayers.contains(it) && !uiState.teamBPlayers.contains(it) 
                },
                onAddExisting = { viewModel.addPlayerToTeamB(it) },
                commonPlayerId = commonPlayerId,
                onLongPressPlayer = { player -> viewModel.setCommonPlayer(player.id) }
            )

            // Match Parameters
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DarkGray.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                    .border(1.dp, CardBorder, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "TOTAL OVERS",
                    color = LightGray.copy(alpha = 0.5f),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold, 
                        letterSpacing = 2.sp
                    )
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("4", "5", "6", "Custom").forEach { option ->
                        val isSelected = if (option == "Custom") uiState.showCustomOvers else uiState.selectedOvers == option && !uiState.showCustomOvers
                        val chipBg = if (isSelected) TeamACyan.copy(alpha = 0.12f) else Color(0xFF0F0F1A)
                        val chipBorderColor = if (isSelected) TeamACyan.copy(alpha = 0.8f) else CardBorder
                        val chipTextColor = if (isSelected) TeamACyan else LightGray
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(chipBg)
                                .border(1.dp, chipBorderColor, RoundedCornerShape(12.dp))
                                .clickable {
                                    if (option == "Custom") {
                                        viewModel.setOvers("", true)
                                    } else {
                                        viewModel.setOvers(option, false)
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = option,
                                color = chipTextColor,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    }
                }
                
                if (uiState.showCustomOvers) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = uiState.customOvers,
                            onValueChange = { viewModel.setOvers(it.filter { char -> char.isDigit() }, true) },
                            label = { Text("Custom Overs", color = LightGray) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = TeamACyan,
                                unfocusedBorderColor = CardBorder,
                                focusedLabelColor = TeamACyan,
                                unfocusedLabelColor = LightGray,
                                focusedTextColor = PureWhite,
                                unfocusedTextColor = PureWhite,
                                focusedContainerColor = Color(0xFF0F0F1A),
                                unfocusedContainerColor = Color(0xFF0F0F1A)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true
                        )

                        Button(
                            onClick = {
                                focusManager.clearFocus()
                                val enteredOvers = uiState.customOvers.toIntOrNull()
                                if (enteredOvers != null && enteredOvers > 0) {
                                    viewModel.setOvers(enteredOvers.toString(), true)
                                } else {
                                    viewModel.setOvers("5", true)
                                }
                            },
                            modifier = Modifier.height(56.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TeamACyan.copy(alpha = 0.15f),
                                contentColor = TeamACyan
                            ),
                            border = BorderStroke(1.dp, TeamACyan.copy(alpha = 0.4f)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Confirm", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            
            // The Toss
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DarkGray.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                    .border(1.dp, CardBorder, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "THE TOSS", 
                    color = LightGray.copy(alpha = 0.5f),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold, 
                        letterSpacing = 2.sp
                    )
                )
                Button(
                    onClick = {
                        tossStep = 0
                        showTossDialog = true
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TeamACyan.copy(alpha = 0.1f), 
                        contentColor = TeamACyan
                    ),
                    border = BorderStroke(1.dp, TeamACyan.copy(alpha = 0.30f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("🪙 Toss Coin for Match Setup", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                }
                
                if (uiState.teamBattingFirst != null) {
                    val winner = uiState.tossWinner
                    val mDecision = uiState.tossDecision
                    val statusText = if (winner != null && mDecision != null) {
                        "Toss won by $winner ($mDecision) -> ${uiState.teamBattingFirst} to bat first."
                    } else {
                        "Manual select -> ${uiState.teamBattingFirst} bats first."
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFF0F0F1A), RoundedCornerShape(12.dp))
                            .border(1.dp, TeamACyan.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                            .padding(14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = statusText,
                            color = TeamACyan,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            
            // Phase 9: Last Man Standing Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DarkGray.copy(alpha = 0.3f), RoundedCornerShape(20.dp))
                    .border(1.dp, CardBorder, RoundedCornerShape(20.dp))
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "LAST MAN STANDING", 
                        color = LightGray.copy(alpha = 0.5f),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold, 
                            letterSpacing = 1.5.sp
                        )
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text("Final batter plays alone", color = LightGray, style = MaterialTheme.typography.bodySmall)
                }
                Switch(
                    checked = uiState.isLastManStanding,
                    onCheckedChange = { viewModel.toggleLastManStanding(it) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = PureBlack,
                        checkedTrackColor = TeamACyan,
                        uncheckedThumbColor = LightGray,
                        uncheckedTrackColor = Color(0xFF1E293B)
                    )
                )
            }
            
            Spacer(modifier = Modifier.height(24.dp))
        }
        
        if (showTossDialog) {
            AlertDialog(
                onDismissRequest = { showTossDialog = false },
                properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
                containerColor = Color(0xFF090912),
                modifier = Modifier.border(1.dp, CardBorder, RoundedCornerShape(28.dp)),
                title = {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "🪙 DIGITAL COIN TOSS",
                            color = PureWhite,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.sp
                        )
                    }
                },
                text = {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        when (tossStep) {
                            0 -> {
                                Text(
                                    text = "${uiState.teamAName}, make your call!",
                                    color = PureWhite,
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(bottom = 20.dp)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            teamAGuessIsHeads = true
                                            tossStep = 1
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = TeamACyan.copy(alpha = 0.12f), 
                                            contentColor = TeamACyan
                                        ),
                                        border = BorderStroke(1.dp, TeamACyan.copy(alpha = 0.4f)),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("HEADS 🪙", fontWeight = FontWeight.ExtraBold)
                                    }
                                    Button(
                                        onClick = {
                                            teamAGuessIsHeads = false
                                            tossStep = 1
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = TeamBOrange.copy(alpha = 0.12f), 
                                            contentColor = TeamBOrange
                                        ),
                                        border = BorderStroke(1.dp, TeamBOrange.copy(alpha = 0.4f)),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("TAILS 🪙", fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                            1 -> {
                                CircularProgressIndicator(
                                    color = TeamACyan,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "Coin spinning in the air...",
                                    color = LightGray,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            2 -> {
                                val resultText = if (flipResultIsHeads) "HEADS" else "TAILS"
                                val guessText = if (teamAGuessIsHeads) "HEADS" else "TAILS"
                                Text(
                                    text = "Result: $resultText!",
                                    color = TeamACyan,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "${uiState.teamAName} guessed $guessText",
                                    color = LightGray,
                                    fontSize = 11.sp,
                                    modifier = Modifier.padding(top = 4.dp, bottom = 16.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFF0F0F1A), RoundedCornerShape(12.dp))
                                        .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
                                        .padding(14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "🏆 $tossWinnerName won the toss!",
                                        color = PureWhite,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyLarge,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(
                                    text = "What does $tossWinnerName choose to do?",
                                    color = LightGray,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(bottom = 12.dp)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val battingTeam = tossWinnerName
                                            viewModel.setTossDetails(
                                                tossWinner = tossWinnerName,
                                                tossDecision = "BAT",
                                                battingTeamName = battingTeam
                                            )
                                            showTossDialog = false
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = TeamACyan.copy(alpha = 0.12f), 
                                            contentColor = TeamACyan
                                        ),
                                        border = BorderStroke(1.dp, TeamACyan.copy(alpha = 0.4f)),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("🏏 BAT", fontWeight = FontWeight.Bold)
                                    }
                                    Button(
                                        onClick = {
                                            val battingTeam = if (tossWinnerName == uiState.teamAName) uiState.teamBName else uiState.teamAName
                                            viewModel.setTossDetails(
                                                tossWinner = tossWinnerName,
                                                tossDecision = "BOWL",
                                                battingTeamName = battingTeam
                                            )
                                            showTossDialog = false
                                        },
                                        modifier = Modifier.weight(1f).height(48.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = TeamBOrange.copy(alpha = 0.12f), 
                                            contentColor = TeamBOrange
                                        ),
                                        border = BorderStroke(1.dp, TeamBOrange.copy(alpha = 0.4f)),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("🔴 BOWL", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = {},
                dismissButton = {
                    if (tossStep != 1) {
                        TextButton(onClick = { showTossDialog = false }) {
                            Text("Cancel", color = LightGray)
                        }
                    }
                }
            )
        }

        if (uiState.showWalkOutSequence) {
            WalkOutOverlay(
                uiState = uiState,
                commonPlayerId = commonPlayerId,
                onCancel = { viewModel.cancelWalkOut() },
                onAddPlayer = { name, onAdded -> viewModel.quickAddPlayerAndReturn(name, onAdded) },
                onComplete = { s, ns, b ->
                    viewModel.createMatch(s, ns, b) { matchId ->
                        onMatchCreated(matchId)
                    }
                }
            )
        }
    }
}

@Composable
fun TeamInputCard(
    teamNameLabel: String,
    teamName: String,
    onTeamNameChange: (String) -> Unit,
    borderColor: Color,
    players: List<PlayerEntity>,
    isTeamA: Boolean,
    onRemove: (PlayerEntity) -> Unit,
    onSwap: (PlayerEntity) -> Unit,
    onQuickAdd: (String) -> Unit,
    availablePlayers: List<PlayerEntity>,
    onAddExisting: (PlayerEntity) -> Unit,
    commonPlayerId: Long?,
    onLongPressPlayer: (PlayerEntity) -> Unit
) {
    var showAddDialog by remember { mutableStateOf(false) }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

    Card(
        colors = CardDefaults.cardColors(containerColor = Color(0xFF090912)),
        border = BorderStroke(1.dp, CardBorder),
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .padding(16.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            OutlinedTextField(
                value = teamName,
                onValueChange = onTeamNameChange,
                label = { Text(teamNameLabel, color = LightGray) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = borderColor,
                    unfocusedBorderColor = CardBorder,
                    focusedLabelColor = borderColor,
                    unfocusedLabelColor = LightGray,
                    focusedTextColor = PureWhite,
                    unfocusedTextColor = PureWhite,
                    focusedContainerColor = Color(0xFF0F0F1A),
                    unfocusedContainerColor = Color(0xFF0F0F1A)
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )

            if (players.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    players.forEachIndexed { index, player ->
                        val isCommon = player.id == commonPlayerId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF0F0F1A), shape = RoundedCornerShape(12.dp))
                                .border(1.dp, if (isCommon) TeamBOrange.copy(alpha = 0.35f) else CardBorder, shape = RoundedCornerShape(12.dp))
                                .pointerInput(Unit) {
                                    detectTapGestures(
                                        onLongPress = { onLongPressPlayer(player) }
                                    )
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val displayName = player.formattedName
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(if (isCommon) TeamBOrange.copy(alpha = 0.15f) else CardBorder.copy(alpha = 0.5f), RoundedCornerShape(100.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        color = if (isCommon) TeamBOrange else LightGray,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = if (isCommon) "$displayName (C)" else displayName,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isCommon) TeamBOrange else PureWhite,
                                    fontWeight = if (isCommon) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 13.sp
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(onClick = { onRemove(player) }, modifier = Modifier.size(36.dp)) {
                                    Icon(Icons.Default.Delete, contentDescription = "Remove", tint = WicketRed, modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { onSwap(player) }, modifier = Modifier.size(36.dp)) {
                                    Icon(
                                        imageVector = if (isTeamA) Icons.AutoMirrored.Filled.ArrowForward else Icons.AutoMirrored.Filled.ArrowBack, 
                                        contentDescription = "Swap", 
                                        tint = borderColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = { showAddDialog = true },
                modifier = Modifier.fillMaxWidth().height(44.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = borderColor.copy(alpha = 0.08f), 
                    contentColor = borderColor
                ),
                border = BorderStroke(1.dp, borderColor.copy(alpha = 0.25f)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("+ Add New Member", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
    
    if (showAddDialog) {
        var searchQuery by remember { mutableStateOf("") }
        var showNewPlayerForm by remember { mutableStateOf(false) }
        var newName by remember { mutableStateOf("") }
        
        AlertDialog(
            onDismissRequest = { 
                focusManager.clearFocus()
                showAddDialog = false 
            },
            properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
            containerColor = Color(0xFF090912),
            modifier = Modifier.border(1.dp, CardBorder, RoundedCornerShape(20.dp)),
            title = { Text("Add Player to $teamName", color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 18.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    if (!showNewPlayerForm) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            label = { Text("Search Existing", color = LightGray) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = borderColor,
                                unfocusedBorderColor = CardBorder,
                                focusedTextColor = PureWhite,
                                unfocusedTextColor = PureWhite,
                                focusedContainerColor = Color(0xFF0F0F1A),
                                unfocusedContainerColor = Color(0xFF0F0F1A)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        val filtered = availablePlayers.filter { 
                            val fullName = "${it.firstName} ${it.lastName ?: ""}".trim()
                            fullName.contains(searchQuery, ignoreCase = true) 
                        }.take(5)
                        
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            items(filtered) { p ->
                                Box(
                                    modifier = Modifier
                                        .background(borderColor.copy(alpha = 0.12f), RoundedCornerShape(100.dp))
                                        .border(1.dp, borderColor.copy(alpha = 0.4f), RoundedCornerShape(100.dp))
                                        .clickable { 
                                            focusManager.clearFocus()
                                            onAddExisting(p)
                                            showAddDialog = false 
                                        }
                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text(p.formattedName, color = borderColor, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        
                        TextButton(
                            onClick = { 
                                focusManager.clearFocus()
                                showNewPlayerForm = true 
                            },
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(vertical = 8.dp)
                        ) {
                            Text("+ Create New Player Profile", color = TeamACyan, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        OutlinedTextField(
                            value = newName, 
                            onValueChange = { newName = it }, 
                            label = { Text("Name", color = LightGray) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = borderColor,
                                unfocusedBorderColor = CardBorder,
                                focusedTextColor = PureWhite,
                                unfocusedTextColor = PureWhite,
                                focusedContainerColor = Color(0xFF0F0F1A),
                                unfocusedContainerColor = Color(0xFF0F0F1A)
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                }
            },
            confirmButton = {
                if (showNewPlayerForm) {
                    Button(
                        onClick = { 
                            if (newName.isNotBlank()) { 
                                focusManager.clearFocus()
                                onQuickAdd(newName)
                                showAddDialog = false 
                            } 
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = TeamACyan.copy(alpha = 0.15f),
                            contentColor = TeamACyan
                        ),
                        border = BorderStroke(1.dp, TeamACyan.copy(alpha = 0.4f)),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Save & Add", fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { 
                    focusManager.clearFocus()
                    if (showNewPlayerForm) showNewPlayerForm = false else showAddDialog = false 
                }) {
                    Text("Cancel", color = LightGray)
                }
            }
        )
    }
}

@Composable
fun WalkOutOverlay(
    uiState: MatchSetupUiState,
    commonPlayerId: Long?,
    onCancel: () -> Unit,
    onAddPlayer: (String, (PlayerEntity) -> Unit) -> Unit,
    onComplete: (PlayerEntity, PlayerEntity, PlayerEntity) -> Unit
) {
    var striker by remember { mutableStateOf<PlayerEntity?>(null) }
    var nonStriker by remember { mutableStateOf<PlayerEntity?>(null) }
    var bowler by remember { mutableStateOf<PlayerEntity?>(null) }
    
    var focusedSlot by remember { mutableStateOf(0) } // 0=Striker, 1=NonStriker, 2=Bowler
    var quickSearchQuery by remember { mutableStateOf("") }
    
    var showNewPlayerForm by remember { mutableStateOf(false) }
    var newPlayerName by remember { mutableStateOf("") }
    
    val battingTeamRaw = if (uiState.teamBattingFirst == uiState.teamAName) uiState.teamAPlayers else uiState.teamBPlayers
    val bowlingTeamRaw = if (uiState.teamBattingFirst == uiState.teamAName) uiState.teamBPlayers else uiState.teamAPlayers

    val battingTeam = remember(battingTeamRaw, commonPlayerId, uiState.availablePlayers) {
        val list = battingTeamRaw.toMutableList()
        if (commonPlayerId != null) {
            val cp = uiState.availablePlayers.find { it.id == commonPlayerId }
            if (cp != null && !list.any { it.id == cp.id }) {
                list.add(cp)
            }
        }
        list
    }

    val bowlingTeam = remember(bowlingTeamRaw, commonPlayerId, uiState.availablePlayers) {
        val list = bowlingTeamRaw.toMutableList()
        if (commonPlayerId != null) {
            val cp = uiState.availablePlayers.find { it.id == commonPlayerId }
            if (cp != null && !list.any { it.id == cp.id }) {
                list.add(cp)
            }
        }
        list
    }
    
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current

    Dialog(
        onDismissRequest = {
            focusManager.clearFocus()
            onCancel()
        },
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = PureBlack
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "THE WALK-OUT", 
                        color = PureWhite, 
                        fontFamily = FontFamily.SansSerif, 
                        fontWeight = FontWeight.ExtraBold, 
                        letterSpacing = 2.sp,
                        fontSize = 20.sp
                    )
                    IconButton(
                        onClick = { 
                            focusManager.clearFocus()
                            onCancel()
                        },
                        modifier = Modifier
                            .background(Color(0xFF0F0F1A), RoundedCornerShape(100.dp))
                            .border(1.dp, CardBorder, RoundedCornerShape(100.dp))
                            .size(36.dp)
                    ) {
                        Text("✕", color = LightGray, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
                
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(TeamACyan.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
                        .border(1.dp, TeamACyan.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${uiState.teamBattingFirst} IS BATTING FIRST", 
                        color = TeamACyan, 
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 1.sp
                    )
                }
                
                // Slots
                PlayerSlot(
                    label = "STRIKER (BAT 1)", 
                    value = striker?.formattedName ?: "", 
                    isFocused = focusedSlot == 0, 
                    activeColor = TeamACyan,
                    onClick = { focusedSlot = 0; quickSearchQuery = "" }
                )
                PlayerSlot(
                    label = "NON-STRIKER (BAT 2)", 
                    value = nonStriker?.formattedName ?: "", 
                    isFocused = focusedSlot == 1, 
                    activeColor = TeamACyan,
                    onClick = { focusedSlot = 1; quickSearchQuery = "" }
                )
                PlayerSlot(
                    label = "OPENING BOWLER", 
                    value = bowler?.formattedName ?: "", 
                    isFocused = focusedSlot == 2, 
                    activeColor = TeamBOrange,
                    onClick = { focusedSlot = 2; quickSearchQuery = "" }
                )

                // 1-Letter Quick Search
                val relevantTeam = if (focusedSlot == 2) bowlingTeam else battingTeam
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF090912), RoundedCornerShape(16.dp))
                        .border(1.dp, CardBorder, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "1-LETTER QUICK SEARCH", 
                        color = LightGray, 
                        fontWeight = FontWeight.Bold, 
                        fontSize = 11.sp, 
                        letterSpacing = 1.sp
                    )
                    
                    if (!showNewPlayerForm) {
                        OutlinedTextField(
                            value = quickSearchQuery,
                            onValueChange = { quickSearchQuery = it },
                            modifier = Modifier.fillMaxWidth().height(52.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = PureWhite, 
                                unfocusedTextColor = PureWhite,
                                focusedBorderColor = TeamACyan,
                                unfocusedBorderColor = CardBorder,
                                focusedContainerColor = Color(0xFF0F0F1A),
                                unfocusedContainerColor = Color(0xFF0F0F1A)
                            ),
                            placeholder = { Text("Type initial to search...", color = Color.Gray, fontSize = 13.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )
                        
                        val selectedStrikerId = striker?.id
                        val selectedNonStrikerId = nonStriker?.id
                        val filtered = relevantTeam.filter { 
                            val matchesSearch = if (quickSearchQuery.isEmpty()) true
                                else it.firstName.startsWith(quickSearchQuery, true) || it.lastName?.startsWith(quickSearchQuery, true) == true
                                
                            val notSelfBowling = if (focusedSlot == 2) {
                                it.id != striker?.id && it.id != nonStriker?.id
                            } else true
                            
                            val isDuplicate = if (focusedSlot == 0) {
                                (nonStriker != null) && (it.id == selectedNonStrikerId || it.firstName.equals(nonStriker?.firstName, ignoreCase = true) && (it.lastName ?: "").equals(nonStriker?.lastName ?: "", ignoreCase = true))
                            } else if (focusedSlot == 1) {
                                (striker != null) && (it.id == selectedStrikerId || it.firstName.equals(striker?.firstName, ignoreCase = true) && (it.lastName ?: "").equals(striker?.lastName ?: "", ignoreCase = true))
                            } else false
                            
                            matchesSearch && notSelfBowling && !isDuplicate
                        }
                        
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            contentPadding = PaddingValues(vertical = 4.dp)
                        ) {
                            items(filtered) { p ->
                                Box(
                                    modifier = Modifier
                                        .background(TeamACyan.copy(alpha = 0.08f), RoundedCornerShape(100.dp))
                                        .border(1.dp, TeamACyan.copy(alpha = 0.35f), RoundedCornerShape(100.dp))
                                        .clickable {
                                            focusManager.clearFocus()
                                            if (focusedSlot == 0) { striker = p; focusedSlot = 1; quickSearchQuery = "" }
                                            else if (focusedSlot == 1) { nonStriker = p; focusedSlot = 2; quickSearchQuery = "" }
                                            else if (focusedSlot == 2) { bowler = p; }
                                        }
                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text(p.formattedName, color = TeamACyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            item {
                                Box(
                                    modifier = Modifier
                                        .background(PureBlack, RoundedCornerShape(100.dp))
                                        .border(1.dp, CardBorder, RoundedCornerShape(100.dp))
                                        .clickable { 
                                            focusManager.clearFocus()
                                            showNewPlayerForm = true 
                                        }
                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                ) {
                                    Text("+ New Member", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = newPlayerName, 
                            onValueChange = { newPlayerName = it }, 
                            label = { Text("Name", color = LightGray) }, 
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = PureWhite, 
                                unfocusedTextColor = PureWhite,
                                focusedBorderColor = TeamACyan,
                                unfocusedBorderColor = CardBorder,
                                focusedContainerColor = Color(0xFF0F0F1A),
                                unfocusedContainerColor = Color(0xFF0F0F1A)
                            ),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp), 
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                        ) {
                            TextButton(onClick = { 
                                focusManager.clearFocus()
                                showNewPlayerForm = false 
                            }) { Text("Cancel", color = LightGray) }
                            Button(
                                onClick = {
                                    if (newPlayerName.isNotBlank()) {
                                        focusManager.clearFocus()
                                        onAddPlayer(newPlayerName) { p ->
                                            if (focusedSlot == 0) { striker = p; focusedSlot = 1 }
                                            else if (focusedSlot == 1) { nonStriker = p; focusedSlot = 2 }
                                            else if (focusedSlot == 2) { bowler = p; }
                                            showNewPlayerForm = false
                                            newPlayerName = ""
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TeamACyan.copy(alpha = 0.15f),
                                    contentColor = TeamACyan
                                ),
                                border = BorderStroke(1.dp, TeamACyan.copy(alpha = 0.4f)),
                                shape = RoundedCornerShape(10.dp)
                            ) { 
                                Text("Save & Pick", fontWeight = FontWeight.Bold) 
                            }
                        }
                    }
                }
                
                Spacer(modifier = Modifier.weight(1f))
                
                val ready = striker != null && nonStriker != null && bowler != null
                Button(
                    onClick = { 
                        focusManager.clearFocus()
                        if (ready) onComplete(striker!!, nonStriker!!, bowler!!) 
                    },
                    modifier = Modifier.fillMaxWidth().height(56.dp).padding(bottom = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (ready) TeamACyan else Color(0xFF1A1A24),
                        contentColor = if (ready) PureBlack else LightGray
                    ),
                    border = if (ready) BorderStroke(1.dp, TeamACyan.copy(alpha = 0.6f)) else null,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        text = "PLAY BALL", 
                        fontFamily = FontFamily.SansSerif, 
                        fontWeight = FontWeight.ExtraBold, 
                        fontSize = 18.sp,
                        letterSpacing = 2.sp
                    )
                }
            }
        }
    }
}

@Composable
fun PlayerSlot(
    label: String, 
    value: String, 
    isFocused: Boolean, 
    activeColor: Color,
    onClick: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label, 
            color = if (isFocused) activeColor else LightGray, 
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = FontWeight.Bold, 
                letterSpacing = 1.sp
            )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(if (isFocused) activeColor.copy(alpha = 0.08f) else Color(0xFF090912), RoundedCornerShape(12.dp))
                .border(1.dp, if (isFocused) activeColor else CardBorder, RoundedCornerShape(12.dp))
                .clickable { onClick() }
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = if (value.isNotEmpty()) value else "TAP TO SELECT...", 
                color = if (value.isNotEmpty()) PureWhite else Color.Gray,
                fontWeight = if (value.isNotEmpty()) FontWeight.Bold else FontWeight.Normal,
                fontSize = 14.sp
            )
        }
    }
}
