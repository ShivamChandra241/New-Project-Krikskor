package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.entities.BallDeliveryEntity
import com.example.data.entities.MatchEntity
import com.example.data.entities.PlayerEntity
import com.example.data.entities.formattedName
import com.example.data.repository.KrikSkorRepository
import com.example.ui.theme.*
import com.example.ui.viewmodels.ScorecardScreenUiState
import com.example.ui.viewmodels.MatchScorecardViewModel
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MatchScorecardScreen(
    matchId: String,
    repository: KrikSkorRepository,
    onBack: () -> Unit
) {
    val viewModel: MatchScorecardViewModel = androidx.lifecycle.viewmodel.compose.viewModel(
        factory = MatchScorecardViewModel.provideFactory(matchId, repository)
    )
    val uiState by viewModel.uiState.collectAsState()

    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current
    var showExportMenu by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Match Scorecard", color = PureWhite, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("scorecard_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = PureWhite
                        )
                    }
                },
                actions = {
                    if (uiState is ScorecardScreenUiState.Success) {
                        val state = uiState as ScorecardScreenUiState.Success
                        Box {
                            IconButton(onClick = { showExportMenu = true }) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Share Options",
                                    tint = PureWhite
                                )
                            }
                            DropdownMenu(
                                expanded = showExportMenu,
                                onDismissRequest = { showExportMenu = false },
                                modifier = Modifier.background(DarkGray)
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Share High-Res PNG Image", color = PureWhite) },
                                    onClick = {
                                        showExportMenu = false
                                        coroutineScope.launch {
                                            try {
                                                val uri = ScorecardExportHelper.exportToHighResPng(context, matchId, state)
                                                val intent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "image/png"
                                                    putExtra(Intent.EXTRA_STREAM, uri)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(intent, "Share Scorecard Image"))
                                            } catch (e: Exception) {
                                                Toast.makeText(context, "Export PNG failed: ${e.message}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Share Professional PDF Document", color = PureWhite) },
                                    onClick = {
                                        showExportMenu = false
                                        coroutineScope.launch {
                                            try {
                                                val uri = ScorecardExportHelper.exportToPdf(context, matchId, state)
                                                val intent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "application/pdf"
                                                    putExtra(Intent.EXTRA_STREAM, uri)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(intent, "Share Scorecard PDF"))
                                            } catch (e: Exception) {
                                                Toast.makeText(context, "Export PDF failed: ${e.message}", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PureBlack)
            )
        },
        containerColor = PureBlack
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (val state = uiState) {
                is ScorecardScreenUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = TeamACyan)
                    }
                }
                is ScorecardScreenUiState.Error -> {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(state.message, color = WicketRed, textAlign = TextAlign.Center)
                            Button(onClick = { viewModel.loadScorecard() }, colors = ButtonDefaults.buttonColors(containerColor = TeamACyan, contentColor = PureBlack)) {
                                Text("Retry")
                            }
                        }
                    }
                }
                is ScorecardScreenUiState.Success -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(PureBlack)
                            .verticalScroll(rememberScrollState())
                    ) {
                        ScorecardContent(
                            match = state.match,
                            players = state.players,
                            i1Deliveries = state.innings1Deliveries,
                            i2Deliveries = state.innings2Deliveries,
                            team1GraphData = state.team1GraphData,
                            team2GraphData = state.team2GraphData,
                            awards = state.awards,
                            innings1Partnerships = state.innings1Partnerships,
                            innings2Partnerships = state.innings2Partnerships,
                            innings1RunRates = state.innings1RunRates,
                            innings2RunRates = state.innings2RunRates,
                            potmName = state.potmName,
                            bestBatName = state.bestBatName,
                            bestBowlName = state.bestBowlName
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ScorecardContent(
    match: MatchEntity,
    players: List<PlayerEntity>,
    i1Deliveries: List<BallDeliveryEntity>,
    i2Deliveries: List<BallDeliveryEntity>,
    team1GraphData: com.example.ui.viewmodels.TeamGraphData,
    team2GraphData: com.example.ui.viewmodels.TeamGraphData,
    awards: com.example.ui.viewmodels.MatchAwards?,
    innings1Partnerships: List<com.example.ui.viewmodels.Partnership>,
    innings2Partnerships: List<com.example.ui.viewmodels.Partnership>,
    innings1RunRates: List<com.example.ui.viewmodels.OverRunRate>,
    innings2RunRates: List<com.example.ui.viewmodels.OverRunRate>,
    potmName: String = "N/A",
    bestBatName: String = "N/A",
    bestBowlName: String = "N/A",
    modifier: Modifier = Modifier
) {
    val playerMap = remember(players) { players.associateBy { it.id } }

    val actualI1 = remember(i1Deliveries) { i1Deliveries.filterNot { it.overNumber == 0 && it.ballNumber == 0 } }
    val actualI2 = remember(i2Deliveries) { i2Deliveries.filterNot { it.overNumber == 0 && it.ballNumber == 0 } }

    // Resolve which team batted first based on 1st innings deliveries
    val teamAIds = remember(match) { match.teamAPlayerIds.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet() }
    val teamBIds = remember(match) { match.teamBPlayerIds.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet() }

    val firstInningsStrikerId = i1Deliveries.firstOrNull()?.strikerId
    val isTeamABattedFirst = remember(firstInningsStrikerId, teamAIds) {
        if (firstInningsStrikerId != null) teamAIds.contains(firstInningsStrikerId) else true
    }

    val team1Name = if (isTeamABattedFirst) match.teamAName else match.teamBName
    val team2Name = if (isTeamABattedFirst) match.teamBName else match.teamAName
    val team1Color = if (isTeamABattedFirst) TeamACyan else TeamBOrange
    val team1TextColor = if (isTeamABattedFirst) PureBlack else PureWhite
    val team2Color = if (isTeamABattedFirst) TeamBOrange else TeamACyan
    val team2TextColor = if (isTeamABattedFirst) PureWhite else PureBlack

    // Innings 1 Calculations
    val i1Runs = actualI1.sumOf { it.runsScored + (if (it.isWide || it.isNoBall) 1 else 0) }
    val i1Wickets = actualI1.count { it.isWicket }
    val i1Balls = actualI1.count { !it.isWide && !it.isNoBall }
    val i1Overs = "${i1Balls / 6}.${i1Balls % 6}"

    // Innings 2 Calculations
    val i2Runs = actualI2.sumOf { it.runsScored + (if (it.isWide || it.isNoBall) 1 else 0) }
    val i2Wickets = actualI2.count { it.isWicket }
    val i2Balls = actualI2.count { !it.isWide && !it.isNoBall }
    val i2Overs = "${i2Balls / 6}.${i2Balls % 6}"

    // Win Margins
    val summaryText = remember(match, i1Runs, i2Runs, i2Wickets, team1Name, team2Name) {
        if (match.isAbandoned) {
            "Match Abandoned / No Result"
        } else if (!match.isCompleted) {
            "Match in Progress"
        } else if (i1Runs > i2Runs) {
            val margin = i1Runs - i2Runs
            "$team1Name won by $margin runs"
        } else if (i2Runs > i1Runs) {
            // Calculate wickets margin
            val battingTeam2Size = if (isTeamABattedFirst) teamBIds.size else teamAIds.size
            val maxWickets = if (match.lastManStanding) battingTeam2Size else (battingTeam2Size - 1)
            val margin = (maxWickets - i2Wickets).coerceAtLeast(1)
            val unitStr = if (margin == 1) "wicket" else "wickets"
            "$team2Name won by $margin $unitStr"
        } else {
            "Match Tied"
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // Match Header Card
        Card(
            colors = CardDefaults.cardColors(containerColor = DarkGray),
            border = BorderStroke(1.dp, Color(0xFF333333)),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "${match.teamAName}  v/s  ${match.teamBName}",
                    color = PureWhite,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                
                Spacer(modifier = Modifier.height(10.dp))
                
                Text(
                    text = summaryText,
                    color = TeamACyan,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "${match.dateString} • ${match.timeString}",
                    color = LightGray,
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Awards or Abandoned Section
        if (match.isAbandoned) {
            Card(
                colors = CardDefaults.cardColors(containerColor = WicketRed.copy(alpha = 0.15f)),
                border = BorderStroke(1.dp, WicketRed),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Match Abandoned", color = WicketRed, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
            }
        } else if (awards != null) {
            var showPotmInfoDialog by remember { mutableStateOf(false) }

            if (showPotmInfoDialog) {
                AlertDialog(
                    onDismissRequest = { showPotmInfoDialog = false },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("ℹ️ ", fontSize = 20.sp, color = PureWhite)
                            Text("Award Calculations", color = PureWhite, fontWeight = FontWeight.Bold)
                        }
                    },
                    containerColor = DarkGray,
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                "KrikScor automates awards dynamically based on official street cricket formulas:",
                                color = LightGray,
                                fontSize = 14.sp
                            )
                            HorizontalDivider(color = Color(0xFF333333))
                            Text(
                                "🏆 Player of the Match (Impact KPI)",
                                color = Color(0xFFFFD700),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                "Restricted solely to players of the winning team for maximum game-impact. Calculated as:\nImpact = (Runs * 1) + (Wkts * 25) + (Dot Balls * 2)",
                                color = LightGray,
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "🏏 Best Batsman",
                                color = TeamACyan,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                "Awarded to the batter with the highest runs. Ties are broken by the higher individual Strike Rate.",
                                color = LightGray,
                                fontSize = 12.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "☄️ Best Bowler",
                                color = TeamBOrange,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                "Awarded to the bowler with the most wickets (excluding run outs). Ties are broken by the lower economy rate.",
                                color = LightGray,
                                fontSize = 12.sp
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { showPotmInfoDialog = false }) {
                            Text("Got It", color = TeamACyan, fontWeight = FontWeight.Bold)
                        }
                    }
                )
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = DarkGray),
                border = BorderStroke(1.dp, Color(0xFF333333)),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Header Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "🏅 KrikScor Match Awards",
                            color = PureWhite,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        IconButton(
                            onClick = { showPotmInfoDialog = true },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Text("ℹ️", color = TeamACyan, fontSize = 18.sp)
                        }
                    }

                    // 1. MVP/POTM
                    awards.playerOfTheMatch?.let { potm ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = PureBlack),
                            border = BorderStroke(1.5.dp, Color(0xFFFFD700)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .padding(16.dp)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = "🏆",
                                        fontSize = 32.sp,
                                        modifier = Modifier.padding(end = 12.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "Player of the Match",
                                            color = Color(0xFFFFD700),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.sp
                                        )
                                        Text(
                                            text = potmName,
                                            color = PureWhite,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                        Text(
                                            text = potm.subStat,
                                            color = LightGray,
                                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                            fontSize = 11.sp,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }
                                Box(
                                    modifier = Modifier
                                        .background(
                                            Color(0xFFFFD700).copy(alpha = 0.15f),
                                            RoundedCornerShape(8.dp)
                                        )
                                        .border(
                                            1.dp,
                                            Color(0xFFFFD700),
                                            RoundedCornerShape(8.dp)
                                        )
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = potm.mainStat,
                                        color = Color(0xFFFFD700),
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        }
                    }

                    // 2. Best Batsman & Best Bowler Side-by-side
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        awards.bestBatsman?.let { batt ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = PureBlack),
                                border = BorderStroke(1.dp, Color(0xFF222222)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("🏏", fontSize = 16.sp, modifier = Modifier.padding(end = 4.dp))
                                        Text("Best Batsman", color = TeamACyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Text(bestBatName, color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(batt.mainStat, color = PureWhite, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                        Text(batt.subStat, color = LightGray, fontSize = 10.sp)
                                    }
                                }
                            }
                        }

                        awards.bestBowler?.let { bowl ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = PureBlack),
                                border = BorderStroke(1.dp, Color(0xFF222222)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("☄️", fontSize = 16.sp, modifier = Modifier.padding(end = 4.dp))
                                        Text("Best Bowler", color = TeamBOrange, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    Text(bestBowlName, color = PureWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 1)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(bowl.mainStat, color = PureWhite, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                                        Text(bowl.subStat, color = LightGray, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Innings 1 Block
        InningsBlock(
            inningsNumber = 1,
            teamName = team1Name,
            teamAccentColor = team1Color,
            teamTextColor = team1TextColor,
            totalRuns = i1Runs,
            totalWickets = i1Wickets,
            oversString = i1Overs,
            deliveries = i1Deliveries,
            actualDeliveries = actualI1,
            playerMap = playerMap
        )

        // Innings 2 Block
        InningsBlock(
            inningsNumber = 2,
            teamName = team2Name,
            teamAccentColor = team2Color,
            teamTextColor = team2TextColor,
            totalRuns = i2Runs,
            totalWickets = i2Wickets,
            oversString = i2Overs,
            deliveries = i2Deliveries,
            actualDeliveries = actualI2,
            playerMap = playerMap
        )

        // Graphs Section
        MatchGraphsSection(
            teamAData = team1GraphData,
            teamBData = team2GraphData,
            teamAName = team1Name,
            teamBName = team2Name,
            teamAColor = team1Color,
            teamBColor = team2Color,
            innings1Partnerships = innings1Partnerships,
            innings2Partnerships = innings2Partnerships,
            innings1RunRates = innings1RunRates,
            innings2RunRates = innings2RunRates
        )
    }
}

@Composable
fun MatchGraphsSection(
    teamAData: com.example.ui.viewmodels.TeamGraphData,
    teamBData: com.example.ui.viewmodels.TeamGraphData,
    teamAName: String,
    teamBName: String,
    teamAColor: Color,
    teamBColor: Color,
    innings1Partnerships: List<com.example.ui.viewmodels.Partnership>,
    innings2Partnerships: List<com.example.ui.viewmodels.Partnership>,
    innings1RunRates: List<com.example.ui.viewmodels.OverRunRate>,
    innings2RunRates: List<com.example.ui.viewmodels.OverRunRate>
) {
    var selectedGraph by remember { mutableStateOf("Manhattan") }

    Card(
        colors = CardDefaults.cardColors(containerColor = PureBlack),
        border = BorderStroke(1.dp, Color.DarkGray),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            // Tab Row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                listOf("Manhattan", "Worm", "Partnerships", "Run Rate").forEach { tab ->
                    val isSelected = selectedGraph == tab
                    TextButton(
                        onClick = { selectedGraph = tab },
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = if (isSelected) PureWhite else LightGray
                        ),
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = tab,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Graph Labels (only show legendary colors if not on partnerships)
            if (selectedGraph == "Manhattan" || selectedGraph == "Worm") {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.size(12.dp).background(teamAColor))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(teamAName, color = PureWhite, fontSize = 12.sp)
                    Spacer(modifier = Modifier.width(16.dp))
                    Box(modifier = Modifier.size(12.dp).background(teamBColor))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(teamBName, color = PureWhite, fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // Canvas Area
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(260.dp)
                    .background(PureBlack)
            ) {
                when (selectedGraph) {
                    "Manhattan" -> ManhattanChart(teamAData.manhattanData, teamBData.manhattanData, teamAColor, teamBColor)
                    "Worm" -> WormChart(teamAData.wormData, teamBData.wormData, teamAColor, teamBColor)
                    "Partnerships" -> PartnershipChart(innings1Partnerships, innings2Partnerships, teamAName, teamBName, teamAColor, teamBColor)
                    "Run Rate" -> RunRateChart(innings1RunRates, innings2RunRates, teamAName, teamBName, teamAColor, teamBColor)
                }
            }
        }
    }
}

@Composable
fun ManhattanChart(
    teamAData: List<com.example.ui.viewmodels.OverSummary>,
    teamBData: List<com.example.ui.viewmodels.OverSummary>,
    teamAColor: Color,
    teamBColor: Color
) {
    val textMeasurer = rememberTextMeasurer()
    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        val maxRunsA = teamAData.maxOfOrNull { it.runsScored } ?: 0
        val maxRunsB = teamBData.maxOfOrNull { it.runsScored } ?: 0
        val maxRuns = maxOf(maxRunsA, maxRunsB, 10).toFloat() // Handle 0

        val maxOversA = teamAData.maxOfOrNull { it.overNumber } ?: 0
        val maxOversB = teamBData.maxOfOrNull { it.overNumber } ?: 0
        val maxOvers = maxOf(maxOversA, maxOversB, 5)

        val leftPadding = 50f
        val bottomPadding = 45f
        val rightPadding = 20f
        val topPadding = 20f

        val chartWidth = size.width - leftPadding - rightPadding
        val chartHeight = size.height - topPadding - bottomPadding
        
        // Grid lines & Y Axis Numbers
        for (i in 0..4) {
            val ratio = i / 4f
            val y = topPadding + chartHeight - (ratio * chartHeight)
            drawLine(
                color = Color.DarkGray,
                start = androidx.compose.ui.geometry.Offset(leftPadding, y),
                end = androidx.compose.ui.geometry.Offset(leftPadding + chartWidth, y),
                strokeWidth = 1f
            )
            val runsValue = (ratio * maxRuns).roundToInt().toString()
            drawText(
                textMeasurer = textMeasurer,
                text = runsValue,
                topLeft = androidx.compose.ui.geometry.Offset(5f, y - 18f),
                style = TextStyle(color = Color.Gray, fontSize = 9.sp)
            )
        }

        val overWidth = chartWidth / maxOvers.toFloat()
        val barWidth = overWidth * 0.35f

        for (over in 1..maxOvers) {
            val aData = teamAData.find { it.overNumber == over }
            val bData = teamBData.find { it.overNumber == over }

            val centerX = leftPadding + (over - 0.5f) * overWidth
            val aCenterX = centerX - barWidth / 2f - 2f
            val bCenterX = centerX + barWidth / 2f + 2f

            // X Axis label underneath
            drawText(
                textMeasurer = textMeasurer,
                text = "O$over",
                topLeft = androidx.compose.ui.geometry.Offset(centerX - 15f, topPadding + chartHeight + 8f),
                style = TextStyle(color = Color.Gray, fontSize = 9.sp)
            )

            if (aData != null) {
                val aHeight = (aData.runsScored / maxRuns) * chartHeight
                drawRect(
                    color = teamAColor,
                    topLeft = androidx.compose.ui.geometry.Offset(aCenterX - barWidth / 2f, topPadding + chartHeight - aHeight),
                    size = androidx.compose.ui.geometry.Size(barWidth, aHeight)
                )
                if (aData.wicketsFell > 0) {
                    val dotY = topPadding + chartHeight - aHeight - 12f
                    drawCircle(
                        color = WicketRed,
                        radius = 6f + (aData.wicketsFell - 1) * 2f,
                        center = androidx.compose.ui.geometry.Offset(aCenterX, dotY)
                    )
                }
            }

            if (bData != null) {
                val bHeight = (bData.runsScored / maxRuns) * chartHeight
                drawRect(
                    color = teamBColor,
                    topLeft = androidx.compose.ui.geometry.Offset(bCenterX - barWidth / 2f, topPadding + chartHeight - bHeight),
                    size = androidx.compose.ui.geometry.Size(barWidth, bHeight)
                )
                if (bData.wicketsFell > 0) {
                    val dotY = topPadding + chartHeight - bHeight - 12f
                    drawCircle(
                        color = WicketRed,
                        radius = 6f + (bData.wicketsFell - 1) * 2f,
                        center = androidx.compose.ui.geometry.Offset(bCenterX, dotY)
                    )
                }
            }
        }
    }
}

@Composable
fun WormChart(
    teamAData: List<com.example.ui.viewmodels.DeliveryCumulative>,
    teamBData: List<com.example.ui.viewmodels.DeliveryCumulative>,
    teamAColor: Color,
    teamBColor: Color
) {
    val textMeasurer = rememberTextMeasurer()
    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp)) {
        val maxScoreA = teamAData.lastOrNull()?.cumulativeRuns ?: 0
        val maxScoreB = teamBData.lastOrNull()?.cumulativeRuns ?: 0
        val maxScore = maxOf(maxScoreA, maxScoreB, 50).toFloat()

        val maxBallsA = teamAData.lastOrNull()?.legalBalls ?: 0
        val maxBallsB = teamBData.lastOrNull()?.legalBalls ?: 0
        val maxBalls = maxOf(maxBallsA, maxBallsB, 30).toFloat()

        val leftPadding = 50f
        val bottomPadding = 45f
        val rightPadding = 20f
        val topPadding = 20f

        val chartWidth = size.width - leftPadding - rightPadding
        val chartHeight = size.height - topPadding - bottomPadding

        // Grid lines & Y Axis Numbers
        for (i in 0..4) {
            val ratio = i / 4f
            val y = topPadding + chartHeight - (ratio * chartHeight)
            drawLine(
                color = Color.DarkGray,
                start = androidx.compose.ui.geometry.Offset(leftPadding, y),
                end = androidx.compose.ui.geometry.Offset(leftPadding + chartWidth, y),
                strokeWidth = 1f
            )
            val scoreValue = (ratio * maxScore).roundToInt().toString()
            drawText(
                textMeasurer = textMeasurer,
                text = scoreValue,
                topLeft = androidx.compose.ui.geometry.Offset(5f, y - 18f),
                style = TextStyle(color = Color.Gray, fontSize = 9.sp)
            )
        }

        // X Axis Labels (Under overs: e.g. for every 6 legal balls / 1 over)
        val overCount = (maxBalls / 6).toInt()
        val step = if (overCount > 10) 2 else 1
        for (over in 0..overCount step step) {
            val balls = over * 6
            val x = leftPadding + (balls / maxBalls) * chartWidth
            drawText(
                textMeasurer = textMeasurer,
                text = if (over == 0) "0" else "O$over",
                topLeft = androidx.compose.ui.geometry.Offset(x - 12f, topPadding + chartHeight + 8f),
                style = TextStyle(color = Color.Gray, fontSize = 9.sp)
            )
        }

        fun drawTeamWorm(data: List<com.example.ui.viewmodels.DeliveryCumulative>, color: Color) {
            if (data.isEmpty()) return
            
            val path = androidx.compose.ui.graphics.Path()
            var started = false

            data.forEach { point ->
                val x = leftPadding + (point.legalBalls / maxBalls) * chartWidth
                val y = topPadding + chartHeight - ((point.cumulativeRuns / maxScore) * chartHeight)
                
                if (!started) {
                    path.moveTo(x, y)
                    started = true
                } else {
                    path.lineTo(x, y)
                }
            }
            
            drawPath(
                path = path,
                color = color,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f)
            )

            // Draw wickets
            data.forEach { point ->
                if (point.isWicket) {
                    val x = leftPadding + (point.legalBalls / maxBalls) * chartWidth
                    val y = topPadding + chartHeight - ((point.cumulativeRuns / maxScore) * chartHeight)
                    drawCircle(
                        color = WicketRed,
                        radius = 8f,
                        center = androidx.compose.ui.geometry.Offset(x, y)
                    )
                }
            }
        }

        drawTeamWorm(teamAData, teamAColor)
        drawTeamWorm(teamBData, teamBColor)
    }
}

@Composable
fun PartnershipChart(
    innings1Partnerships: List<com.example.ui.viewmodels.Partnership>,
    innings2Partnerships: List<com.example.ui.viewmodels.Partnership>,
    teamAName: String,
    teamBName: String,
    teamAColor: Color,
    teamBColor: Color
) {
    var selectedTeamByFirstInnings by remember { mutableStateOf(true) }

    val partnerships = if (selectedTeamByFirstInnings) innings1Partnerships else innings2Partnerships
    val teamColor = if (selectedTeamByFirstInnings) teamAColor else teamBColor

    Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {
        // Toggle for Team A vs Team B
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.Center
        ) {
            FilledTonalButton(
                onClick = { selectedTeamByFirstInnings = true },
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (selectedTeamByFirstInnings) teamColor.copy(alpha = 0.25f) else DarkGray,
                    contentColor = PureWhite
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.padding(end = 8.dp).height(32.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
            ) {
                Text(teamAName, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            FilledTonalButton(
                onClick = { selectedTeamByFirstInnings = false },
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (!selectedTeamByFirstInnings) teamColor.copy(alpha = 0.25f) else DarkGray,
                    contentColor = PureWhite
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.height(32.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp)
            ) {
                Text(teamBName, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (partnerships.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No partnership data available yet", color = LightGray, fontSize = 13.sp)
            }
        } else {
            val maxRuns = (partnerships.maxOfOrNull { it.totalRuns }?.toFloat() ?: 1.0f).coerceAtLeast(1.0f)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                partnerships.forEach { p ->
                    val colorA = teamColor
                    val colorB = teamColor.copy(alpha = 0.4f)

                    val runsA = p.playerARuns
                    val runsB = p.playerBRuns
                    val extras = p.totalRuns - runsA - runsB

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Wkt ${p.wicketNumber}: ${p.playerAName} & ${p.playerBName}",
                                color = PureWhite,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${p.totalRuns} runs (${p.playerABalls + p.playerBBalls} balls)",
                                color = teamColor,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(start = 8.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Embedded Canvas to draw the horizontal stacked bar
                        androidx.compose.foundation.Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(16.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(Color(0xFF111111))
                        ) {
                            val w = size.width
                            val h = size.height

                            val fracA = runsA / maxRuns
                            val fracB = runsB / maxRuns
                            val fracExt = extras / maxRuns

                            val widthA = fracA * w
                            val widthB = fracB * w
                            val widthExt = fracExt * w

                            drawRect(
                                color = colorA,
                                topLeft = androidx.compose.ui.geometry.Offset(0f, 0f),
                                size = androidx.compose.ui.geometry.Size(widthA, h)
                            )
                            drawRect(
                                color = colorB,
                                topLeft = androidx.compose.ui.geometry.Offset(widthA, 0f),
                                size = androidx.compose.ui.geometry.Size(widthB, h)
                            )
                            if (widthExt > 0) {
                                drawRect(
                                    color = Color.DarkGray,
                                    topLeft = androidx.compose.ui.geometry.Offset(widthA + widthB, 0f),
                                    size = androidx.compose.ui.geometry.Size(widthExt, h)
                                )
                            }
                        }

                        // Legenda text below bar
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val lastNameA = p.playerAName.split(" ").lastOrNull() ?: ""
                            val lastNameB = p.playerBName.split(" ").lastOrNull() ?: ""
                            Text(
                                text = "$lastNameA: $runsA (${p.playerABalls}b)",
                                color = LightGray,
                                fontSize = 10.sp
                            )
                            Text(
                                text = "$lastNameB: $runsB (${p.playerBBalls}b)",
                                color = LightGray,
                                fontSize = 10.sp
                            )
                            if (extras > 0) {
                                Text(
                                    text = "Extras: $extras",
                                    color = LightGray,
                                    fontSize = 10.sp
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
fun RunRateChart(
    innings1Rates: List<com.example.ui.viewmodels.OverRunRate>,
    innings2Rates: List<com.example.ui.viewmodels.OverRunRate>,
    teamAName: String,
    teamBName: String,
    teamAColor: Color,
    teamBColor: Color
) {
    var selectedInnings by remember { mutableStateOf(2) }

    val rates = if (selectedInnings == 1) innings1Rates else innings2Rates
    val teamColor = if (selectedInnings == 1) teamAColor else teamBColor

    Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {
        // Selector row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(
                onClick = { selectedInnings = 1 },
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (selectedInnings == 1) teamColor.copy(alpha = 0.25f) else DarkGray,
                    contentColor = PureWhite
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.padding(end = 8.dp).height(32.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Text("1st Innings (CRR)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            FilledTonalButton(
                onClick = { selectedInnings = 2 },
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = if (selectedInnings == 2) teamColor.copy(alpha = 0.25f) else DarkGray,
                    contentColor = PureWhite
                ),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.height(32.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
            ) {
                Text("2nd Innings (CRR vs RRR)", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (rates.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No run rate data available yet", color = LightGray, fontSize = 13.sp)
            }
        } else {
            val maxRate = remember(rates) {
                val crrMax = rates.maxOfOrNull { it.currentRunRate } ?: 6f
                val rrrMax = rates.maxOfOrNull { it.requiredRunRate ?: 0f } ?: 0f
                maxOf(crrMax, rrrMax, 8f) + 2f
            }

            val maxOver = remember(rates) {
                val rawMax = rates.maxOfOrNull { it.overNumber } ?: 1
                if (rawMax <= 0) 1 else rawMax
            }

            // Legend
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.size(10.dp, 3.dp).background(teamColor))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Current Run Rate (CRR)", color = LightGray, fontSize = 10.sp)

                if (selectedInnings == 2) {
                    Spacer(modifier = Modifier.width(16.dp))
                    Box(modifier = Modifier.size(10.dp, 3.dp).background(WicketRed))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Required Run Rate (RRR)", color = LightGray, fontSize = 10.sp)
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            val textMeasurer = rememberTextMeasurer()
            androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 8.dp)) {
                val leftPadding = 50f
                val bottomPadding = 45f
                val rightPadding = 20f
                val topPadding = 20f

                val chartWidth = size.width - leftPadding - rightPadding
                val chartHeight = size.height - topPadding - bottomPadding

                // Draw grid lines & Y Axis Numbers
                for (i in 0..4) {
                    val ratio = i / 4f
                    val y = topPadding + chartHeight - (ratio * chartHeight)
                    drawLine(
                        color = Color.DarkGray,
                        start = androidx.compose.ui.geometry.Offset(leftPadding, y),
                        end = androidx.compose.ui.geometry.Offset(leftPadding + chartWidth, y),
                        strokeWidth = 1f
                    )
                    val rRateVal = String.format(java.util.Locale.US, "%.1f", ratio * maxRate)
                    drawText(
                        textMeasurer = textMeasurer,
                        text = rRateVal,
                        topLeft = androidx.compose.ui.geometry.Offset(5f, y - 18f),
                        style = TextStyle(color = Color.Gray, fontSize = 9.sp)
                    )
                }

                // Draw X Axis labels
                for (over in 1..maxOver) {
                    val x = leftPadding + (over.toFloat() / maxOver.toFloat()) * chartWidth
                    drawText(
                        textMeasurer = textMeasurer,
                        text = "O$over",
                        topLeft = androidx.compose.ui.geometry.Offset(x - 12f, topPadding + chartHeight + 8f),
                        style = TextStyle(color = Color.Gray, fontSize = 9.sp)
                    )
                }

                // Draw CRR solid path
                if (rates.isNotEmpty()) {
                    val crrPath = androidx.compose.ui.graphics.Path()
                    var startedCrr = false

                    rates.forEach { r ->
                        val x = leftPadding + (r.overNumber.toFloat() / maxOver.toFloat()) * chartWidth
                        val y = topPadding + chartHeight - ((r.currentRunRate / maxRate) * chartHeight)

                        if (!startedCrr) {
                            crrPath.moveTo(x, y)
                            startedCrr = true
                        } else {
                            crrPath.lineTo(x, y)
                        }
                    }

                    drawPath(
                        path = crrPath,
                        color = teamColor,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 4f)
                    )

                    // Draw node circles on CRR path
                    rates.forEach { r ->
                        val x = leftPadding + (r.overNumber.toFloat() / maxOver.toFloat()) * chartWidth
                        val y = topPadding + chartHeight - ((r.currentRunRate / maxRate) * chartHeight)
                        drawCircle(
                            color = teamColor,
                            radius = 6f,
                            center = androidx.compose.ui.geometry.Offset(x, y)
                        )
                    }
                }

                // Draw RRR line
                if (selectedInnings == 2) {
                    val rrrPath = androidx.compose.ui.graphics.Path()
                    var startedRrr = false

                    rates.forEach { r ->
                        val rrrVal = r.requiredRunRate
                        if (rrrVal != null) {
                            val x = leftPadding + (r.overNumber.toFloat() / maxOver.toFloat()) * chartWidth
                            val y = topPadding + chartHeight - ((rrrVal / maxRate) * chartHeight)

                            if (!startedRrr) {
                                rrrPath.moveTo(x, y)
                                startedRrr = true
                            } else {
                                rrrPath.lineTo(x, y)
                            }
                        }
                    }

                    drawPath(
                        path = rrrPath,
                        color = WicketRed,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = 3f,
                            pathEffect = androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(12f, 12f), 0f)
                        )
                    )

                    // Draw node circles on RRR path
                    rates.forEach { r ->
                        r.requiredRunRate?.let { rrrVal ->
                            val x = leftPadding + (r.overNumber.toFloat() / maxOver.toFloat()) * chartWidth
                            val y = topPadding + chartHeight - ((rrrVal / maxRate) * chartHeight)
                            drawCircle(
                                color = WicketRed,
                                radius = 4f,
                                center = androidx.compose.ui.geometry.Offset(x, y)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun InningsBlock(
    inningsNumber: Int,
    teamName: String,
    teamAccentColor: Color,
    teamTextColor: Color,
    totalRuns: Int,
    totalWickets: Int,
    oversString: String,
    deliveries: List<BallDeliveryEntity>,
    actualDeliveries: List<BallDeliveryEntity>,
    playerMap: Map<Long, PlayerEntity>
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = DarkGray.copy(alpha = 0.4f)),
        border = BorderStroke(1.dp, Color(0xFF222222)),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth().testTag("innings_block_$inningsNumber")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Team Header Row (Background color matches team's accent)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(teamAccentColor)
                    .padding(vertical = 12.dp, horizontal = 16.dp)
                    .testTag("scorecard_team_header_$teamName")
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = teamName,
                        color = teamTextColor,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = "$totalRuns - $totalWickets ($oversString Overs)",
                        color = teamTextColor,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // BATTSMAN TABLE
            Text(
                text = "BATTING",
                color = TeamACyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
            )

            // Header columns
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .background(PureBlack.copy(alpha = 0.3f))
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Batsman", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(3f))
                Text("R", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Text("B", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.1f), textAlign = TextAlign.End)
                Text("4s", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Text("6s", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Text("SR", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End)
            }

            // Find all batters in order of entry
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
                Text(
                    "No batting stats available",
                    color = LightGray,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(16.dp)
                )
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

                    // Dismissal String
                    val wicketBall = actualDeliveries.find { it.isWicket && (it.runOutDismissedPlayerId ?: it.strikerId) == bId }
                    val dismissalText = getDismissalAnnotatedString(wicketBall, playerMap)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(3f)) {
                                Text(
                                    text = batsmanName,
                                    color = PureWhite,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
                            Text(text = sr, color = TeamACyan, fontSize = 13.sp, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End)
                        }
                    }
                    HorizontalDivider(color = Color(0xFF222222), thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                }
            }

            // EXTRAS ROW
            val widesCount = remember(actualDeliveries) { actualDeliveries.count { it.isWide } }
            val noBallsCount = remember(actualDeliveries) { actualDeliveries.count { it.isNoBall } }
            val extrasTotal = remember(actualDeliveries) {
                actualDeliveries.filter { it.isWide || it.isNoBall }.sumOf { 1 + it.runsScored }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Extras",
                    color = LightGray,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "$extrasTotal (B: 0, LB: 0, WD: $widesCount, NB: $noBallsCount)",
                    color = PureWhite,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            HorizontalDivider(color = Color(0xFF333333), thickness = 1.dp)

            // BOWLER TABLE
            Text(
                text = "BOWLING",
                color = TeamBOrange,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            // Header columns
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .background(PureBlack.copy(alpha = 0.3f))
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Bowler", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(3.5f))
                Text("O", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
                Text("M", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                Text("R", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
                Text("W", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
                Text("ER", color = LightGray, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End)
            }

            val bowlerIds = remember(actualDeliveries) { actualDeliveries.map { it.bowlerId }.distinct() }

            if (bowlerIds.isEmpty()) {
                Text(
                    "No bowling stats available",
                    color = LightGray,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(16.dp)
                )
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

                    // Calculate Maidens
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
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = bowlerName,
                            color = PureWhite,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(3.5f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(text = overs, color = PureWhite, fontSize = 14.sp, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
                        Text(text = "$maidens", color = LightGray, fontSize = 14.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.End)
                        Text(text = "$runsConceded", color = LightGray, fontSize = 14.sp, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
                        Text(text = "$wickets", color = WicketRed, fontSize = 14.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1.2f), textAlign = TextAlign.End)
                        Text(text = er, color = TeamBOrange, fontSize = 13.sp, modifier = Modifier.weight(1.5f), textAlign = TextAlign.End)
                    }
                    HorizontalDivider(color = Color(0xFF222222), thickness = 0.5.dp, modifier = Modifier.padding(horizontal = 16.dp))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // FALL OF WICKETS
            val fowList = remember(actualDeliveries) {
                val list = mutableListOf<String>()
                var cumulativeRuns = 0
                var wicketCount = 0
                var fairCount = 0
                actualDeliveries.forEach { d ->
                    if (!d.isWide && !d.isNoBall) {
                        fairCount++
                    }
                    cumulativeRuns += d.runsScored + (if (d.isWide || d.isNoBall) 1 else 0)
                    if (d.isWicket) {
                        wicketCount++
                        val fowOvers = (fairCount - 1) / 6
                        val fowBalls = (fairCount - 1) % 6 + 1
                        list.add("$cumulativeRuns/$wicketCount at $fowOvers.$fowBalls")
                    }
                }
                list
            }

            if (fowList.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "FALL OF WICKETS",
                        color = Color.Gray,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = fowList.joinToString("  |  "),
                        color = LightGray,
                        fontSize = 12.sp,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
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
