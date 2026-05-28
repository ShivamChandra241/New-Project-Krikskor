package com.example.ui.screens

import android.content.Context
import android.graphics.*
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.entities.BallDeliveryEntity
import com.example.data.entities.MatchEntity
import com.example.data.entities.PlayerEntity
import com.example.data.entities.formattedName
import com.example.ui.viewmodels.MatchAwards
import com.example.ui.viewmodels.Partnership
import com.example.ui.viewmodels.ScorecardScreenUiState
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

object ScorecardExportHelper {

    private const val TEAM_A_CYAN = 0xFF00E5FF.toInt()
    private const val TEAM_B_ORANGE = 0xFFFF9100.toInt()
    private const val PURE_WHITE = 0xFFFFFFFF.toInt()
    private const val LIGHT_GRAY = 0xFFCCCCCC.toInt()
    private const val GRAY = 0xFF888888.toInt()
    private const val DARK_GRAY = 0xFF1A1A1A.toInt()
    private const val PURE_BLACK = 0xFF000000.toInt()
    private const val WICKET_RED = 0xFFEF5350.toInt()
    private const val POTM_GOLD = 0xFFFFD700.toInt()

    fun drawProfessionalScorecard(
        canvas: Canvas,
        width: Float,
        state: ScorecardScreenUiState.Success
    ): Float {
        // Enforce solid black background
        canvas.drawColor(PURE_BLACK)

        val playerMap = state.players.associateBy { it.id }
        
        // Setup paints
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PURE_WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PURE_WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF333333.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }

        var y = 50f

        // 1. App Logo / Match Header
        headerPaint.textSize = 24f
        headerPaint.color = TEAM_A_CYAN
        headerPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("KRIKSCOR OFFICIAL MATCH SCORECARD", width / 2f, y, headerPaint)
        y += 40f

        // Horizontal Divider Line
        canvas.drawLine(50f, y, width - 50f, y, linePaint)
        y += 45f

        // Team names vs Team names
        headerPaint.textSize = 34f
        headerPaint.color = PURE_WHITE
        headerPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("${state.match.teamAName}  V/S  ${state.match.teamBName}", width / 2f, y, headerPaint)
        y += 45f

        // Win Summary
        val summaryText = getWinnerSummary(state)
        headerPaint.textSize = 24f
        headerPaint.color = POTM_GOLD
        canvas.drawText(summaryText, width / 2f, y, headerPaint)
        y += 35f

        // Match Meta (Date/Time)
        textPaint.textSize = 18f
        textPaint.color = LIGHT_GRAY
        textPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("${state.match.dateString}  •  ${state.match.timeString}", width / 2f, y, textPaint)
        y += 50f

        // 2. Awards Section
        state.awards?.let { awards ->
            bgPaint.color = DARK_GRAY
            val r = RectF(50f, y, width - 50f, y + 210f)
            canvas.drawRoundRect(r, 12f, 12f, bgPaint)

            // Boarder
            linePaint.color = 0xFF444444.toInt()
            canvas.drawRoundRect(r, 12f, 12f, linePaint)

            // Section Title
            headerPaint.textSize = 20f
            headerPaint.color = POTM_GOLD
            headerPaint.textAlign = Paint.Align.LEFT
            canvas.drawText("🏅 Match Awards", 70f, y + 35f, headerPaint)

            // Draw POTM info
            awards.playerOfTheMatch?.let { potm ->
                textPaint.color = PURE_WHITE
                textPaint.textSize = 18f
                textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                canvas.drawText("🏆 Player of the Match: ${state.potmName}", 70f, y + 75f, textPaint)
                
                textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textPaint.textSize = 16f
                textPaint.color = LIGHT_GRAY
                canvas.drawText("${potm.mainStat} (${potm.subStat})", 70f, y + 100f, textPaint)
            }

            // Draw Best Batsman & Bowler info
            var statsY = y + 140f
            awards.bestBatsman?.let { batt ->
                textPaint.color = PURE_WHITE
                textPaint.textSize = 16f
                textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                canvas.drawText("🏏 Best Batsman: ${state.bestBatName}", 70f, statsY, textPaint)
                
                textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textPaint.color = LIGHT_GRAY
                canvas.drawText("   Score: ${batt.mainStat} | ${batt.subStat}", 70f, statsY + 22f, textPaint)
            }

            awards.bestBowler?.let { bowl ->
                textPaint.color = PURE_WHITE
                textPaint.textSize = 16f
                textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                canvas.drawText("☄️ Best Bowler: ${state.bestBowlName}", width / 2f + 20f, statsY, textPaint)
                
                textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                textPaint.color = LIGHT_GRAY
                canvas.drawText("   Score: ${bowl.mainStat} | ${bowl.subStat}", width / 2f + 20f, statsY + 22f, textPaint)
            }

            y += 240f
        }

        // Helper calculations for innings headings
        val actualI1 = state.innings1Deliveries.filterNot { it.overNumber == 0 && it.ballNumber == 0 }
        val actualI2 = state.innings2Deliveries.filterNot { it.overNumber == 0 && it.ballNumber == 0 }

        val teamAIds = state.match.teamAPlayerIds.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
        val firstInningsStrikerId = state.innings1Deliveries.firstOrNull()?.strikerId
        val isTeamABattedFirst = if (firstInningsStrikerId != null) teamAIds.contains(firstInningsStrikerId) else true

        val team1Name = if (isTeamABattedFirst) state.match.teamAName else state.match.teamBName
        val team2Name = if (isTeamABattedFirst) state.match.teamBName else state.match.teamAName
        val team1Color = if (isTeamABattedFirst) TEAM_A_CYAN else TEAM_B_ORANGE
        val team1TextColor = if (isTeamABattedFirst) PURE_BLACK else PURE_WHITE
        val team2Color = if (isTeamABattedFirst) TEAM_B_ORANGE else TEAM_A_CYAN
        val team2TextColor = if (isTeamABattedFirst) PURE_WHITE else PURE_BLACK

        // 3. Innings 1 Scorecard
        val i1Runs = actualI1.sumOf { it.runsScored + (if (it.isWide || it.isNoBall) 1 else 0) }
        val i1Wickets = actualI1.count { it.isWicket }
        val i1Balls = actualI1.count { !it.isWide && !it.isNoBall }
        val i1Overs = "${i1Balls / 6}.${i1Balls % 6}"

        y = drawInningsBlock(
            canvas = canvas,
            width = width,
            yStart = y,
            inningsNum = 1,
            teamName = team1Name,
            accentColor = team1Color,
            textColor = team1TextColor,
            runs = i1Runs,
            wickets = i1Wickets,
            oversStr = i1Overs,
            deliveries = state.innings1Deliveries,
            actualDeliveries = actualI1,
            playerMap = playerMap
        )
        y += 30f

        // 4. Innings 2 Scorecard
        val i2Runs = actualI2.sumOf { it.runsScored + (if (it.isWide || it.isNoBall) 1 else 0) }
        val i2Wickets = actualI2.count { it.isWicket }
        val i2Balls = actualI2.count { !it.isWide && !it.isNoBall }
        val i2Overs = "${i2Balls / 6}.${i2Balls % 6}"

        y = drawInningsBlock(
            canvas = canvas,
            width = width,
            yStart = y,
            inningsNum = 2,
            teamName = team2Name,
            accentColor = team2Color,
            textColor = team2TextColor,
            runs = i2Runs,
            wickets = i2Wickets,
            oversStr = i2Overs,
            deliveries = state.innings2Deliveries,
            actualDeliveries = actualI2,
            playerMap = playerMap
        )
        y += 40f

        // 5. Advanced Analytical Graphs Section
        canvas.drawLine(50f, y, width - 50f, y, linePaint)
        y += 30f

        headerPaint.textSize = 22f
        headerPaint.color = PURE_WHITE
        headerPaint.textAlign = Paint.Align.CENTER
        canvas.drawText("📊 MATCH ANALYTICAL GRAPH STATISTICS", width / 2f, y, headerPaint)
        y += 40f

        // Let's draw Manhattan chart
        y = drawManhattanOnCanvas(canvas, width, y, state.team1GraphData.manhattanData, state.team2GraphData.manhattanData, team1Color, team2Color)
        y += 40f

        // Let's draw partnership chart
        y = drawPartnershipsOnCanvas(canvas, width, y, state.innings1Partnerships, state.innings2Partnerships, team1Name, team2Name, team1Color, team2Color)
        y += 50f

        return y
    }

    private fun getWinnerSummary(state: ScorecardScreenUiState.Success): String {
        val actualI1 = state.innings1Deliveries.filterNot { it.overNumber == 0 && it.ballNumber == 0 }
        val actualI2 = state.innings2Deliveries.filterNot { it.overNumber == 0 && it.ballNumber == 0 }
        
        val teamAIds = state.match.teamAPlayerIds.split(",").mapNotNull { it.trim().toLongOrNull() }.toSet()
        val firstInningsStrikerId = state.innings1Deliveries.firstOrNull()?.strikerId
        val isTeamABattedFirst = if (firstInningsStrikerId != null) teamAIds.contains(firstInningsStrikerId) else true

        val team1Name = if (isTeamABattedFirst) state.match.teamAName else state.match.teamBName
        val team2Name = if (isTeamABattedFirst) state.match.teamBName else state.match.teamAName

        val i1Runs = actualI1.sumOf { it.runsScored + (if (it.isWide || it.isNoBall) 1 else 0) }
        val i2Runs = actualI2.sumOf { it.runsScored + (if (it.isWide || it.isNoBall) 1 else 0) }
        val i2Wickets = actualI2.count { it.isWicket }

        return if (state.match.isAbandoned) {
            "Match Abandoned"
        } else if (!state.match.isCompleted) {
            "Match in Progress"
        } else if (i1Runs > i2Runs) {
            val margin = i1Runs - i2Runs
            "$team1Name won by $margin runs"
        } else if (i2Runs > i1Runs) {
            val teamBSize = if (isTeamABattedFirst) state.match.teamBPlayerIds.split(",").size else state.match.teamAPlayerIds.split(",").size
            val maxWickets = if (state.match.lastManStanding) teamBSize else (teamBSize - 1)
            val margin = (maxWickets - i2Wickets).coerceAtLeast(1)
            val unitStr = if (margin == 1) "wicket" else "wickets"
            "$team2Name won by $margin $unitStr"
        } else {
            "Match Tied"
        }
    }

    private fun drawInningsBlock(
        canvas: Canvas,
        width: Float,
        yStart: Float,
        inningsNum: Int,
        teamName: String,
        accentColor: Int,
        textColor: Int,
        runs: Int,
        wickets: Int,
        oversStr: String,
        deliveries: List<BallDeliveryEntity>,
        actualDeliveries: List<BallDeliveryEntity>,
        playerMap: Map<Long, PlayerEntity>
    ): Float {
        var cy = yStart

        val bgPaint = Paint().apply { style = Paint.Style.FILL }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = PURE_WHITE }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PURE_WHITE
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        // Draw Inning Header Band
        bgPaint.color = accentColor
        val rHeader = RectF(50f, cy, width - 50f, cy + 50f)
        canvas.drawRoundRect(rHeader, 8f, 8f, bgPaint)

        boldPaint.color = textColor
        boldPaint.textSize = 18f
        boldPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("$teamName Inning", 70f, cy + 32f, boldPaint)

        boldPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("$runs - $wickets ($oversStr Overs)", width - 70f, cy + 32f, boldPaint)
        
        cy += 70f

        // BATTING SECTION
        boldPaint.color = TEAM_A_CYAN
        boldPaint.textSize = 16f
        boldPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("🏏 BATTING", 50f, cy, boldPaint)
        cy += 25f

        // Batting Table Headers: Batsman, R, B, 4s, 6s, SR
        boldPaint.color = GRAY
        boldPaint.textSize = 14f
        canvas.drawText("Batsman", 60f, cy, boldPaint)
        
        boldPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("R", 750f, cy, boldPaint)
        canvas.drawText("B", 850f, cy, boldPaint)
        canvas.drawText("4s", 930f, cy, boldPaint)
        canvas.drawText("6s", 1010f, cy, boldPaint)
        canvas.drawText("SR", 1120f, cy, boldPaint)
        
        cy += 15f
        canvas.drawLine(50f, cy, width - 50f, cy, Paint().apply { color = 0xFF333333.toInt() })
        cy += 25f

        // Resolve batters in order
        val battingIdsInOrder = mutableListOf<Long>()
        val dummy = deliveries.firstOrNull { it.overNumber == 0 && it.ballNumber == 0 }
        if (dummy != null) {
            battingIdsInOrder.add(dummy.strikerId)
            dummy.nonStrikerId?.let { battingIdsInOrder.add(it) }
        }
        deliveries.forEach { d ->
            if (d.overNumber != 0 || d.ballNumber != 0) {
                if (!battingIdsInOrder.contains(d.strikerId)) {
                    battingIdsInOrder.add(d.strikerId)
                }
                d.nonStrikerId?.let { ns ->
                    if (!battingIdsInOrder.contains(ns)) {
                        battingIdsInOrder.add(ns)
                    }
                }
            }
        }

        if (battingIdsInOrder.isEmpty()) {
            textPaint.textSize = 15f
            textPaint.color = LIGHT_GRAY
            textPaint.textAlign = Paint.Align.LEFT
            canvas.drawText("No batting data.", 70f, cy, textPaint)
            cy += 30f
        } else {
            battingIdsInOrder.forEach { bId ->
                val player = playerMap[bId]
                val bName = player?.formattedName ?: "Batter #$bId"
                val faced = actualDeliveries.filter { it.strikerId == bId }

                val bRuns = faced.filter { !it.isWide }.sumOf { it.runsScored }
                val bBalls = faced.count { !it.isWide }
                val f4s = faced.count { !it.isWide && it.runsScored == 4 }
                val f6s = faced.count { !it.isWide && it.runsScored == 6 }
                val srStr = if (bBalls > 0) String.format("%.1f", (bRuns.toDouble() / bBalls * 100)) else "0.0"

                // Wicket dismissal
                val wicketBall = actualDeliveries.find { it.isWicket && (it.runOutDismissedPlayerId ?: it.strikerId) == bId }
                val dismissalStr = getDismissalText(wicketBall, playerMap)

                // Draw names
                boldPaint.color = PURE_WHITE
                boldPaint.textSize = 16f
                boldPaint.textAlign = Paint.Align.LEFT
                canvas.drawText(bName, 60f, cy, boldPaint)

                textPaint.color = LIGHT_GRAY
                textPaint.textSize = 13f
                textPaint.textAlign = Paint.Align.LEFT
                canvas.drawText(dismissalStr, 60f, cy + 18f, textPaint)

                // Stats columns
                boldPaint.textSize = 16f
                boldPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText("$bRuns", 750f, cy + 8f, boldPaint)
                
                textPaint.textSize = 15f
                textPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText("$bBalls", 850f, cy + 8f, textPaint)
                canvas.drawText("$f4s", 930f, cy + 8f, textPaint)
                canvas.drawText("$f6s", 1010f, cy + 8f, textPaint)

                boldPaint.color = TEAM_A_CYAN
                canvas.drawText(srStr, 1120f, cy + 8f, boldPaint)

                cy += 45f
                canvas.drawLine(50f, cy, width - 50f, cy, Paint().apply { color = 0xFF222222.toInt() })
                cy += 20f
            }
        }

        // Extras row
        val widesCount = actualDeliveries.count { it.isWide }
        val noBallsCount = actualDeliveries.count { it.isNoBall }
        val extrasTotal = actualDeliveries.filter { it.isWide || it.isNoBall }.sumOf { 1 + it.runsScored }

        textPaint.color = LIGHT_GRAY
        textPaint.textSize = 15f
        textPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("Extras", 60f, cy, textPaint)

        boldPaint.color = PURE_WHITE
        boldPaint.textSize = 15f
        boldPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("$extrasTotal (WD: $widesCount, NB: $noBallsCount, B: 0, LB: 0)", width - 70f, cy, boldPaint)
        cy += 35f

        // BOWLING SECTION
        boldPaint.color = TEAM_B_ORANGE
        boldPaint.textSize = 16f
        boldPaint.textAlign = Paint.Align.LEFT
        canvas.drawText("☄️ BOWLING", 50f, cy, boldPaint)
        cy += 25f

        boldPaint.color = GRAY
        boldPaint.textSize = 14f
        canvas.drawText("Bowler", 60f, cy, boldPaint)
        
        boldPaint.textAlign = Paint.Align.RIGHT
        canvas.drawText("O", 750f, cy, boldPaint)
        canvas.drawText("M", 840f, cy, boldPaint)
        canvas.drawText("R", 920f, cy, boldPaint)
        canvas.drawText("W", 1000f, cy, boldPaint)
        canvas.drawText("ER", 1120f, cy, boldPaint)

        cy += 15f
        canvas.drawLine(50f, cy, width - 50f, cy, Paint().apply { color = 0xFF333333.toInt() })
        cy += 25f

        val bowlerIds = actualDeliveries.map { it.bowlerId }.distinct()
        if (bowlerIds.isEmpty()) {
            textPaint.color = LIGHT_GRAY
            textPaint.textSize = 15f
            textPaint.textAlign = Paint.Align.LEFT
            canvas.drawText("No bowling stats available.", 70f, cy, textPaint)
            cy += 35f
        } else {
            bowlerIds.forEach { bId ->
                val bowlerPlayer = playerMap[bId]
                val bowlerName = bowlerPlayer?.formattedName ?: "Bowler #$bId"
                val bowlerBalls = actualDeliveries.filter { it.bowlerId == bId }

                val fairBallsCount = bowlerBalls.count { !it.isWide && !it.isNoBall }
                val oversNumStr = "${fairBallsCount / 6}.${fairBallsCount % 6}"
                val runsConceded = bowlerBalls.sumOf { it.runsScored + (if (it.isWide || it.isNoBall) 1 else 0) }
                val wicketsCount = bowlerBalls.count { it.isWicket && it.wicketType != "Run Out" }
                val erStr = if (fairBallsCount > 0) String.format("%.2f", (runsConceded.toDouble() / (fairBallsCount / 6.0))) else "0.00"

                // Calculate Maidens
                val distinctOversBowledByThisBowler = bowlerBalls.map { it.overNumber }.distinct()
                val maidensCount = distinctOversBowledByThisBowler.count { overNum ->
                    val overBalls = bowlerBalls.filter { it.overNumber == overNum }
                    val fairDeliveriesInOver = overBalls.count { !it.isWide && !it.isNoBall }
                    val isSixBallOver = fairDeliveriesInOver >= 6
                    val overRunsConceded = overBalls.sumOf { it.runsScored + (if (it.isWide || it.isNoBall) 1 else 0) }
                    isSixBallOver && overRunsConceded == 0
                }

                boldPaint.color = PURE_WHITE
                boldPaint.textSize = 16f
                boldPaint.textAlign = Paint.Align.LEFT
                canvas.drawText(bowlerName, 60f, cy, boldPaint)

                boldPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText(oversNumStr, 750f, cy, boldPaint)
                
                textPaint.textSize = 15f
                textPaint.color = LIGHT_GRAY
                textPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText("$maidensCount", 840f, cy, textPaint)
                canvas.drawText("$runsConceded", 920f, cy, textPaint)
                
                boldPaint.color = WICKET_RED
                canvas.drawText("$wicketsCount", 1000f, cy, boldPaint)

                boldPaint.color = TEAM_B_ORANGE
                canvas.drawText(erStr, 1120f, cy, boldPaint)

                cy += 35f
                canvas.drawLine(50f, cy, width - 50f, cy, Paint().apply { color = 0xFF222222.toInt() })
                cy += 15f
            }
        }

        // Fall of wickets row
        val fowList = mutableListOf<String>()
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
                val fowOversIdx = (fairCount - 1) / 6
                val fowBallsIdx = (fairCount - 1) % 6 + 1
                fowList.add("$cumulativeRuns/$wicketCount at $fowOversIdx.$fowBallsIdx")
            }
        }

        if (fowList.isNotEmpty()) {
            cy += 10f
            textPaint.color = GRAY
            textPaint.textSize = 13f
            textPaint.textAlign = Paint.Align.LEFT
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            canvas.drawText("FALL OF WICKETS", 60f, cy, textPaint)
            
            cy += 20f
            textPaint.color = LIGHT_GRAY
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            canvas.drawText(fowList.joinToString("  |  "), 60f, cy, textPaint)
            cy += 25f
        }

        return cy
    }

    private fun getDismissalText(
        d: BallDeliveryEntity?,
        playerMap: Map<Long, PlayerEntity>
    ): String {
        if (d == null) return "not out"
        val type = d.wicketType ?: "Wicket"
        val bowlerName = playerMap[d.bowlerId]?.formattedName ?: "Bowler"
        val fielder = d.wicketFielderName

        return when (type) {
            "Bowled" -> "b $bowlerName"
            "Caught" -> if (!fielder.isNullOrBlank()) "c $fielder b $bowlerName" else "b $bowlerName"
            "LBW" -> "lbw b $bowlerName"
            "Stumped" -> if (!fielder.isNullOrBlank()) "st $fielder b $bowlerName" else "b $bowlerName"
            "Run Out" -> if (!fielder.isNullOrBlank()) "run out ($fielder)" else "run out"
            else -> "$type b $bowlerName"
        }
    }

    private fun drawManhattanOnCanvas(
        canvas: Canvas,
        width: Float,
        yStart: Float,
        teamA: List<com.example.ui.viewmodels.OverSummary>,
        teamB: List<com.example.ui.viewmodels.OverSummary>,
        colorA: Int,
        colorB: Int
    ): Float {
        var cy = yStart
        val borderPaint = Paint().apply {
            color = 0xFF1A1A1A.toInt()
            style = Paint.Style.FILL
        }
        val paintStroke = Paint().apply {
            color = 0xFF444444.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val barPaint = Paint().apply { style = Paint.Style.FILL }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PURE_WHITE
            textSize = 13f
        }

        // Draw background box
        val rect = RectF(50f, cy, width - 50f, cy + 260f)
        canvas.drawRoundRect(rect, 10f, 10f, borderPaint)
        canvas.drawRoundRect(rect, 10f, 10f, paintStroke)

        // Title
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.textSize = 16f
        canvas.drawText("📈 Manhattan Chart (Runs Per Over)", 75f, cy + 35f, textPaint)

        // Find maximum runs scored
        val maxRunsA = teamA.maxOfOrNull { it.runsScored } ?: 0
        val maxRunsB = teamB.maxOfOrNull { it.runsScored } ?: 0
        val maxRuns = maxOf(maxRunsA, maxRunsB, 10).toFloat()

        val maxOversA = teamA.maxOfOrNull { it.overNumber } ?: 0
        val maxOversB = teamB.maxOfOrNull { it.overNumber } ?: 0
        val maxOvers = maxOf(maxOversA, maxOversB, 5)

        val chartLeft = 110f
        val chartRight = width - 85f
        val chartWidth = chartRight - chartLeft
        val chartBottom = cy + 215f
        val chartTop = cy + 65f
        val chartHeight = chartBottom - chartTop

        // Y-axis grid
        paintStroke.color = 0xFF333333.toInt()
        textPaint.color = GRAY
        textPaint.textSize = 12f
        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        textPaint.textAlign = Paint.Align.RIGHT

        for (i in 0..4) {
            val ratio = i / 4f
            val yVal = chartBottom - (ratio * chartHeight)
            canvas.drawLine(chartLeft, yVal, chartRight, yVal, paintStroke)
            val scoreVal = (ratio * maxRuns).toInt().toString()
            canvas.drawText(scoreVal, chartLeft - 15f, yVal + 5f, textPaint)
        }

        // X-axis over bars
        val overWidth = chartWidth / maxOvers.toFloat()
        val barWidthRatio = overWidth * 0.35f

        for (over in 1..maxOvers) {
            val aData = teamA.find { it.overNumber == over }
            val bData = teamB.find { it.overNumber == over }

            val centerX = chartLeft + (over - 0.5f) * overWidth
            val aCenterX = centerX - barWidthRatio / 2f - 2f
            val bCenterX = centerX + barWidthRatio / 2f + 2f

            // Over labels below X axis
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 12f
            textPaint.color = LIGHT_GRAY
            canvas.drawText("O$over", centerX, chartBottom + 25f, textPaint)

            // Team A bar
            if (aData != null) {
                val aHeight = (aData.runsScored / maxRuns) * chartHeight
                barPaint.color = colorA
                canvas.drawRect(
                    aCenterX - barWidthRatio / 2f,
                    chartBottom - aHeight,
                    aCenterX + barWidthRatio / 2f,
                    chartBottom,
                    barPaint
                )
                // Wicket marker
                if (aData.wicketsFell > 0) {
                    barPaint.color = WICKET_RED
                    canvas.drawCircle(aCenterX, chartBottom - aHeight - 8f, 5f + (aData.wicketsFell - 1) * 2f, barPaint)
                }
            }

            // Team B bar
            if (bData != null) {
                val bHeight = (bData.runsScored / maxRuns) * chartHeight
                barPaint.color = colorB
                canvas.drawRect(
                    bCenterX - barWidthRatio / 2f,
                    chartBottom - bHeight,
                    bCenterX + barWidthRatio / 2f,
                    chartBottom,
                    barPaint
                )
                if (bData.wicketsFell > 0) {
                    barPaint.color = WICKET_RED
                    canvas.drawCircle(bCenterX, chartBottom - bHeight - 8f, 5f + (bData.wicketsFell - 1) * 2f, barPaint)
                }
            }
        }

        return cy + 270f
    }

    private fun drawPartnershipsOnCanvas(
        canvas: Canvas,
        width: Float,
        yStart: Float,
        p1: List<Partnership>,
        p2: List<Partnership>,
        team1Name: String,
        team2Name: String,
        color1: Int,
        color2: Int
    ): Float {
        var cy = yStart
        val borderPaint = Paint().apply {
            color = 0xFF1A1A1A.toInt()
            style = Paint.Style.FILL
        }
        val paintStroke = Paint().apply {
            color = 0xFF444444.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = PURE_WHITE
            textSize = 14f
        }

        val allPartnerships = p1 + p2
        val maxRuns = (allPartnerships.maxOfOrNull { it.totalRuns }?.toFloat() ?: 1.0f).coerceAtLeast(1.0f)

        // Title box
        val verticalBoxSize = 50f + (p1.size.coerceAtLeast(1) + p2.size.coerceAtLeast(1)) * 105f
        val rect = RectF(50f, cy, width - 50f, cy + verticalBoxSize)
        canvas.drawRoundRect(rect, 10f, 10f, borderPaint)
        canvas.drawRoundRect(rect, 10f, 10f, paintStroke)

        textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.textSize = 16f
        canvas.drawText("🤝 Partnership Breakdown & Balls Faced", 75f, cy + 35f, textPaint)

        cy += 55f

        fun drawInningsPart(partnerships: List<Partnership>, tName: String, tColor: Int) {
            textPaint.color = tColor
            textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textPaint.textSize = 14f
            canvas.drawText("$tName Partnerships", 70f, cy, textPaint)
            cy += 18f

            if (partnerships.isEmpty()) {
                textPaint.color = GRAY
                textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                canvas.drawText("No partnerships recorded.", 80f, cy, textPaint)
                cy += 25f
                return
            }

            partnerships.forEach { p ->
                val pTotalBalls = p.playerABalls + p.playerBBalls

                // Wicket Title
                textPaint.color = PURE_WHITE
                textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                textPaint.textSize = 13f
                canvas.drawText("Wkt ${p.wicketNumber}: ${p.playerAName} & ${p.playerBName}", 70f, cy, textPaint)

                // Total Runs & Balls right aligned
                textPaint.color = tColor
                textPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText("${p.totalRuns} runs ($pTotalBalls balls)", width - 70f, cy, textPaint)
                textPaint.textAlign = Paint.Align.LEFT

                cy += 10f

                // Draw horizontal stacked bar
                val barLeft = 70f
                val barRight = width - 70f
                val barWidth = barRight - barLeft
                val barHeight = 16f

                val runsA = p.playerARuns
                val runsB = p.playerBRuns
                val extras = p.totalRuns - runsA - runsB

                val fracA = runsA / maxRuns
                val fracB = runsB / maxRuns
                val fracExt = extras / maxRuns

                val widthA = fracA * barWidth
                val widthB = fracB * barWidth
                val widthExt = fracExt * barWidth

                val itemPaint = Paint().apply { style = Paint.Style.FILL }
                
                // Color A (Solid Accented team color)
                itemPaint.color = tColor
                canvas.drawRect(barLeft, cy, barLeft + widthA, cy + barHeight, itemPaint)

                // Color B (Lighter/More transparent team color)
                itemPaint.color = (tColor and 0x00FFFFFF) or 0x66000000 // 40% alpha
                canvas.drawRect(barLeft + widthA, cy, barLeft + widthA + widthB, cy + barHeight, itemPaint)

                // Extras (Dark Gray)
                if (widthExt > 0) {
                    itemPaint.color = 0xFF555555.toInt()
                    canvas.drawRect(barLeft + widthA + widthB, cy, barLeft + widthA + widthB + widthExt, cy + barHeight, itemPaint)
                }

                cy += barHeight + 8f

                // Under-bar individual player labels showing runs AND balls faced
                textPaint.color = LIGHT_GRAY
                textPaint.textSize = 12f
                textPaint.typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                
                val lastA = p.playerAName.split(" ").lastOrNull() ?: ""
                val lastB = p.playerBName.split(" ").lastOrNull() ?: ""
                canvas.drawText("$lastA: $runsA runs (${p.playerABalls}b)", 70f, cy, textPaint)

                textPaint.textAlign = Paint.Align.RIGHT
                canvas.drawText("$lastB: $runsB runs (${p.playerBBalls}b)", width - 70f, cy, textPaint)
                textPaint.textAlign = Paint.Align.LEFT

                cy += 30f
            }
        }

        drawInningsPart(p1, team1Name, color1)
        cy += 15f
        drawInningsPart(p2, team2Name, color2)

        return cy
    }

    fun calculateRequiredHeight(state: ScorecardScreenUiState.Success, width: Float): Float {
        var h = 320f // Base stats header padding

        // Awards Box
        if (state.awards != null) {
            h += 240f
        }

        // Innings 1 Calculation
        h += 70f // Header Band
        h += 25f // title
        h += 25f // columns
        val b1Count = getBattersCount(state.innings1Deliveries)
        h += b1Count * 65f
        h += 35f // Extras
        h += 25f // bowling title
        h += 25f // col
        val w1Count = state.innings1Deliveries.filterNot { it.overNumber == 0 && it.ballNumber == 0 }.map { it.bowlerId }.distinct().size
        h += w1Count * 50f
        h += 100f // Fall of wickets & paddings

        // Innings 2 Calculation
        h += 70f // Header Band
        h += 25f // title
        h += 25f // columns
        val b2Count = getBattersCount(state.innings2Deliveries)
        h += b2Count * 65f
        h += 35f // Extras
        h += 25f // bowling title
        h += 25f // col
        val w2Count = state.innings2Deliveries.filterNot { it.overNumber == 0 && it.ballNumber == 0 }.map { it.bowlerId }.distinct().size
        h += w2Count * 50f
        h += 100f // Fall of wickets & paddings

        // Charts
        h += 110f // Section text padding
        h += 270f // Manhattan
        
        val p1Size = state.innings1Partnerships.size
        val p2Size = state.innings2Partnerships.size
        h += 50f + (p1Size.coerceAtLeast(1) + p2Size.coerceAtLeast(1)) * 105f // Partnership table custom layout height
        h += 120f // margins safety
        
        return h
    }

    private fun getBattersCount(deliveries: List<BallDeliveryEntity>): Int {
        val battingIdsInOrder = mutableListOf<Long>()
        val dummy = deliveries.firstOrNull { it.overNumber == 0 && it.ballNumber == 0 }
        if (dummy != null) {
            battingIdsInOrder.add(dummy.strikerId)
            dummy.nonStrikerId?.let { battingIdsInOrder.add(it) }
        }
        deliveries.forEach { d ->
            if (d.overNumber != 0 || d.ballNumber != 0) {
                if (!battingIdsInOrder.contains(d.strikerId)) {
                    battingIdsInOrder.add(d.strikerId)
                }
                d.nonStrikerId?.let { ns ->
                    if (!battingIdsInOrder.contains(ns)) {
                        battingIdsInOrder.add(ns)
                    }
                }
            }
        }
        return battingIdsInOrder.size.coerceAtLeast(1)
    }

    @Throws(IOException::class)
    fun exportToPdf(context: Context, matchId: String, state: ScorecardScreenUiState.Success): Uri {
        val pdfDocument = PdfDocument()

        val pageWidth = 1200
        val pageHeight = calculateRequiredHeight(state, pageWidth.toFloat()).toInt()

        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
        val page = pdfDocument.startPage(pageInfo)

        drawProfessionalScorecard(page.canvas, pageWidth.toFloat(), state)

        pdfDocument.finishPage(page)

        val cacheDir = File(context.cacheDir, "shared_pdfs")
        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }
        val pdfFile = File(cacheDir, "KrikScor_${matchId}.pdf")
        val fos = FileOutputStream(pdfFile)
        pdfDocument.writeTo(fos)
        fos.flush()
        fos.close()
        pdfDocument.close()

        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            pdfFile
        )
    }

    @Throws(IOException::class)
    fun exportToHighResPng(context: Context, matchId: String, state: ScorecardScreenUiState.Success): Uri {
        val imgWidth = 1200
        val imgHeight = calculateRequiredHeight(state, imgWidth.toFloat()).toInt()

        val bitmap = Bitmap.createBitmap(imgWidth, imgHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        drawProfessionalScorecard(canvas, imgWidth.toFloat(), state)

        val cacheDir = File(context.cacheDir, "shared_images")
        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }
        val imageFile = File(cacheDir, "scorecard_${matchId}.png")
        val fos = FileOutputStream(imageFile)
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
        fos.flush()
        fos.close()

        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            imageFile
        )
    }
}
