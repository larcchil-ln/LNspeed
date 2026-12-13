package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.network.ConnectionType
import com.example.network.TrafficMonitor
import com.example.network.TrafficStatsReader
import com.example.service.SpeedNotificationHelper
import com.example.utils.IndicatorColorOption
import com.example.utils.SpeedFormatter
import com.example.utils.SpeedUnitPreference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `app name matches LNSpeed`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("LNSpeed", context.getString(R.string.app_name))
  }

  @Test
  fun `traffic monitor combines download and upload and clamps resets`() {
    var rx = 1_000_000L
    var tx = 200_000L
    var timeMs = 1_000L

    val fakeReader =
      object : TrafficStatsReader {
        override fun totalRxBytes(): Long = rx

        override fun totalTxBytes(): Long = tx

        override fun elapsedRealtimeMs(): Long = timeMs
      }

    val monitor = TrafficMonitor(reader = fakeReader)
    // First sample sets baseline
    val baseline = monitor.sample()
    assertEquals(0L to 0L, baseline)

    // Advance 1 second: +1.20 MB/s rx, +0.22 MB/s tx => +1.42 MB/s total
    timeMs = 2_000L
    rx += 1_258_291L // ~1.20 MiB
    tx += 230_686L // ~0.22 MiB
    val delta = monitor.sample()
    assertEquals(1_258_291L to 230_686L, delta)

    val state = monitor.state.value
    assertTrue(state.totalBytesPerSec > 1_400_000.0)
    assertEquals("1.42 MB/s", SpeedFormatter.formatSpeed(state.totalBytesPerSec, SpeedUnitPreference.AUTO).fullText)

    // Simulate counter reset (negative delta) -> must never be negative
    timeMs = 3_000L
    rx = 500L
    tx = 100L
    val resetDelta = monitor.sample()
    assertEquals(0L to 0L, resetDelta)
    assertEquals(0.0, monitor.state.value.totalBytesPerSec, 0.001)
  }

  @Test
  fun `notification builder includes collapsed and expanded views`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val helper = SpeedNotificationHelper(context)
    helper.ensureChannel()
    val notification =
      helper.buildNotification(
        downloadBytesPerSec = 1_258_291.0,
        uploadBytesPerSec = 230_686.0,
        totalBytesPerSec = 1_488_977.0,
        connectionType = ConnectionType.WIFI,
        unitPref = SpeedUnitPreference.AUTO,
        indicatorColorInt = IndicatorColorOption.SYSTEM_AUTO.colorInt,
      )
    assertNotNull(notification.contentView)
    assertNotNull(notification.bigContentView)
  }

  @Test
  fun `navigation switches cleanly across all four tabs`() {
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("monitoring_switch").assertIsDisplayed()
    composeTestRule.onNodeWithTag("dashboard_speedtest_button").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_speedtest").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("speedtest_start_button").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_statistics").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("stats_period_weekly").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("switch_status_bar").assertIsDisplayed()
  }
}
