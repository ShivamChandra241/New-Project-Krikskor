package com.example

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.KrikSkorDatabase
import com.example.data.repository.KrikSkorRepository
import com.example.ui.screens.LiveScoreScreen
import com.example.ui.theme.KrikSkorTheme
import com.example.ui.viewmodels.LiveScoreViewModel
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class LiveScoreScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun live_score_screenshot() {
    val database = KrikSkorDatabase.getDatabase(ApplicationProvider.getApplicationContext())
    val repository = KrikSkorRepository(
        playerDao = database.playerDao(),
        matchDao = database.matchDao(),
        ballDeliveryDao = database.ballDeliveryDao(),
        analyticsDao = database.analyticsDao()
    )
    val viewModel = LiveScoreViewModel(repository, "test_match")

    composeTestRule.setContent { KrikSkorTheme { LiveScoreScreen(viewModel) } }

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/live_score.png")
  }

  @Test
  fun live_score_viewer_mode_screenshot() {
    val database = KrikSkorDatabase.getDatabase(ApplicationProvider.getApplicationContext())
    val repository = KrikSkorRepository(
        playerDao = database.playerDao(),
        matchDao = database.matchDao(),
        ballDeliveryDao = database.ballDeliveryDao(),
        analyticsDao = database.analyticsDao()
    )
    val viewModel = LiveScoreViewModel(repository, "test_match", isViewer = true)

    composeTestRule.setContent { KrikSkorTheme { LiveScoreScreen(viewModel) } }

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/live_score_viewer.png")
  }
}
