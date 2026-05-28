package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.*
import com.example.ui.viewmodels.LiveScoreUiState
import com.example.ui.viewmodels.LiveScoreViewModel
import com.example.data.entities.formattedName
import com.example.data.entities.unformattedFullName
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow

private fun androidx.compose.ui.focus.FocusManager.tryClear() {
    try {
        clearFocus()
    } catch (e: Throwable) {
        // Safe check
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LiveScoreScreen(
    viewModel: LiveScoreViewModel,
    onNavigateToMatchList: () -> Unit = {},
    onNavigateToMatchSetup: () -> Unit = {}
) {
    val uiState by viewModel.uiState.collectAsState()

    if (uiState.match == null || uiState.match?.isCompleted == true) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PureBlack)
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth(0.85f)
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Start Match",
                    tint = TeamACyan,
                    modifier = Modifier.size(64.dp)
                )
                
                Text(
                    text = "No Active Match Session",
                    color = PureWhite,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )
                
                Text(
                    text = "Start a new match from the Setup tab to begin scoring in real-time.",
                    color = LightGray,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyMedium,
                    lineHeight = 20.sp
                )
                
                Spacer(modifier = Modifier.height(8.dp))
                
                Button(
                    onClick = onNavigateToMatchSetup,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TeamACyan,
                        contentColor = PureBlack
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(
                        text = "START NEW MATCH",
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        letterSpacing = 0.5.sp
                    )
                }
            }
        }
        return
    }

    val showInningsSummaryDialog by viewModel.showInningsSummaryDialog.collectAsState()
    val strikerPlayer by viewModel.strikerPlayer.collectAsState()
    val nonStrikerPlayer by viewModel.nonStrikerPlayer.collectAsState()
    val bowlerPlayer by viewModel.bowlerPlayer.collectAsState()
    var showTeamInfoDialog by remember { mutableStateOf(false) }

    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    DisposableEffect(context) {
        val activity = context.findActivity()
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(PureBlack)
        ) {
            // Top HUD
            ScoreHudBlock(
                uiState = uiState,
                viewModel = viewModel,
                onTitleLongClick = { showTeamInfoDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
            )

            // Middle Context
            MatchContextBlock(
                uiState = uiState,
                strikerPlayer = strikerPlayer,
                nonStrikerPlayer = nonStrikerPlayer,
                bowlerPlayer = bowlerPlayer,
                onGhostEdit = { index ->
                    haptics.safePerform(HapticFeedbackType.LongPress)
                    viewModel.onBallLongPressed(index)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentHeight()
            )

            // Phase 8: Ghosting Fast-Forward Rebuild
            if (uiState.erasedGhostDeliveries.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.erasedGhostDeliveries) { ghost ->
                        val txt = when {
                            ghost.isWicket -> "W"
                            ghost.isWide -> "WD"
                            ghost.isNoBall -> "NB"
                            ghost.isOneDeclare -> "1-D"
                            else -> ghost.runsScored.toString()
                        }
                        OutlinedButton(
                            onClick = { viewModel.reapplyGhostDelivery(ghost) },
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = TeamBOrange.copy(alpha = 0.2f)),
                            border = BorderStroke(1.dp, TeamBOrange)
                        ) {
                            Text("Confirm Old Ball: $txt", color = TeamBOrange)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Bottom Action Pad (weight 1 to consume remaining space)
            ActionPadBlock(
                uiState = uiState,
                viewModel = viewModel,
                modifier = Modifier.weight(1f)
            )
        }


    }
    
    // Phase 4: Over Summary Dialog
    if (uiState.showOverSummaryDialog) {
        val overRuns = uiState.currentOverDeliveries.sumOf { it.runsScored + if (it.isWide || it.isNoBall) 1 else 0 }
        val overWickets = uiState.currentOverDeliveries.count { it.isWicket }
        val deliveriesInOver = uiState.currentOverDeliveries

        var secondsLeft by remember { mutableStateOf(3) }
        LaunchedEffect(Unit) {
            while (secondsLeft > 0) {
                kotlinx.coroutines.delay(1000L)
                secondsLeft--
            }
            viewModel.dismissOverSummary()
            viewModel.openNextBowlerSearch()
        }

        androidx.compose.ui.window.Dialog(
            onDismissRequest = { /* completely non-cancelable */ },
            properties = androidx.compose.ui.window.DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
        ) {
            Surface(
                color = DarkGray,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, TeamACyan.copy(alpha = 0.5f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "OVER COMPLETED",
                        color = TeamACyan,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("RUNS", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("$overRuns", color = PureWhite, fontSize = 28.sp, fontWeight = FontWeight.Black)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("EXTRAS", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            val widesCount = deliveriesInOver.count { it.isWide }
                            val noBallsCount = deliveriesInOver.count { it.isNoBall }
                            Text(
                                text = "${widesCount}WD, ${noBallsCount}NB",
                                color = TeamBOrange,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("WICKETS", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            Text("$overWickets", color = WicketRed, fontSize = 28.sp, fontWeight = FontWeight.Black)
                        }
                    }

                    Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color.Gray.copy(alpha = 0.3f)))

                    Text(
                        text = "DELIVERIES",
                        color = LightGray,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 4.dp)
                        ) {
                            deliveriesInOver.forEach { delivery ->
                                val isWide = delivery.isWide
                                val isNoBall = delivery.isNoBall
                                val isWicket = delivery.isWicket

                                val text = when {
                                    isWide -> "WD"
                                    isNoBall -> "NB"
                                    isWicket -> "W"
                                    else -> "${delivery.runsScored}"
                                }

                                val bgColor = when {
                                    isWicket -> WicketRed
                                    isWide || isNoBall -> TeamBOrange
                                    else -> LightGray
                                }

                                val textColor = when {
                                    isWicket || isWide || isNoBall -> PureWhite
                                    else -> PureBlack
                                }

                                val isWideOrNoBall = isWide || isNoBall
                                val shape = RoundedCornerShape(6.dp)
                                val sizeModifier = if (isWideOrNoBall) {
                                    Modifier.height(28.dp).width(44.dp)
                                } else {
                                    Modifier.size(28.dp)
                                }

                                Box(
                                    modifier = sizeModifier
                                        .clip(shape)
                                        .background(bgColor),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isWideOrNoBall) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.Center,
                                            modifier = Modifier.padding(horizontal = 2.dp)
                                        ) {
                                            Text(
                                                text = if (isNoBall) "NB" else "WD",
                                                color = textColor,
                                                fontSize = 8.sp,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Spacer(modifier = Modifier.width(2.dp))
                                            Text(
                                                text = "${delivery.runsScored}",
                                                color = textColor,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Black
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = text,
                                            color = textColor,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = TeamACyan,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Next bowler in ${secondsLeft}s...",
                            color = LightGray,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }

    // Phase 4: Bowler Change logic
    if (uiState.showBowlerChange) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissBowlerChangeAndOpenSearch() },
            title = { Text("Common Player Notice", color = TeamBOrange) },
            text = { Text("The incoming batter is also the current bowler. You must swap the bowler before continuing.", color = LightGray) },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissBowlerChangeAndOpenSearch() }) {
                    Text("Select New Bowler", color = TeamACyan)
                }
            },
            containerColor = DarkGray
        )
    }

    // Phase 4: Ghost Edit Validation
    if (uiState.ghostEditWarningDialogVisible) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissGhostEditWarning() },
            title = { Text("Edit this delivery?", color = PureWhite) },
            text = { Text("Warning: All subsequent deliveries in this over will be marked for re-entry.", color = WicketRed) },
            confirmButton = {
                TextButton(onClick = { viewModel.confirmStartGhostEdit() }) {
                    Text("YES, EDIT", color = WicketRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissGhostEditWarning() }) {
                    Text("CANCEL", color = LightGray)
                }
            },
            containerColor = DarkGray
        )
    }

    // Phase 7: Dead Ball Warning
    if (uiState.showDeadBallWarning) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissDeadBallWarning() },
            title = { Text("Dead Ball", color = TeamBOrange) },
            text = { Text("Delivery nullified. Re-bowl required.", color = LightGray) },
            confirmButton = {
                TextButton(onClick = { viewModel.dismissDeadBallWarning() }) { Text("OK", color = TeamACyan) }
            },
            containerColor = DarkGray
        )
    }
    
    // Phase 7: Wicket Wizard
    if (uiState.showWicketWizard && !uiState.isViewerMode) {
        WicketWizardModal(uiState = uiState, viewModel = viewModel)
    }

    // Phase 10: Admin Tools
    if (uiState.showAdminTools && !uiState.isViewerMode) {
        AdminToolsBottomSheet(
            uiState = uiState,
            viewModel = viewModel,
            strikerPlayer = strikerPlayer,
            nonStrikerPlayer = nonStrikerPlayer,
            bowlerPlayer = bowlerPlayer,
            onAbandonMatch = onNavigateToMatchList
        )
    }
    
    // Phase 10: Withdraw Player Search
    if (uiState.showWithdrawPlayerSearch && !uiState.isViewerMode) {
        WithdrawPlayerOverlay(uiState = uiState, viewModel = viewModel)
    }



    if (showInningsSummaryDialog) {
        InningsSummaryScreenContent(
            uiState = uiState,
            viewModel = viewModel,
            onNavigateToMatchSetup = onNavigateToMatchSetup
        )
    }

    if (uiState.showInnings2WalkOut && !uiState.isViewerMode) {
        Innings2WalkOutOverlay(
            uiState = uiState,
            viewModel = viewModel,
            onCancel = { viewModel.cancelInnings2WalkOut() }
        )
    }

    if (uiState.showNextBowlerSearch) {
        NextBowlerOverlay(uiState = uiState, viewModel = viewModel)
    }

    if (showTeamInfoDialog) {
        TeamInfoOverlay(
            uiState = uiState,
            onDismiss = { showTeamInfoDialog = false }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ScoreHudBlock(uiState: LiveScoreUiState, viewModel: LiveScoreViewModel, onTitleLongClick: () -> Unit, modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(1250, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 2.dp, start = 12.dp, end = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            // Left: Innings badge
            val badgeColor = if (uiState.inningsNumber == 1) TeamACyan else TeamBOrange
            val badgeBg = if (uiState.inningsNumber == 1) SoftGlowCyan else SoftGlowOrange
            Row(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .background(badgeBg, RoundedCornerShape(100.dp))
                    .border(1.dp, badgeColor.copy(alpha = 0.25f), RoundedCornerShape(100.dp))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(badgeColor.copy(alpha = pulseAlpha))
                    )
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(badgeColor)
                    )
                }
                Text(
                    text = "INN ${uiState.inningsNumber}",
                    color = badgeColor,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.5.sp
                )
            }

            // Center: BRAND NAME
            Text(
                text = "Krikskor Pro",
                color = LightGray.copy(alpha = 0.5f),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = FontFamily.SansSerif,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 3.sp,
                    fontSize = 14.sp
                ),
                modifier = Modifier
                    .align(Alignment.Center)
                    .combinedClickable(
                        onLongClick = onTitleLongClick,
                        onClick = {}
                    )
            )

            // Right: GEAR icon (IconButton with custom gear style)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .size(30.dp)
                    .background(DarkGray, RoundedCornerShape(9.dp))
                    .border(1.dp, CardBorder, RoundedCornerShape(9.dp))
                    .clickable { viewModel.toggleAdminTools() },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "⚙",
                    color = LightGray,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = DarkGray.copy(alpha = 0.6f)),
            border = BorderStroke(1.dp, CardBorder),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight(),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Left area: Total Score and wickets
                Column(
                    modifier = Modifier
                        .weight(0.57f)
                        .padding(horizontal = 12.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = "TOTAL SCORE",
                        color = LightGray.copy(alpha = 0.5f),
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 2.sp
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Text(
                        text = "${uiState.matchScore}",
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Black,
                        color = PureWhite,
                        letterSpacing = (-1).sp,
                        lineHeight = 44.sp
                    )
                    Spacer(modifier = Modifier.height(1.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "/",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Light,
                            color = LightGray.copy(alpha = 0.4f)
                        )
                        Text(
                            text = "${uiState.matchWickets}",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Black,
                            color = WicketRed
                        )
                        Text(
                            text = "wickets",
                            color = LightGray.copy(alpha = 0.5f),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            modifier = Modifier.padding(start = 1.dp)
                        )
                    }
                     // Target chip for Innings 2 layout (Img 3)
                     if (uiState.inningsNumber == 2) {
                         Spacer(modifier = Modifier.height(2.dp))
                         Surface(
                             shape = RoundedCornerShape(8.dp),
                             color = TeamBOrange.copy(alpha = 0.08f),
                             border = BorderStroke(1.dp, TeamBOrange.copy(alpha = 0.25f)),
                             modifier = Modifier.padding(top = 2.dp)
                         ) {
                             Row(
                                 verticalAlignment = Alignment.CenterVertically,
                                 modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                 horizontalArrangement = Arrangement.spacedBy(4.dp)
                             ) {
                                 Text(
                                     text = "TARGET",
                                     color = LightGray.copy(alpha = 0.5f),
                                     fontSize = 8.sp,
                                     fontWeight = FontWeight.Bold,
                                     letterSpacing = 1.sp
                                 )
                                 Text(
                                     text = "${uiState.targetRuns ?: 0}",
                                     color = TeamBOrange,
                                     fontSize = 12.sp,
                                     fontWeight = FontWeight.Black
                                 )
                             }
                         }
                     }
                 }

                 // Custom beautiful vertical divider
                 Box(
                     modifier = Modifier
                         .width(1.dp)
                         .height(70.dp)
                         .background(
                             brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                                 colors = listOf(
                                     androidx.compose.ui.graphics.Color.Transparent,
                                     CardBorder.copy(alpha = 0.8f),
                                     CardBorder.copy(alpha = 0.8f),
                                     androidx.compose.ui.graphics.Color.Transparent
                                 )
                             )
                         )
                 )

                 // Right Area: Metrics (Overs, Run Rate, Max Overs / Req Rate)
                 Column(
                     modifier = Modifier
                         .weight(0.43f)
                         .padding(horizontal = 12.dp),
                     verticalArrangement = Arrangement.spacedBy(8.dp)
                 ) {
                     // 1. OVERS
                     Column {
                         Text(
                             text = "OVERS",
                             color = LightGray.copy(alpha = 0.5f),
                             fontSize = 8.sp,
                             fontWeight = FontWeight.Bold,
                             letterSpacing = 1.8.sp
                         )
                         Text(
                             text = "${uiState.oversCompleted}.${uiState.ballsInCurrentOver}",
                             color = PureWhite,
                             fontSize = 24.sp,
                             fontWeight = FontWeight.SemiBold,
                             fontFamily = FontFamily.SansSerif
                         )
                     }

                     // 2. RUN RATE
                     Column {
                         Text(
                             text = "RUN RATE",
                             color = LightGray.copy(alpha = 0.5f),
                             fontSize = 8.sp,
                             fontWeight = FontWeight.Bold,
                             letterSpacing = 1.8.sp
                         )
                         Text(
                             text = String.format("%.2f", uiState.runRate),
                             color = TeamBOrange, // styled orange as in the screens
                             fontSize = 24.sp,
                             fontWeight = FontWeight.SemiBold,
                             fontFamily = FontFamily.SansSerif
                         )
                     }

                     // 3. REQUIRED RATE (for 2nd innings) or MAX OVERS
                     if (uiState.inningsNumber == 2) {
                         val remainingRuns = maxOf(0, (uiState.targetRuns ?: 0) - uiState.totalRuns)
                         val remainingBalls = maxOf(0, (uiState.maxOvers * 6) - (uiState.oversCompleted * 6 + uiState.ballsInCurrentOver))
                         val rrr = if (remainingBalls > 0) (remainingRuns.toFloat() / remainingBalls.toFloat()) * 6f else 0.0f
                         Column {
                             Text(
                                 text = "REQ. RATE",
                                 color = LightGray.copy(alpha = 0.5f),
                                 fontSize = 8.sp,
                                 fontWeight = FontWeight.Bold,
                                 letterSpacing = 1.8.sp
                             )
                             Text(
                                 text = String.format("%.2f", rrr),
                                 color = TeamBOrange,
                                 fontSize = 24.sp,
                                 fontWeight = FontWeight.SemiBold,
                                 fontFamily = FontFamily.SansSerif
                             )
                         }
                     } else {
                         // 4. MAX OVERS
                         Column {
                             Text(
                                 text = "MAX OVERS",
                                 color = LightGray.copy(alpha = 0.5f),
                                 fontSize = 8.sp,
                                 fontWeight = FontWeight.Bold,
                                 letterSpacing = 1.8.sp
                             )
                             Text(
                                 text = "${uiState.maxOvers}",
                                 color = PureWhite,
                                 fontSize = 24.sp,
                                 fontWeight = FontWeight.SemiBold,
                                 fontFamily = FontFamily.SansSerif
                             )
                         }
                     }
                 }
             }
         }

         if (uiState.inningsNumber == 2) {
             val remainingRuns = maxOf(0, (uiState.targetRuns ?: 0) - uiState.totalRuns)
             val remainingBalls = maxOf(0, (uiState.maxOvers * 6) - (uiState.oversCompleted * 6 + uiState.ballsInCurrentOver))
             Spacer(modifier = Modifier.height(4.dp))
             Surface(
                 shape = RoundedCornerShape(12.dp),
                 color = TeamBOrange.copy(alpha = 0.08f),
                 border = BorderStroke(1.dp, TeamBOrange.copy(alpha = 0.2f)),
                 modifier = Modifier.fillMaxWidth()
             ) {
                 Row(
                     horizontalArrangement = Arrangement.Center,
                     verticalAlignment = Alignment.CenterVertically,
                     modifier = Modifier.padding(vertical = 10.dp, horizontal = 16.dp)
                 ) {
                     Box(
                         modifier = Modifier
                             .size(5.dp)
                             .clip(CircleShape)
                             .background(TeamBOrange)
                     )
                     Spacer(modifier = Modifier.width(6.dp))
                     Text(
                         text = "NEED $remainingRuns RUNS IN $remainingBalls BALLS",
                         color = TeamBOrange,
                         fontSize = 11.sp,
                         fontWeight = FontWeight.ExtraBold,
                         letterSpacing = 1.sp
                     )
                 }
             }
         }

         if (false) {
             Box(
                 modifier = Modifier
                     .padding(top = 4.dp)
                     .background(WicketRed.copy(alpha = 0.15f), RoundedCornerShape(100.dp))
                     .border(1.dp, WicketRed, RoundedCornerShape(100.dp))
                     .padding(horizontal = 16.dp, vertical = 4.dp)
             ) {
                 // FH display moved to striker side
             }
         }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminToolsBottomSheet(
    uiState: LiveScoreUiState,
    viewModel: LiveScoreViewModel,
    strikerPlayer: com.example.data.entities.PlayerEntity?,
    nonStrikerPlayer: com.example.data.entities.PlayerEntity?,
    bowlerPlayer: com.example.data.entities.PlayerEntity?,
    onAbandonMatch: () -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = { viewModel.toggleAdminTools() },
        containerColor = DarkGray,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(24.dp)
        ) {
            Text("Match Admin Tools", color = PureWhite, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            
            // 1. Dynamic Over Adjustment
            Card(colors = CardDefaults.cardColors(containerColor = PureBlack), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Total Match Overs", color = TeamACyan, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        IconButton(onClick = { viewModel.updateTotalOvers(-1) }, modifier = Modifier.background(DarkGray, CircleShape)) {
                            Text("-", color = PureWhite, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                        Text("${uiState.match?.totalOvers ?: uiState.maxOvers}", color = PureWhite, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        IconButton(onClick = { viewModel.updateTotalOvers(1) }, modifier = Modifier.background(DarkGray, CircleShape)) {
                            Text("+", color = PureWhite, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Text("Current: ${uiState.oversCompleted} completed.", color = LightGray, fontSize = 12.sp)
                }
            }
            
            // 2. Mid-Match Roster Add
            var showAddPlayerDialog by remember { mutableStateOf(false) }
            Card(colors = CardDefaults.cardColors(containerColor = PureBlack), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Mid-Match Shuffles", color = TeamACyan, fontWeight = FontWeight.Bold)
                    Button(
                        onClick = { showAddPlayerDialog = true },
                        colors = ButtonDefaults.buttonColors(containerColor = TeamACyan.copy(alpha=0.2f), contentColor = TeamACyan),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("+ Add Player to Match")
                    }
                }
            }

            if (showAddPlayerDialog) {
                var newPlayerName by remember { mutableStateOf("") }
                var selectedTeam by remember { mutableStateOf("A") }
                AlertDialog(
                    onDismissRequest = { showAddPlayerDialog = false },
                    title = { Text("Add Mid-Match", color = PureWhite) },
                    containerColor = DarkGray,
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            OutlinedTextField(
                                value = newPlayerName,
                                onValueChange = { newPlayerName = it },
                                label = { Text("Player Name") },
                                singleLine = true
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilterChip(
                                    selected = selectedTeam == "A",
                                    onClick = { selectedTeam = "A" },
                                    label = { Text("Team A") }
                                )
                                FilterChip(
                                    selected = selectedTeam == "B",
                                    onClick = { selectedTeam = "B" },
                                    label = { Text("Team B") }
                                )
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            if (newPlayerName.isNotBlank()) {
                                viewModel.midMatchAddPlayer(newPlayerName, selectedTeam)
                                showAddPlayerDialog = false
                            }
                        }) { Text("Force Add", color = TeamACyan) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddPlayerDialog = false }) { Text("Cancel", color = LightGray) }
                    }
                )
            }

            // 4. Retire Player & Swap Strike
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { 
                        viewModel.swapStrike()
                        viewModel.toggleAdminTools()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = TeamACyan, contentColor = PureBlack),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Swap Strike", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
                Button(
                    onClick = {
                        viewModel.openWithdrawPlayer()
                        viewModel.toggleAdminTools()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = WicketRed, contentColor = PureWhite),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Retire/Withdraw", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }

            // Phase 3: Innings Declaration & Match Abandonment
            var showAbandonConfirmDialog by remember { mutableStateOf(false) }
            Card(colors = CardDefaults.cardColors(containerColor = PureBlack), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Match Conclusion", color = TeamBOrange, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                viewModel.declareInnings()
                                viewModel.toggleAdminTools()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = TeamBOrange.copy(alpha = 0.2f), contentColor = TeamBOrange),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Declare Inn")
                        }
                        Button(
                            onClick = {
                                showAbandonConfirmDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = WicketRed.copy(alpha = 0.2f), contentColor = WicketRed),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Abandon")
                        }
                    }
                }
            }
            
            if (showAbandonConfirmDialog) {
                androidx.compose.material3.AlertDialog(
                    onDismissRequest = { showAbandonConfirmDialog = false },
                    title = { Text("Abandon Match?", fontWeight = FontWeight.Bold, color = PureWhite) },
                    text = { Text("Are you sure you want to abandon this match? Its scores and player statistics will NOT be counted in overall or historical calculations.", color = LightGray) },
                    confirmButton = {
                        Button(
                            onClick = {
                                showAbandonConfirmDialog = false
                                viewModel.abandonMatch()
                                viewModel.toggleAdminTools()
                                onAbandonMatch()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = WicketRed, contentColor = PureWhite)
                        ) {
                            Text("Abandon")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAbandonConfirmDialog = false }) {
                            Text("Cancel", color = LightGray)
                        }
                    },
                    containerColor = DarkGray
                )
            }
            
            Spacer(modifier = Modifier.height(48.dp))
        }
    }
}

@Composable
fun StatAdjuster(label: String, value: Int, onMinus: () -> Unit, onPlus: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = LightGray, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onMinus, modifier = Modifier.size(24.dp)) { Text("-", color = PureWhite) }
            Text(value.toString(), color = PureWhite, modifier = Modifier.padding(horizontal = 8.dp))
            IconButton(onClick = onPlus, modifier = Modifier.size(24.dp)) { Text("+", color = PureWhite) }
        }
    }
}

@Composable
fun WithdrawPlayerOverlay(uiState: LiveScoreUiState, viewModel: LiveScoreViewModel) {
    var quickSearchQuery by remember { mutableStateOf("") }
    
    // Smart derived filtering
    val availableRoster by remember(uiState.battingTeamPlayers, quickSearchQuery, uiState.currentStrikerId, uiState.currentNonStrikerId, uiState.dismissedPlayerIds) {
        derivedStateOf {
            val roster = uiState.battingTeamPlayers.filter {
                it.id != uiState.currentStrikerId && 
                it.id != uiState.currentNonStrikerId && 
                !uiState.dismissedPlayerIds.contains(it.id)
            }
            if (quickSearchQuery.isEmpty()) roster else roster.filter {
                it.firstName.startsWith(quickSearchQuery, true) || it.lastName?.startsWith(quickSearchQuery, true) == true
            }
        }
    }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = { viewModel.dismissWithdrawPlayer() },
        properties = androidx.compose.ui.window.DialogProperties(dismissOnBackPress = true, dismissOnClickOutside = true)
    ) {
        Surface(color = DarkGray, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Withdraw Player", color = WicketRed, style = MaterialTheme.typography.titleLarge)
                Text("${uiState.strikerName} is retiring. This will NOT count as a wicket.", color = LightGray)
                
                OutlinedTextField(
                    value = quickSearchQuery,
                    onValueChange = { quickSearchQuery = it },
                    label = { Text("Search Next Batter") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = PureWhite, unfocusedTextColor = PureWhite)
                )
                
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(availableRoster) { p ->
                        FilterChip(
                            selected = false,
                            onClick = { 
                                viewModel.confirmWithdrawPlayer(p.id, "${p.firstName} ${p.lastName ?: ""}".trim())
                            },
                            label = { Text("${p.firstName} ${p.lastName ?: ""}".trim()) }
                        )
                    }
                }
                
                Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                    TextButton(onClick = { viewModel.dismissWithdrawPlayer() }) { Text("Cancel", color = LightGray) }
                }
            }
        }
    }
}

@Composable
fun NextBowlerOverlay(uiState: LiveScoreUiState, viewModel: LiveScoreViewModel) {
    val context = LocalContext.current
    var quickSearchQuery by remember { mutableStateOf("") }
    
    // Smart derived filtering that excludes current bowler and active batsmen
    val availableBowlers by remember(uiState.bowlingTeamPlayers, quickSearchQuery, uiState.currentBowlerId, uiState.currentStrikerId, uiState.currentNonStrikerId) {
        derivedStateOf {
            val roster = uiState.bowlingTeamPlayers.filter {
                it.id != uiState.currentBowlerId && it.id != uiState.currentStrikerId && it.id != uiState.currentNonStrikerId
            }
            if (quickSearchQuery.isEmpty()) roster else roster.filter {
                it.firstName.startsWith(quickSearchQuery, true) || it.lastName?.startsWith(quickSearchQuery, true) == true
            }
        }
    }

    androidx.compose.ui.window.Dialog(
        onDismissRequest = { /* Non-dismissible */ },
        properties = androidx.compose.ui.window.DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(color = DarkGray, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = if (uiState.ballsInCurrentOver > 0) "Mid-Over Bowler Swap" else "Select Next Bowler",
                    color = TeamACyan,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (uiState.ballsInCurrentOver > 0) {
                        "Common Player batsman swap exception. Select any fielder to complete the remaining balls of this over."
                    } else {
                        "Previous bowler (${uiState.bowlerName}) cannot bowl two consecutive overs."
                    },
                    color = LightGray,
                    style = MaterialTheme.typography.bodyMedium
                )
                
                OutlinedTextField(
                    value = quickSearchQuery,
                    onValueChange = { quickSearchQuery = it },
                    label = { Text("1-Letter Quick Search") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = PureWhite, unfocusedTextColor = PureWhite)
                )
                
                LazyRow(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(availableBowlers) { p ->
                        val fullName = "${p.firstName} ${p.lastName ?: ""}".trim()
                        FilterChip(
                            selected = false,
                            onClick = { 
                                val error = viewModel.selectNextBowler(p.id, fullName)
                                if (error != null) {
                                    android.widget.Toast.makeText(context, error, android.widget.Toast.LENGTH_SHORT).show()
                                }
                            },
                            label = { Text(p.firstName) },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = PureBlack,
                                labelColor = PureWhite
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DiagonalPlayerName(
    name: String,
    isStriker: Boolean
) {
    val trimmed = name.trim()
    val color = if (isStriker) TeamACyan else LightGray
    val style = MaterialTheme.typography.titleMedium
    
    Text(
        text = if (isStriker) "$trimmed *" else trimmed,
        color = color,
        style = style,
        maxLines = 1,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        textAlign = if (isStriker) TextAlign.Start else TextAlign.End
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MatchContextBlock(
    uiState: LiveScoreUiState, 
    strikerPlayer: com.example.data.entities.PlayerEntity?,
    nonStrikerPlayer: com.example.data.entities.PlayerEntity?,
    bowlerPlayer: com.example.data.entities.PlayerEntity?,
    onGhostEdit: (Int) -> Unit, 
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = DarkGray),
            border = BorderStroke(1.5.dp, CardBorder),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                // Top Half: Batting (Clean, vertically stacked Column)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Striker Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = SoftGlowCyan,
                                border = BorderStroke(1.dp, TeamACyan.copy(alpha = 0.4f)),
                                modifier = Modifier.padding(end = 6.dp)
                            ) {
                                Text(
                                    text = "STR",
                                    color = TeamACyan,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = strikerPlayer?.formattedName ?: uiState.strikerName,
                                color = TeamACyan,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            if (uiState.isFreeHitActive) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(4.dp),
                                    color = WicketRed.copy(alpha = 0.12f),
                                    border = BorderStroke(1.dp, WicketRed.copy(alpha = 0.6f)),
                                ) {
                                    Text(
                                        text = "FREE HIT",
                                        color = WicketRed,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                                    )
                                }
                            }
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(start = 6.dp)
                        ) {
                            
                            // Runs/Balls column
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = "${uiState.strikerRuns}",
                                        color = PureWhite,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                    Text(
                                        text = "(${uiState.strikerBalls})",
                                        color = LightGray,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Normal,
                                        modifier = Modifier.padding(start = 2.dp, bottom = 1.dp)
                                    )
                                }
                                Text(
                                    text = "R(B)",
                                    color = LightGray.copy(alpha = 0.6f),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                )
                            }

                            // Strike Rate column
                            val strSR = if (uiState.strikerBalls > 0) (uiState.strikerRuns.toFloat() / uiState.strikerBalls * 100f) else 0f
                            val srFormatted = if (strSR % 1.0f == 0.0f) strSR.toInt().toString() else String.format("%.0f", strSR)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = srFormatted,
                                    color = TeamACyan,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black
                                )
                                Text(
                                    text = "SR",
                                    color = LightGray.copy(alpha = 0.6f),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                )
                            }
                        }
                    }

                    // Non-Striker Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = PureBlack.copy(alpha = 0.3f),
                                border = BorderStroke(0.5.dp, CardBorder),
                                modifier = Modifier.padding(end = 6.dp)
                            ) {
                                Text(
                                    text = "NON",
                                    color = LightGray,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                            Text(
                                text = nonStrikerPlayer?.formattedName ?: uiState.nonStrikerName,
                                color = LightGray,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            modifier = Modifier.padding(start = 6.dp)
                        ) {
                            
                            // Runs/Balls column
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = "${uiState.nonStrikerRuns}",
                                        color = LightGray,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "(${uiState.nonStrikerBalls})",
                                        color = LightGray.copy(alpha = 0.7f),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Normal,
                                        modifier = Modifier.padding(start = 2.dp, bottom = 1.dp)
                                    )
                                }
                                Text(
                                    text = "R(B)",
                                    color = LightGray.copy(alpha = 0.5f),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                )
                            }

                            // Strike Rate column
                            val nsSR = if (uiState.nonStrikerBalls > 0) (uiState.nonStrikerRuns.toFloat() / uiState.nonStrikerBalls * 100f) else 0f
                            val nsSRFormatted = if (nsSR % 1.0f == 0.0f) nsSR.toInt().toString() else String.format("%.0f", nsSR)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = nsSRFormatted,
                                    color = LightGray,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "SR",
                                    color = LightGray.copy(alpha = 0.5f),
                                    fontSize = 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.5.sp
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = CardBorder
                )

                // Bottom Half: Bowling (Clean Row)
                val activeBowlerColor = if (uiState.inningsNumber == 1) TeamBOrange else TeamACyan
                val activeGlow = if (uiState.inningsNumber == 1) SoftGlowOrange else SoftGlowCyan
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = activeGlow,
                            border = BorderStroke(1.dp, activeBowlerColor.copy(alpha = 0.4f)),
                            modifier = Modifier.padding(end = 6.dp)
                        ) {
                            Text(
                                text = "BWL",
                                color = activeBowlerColor,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = bowlerPlayer?.formattedName ?: uiState.bowlerName,
                            color = activeBowlerColor,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Black,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(start = 6.dp)
                    ) {
                        
                        val displayOversCount = uiState.bowlerBalls / 6
                        val displayBallsIndex = uiState.bowlerBalls % 6
                        val displayOversAndBalls = "$displayOversCount.$displayBallsIndex"
                        val bowlerEconRate = if (uiState.bowlerBalls > 0) {
                            String.format("%.1f", (uiState.bowlerRuns.toFloat() / uiState.bowlerBalls * 6f))
                        } else {
                            "0.0"
                        }

                        // Column 1: OVERS
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.widthIn(min = 36.dp)
                        ) {
                            Text(
                                text = displayOversAndBalls,
                                color = LightGray,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "OVERS",
                                color = LightGray.copy(alpha = 0.5f),
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp
                            )
                        }

                        // Column 2: RUNS
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.widthIn(min = 32.dp)
                        ) {
                            Text(
                                text = "${uiState.bowlerRuns}",
                                color = LightGray,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "RUNS",
                                color = LightGray.copy(alpha = 0.5f),
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp
                            )
                        }

                        // Column 3: WKTS
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.widthIn(min = 32.dp)
                        ) {
                            Text(
                                text = "${uiState.bowlerWickets}",
                                color = activeBowlerColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "WKTS",
                                color = LightGray.copy(alpha = 0.5f),
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp
                            )
                        }

                        // Column 4: ECON
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.widthIn(min = 32.dp)
                        ) {
                            Text(
                                text = bowlerEconRate,
                                color = LightGray,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "ECON",
                                color = LightGray.copy(alpha = 0.5f),
                                fontSize = 7.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.4.sp
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Over Progression indicators
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val currentOverIndex = uiState.oversCompleted
            val deliveriesToDisplay = uiState.currentOverDeliveries
            val legalBallsBowled = deliveriesToDisplay.count { !it.isWide && !it.isNoBall }
            val remainingLegalBalls = maxOf(0, 6 - legalBallsBowled)
            val slots = deliveriesToDisplay + List(remainingLegalBalls) { null }

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                slots.forEachIndexed { index, delivery ->
                    val isBowled = delivery != null
                    
                    val isPastOver = delivery != null && delivery.overNumber < currentOverIndex
                    val alphaValue = if (isPastOver) 0.5f else 1f
                    
                    val isActiveEdit = uiState.ghostEditTargetIndex != null && index == uiState.ghostEditTargetIndex
                    val isAwaitingRebuild = uiState.ghostEditTargetIndex != null && index > uiState.ghostEditTargetIndex && index < deliveriesToDisplay.size

                    val isWide = delivery?.isWide == true
                    val isNoBall = delivery?.isNoBall == true
                    val isWicket = delivery?.isWicket == true
                    
                    val isFirstUnbowled = !isBowled && index == deliveriesToDisplay.size
                    val isUpcomingFreeHit = isFirstUnbowled && uiState.isFreeHitActive
                    
                    val sizeValue = if (isBowled || isUpcomingFreeHit || isActiveEdit) 28.dp else 16.dp
                    
                    val text = when {
                        isWide -> "WD"
                        isNoBall -> "NB"
                        isWicket -> "W"
                        isBowled -> "${delivery?.runsScored ?: 0}"
                        isUpcomingFreeHit -> "FH"
                        else -> ""
                    }
                    
                    val bgColor = when {
                        isAwaitingRebuild -> WicketRed
                        isActiveEdit -> TeamBOrange
                        isWicket -> WicketRed
                        isWide || isNoBall -> TeamBOrange
                        isBowled -> LightGray
                        else -> Color.Transparent
                    }
                    
                    val textColor = when {
                        isAwaitingRebuild -> PureWhite
                        isActiveEdit -> PureBlack
                        isWicket || isWide || isNoBall -> PureWhite
                        isBowled -> PureBlack
                        isUpcomingFreeHit -> TeamBOrange
                        else -> Color.Transparent
                    }

                    val borderWidth = if (isActiveEdit || isUpcomingFreeHit) 2.dp else 1.dp
                    
                    val borderColor = when {
                        isAwaitingRebuild -> WicketRed
                        isActiveEdit -> PureWhite
                        isUpcomingFreeHit -> TeamBOrange
                        isBowled -> Color.Transparent
                        else -> LightGray
                    }

                    val isWideOrNoBall = isWide || isNoBall
                    val shape = RoundedCornerShape(6.dp)
                    val sizeModifier = if (isWideOrNoBall && (isBowled || isActiveEdit || isAwaitingRebuild)) {
                        Modifier.height(28.dp).width(44.dp)
                    } else {
                        Modifier.size(sizeValue)
                    }

                    Box(
                        modifier = sizeModifier
                            .alpha(alphaValue)
                            .clip(shape)
                            .background(bgColor)
                            .border(
                                width = borderWidth,
                                color = borderColor,
                                shape = shape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isBowled || isUpcomingFreeHit || isActiveEdit || isAwaitingRebuild) {
                            if (isWideOrNoBall) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 2.dp)
                                ) {
                                    Text(
                                        text = if (isNoBall) "NB" else "WD",
                                        color = textColor,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(2.dp))
                                    Text(
                                        text = "${delivery?.runsScored ?: 0}",
                                        color = textColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black
                                    )
                                }
                            } else {
                                Text(
                                    text = text,
                                    color = textColor,
                                    fontSize = if (isUpcomingFreeHit) 11.sp else 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ActionPadBlock(
    uiState: LiveScoreUiState,
    viewModel: LiveScoreViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val isGhostEditing = uiState.ghostEditTargetIndex != null
    val triggerRecord = { runs: Int, isWide: Boolean, isNoBall: Boolean, isWicket: Boolean, isOneDeclare: Boolean ->
        if (isGhostEditing) {
            val error = viewModel.rebuildDeliveryAtTarget(runs, isWide = isWide, isNoBall = isNoBall, isWicket = isWicket, isOneDeclare = isOneDeclare)
            if (error != null) {
                android.widget.Toast.makeText(context, error, android.widget.Toast.LENGTH_SHORT).show()
            }
        } else {
            viewModel.recordDelivery(runs, isWide = isWide, isNoBall = isNoBall, isWicket = isWicket, isOneDeclare = isOneDeclare)
        }
    }

    var showNoBallRunsDialog by remember { mutableStateOf(false) }
    var showWideRunsDialog by remember { mutableStateOf(false) }

    val actualDeliveries = remember(uiState.inningsDeliveries) {
        uiState.inningsDeliveries.filterNot { it.overNumber == 0 && it.ballNumber == 0 }
    }
    val lastWicketBall = remember(actualDeliveries) {
        actualDeliveries.lastOrNull { it.isWicket }
    }
    val lastWicketDisplay = remember(lastWicketBall, actualDeliveries, uiState.battingTeamPlayers) {
        if (lastWicketBall != null) {
            val whoGotOut = lastWicketBall.runOutDismissedPlayerId ?: lastWicketBall.strikerId
            val idxOfWicket = actualDeliveries.indexOf(lastWicketBall)
            val deliveriesUpToWicket = actualDeliveries.take(idxOfWicket + 1)
            val runs = deliveriesUpToWicket.filter { it.strikerId == whoGotOut && !it.isWide }.sumOf { it.runsScored }
            val balls = deliveriesUpToWicket.count { it.strikerId == whoGotOut && !it.isWide }
            val player = uiState.battingTeamPlayers.find { it.id == whoGotOut }
            val name = player?.formattedName ?: "Batter"
            "L.Wkt:\n$name $runs($balls)"
        } else {
            "Last Wkt:\nNone"
        }
    }

    val handleW = {
        if (isGhostEditing) {
            val error = viewModel.rebuildDeliveryAtTarget(0, isWicket = true)
            if (error != null) {
                android.widget.Toast.makeText(context, error, android.widget.Toast.LENGTH_SHORT).show()
            }
        } else {
            viewModel.triggerWicketWizard()
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = PureBlack),
        border = BorderStroke(1.dp, Color.DarkGray),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (isGhostEditing) {
                val targetIndex = uiState.ghostEditTargetIndex ?: 0
                val originalDelivery = uiState.ghostEditOriginalDeliveries.getOrNull(targetIndex)
                Column(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (originalDelivery != null) {
                        val label = when {
                            originalDelivery.isWicket -> "Wicket"
                            originalDelivery.isWide -> "WD"
                            originalDelivery.isNoBall -> "NB"
                            else -> "${originalDelivery.runsScored}"
                        }
                        Button(
                            onClick = {
                                haptics.safePerform(HapticFeedbackType.TextHandleMove)
                                viewModel.keepOriginalScoreForTarget()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = TeamBOrange, contentColor = PureWhite),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Keep Old Score: $label", fontWeight = FontWeight.Bold)
                        }
                    }
                    Button(
                        onClick = {
                            haptics.safePerform(HapticFeedbackType.LongPress)
                            val error = viewModel.deleteDeliveryAtTarget()
                            if (error != null) {
                                android.widget.Toast.makeText(context, error, android.widget.Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("delete_entry_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = WicketRed, contentColor = PureWhite),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("🗑 Delete This Entry (Input ${targetIndex + 1})", fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Grid Row 1: 0, 1, 2
            Row(modifier = Modifier.fillMaxWidth().height(46.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton(
                    text = "0", 
                    borderColor = CardBorder,
                    backgroundColor = Color(0xFF0F0F1A),
                    contentColor = LightGray,
                    modifier = Modifier.weight(1f)
                ) { triggerRecord(0, false, false, false, false) }
                ActionButton(
                    text = "1", 
                    borderColor = CardBorder,
                    backgroundColor = Color(0xFF0F0F1A),
                    contentColor = LightGray,
                    modifier = Modifier.weight(1f)
                ) { triggerRecord(1, false, false, false, false) }
                ActionButton(
                    text = "2", 
                    borderColor = CardBorder,
                    backgroundColor = Color(0xFF0F0F1A),
                    contentColor = LightGray,
                    modifier = Modifier.weight(1f)
                ) { triggerRecord(2, false, false, false, false) }
            }
            // Grid Row 2: 4, 6, 1-D
            Row(modifier = Modifier.fillMaxWidth().height(46.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton(
                    text = "4", 
                    borderColor = Color(0xFFFF5E3A).copy(alpha = 0.5f),
                    backgroundColor = Color(0xFFFF5E3A).copy(alpha = 0.1f),
                    contentColor = Color(0xFFFF5E3A),
                    modifier = Modifier.weight(1f)
                ) { triggerRecord(4, false, false, false, false) }
                ActionButton(
                    text = "6", 
                    borderColor = Color(0xFF7EB8F7).copy(alpha = 0.5f),
                    backgroundColor = Color(0xFF7EB8F7).copy(alpha = 0.1f),
                    contentColor = Color(0xFF7EB8F7),
                    modifier = Modifier.weight(1f)
                ) { triggerRecord(6, false, false, false, false) }
                ActionButton(
                    text = "1-D", 
                    borderColor = CardBorder,
                    backgroundColor = Color(0xFF0F0F1A),
                    contentColor = LightGray,
                    modifier = Modifier.weight(1f)
                ) { triggerRecord(1, false, false, false, true) }
            }
            // Grid Row 3: W, WD, NB
            Row(modifier = Modifier.fillMaxWidth().height(46.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ActionButton(
                    text = "W", 
                    borderColor = WicketRed.copy(alpha = 0.6f),
                    backgroundColor = WicketRed.copy(alpha = 0.15f),
                    contentColor = WicketRed,
                    modifier = Modifier.weight(1f)
                ) { handleW() }
                ActionButton(
                    text = "WD", 
                    borderColor = CardBorder.copy(alpha = 0.6f),
                    backgroundColor = Color(0xFF090912),
                    contentColor = LightGray.copy(alpha = 0.8f),
                    modifier = Modifier.weight(1f)
                ) { showWideRunsDialog = true }
                ActionButton(
                    text = "NB", 
                    borderColor = CardBorder.copy(alpha = 0.6f),
                    backgroundColor = Color(0xFF090912),
                    contentColor = LightGray.copy(alpha = 0.8f),
                    modifier = Modifier.weight(1f)
                ) { showNoBallRunsDialog = true }
            }
            
            Spacer(modifier = Modifier.height(4.dp))
            Text("CUSTOM GULLY EVENTS", color = LightGray, style = MaterialTheme.typography.labelSmall)
            
            Row(
                modifier = Modifier.fillMaxWidth().height(38.dp), 
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // 3 Runs
                OutlinedButton(
                    onClick = {
                        haptics.safePerform(HapticFeedbackType.TextHandleMove)
                        triggerRecord(3, false, false, false, false)
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    shape = RoundedCornerShape(9.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = Color(0xFF0F0F1A),
                        contentColor = LightGray
                    ),
                    border = BorderStroke(1.dp, CardBorder),
                    contentPadding = PaddingValues(0.dp)
                ) { 
                    Text(
                        text = "3 Runs", 
                        color = LightGray, 
                        fontSize = 11.sp, 
                        fontWeight = FontWeight.Bold
                    ) 
                }

                // Last Wicket Spec Display
                Surface(
                    modifier = Modifier.weight(1.1f).fillMaxHeight(),
                    shape = RoundedCornerShape(9.dp),
                    color = WicketRed.copy(alpha = 0.1f),
                    border = BorderStroke(1.dp, WicketRed.copy(alpha = 0.25f))
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = lastWicketDisplay.replace("\n", " "),
                            color = WicketRed,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }

                // Undo delivery
                OutlinedButton(
                    onClick = {
                        haptics.safePerform(HapticFeedbackType.LongPress)
                        viewModel.undoLastDelivery()
                    },
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    shape = RoundedCornerShape(9.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = TeamACyan.copy(alpha = 0.08f),
                        contentColor = TeamACyan
                    ),
                    border = BorderStroke(1.dp, TeamACyan.copy(alpha = 0.25f)),
                    contentPadding = PaddingValues(0.dp)
                ) { 
                    Text(
                        text = "⟲ Undo Ball",
                        color = TeamACyan, 
                        fontSize = 11.sp, 
                        fontWeight = FontWeight.Bold
                    ) 
                }
            }

            if (uiState.isEditingCompletedOver) {
                Spacer(modifier = Modifier.height(16.dp))
                val allResolved = uiState.ghostEditTargetIndex == null
                val buttonColor = if (allResolved) Color(0xFF4CAF50) else Color(0xFF555555)
                Button(
                    onClick = { viewModel.proceedNextOver() },
                    enabled = allResolved,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("proceed_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = buttonColor, contentColor = PureWhite),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Proceed ➔", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                }
            }
            if (showNoBallRunsDialog) {
                androidx.compose.ui.window.Dialog(
                    onDismissRequest = { showNoBallRunsDialog = false },
                    properties = androidx.compose.ui.window.DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
                ) {
                    Surface(
                        color = DarkGray,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No Ball: Runs off the Bat",
                                color = TeamACyan,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Select any runs scored off the bat for this No Ball delivery.",
                                color = LightGray,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("0", "1", "2", "3", "4", "6", "1-D").forEach { option ->
                                    Button(
                                        onClick = {
                                            haptics.safePerform(HapticFeedbackType.TextHandleMove)
                                            if (option == "1-D") {
                                                triggerRecord(1, false, true, false, true)
                                            } else {
                                                triggerRecord(option.toInt(), false, true, false, false)
                                            }
                                            showNoBallRunsDialog = false
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = PureBlack, contentColor = PureWhite),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text(option)
                                    }
                                }
                            }
                            TextButton(onClick = { showNoBallRunsDialog = false }) {
                                Text("Cancel", color = LightGray)
                            }
                        }
                    }
                }
            }
            if (showWideRunsDialog) {
                androidx.compose.ui.window.Dialog(
                    onDismissRequest = { showWideRunsDialog = false },
                    properties = androidx.compose.ui.window.DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
                ) {
                    Surface(
                        color = DarkGray,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth().padding(16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Wide Ball: Extras/Runs",
                                color = TeamBOrange,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Select any runs scored off this Wide delivery (byes, overthrows, etc.).",
                                color = LightGray,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("0", "1", "2", "3", "4", "1-D").forEach { option ->
                                    Button(
                                        onClick = {
                                            haptics.safePerform(HapticFeedbackType.TextHandleMove)
                                            if (option == "1-D") {
                                                triggerRecord(1, true, false, false, true)
                                            } else {
                                                triggerRecord(option.toInt(), true, false, false, false)
                                            }
                                            showWideRunsDialog = false
                                        },
                                        modifier = Modifier.weight(1f),
                                        colors = ButtonDefaults.buttonColors(containerColor = PureBlack, contentColor = PureWhite),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text(option)
                                    }
                                }
                            }
                            TextButton(onClick = { showWideRunsDialog = false }) {
                                Text("Cancel", color = LightGray)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ActionButton(
    text: String,
    borderColor: Color = Color(0xFF555555),
    backgroundColor: Color = Color.Transparent,
    contentColor: Color = PureWhite,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    OutlinedButton(
        onClick = {
            if (text == "W") {
                haptics.safePerform(HapticFeedbackType.LongPress)
            } else {
                haptics.safePerform(HapticFeedbackType.TextHandleMove)
            }
            onClick()
        },
        modifier = modifier.fillMaxHeight(),
        shape = RoundedCornerShape(11.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = backgroundColor,
            contentColor = contentColor
        ),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Text(
            text = text,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.SansSerif
        )
    }
}

@Composable
fun WicketWizardModal(uiState: LiveScoreUiState, viewModel: LiveScoreViewModel) {
    var step by remember { mutableStateOf(1) }
    var selectedType by remember { mutableStateOf("") }
    var runsCompleted by remember { mutableStateOf(0) }
    var whoGotOut by remember { mutableStateOf<Long?>(null) }
    
    // For final step
    var newBatterSearchQuery by remember { mutableStateOf("") }
    var selectedNewBatterId by remember { mutableStateOf<Long?>(null) }
    var whoFacesNextId by remember { mutableStateOf<Long?>(null) }
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    
    // Added for detailed dismissals
    var wicketFielderName by remember { mutableStateOf("") }
    var isCaughtBehind by remember { mutableStateOf(false) }
    
    val survivingBatterId = if (whoGotOut == uiState.currentStrikerId) uiState.currentNonStrikerId else uiState.currentStrikerId
    val isLMSActive = uiState.match?.lastManStanding == true
    val totalPlayers = uiState.battingTeamPlayers.size
    val maxPossibleWickets = if (isLMSActive) totalPlayers else maxOf(1, totalPlayers - 1)
    
    // Check if this wicket makes them all out
    val isAllOutTriggered = (uiState.wickets + 1) >= maxPossibleWickets
    
    // Check if Last Man Standing is triggered (only 1 player remains, but LMS is enabled)
    val isLMSTriggered = isLMSActive && !isAllOutTriggered && (uiState.wickets + 1) >= (totalPlayers - 1)

    androidx.compose.ui.window.Dialog(
        onDismissRequest = { 
            focusManager.tryClear()
            viewModel.dismissWicketWizard() 
        },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true, dismissOnClickOutside = true)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = PureBlack
        ) {
            Column(
                modifier = Modifier.padding(16.dp).fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Text("WICKET WIZARD", color = WicketRed, style = MaterialTheme.typography.headlineMedium)
                
                if (step == 1) {
                    Text("How was the batter dismissed?", color = PureWhite, style = MaterialTheme.typography.titleMedium)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        val isFreeHit = uiState.isFreeHitActive
                        
                        // Row 1: Bowled & Caught
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { 
                                    selectedType = "Bowled"
                                    whoGotOut = uiState.currentStrikerId
                                    runsCompleted = 0
                                    wicketFielderName = ""
                                    if (isAllOutTriggered || isLMSTriggered) { 
                                        focusManager.tryClear()
                                        viewModel.recordDelivery(
                                            runs = 0,
                                            isWicket = true,
                                            wicketType = "Bowled",
                                            whoGotOutId = uiState.currentStrikerId,
                                            whoFacesNextId = null,
                                            newBatterId = null,
                                            wicketFielderName = null
                                        )
                                    } else { 
                                        whoFacesNextId = null
                                        step = 2 
                                    }
                                },
                                enabled = !isFreeHit,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = DarkGray, contentColor = PureWhite)
                            ) { Text("Bowled" + if(isFreeHit) " (FH)" else "") }
                            
                            Button(
                                onClick = { 
                                    selectedType = "Caught"
                                    whoGotOut = uiState.currentStrikerId
                                    wicketFielderName = ""
                                    runsCompleted = 0
                                    isCaughtBehind = false
                                    step = 11 // Caught details
                                },
                                enabled = !isFreeHit,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = DarkGray, contentColor = PureWhite)
                            ) { Text("Caught" + if(isFreeHit) " (FH)" else "") }
                        }
                        
                        // Row 2: Stumped & Run Out
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { 
                                    selectedType = "Stumped"
                                    whoGotOut = uiState.currentStrikerId
                                    wicketFielderName = ""
                                    runsCompleted = 0
                                    step = 12 // Stumped details
                                },
                                enabled = !isFreeHit,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = DarkGray, contentColor = PureWhite)
                            ) { Text("Stumped" + if(isFreeHit) " (FH)" else "") }
                            
                            Button(
                                onClick = { 
                                    selectedType = "Run Out"
                                    wicketFielderName = ""
                                    whoGotOut = null
                                    runsCompleted = 0
                                    step = 15 // Run Out details
                                },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = DarkGray, contentColor = PureWhite)
                            ) { Text("Run Out") }
                        }
                        
                        // Row 3: Other
                        Button(
                            onClick = { 
                                selectedType = "Other"
                                wicketFielderName = ""
                                whoGotOut = uiState.currentStrikerId
                                runsCompleted = 0
                                step = 13 // Other details
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = DarkGray, contentColor = PureWhite)
                        ) { Text("Other") }
                    }
                } else if (step == 11) {
                    Text("Caught Details", color = PureWhite, style = MaterialTheme.typography.titleMedium)
                    
                    Text("Runs completed before catch?", color = LightGray)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(0, 1, 2, 3, 4, 5, 6).forEach { r ->
                            Button(
                                onClick = { runsCompleted = r }, 
                                modifier = Modifier.weight(1f), 
                                contentPadding = PaddingValues(0.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = if(runsCompleted == r) TeamACyan else DarkGray, contentColor = if(runsCompleted == r) PureBlack else PureWhite)
                            ) { Text("$r", fontSize = 12.sp) }
                        }
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Caught by:", color = LightGray)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { isCaughtBehind = false }, 
                            modifier = Modifier.weight(1f), 
                            colors = ButtonDefaults.buttonColors(containerColor = if(!isCaughtBehind) TeamACyan else DarkGray, contentColor = if(!isCaughtBehind) PureBlack else PureWhite)
                        ) { Text("Fielder") }
                        
                        Button(
                            onClick = { isCaughtBehind = true }, 
                            modifier = Modifier.weight(1f), 
                            colors = ButtonDefaults.buttonColors(containerColor = if(isCaughtBehind) TeamACyan else DarkGray, contentColor = if(isCaughtBehind) PureBlack else PureWhite)
                        ) { Text("Caught Behind (WK)") }
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = wicketFielderName,
                        onValueChange = { wicketFielderName = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (isCaughtBehind) "Wicketkeeper's Name" else "Catching Fielder's Name") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = PureWhite, unfocusedTextColor = PureWhite, focusedLabelColor = TeamACyan, unfocusedLabelColor = LightGray)
                    )
                    
                    val fieldingPlayers = if (isCaughtBehind) {
                        uiState.bowlingTeamPlayers.filter { 
                            it.id != uiState.currentBowlerId && 
                            it.id != uiState.currentStrikerId && 
                            it.id != uiState.currentNonStrikerId 
                        }
                    } else {
                        uiState.bowlingTeamPlayers.filter { 
                            it.id != uiState.currentStrikerId && 
                            it.id != uiState.currentNonStrikerId 
                        }
                    }
                    if (fieldingPlayers.isNotEmpty()) {
                        Text("Quick Select Fielder:", color = LightGray, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                        LazyRow(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(fieldingPlayers) { p ->
                                val isSelected = wicketFielderName == p.formattedName
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        focusManager.tryClear()
                                        wicketFielderName = p.formattedName
                                    },
                                    label = { Text(p.formattedName) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = TeamACyan,
                                        selectedLabelColor = PureBlack,
                                        containerColor = DarkGray,
                                        labelColor = PureWhite
                                    )
                                )
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.weight(1f))
                    Button(
                        onClick = { 
                            if (isAllOutTriggered || isLMSTriggered) {
                                focusManager.tryClear()
                                viewModel.recordDelivery(
                                    runs = runsCompleted,
                                    isWicket = true,
                                    wicketType = "Caught",
                                    whoGotOutId = whoGotOut,
                                    whoFacesNextId = null,
                                    newBatterId = null,
                                    wicketFielderName = if (wicketFielderName.isNotBlank()) wicketFielderName else null
                                )
                            } else {
                                step = 2 
                            }
                        }, 
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Next", color = PureBlack) }
                } else if (step == 12) {
                    Text("Stumped Details", color = PureWhite, style = MaterialTheme.typography.titleMedium)
                    
                    OutlinedTextField(
                        value = wicketFielderName,
                        onValueChange = { wicketFielderName = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Wicketkeeper's Name") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = PureWhite, unfocusedTextColor = PureWhite, focusedLabelColor = TeamACyan, unfocusedLabelColor = LightGray)
                    )
                    
                    val fieldingPlayers = uiState.bowlingTeamPlayers.filter { 
                        it.id != uiState.currentBowlerId && 
                        it.id != uiState.currentStrikerId && 
                        it.id != uiState.currentNonStrikerId 
                    }
                    if (fieldingPlayers.isNotEmpty()) {
                        Text("Quick Select Fielder:", color = LightGray, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                        LazyRow(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(fieldingPlayers) { p ->
                                val isSelected = wicketFielderName == p.formattedName
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        focusManager.tryClear()
                                        wicketFielderName = p.formattedName
                                    },
                                    label = { Text(p.formattedName) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = TeamACyan,
                                        selectedLabelColor = PureBlack,
                                        containerColor = DarkGray,
                                        labelColor = PureWhite
                                    )
                                )
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.weight(1f))
                    Button(
                        onClick = { 
                            runsCompleted = 0 
                            if (isAllOutTriggered || isLMSTriggered) {
                                focusManager.tryClear()
                                viewModel.recordDelivery(
                                    runs = 0,
                                    isWicket = true,
                                    wicketType = "Stumped",
                                    whoGotOutId = whoGotOut,
                                    whoFacesNextId = null,
                                    newBatterId = null,
                                    wicketFielderName = if (wicketFielderName.isNotBlank()) wicketFielderName else null
                                )
                            } else {
                                step = 2 
                            }
                        }, 
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Next", color = PureBlack) }
                } else if (step == 13) {
                    Text("Other Dismissal Details", color = PureWhite, style = MaterialTheme.typography.titleMedium)
                    
                    Text("Who got out?", color = LightGray)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { whoGotOut = uiState.currentStrikerId }, 
                            modifier = Modifier.weight(1f), 
                            colors = ButtonDefaults.buttonColors(containerColor = if(whoGotOut == uiState.currentStrikerId) TeamACyan else DarkGray, contentColor = if(whoGotOut == uiState.currentStrikerId) PureBlack else PureWhite)
                        ) { Text("Striker") }
                        
                        Button(
                            onClick = { whoGotOut = uiState.currentNonStrikerId }, 
                            modifier = Modifier.weight(1f), 
                            colors = ButtonDefaults.buttonColors(containerColor = if(whoGotOut == uiState.currentNonStrikerId) TeamACyan else DarkGray, contentColor = if(whoGotOut == uiState.currentNonStrikerId) PureBlack else PureWhite)
                        ) { Text("Non-Striker") }
                    }
                    
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = wicketFielderName,
                        onValueChange = { wicketFielderName = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Notes / Infraction") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = PureWhite, unfocusedTextColor = PureWhite, focusedLabelColor = TeamACyan, unfocusedLabelColor = LightGray)
                    )
                    
                    Spacer(modifier = Modifier.weight(1f))
                    Button(
                        onClick = { 
                            runsCompleted = 0
                            if (isAllOutTriggered || isLMSTriggered) {
                                focusManager.tryClear()
                                viewModel.recordDelivery(
                                    runs = 0,
                                    isWicket = true,
                                    wicketType = "Other",
                                    whoGotOutId = whoGotOut,
                                    whoFacesNextId = null,
                                    newBatterId = null,
                                    wicketFielderName = if (wicketFielderName.isNotBlank()) wicketFielderName else null
                                )
                            } else {
                                step = 2 
                            }
                        }, 
                        modifier = Modifier.fillMaxWidth(),
                        enabled = whoGotOut != null
                    ) { Text("Next", color = PureBlack) }
                } else if (step == 15) {
                    Text("Run Out Details", color = PureWhite)
                    Text("Who got out?", color = LightGray)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { whoGotOut = uiState.currentStrikerId }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = if(whoGotOut == uiState.currentStrikerId) TeamACyan else DarkGray, contentColor = if(whoGotOut == uiState.currentStrikerId) PureBlack else PureWhite)) { Text("Striker") }
                        Button(onClick = { whoGotOut = uiState.currentNonStrikerId }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = if(whoGotOut == uiState.currentNonStrikerId) TeamACyan else DarkGray, contentColor = if(whoGotOut == uiState.currentNonStrikerId) PureBlack else PureWhite)) { Text("Non-Striker") }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Runs completed before run out?", color = LightGray)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf(0,1,2,3,4,5,6).forEach { r ->
                            Button(onClick = { runsCompleted = r }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp), colors = ButtonDefaults.buttonColors(containerColor = if(runsCompleted == r) TeamACyan else DarkGray, contentColor = if(runsCompleted == r) PureBlack else PureWhite)) { Text("$r", fontSize = 12.sp) }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = wicketFielderName,
                        onValueChange = { wicketFielderName = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Fielder performing run-out") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = PureWhite, unfocusedTextColor = PureWhite, focusedLabelColor = TeamACyan, unfocusedLabelColor = LightGray)
                    )
                    
                    val fieldingPlayers = uiState.bowlingTeamPlayers.filter { 
                        it.id != uiState.currentStrikerId && 
                        it.id != uiState.currentNonStrikerId 
                    }
                    if (fieldingPlayers.isNotEmpty()) {
                        Text("Quick Select Fielder:", color = LightGray, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                        LazyRow(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(fieldingPlayers) { p ->
                                val isSelected = wicketFielderName == p.formattedName
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        focusManager.tryClear()
                                        wicketFielderName = p.formattedName
                                    },
                                    label = { Text(p.formattedName) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = TeamACyan,
                                        selectedLabelColor = PureBlack,
                                        containerColor = DarkGray,
                                        labelColor = PureWhite
                                    )
                                )
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.weight(1f))
                    Button(onClick = { 
                        if (isAllOutTriggered || isLMSTriggered) {
                            focusManager.tryClear()
                            viewModel.recordDelivery(
                                runs = runsCompleted,
                                isWicket = true,
                                wicketType = "Run Out",
                                whoGotOutId = whoGotOut,
                                whoFacesNextId = null,
                                newBatterId = null,
                                wicketFielderName = if (wicketFielderName.isNotBlank()) wicketFielderName else null
                            )
                        } else {
                            step = 2 
                        }
                    }, modifier = Modifier.fillMaxWidth(), enabled = whoGotOut != null) { Text("Next", color = PureBlack) }
                } else if (step == 2) {
                    Text("Who is the New Batter?", color = PureWhite, style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = newBatterSearchQuery,
                        onValueChange = { newBatterSearchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("1-Letter Quick Search") },
                        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = PureWhite, unfocusedTextColor = PureWhite, focusedLabelColor = TeamACyan, unfocusedLabelColor = LightGray)
                    )
                    
                    val filtered = uiState.battingTeamPlayers.filter {
                        (newBatterSearchQuery.isEmpty() || it.firstName.startsWith(newBatterSearchQuery, true)) &&
                        it.id != uiState.currentStrikerId && 
                        it.id != uiState.currentNonStrikerId &&
                        !uiState.dismissedPlayerIds.contains(it.id)
                    }
                    LazyRow(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(filtered) { p ->
                            FilterChip(
                                selected = selectedNewBatterId == p.id,
                                onClick = {
                                    focusManager.tryClear()
                                    selectedNewBatterId = p.id 
                                    if (selectedType != "Run Out" && selectedType != "Other") {
                                        whoFacesNextId = p.id
                                        // Auto-record and close because it is a normal wicket
                                        viewModel.recordDelivery(
                                            runs = runsCompleted,
                                            isWicket = true,
                                            wicketType = selectedType,
                                            whoGotOutId = whoGotOut,
                                            whoFacesNextId = p.id,
                                            newBatterId = p.id,
                                            wicketFielderName = if (wicketFielderName.isNotBlank()) wicketFielderName else null
                                        )
                                    }
                                },
                                label = { Text(p.formattedName) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = TeamACyan,
                                    selectedLabelColor = PureBlack,
                                    containerColor = DarkGray,
                                    labelColor = PureWhite
                                )
                            )
                        }
                    }
                    
                    val needsStrikeSelection = (selectedType == "Run Out" || selectedType == "Other") && !isLMSTriggered
                    if (needsStrikeSelection && selectedNewBatterId != null) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("Who faces the next ball?", color = PureWhite, style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val newName = uiState.battingTeamPlayers.find { it.id == selectedNewBatterId }?.formattedName ?: "New Batter"
                            val survivingName = uiState.battingTeamPlayers.find { it.id == survivingBatterId }?.formattedName ?: "Surviving Batter"
                            
                            Button(
                                onClick = { 
                                    whoFacesNextId = selectedNewBatterId
                                    viewModel.recordDelivery(
                                        runs = runsCompleted,
                                        isWicket = true,
                                        wicketType = selectedType,
                                        whoGotOutId = whoGotOut,
                                        whoFacesNextId = selectedNewBatterId,
                                        newBatterId = selectedNewBatterId,
                                        wicketFielderName = if (wicketFielderName.isNotBlank()) wicketFielderName else null
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .then(if (whoFacesNextId != selectedNewBatterId) Modifier.border(1.dp, PureWhite, RoundedCornerShape(50)) else Modifier),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if(whoFacesNextId == selectedNewBatterId) TeamACyan else Color(0xFF444444),
                                    contentColor = if(whoFacesNextId == selectedNewBatterId) PureBlack else PureWhite
                                )
                            ) { Text(newName) }
                            
                            Button(
                                onClick = { 
                                    whoFacesNextId = survivingBatterId
                                    viewModel.recordDelivery(
                                        runs = runsCompleted,
                                        isWicket = true,
                                        wicketType = selectedType,
                                        whoGotOutId = whoGotOut,
                                        whoFacesNextId = survivingBatterId,
                                        newBatterId = selectedNewBatterId,
                                        wicketFielderName = if (wicketFielderName.isNotBlank()) wicketFielderName else null
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .then(if (whoFacesNextId != survivingBatterId) Modifier.border(1.dp, PureWhite, RoundedCornerShape(50)) else Modifier),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if(whoFacesNextId == survivingBatterId) TeamACyan else Color(0xFF444444),
                                    contentColor = if(whoFacesNextId == survivingBatterId) PureBlack else PureWhite
                                )
                            ) { Text(survivingName) }
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                }

                /* Old step 3 layout commented out to avoid conflict:
                if (true) {
                            Button(
                                onClick = { whoFacesNextId = selectedNewBatterId },
                                modifier = Modifier
                                    .weight(1f)
                                    .then(if (whoFacesNextId != selectedNewBatterId) Modifier.border(1.dp, PureWhite, RoundedCornerShape(50)) else Modifier),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if(whoFacesNextId == selectedNewBatterId) TeamACyan else Color(0xFF444444),
                                    contentColor = if(whoFacesNextId == selectedNewBatterId) PureBlack else PureWhite
                                )
                            ) { Text("New Batter") }
                            
                            Button(
                                onClick = { whoFacesNextId = survivingBatterId },
                                modifier = Modifier
                                    .weight(1f)
                                    .then(if (whoFacesNextId != survivingBatterId) Modifier.border(1.dp, PureWhite, RoundedCornerShape(50)) else Modifier),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if(whoFacesNextId == survivingBatterId) TeamACyan else Color(0xFF444444),
                                    contentColor = if(whoFacesNextId == survivingBatterId) PureBlack else PureWhite
                                )
                            ) { Text("Surviving Batter") }
                         }
                     }
                     
                     Spacer(modifier = Modifier.weight(1f))
                     
                     Button(
                        onClick = { 
                            focusManager.clearFocus()
                            viewModel.recordDelivery(
                                runs = runsCompleted,
                                isWicket = true,
                                wicketType = selectedType,
                                whoGotOutId = whoGotOut,
                                whoFacesNextId = whoFacesNextId,
                                newBatterId = selectedNewBatterId
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = whoFacesNextId != null,
                        colors = ButtonDefaults.buttonColors(containerColor = WicketRed)
                     ) { Text("CONFIRM WICKET", color = PureWhite, fontWeight = FontWeight.Bold) }
                }
                
                */
                
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = { 
                    focusManager.tryClear()
                    viewModel.dismissWicketWizard() 
                }) { Text("Cancel", color = LightGray) }
            }
        }
    }
}

fun Context.findActivity(): Activity? {
    var context = this
    while (context is ContextWrapper) {
        if (context is Activity) return context
        context = context.baseContext
    }
    return null
}

@Composable
fun InningsSummaryScreenContent(
    uiState: LiveScoreUiState,
    viewModel: LiveScoreViewModel,
    onNavigateToMatchSetup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val playerMap = remember(uiState) { 
        (uiState.battingTeamPlayers + uiState.bowlingTeamPlayers).associateBy { it.id } 
    }
    val deliveries = uiState.inningsDeliveries
    val actualDeliveries = remember(deliveries) {
        deliveries.filterNot { it.overNumber == 0 && it.ballNumber == 0 }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(PureBlack)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .statusBarsPadding()
    ) {
        // Broadcast Header Title
        val isFirstInnings = uiState.inningsNumber == 1
        val headerTitle = if (isFirstInnings) "END OF 1ST INNINGS" else "MATCH OVER"
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E1E1E)),
            border = BorderStroke(1.dp, if (isFirstInnings) TeamACyan else TeamBOrange),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = headerTitle,
                    color = if (isFirstInnings) TeamACyan else TeamBOrange,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    letterSpacing = 1.5.sp
                )
                
                Text(
                    text = "${uiState.matchScore} / ${uiState.matchWickets}",
                    color = PureWhite,
                    fontWeight = FontWeight.Black,
                    fontSize = 42.sp
                )
                
                Text(
                    text = "in ${uiState.oversCompleted}.${uiState.ballsInCurrentOver} Overs",
                    color = LightGray,
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp
                )
                
                uiState.match?.let { match ->
                    val runRate = if (uiState.oversCompleted * 6 + uiState.ballsInCurrentOver > 0) {
                        (uiState.matchScore.toFloat() / (uiState.oversCompleted + (uiState.ballsInCurrentOver.toFloat() / 6f)))
                    } else 0f
                    Text(
                        text = "${match.teamAName} vs ${match.teamBName} • Run Rate: ${String.format("%.2f", runRate)}",
                        color = LightGray.copy(alpha = 0.8f),
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        
        Spacer(modifier = Modifier.height(24.dp))
        
        // BATTING DIVISION TABLE
        Text(
            text = "BATTING DIVISION",
            color = TeamACyan,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
        )
        
        // Table Headers Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF111111))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Batsman", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(3f))
            Text("R", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Text("B", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.1f), textAlign = TextAlign.End)
            Text("4s", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Text("6s", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Text("SR", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End)
        }
        
        val battingIdsInOrder = remember(deliveries) {
            val list = mutableListOf<Long>()
            val dummy = deliveries.firstOrNull { it.overNumber == 0 && it.ballNumber == 0 }
            if (dummy != null) {
                list.add(dummy.strikerId)
                dummy.nonStrikerId?.let { list.add(it) }
            }
            deliveries.forEach { d ->
                if (!list.contains(d.strikerId)) {
                    list.add(d.strikerId)
                }
                d.nonStrikerId?.let { ns ->
                    if (!list.contains(ns)) {
                        list.add(ns)
                    }
                }
            }
            list
        }
        
        if (battingIdsInOrder.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("No batsman stats recorded yet", color = LightGray, fontSize = 13.sp)
            }
        } else {
            battingIdsInOrder.forEach { bId ->
                val player = playerMap[bId]
                val batsmanName = player?.formattedName ?: "Batter #$bId"
                val faced = actualDeliveries.filter { it.strikerId == bId }
                
                val runs = faced.filter { !it.isWide }.sumOf { it.runsScored }
                val balls = faced.count { !it.isWide }
                val fours = faced.count { !it.isWide && it.runsScored == 4 }
                val sixes = faced.count { !it.isWide && it.runsScored == 6 }
                val sr = if (balls > 0) String.format("%.1f", (runs.toDouble() / balls * 100)) else "0.0"
                
                val wicketBall = actualDeliveries.find { it.isWicket && (it.runOutDismissedPlayerId ?: it.strikerId) == bId }
                val dismissalText = getDismissalAnnotatedString(wicketBall, playerMap)
                
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(3f)) {
                            Text(
                                text = batsmanName,
                                color = PureWhite,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = dismissalText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Normal
                            )
                        }
                        Text(text = "$runs", color = PureWhite, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                        Text(text = "$balls", color = LightGray, fontSize = 14.sp, modifier = Modifier.weight(1.1f), textAlign = TextAlign.End)
                        Text(text = "$fours", color = LightGray, fontSize = 14.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                        Text(text = "$sixes", color = LightGray, fontSize = 14.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                        Text(text = sr, color = TeamACyan, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End)
                    }
                }
                HorizontalDivider(color = Color(0xFF222222), thickness = 0.5.dp)
            }
        }
        
        // Extras summary row below batting
        val widesCount = remember(actualDeliveries) { actualDeliveries.count { it.isWide } }
        val noBallsCount = remember(actualDeliveries) { actualDeliveries.count { it.isNoBall } }
        val extrasTotal = remember(actualDeliveries) {
            actualDeliveries.filter { it.isWide || it.isNoBall }.sumOf { 1 + it.runsScored }
        }
        
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Extras: $extrasTotal (wd $widesCount, nb $noBallsCount)",
                color = LightGray,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        // BOWLING ATTACK TABLE
        Text(
            text = "BOWLING ATTACK",
            color = TeamBOrange,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
        )
        
        // Bowling Headers Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF111111))
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Bowler", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(3.5f))
            Text("O", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
            Text("M", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
            Text("R", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
            Text("W", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
            Text("ER", color = LightGray, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End)
        }
        
        val bowlerIds = remember(actualDeliveries) { actualDeliveries.map { it.bowlerId }.distinct() }
        
        if (bowlerIds.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text("No bowler stats recorded yet", color = LightGray, fontSize = 13.sp)
            }
        } else {
            bowlerIds.forEach { bId ->
                val bowlerPlayer = playerMap[bId]
                val bowlerName = bowlerPlayer?.formattedName ?: "Bowler #$bId"
                val bowlerBalls = actualDeliveries.filter { it.bowlerId == bId }
                
                val fairBallsCount = bowlerBalls.count { !it.isWide && !it.isNoBall }
                val overs = "${fairBallsCount / 6}.${fairBallsCount % 6}"
                val runsConceded = bowlerBalls.sumOf { it.runsScored + (if (it.isWide || it.isNoBall) 1 else 0) }
                val wickets = bowlerBalls.count { it.isWicket && it.wicketType != "Run Out" }
                val er = if (fairBallsCount > 0) String.format("%.2f", (runsConceded.toDouble() / (fairBallsCount / 6.0))) else "0.00"
                
                val distinctOversBowledByThisBowler = bowlerBalls.map { it.overNumber }.distinct()
                val maidens = distinctOversBowledByThisBowler.count { overNum ->
                    val overBalls = bowlerBalls.filter { it.overNumber == overNum }
                    val fairDeliveriesInOver = overBalls.count { !it.isWide && !it.isNoBall }
                    val isSixBallOver = fairDeliveriesInOver >= 6
                    val overRunsConceded = overBalls.sumOf { it.runsScored + (if (it.isWide || it.isNoBall) 1 else 0) }
                    isSixBallOver && overRunsConceded == 0
                }
                
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bowlerName,
                        color = PureWhite,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(3.5f)
                    )
                    Text(text = overs, color = PureWhite, fontSize = 14.sp, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
                    Text(text = "$maidens", color = LightGray, fontSize = 14.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                    Text(text = "$runsConceded", color = LightGray, fontSize = 14.sp, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
                    Text(text = "$wickets", color = WicketRed, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
                    Text(text = er, color = TeamBOrange, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End)
                }
                HorizontalDivider(color = Color(0xFF222222), thickness = 0.5.dp)
            }
        }
        
        Spacer(modifier = Modifier.height(32.dp))
        
        // PROCEED ACTION BUTTON
        Button(
            onClick = {
                viewModel.proceedInningsTransition(onCompleteInnings2 = onNavigateToMatchSetup)
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isFirstInnings) TeamACyan else TeamBOrange,
                contentColor = PureBlack
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("proceed_to_next_innings_button")
        ) {
            val buttonText = if (isFirstInnings) "PROCEED TO 2ND INNINGS" else "FINISH MATCH"
            Text(
                text = buttonText,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                letterSpacing = 0.5.sp
            )
        }
        
        Spacer(modifier = Modifier.height(100.dp))
    }
}

@Composable
fun Innings2WalkOutOverlay(
    uiState: LiveScoreUiState,
    viewModel: LiveScoreViewModel,
    onCancel: () -> Unit
) {
    var striker by remember { mutableStateOf<com.example.data.entities.PlayerEntity?>(null) }
    var nonStriker by remember { mutableStateOf<com.example.data.entities.PlayerEntity?>(null) }
    var bowler by remember { mutableStateOf<com.example.data.entities.PlayerEntity?>(null) }
    
    var focusedSlot by remember { mutableStateOf(0) } // 0=Striker, 1=NonStriker, 2=Bowler
    var quickSearchQuery by remember { mutableStateOf("") }
    
    var showNewPlayerForm by remember { mutableStateOf(false) }
    var newPlayerName by remember { mutableStateOf("") }
    
    val battingTeam = uiState.bowlingTeamPlayers // Team batting in 2nd Innings
    val bowlingTeam = uiState.battingTeamPlayers // Team bowling in 2nd Innings

    androidx.compose.ui.window.Dialog(
        onDismissRequest = {
            onCancel()
        },
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = true, dismissOnClickOutside = true)
    ) {
        androidx.compose.material3.Surface(
            modifier = Modifier.fillMaxSize(),
            color = PureBlack
        ) {
            Column(
                modifier = Modifier.padding(16.dp).fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("START 2ND INNINGS", color = PureWhite, style = MaterialTheme.typography.headlineMedium)
                    IconButton(onClick = { 
                        onCancel()
                    }) {
                        Text("X", color = LightGray, fontSize = 24.sp)
                    }
                }
                
                Text("Setup opening pair and bowler for the 2nd Innings.", color = TeamBOrange)
                
                // Slots
                WalkoutSlot("Striker", striker?.formattedName ?: "", focusedSlot == 0, { focusedSlot = 0; quickSearchQuery = "" })
                WalkoutSlot("Non-Striker", nonStriker?.formattedName ?: "", focusedSlot == 1, { focusedSlot = 1; quickSearchQuery = "" })
                WalkoutSlot("Bowler", bowler?.formattedName ?: "", focusedSlot == 2, { focusedSlot = 2; quickSearchQuery = "" })

                // 1-Letter Quick Search
                val relevantTeam = if (focusedSlot == 2) bowlingTeam else battingTeam
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("1-Letter Quick Search", color = LightGray)
                    
                    if (!showNewPlayerForm) {
                        OutlinedTextField(
                            value = quickSearchQuery,
                            onValueChange = { quickSearchQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = PureWhite, unfocusedTextColor = PureWhite)
                        )
                        
                        Spacer(modifier = Modifier.height(16.dp))
                        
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
                        
                        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(filtered) { p ->
                                androidx.compose.material3.FilterChip(
                                    selected = false,
                                    onClick = {
                                        if (focusedSlot == 0) { striker = p; focusedSlot = 1; quickSearchQuery = "" }
                                        else if (focusedSlot == 1) { nonStriker = p; focusedSlot = 2; quickSearchQuery = "" }
                                        else if (focusedSlot == 2) { bowler = p; }
                                    },
                                    label = { Text(p.formattedName) }
                                )
                            }
                            item {
                                androidx.compose.material3.FilterChip(
                                    selected = false,
                                    onClick = { 
                                        showNewPlayerForm = true 
                                    },
                                    label = { Text("+ Add New Member", color = TeamACyan) }
                                )
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = newPlayerName, 
                            onValueChange = { newPlayerName = it }, 
                            label = { Text("Name") }, 
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(modifier = Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = { 
                                showNewPlayerForm = false 
                            }) { Text("Cancel", color = LightGray) }
                            TextButton(onClick = {
                                if (newPlayerName.isNotBlank()) {
                                    val isTeamABattedFirst = if (uiState.match != null && uiState.match.tossWinner != null && uiState.match.tossDecision != null) {
                                        if (uiState.match.tossWinner == uiState.match.teamAName) {
                                            uiState.match.tossDecision.equals("Bat", ignoreCase = true)
                                        } else {
                                            uiState.match.tossDecision.equals("Bowl", ignoreCase = true)
                                        }
                                    } else {
                                        true
                                    }
                                    val isSettingBowler = (focusedSlot == 2)
                                    val targetTeamId = if (isTeamABattedFirst) {
                                        if (isSettingBowler) "A" else "B"
                                    } else {
                                        if (isSettingBowler) "B" else "A"
                                    }
                                    viewModel.midMatchAddPlayer(newPlayerName, targetTeamId) { p ->
                                        if (focusedSlot == 0) { striker = p; focusedSlot = 1 }
                                        else if (focusedSlot == 1) { nonStriker = p; focusedSlot = 2 }
                                        else if (focusedSlot == 2) { bowler = p; }
                                        showNewPlayerForm = false
                                        newPlayerName = ""
                                    }
                                }
                            }) { Text("Save & Pick", color = TeamACyan) }
                        }
                    }
                }
                
                Spacer(modifier = Modifier.weight(1f))
                
                Button(
                    onClick = { 
                        if (striker != null && nonStriker != null && bowler != null) {
                            viewModel.completeInnings2WalkOut(striker!!.id, nonStriker!!.id, bowler!!.id)
                        } 
                    },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 32.dp).testTag("play_ball_2nd_innings_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = if (striker != null && nonStriker != null && bowler != null) TeamBOrange else DarkGray)
                ) {
                    Text("PLAY BALL (2ND INNINGS)", color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                }
            }
        }
    }
}

@Composable
fun WalkoutSlot(label: String, value: String, isFocused: Boolean, onClick: () -> Unit) {
    Column {
        Text(label, color = LightGray, style = MaterialTheme.typography.labelMedium)
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(if (isFocused) Color(0xFF222222) else DarkGray, RoundedCornerShape(8.dp))
                .border(1.dp, if (isFocused) TeamACyan else Color.Transparent, RoundedCornerShape(8.dp))
                .clickable { onClick() }
                .padding(16.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(if (value.isNotEmpty()) value else "Tap to select", color = if (value.isNotEmpty()) PureWhite else Color.Gray)
        }
    }
}

@Composable
fun ViewerDashboardBlock(
    uiState: LiveScoreUiState,
    modifier: Modifier = Modifier
) {
    var fireCount by remember { mutableStateOf(4) }
    var clapCount by remember { mutableStateOf(12) }
    var wowCount by remember { mutableStateOf(7) }
    var sixCount by remember { mutableStateOf(9) }

    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current

    val battingWinProb = remember(uiState.totalRuns, uiState.wickets, uiState.inningsNumber) {
        if (uiState.inningsNumber == 1) {
            val base = 50
            val runsBonus = (uiState.totalRuns / 1.5).coerceIn(0.0, 40.0)
            val wicketPenalty = uiState.wickets * 8
            (base + runsBonus - wicketPenalty).toInt().coerceIn(10, 90)
        } else {
            val target = 45
            val runsNeeded = target - uiState.totalRuns
            if (runsNeeded <= 0) 95
            else {
                val wicketsRemaining = 10 - uiState.wickets
                val base = wicketsRemaining * 10
                (base - (runsNeeded * 0.8)).toInt().coerceIn(5, 95)
            }
        }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = PureBlack),
        border = BorderStroke(1.dp, Color.DarkGray),
        shape = RoundedCornerShape(16.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "📊 LIVE ANALYTICS & INTERACTION",
                    color = TeamACyan,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Badge(containerColor = WicketRed) {
                    Text(
                        text = "LIVE FEED",
                        color = PureWhite,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }

            // 1) WIN PROBABILITY
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Batting Unit Win Prob: $battingWinProb%",
                        color = PureWhite,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Bowling Unit: ${100 - battingWinProb}%",
                        color = TeamBOrange,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { battingWinProb / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = TeamACyan,
                    trackColor = TeamBOrange
                )
            }

            // 2) DUEL MATCHUP CARD
            Surface(
                color = Color(0xFF141414),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(0.5.dp, Color.Gray.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "🔥 BATTER VS BOWLER DUEL",
                        color = Color.LightGray,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = uiState.strikerName,
                                color = TeamACyan,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Score: ${uiState.strikerRuns} runs (${uiState.strikerBalls}b)",
                                color = LightGray,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Text(
                            text = "VS",
                            color = WicketRed,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = uiState.bowlerName,
                                color = TeamBOrange,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Overs: ${uiState.bowlerBalls / 6}.${uiState.bowlerBalls % 6} | W: ${uiState.bowlerWickets}",
                                color = LightGray,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }

            // 3) MILESTONES & RULE-BASED LIVE PLAY-BY-PLAY COMMENTARY
            val commentary = remember(uiState.totalRuns, uiState.wickets, uiState.strikerRuns) {
                when {
                    uiState.wickets >= 3 -> "Great pressure! The bowling unit has dismantled the top order with ${uiState.wickets} wickets fall!"
                    uiState.strikerRuns >= 15 -> "🏆 MILESTONE! ${uiState.strikerName} is driving the innings forward, playing a supreme knock in this short format!"
                    uiState.totalRuns >= 35 -> "Match on fire! Scoring past 35 runs has put massive pressure on bowler's plans."
                    uiState.ballsInCurrentOver == 0 -> "Let's see who dominates the brand new over!"
                    else -> "Tactical build-up! Strikers are rotating strike meticulously to squeeze every run."
                }
            }

            Surface(
                color = Color(0xFF1E1510),
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(0.5.dp, TeamBOrange.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("📣", fontSize = 18.sp)
                    Text(
                        text = commentary,
                        color = PureWhite,
                        style = MaterialTheme.typography.bodySmall,
                        lineHeight = 15.sp
                    )
                }
            }

            // 4) FLOATING REACTION PAD FOR FRIENDS
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "REACTION EMBASSY (TAP TO CHEER):",
                    color = Color.Gray,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        Triple("🔥 Fire", fireCount) { fireCount++ },
                        Triple("👏 Clap", clapCount) { clapCount++ },
                        Triple("😮 Wow", wowCount) { wowCount++ },
                        Triple("🏏 Shot", sixCount) { sixCount++ }
                    ).forEach { (label, count, onClick) ->
                        Button(
                            onClick = {
                                haptic.safePerform(HapticFeedbackType.LongPress)
                                onClick()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFF222222),
                                contentColor = PureWhite
                            ),
                            shape = RoundedCornerShape(8.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(38.dp)
                        ) {
                            Text(
                                text = "$label ($count)",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}





// Safe haptic feedback wrapper to prevent emulator & platform specific crashes
private fun androidx.compose.ui.hapticfeedback.HapticFeedback.safePerform(type: androidx.compose.ui.hapticfeedback.HapticFeedbackType) {
    try {
        this.performHapticFeedback(type)
    } catch (e: Throwable) {
        // Fallback or ignore device/emulator specific haptic feedback failure gracefully
    }
}

private fun getDismissalAnnotatedString(
    wicketBall: com.example.data.entities.BallDeliveryEntity?,
    playerMap: Map<Long, com.example.data.entities.PlayerEntity>
): androidx.compose.ui.text.AnnotatedString {
    if (wicketBall == null) {
        return buildAnnotatedString {
            withStyle(style = SpanStyle(color = LightGray)) {
                append("not out")
            }
        }
    }
    
    val type = wicketBall.wicketType ?: "Wicket"
    val bowlerName = playerMap[wicketBall.bowlerId]?.formattedName ?: "Bowler"
    val fielder = wicketBall.wicketFielderName
    
    val actionColor = androidx.compose.ui.graphics.Color(0xFFEF5350) // Bright readable red for actions
    val playerColor = PureWhite
    
    return buildAnnotatedString {
        when (type) {
            "Bowled" -> {
                withStyle(style = SpanStyle(color = actionColor, fontWeight = FontWeight.SemiBold)) {
                    append("b ")
                }
                withStyle(style = SpanStyle(color = playerColor, fontWeight = FontWeight.Bold)) {
                    append(bowlerName)
                }
            }
            "Caught" -> {
                withStyle(style = SpanStyle(color = actionColor, fontWeight = FontWeight.SemiBold)) {
                    append("c ")
                }
                if (!fielder.isNullOrBlank()) {
                    withStyle(style = SpanStyle(color = playerColor, fontWeight = FontWeight.Bold)) {
                        append(fielder)
                    }
                    withStyle(style = SpanStyle(color = actionColor, fontWeight = FontWeight.SemiBold)) {
                        append(" b ")
                    }
                } else {
                    withStyle(style = SpanStyle(color = actionColor, fontWeight = FontWeight.SemiBold)) {
                        append("b ")
                    }
                }
                withStyle(style = SpanStyle(color = playerColor, fontWeight = FontWeight.Bold)) {
                    append(bowlerName)
                }
            }
            "LBW" -> {
                withStyle(style = SpanStyle(color = actionColor, fontWeight = FontWeight.SemiBold)) {
                    append("lbw b ")
                }
                withStyle(style = SpanStyle(color = playerColor, fontWeight = FontWeight.Bold)) {
                    append(bowlerName)
                }
            }
            "Stumped" -> {
                withStyle(style = SpanStyle(color = actionColor, fontWeight = FontWeight.SemiBold)) {
                    append("st ")
                }
                if (!fielder.isNullOrBlank()) {
                    withStyle(style = SpanStyle(color = playerColor, fontWeight = FontWeight.Bold)) {
                        append(fielder)
                    }
                    withStyle(style = SpanStyle(color = actionColor, fontWeight = FontWeight.SemiBold)) {
                        append(" b ")
                    }
                } else {
                    withStyle(style = SpanStyle(color = actionColor, fontWeight = FontWeight.SemiBold)) {
                        append("b ")
                    }
                }
                withStyle(style = SpanStyle(color = playerColor, fontWeight = FontWeight.Bold)) {
                    append(bowlerName)
                }
            }
            "Run Out" -> {
                withStyle(style = SpanStyle(color = actionColor, fontWeight = FontWeight.SemiBold)) {
                    append("run out ")
                }
                if (!fielder.isNullOrBlank()) {
                    withStyle(style = SpanStyle(color = actionColor)) {
                        append("(")
                    }
                    withStyle(style = SpanStyle(color = playerColor, fontWeight = FontWeight.Bold)) {
                        append(fielder)
                    }
                    withStyle(style = SpanStyle(color = actionColor)) {
                        append(")")
                    }
                }
            }
            else -> {
                withStyle(style = SpanStyle(color = actionColor, fontWeight = FontWeight.SemiBold)) {
                    append("$type ")
                }
                if (!fielder.isNullOrBlank()) {
                    withStyle(style = SpanStyle(color = actionColor)) {
                        append("(")
                    }
                    withStyle(style = SpanStyle(color = playerColor, fontWeight = FontWeight.Bold)) {
                        append(fielder)
                    }
                    withStyle(style = SpanStyle(color = actionColor)) {
                        append(") b ")
                    }
                } else {
                    withStyle(style = SpanStyle(color = actionColor, fontWeight = FontWeight.SemiBold)) {
                        append("b ")
                    }
                }
                withStyle(style = SpanStyle(color = playerColor, fontWeight = FontWeight.Bold)) {
                    append(bowlerName)
                }
            }
        }
    }
}

@Composable
fun TeamInfoOverlay(
    uiState: LiveScoreUiState,
    onDismiss: () -> Unit
) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .wrapContentHeight()
                .clip(RoundedCornerShape(24.dp))
                .border(1.dp, CardBorder.copy(alpha = 0.5f), RoundedCornerShape(24.dp)),
            color = Color(0xFF0C0C14)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "TEAM ROSTERS",
                    color = TeamACyan,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 2.sp
                    ),
                    modifier = Modifier.padding(bottom = 20.dp)
                )

                val match = uiState.match
                if (match != null) {
                    val teamAName = match.teamAName
                    val teamBName = match.teamBName
                    val teamAPlayerIds = match.teamAPlayerIds.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
                    val teamBPlayerIds = match.teamBPlayerIds.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
                    val commonPlayerId = match.commonPlayerId

                    val teamAPlayers = uiState.allPlayers.filter { teamAPlayerIds.contains(it.id) && it.id != commonPlayerId }
                    val teamBPlayers = uiState.allPlayers.filter { teamBPlayerIds.contains(it.id) && it.id != commonPlayerId }
                    val commonPlayer = uiState.allPlayers.find { it.id == commonPlayerId }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Team A
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = teamAName,
                                color = TeamACyan,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 12.dp),
                                textAlign = TextAlign.End
                            )
                            teamAPlayers.forEach { player ->
                                Text(
                                    text = player.formattedName,
                                    color = PureWhite,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    textAlign = TextAlign.End
                                )
                            }
                            if (teamAPlayers.isEmpty()) {
                                Text("No players", color = Color.Gray, fontSize = 12.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                            }
                        }

                        // Stylish Center Sleek Vertical Line with Common Player
                        Box(
                            modifier = Modifier
                                .width(60.dp)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.Center
                        ) {
                            // Vertical stylish sleek line
                            Box(
                                modifier = Modifier
                                    .width(2.dp)
                                    .fillMaxHeight()
                                    .background(
                                        brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                                            colors = listOf(TeamACyan, TeamBOrange)
                                        )
                                    )
                            )

                            // Common Player Badge in the exact center of both teams' line
                            if (commonPlayer != null) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .background(Color(0xFF0C0C14))
                                        .padding(vertical = 8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(100))
                                            .background(PureWhite.copy(alpha = 0.08f))
                                            .border(1.dp, PureWhite, RoundedCornerShape(100))
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "COMMON",
                                            color = PureWhite,
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 1.sp
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = commonPlayer.formattedName,
                                        color = PureWhite,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.widthIn(max = 75.dp)
                                    )
                                }
                            }
                        }

                        // Team B
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 12.dp),
                            horizontalAlignment = Alignment.Start
                        ) {
                            Text(
                                text = teamBName,
                                color = TeamBOrange,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 12.dp),
                                textAlign = TextAlign.Start
                            )
                            teamBPlayers.forEach { player ->
                                Text(
                                    text = player.formattedName,
                                    color = PureWhite,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(vertical = 4.dp),
                                    textAlign = TextAlign.Start
                                )
                            }
                            if (teamBPlayers.isEmpty()) {
                                Text("No players", color = Color.Gray, fontSize = 12.sp, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic)
                            }
                        }
                    }
                } else {
                    Text("No match detail found", color = LightGray)
                }

                Spacer(modifier = Modifier.height(24.dp))
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = DarkGray,
                        contentColor = PureWhite
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(0.6f)
                ) {
                    Text("CLOSE", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

