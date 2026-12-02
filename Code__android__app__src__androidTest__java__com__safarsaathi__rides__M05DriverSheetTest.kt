package com.safarsaathi.rides

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.safarsaathi.rides.m01.M01UiState
import com.safarsaathi.rides.m01.M01ViewModel
import com.safarsaathi.rides.m01.M05UiState
import com.safarsaathi.rides.m01.NearbyDriver
import com.safarsaathi.rides.m01.PassengerM05Drivers
import com.safarsaathi.rides.m01.RidePoint
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class M05DriverSheetTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun tenDriversExpandOnScrollAndCollapseToMap() {
        val pickup = RidePoint(26.1445, 91.7362)
        val drivers = (1..10).map { number ->
            NearbyDriver("driver-$number", "Driver $number", "AS01AB$number", pickup,
                number.toDouble())
        }
        val state = M01UiState(ride = M05UiState(pickup = pickup, drivers = drivers))
        rule.runOnUiThread {
            val model = ViewModelProvider(rule.activity)[M01ViewModel::class.java]
            rule.activity.setContent {
                Column(Modifier.fillMaxSize()) { PassengerM05Drivers(state, model) }
            }
        }

        rule.onNodeWithContentDescription("Expand driver list").assertExists()
        val collapsedTop = rule.onNodeWithContentDescription("Expand driver list")
            .fetchSemanticsNode().boundsInRoot.top
        rule.onRoot().performTouchInput {
            swipeUp(startY = height * 0.90f, endY = height * 0.55f)
        }
        rule.onNodeWithContentDescription("Show more map").assertExists()
        val expandedTop = rule.onNodeWithContentDescription("Show more map")
            .fetchSemanticsNode().boundsInRoot.top
        assertTrue("Expanding should give the driver list more height", expandedTop < collapsedTop)
        rule.onNodeWithText("Driver 10").performScrollTo().assertIsDisplayed()
        rule.onNodeWithContentDescription("Show more map").performScrollTo()
        rule.onRoot().performTouchInput {
            swipeDown(startY = height * 0.55f, endY = height * 0.90f)
        }
        rule.onNodeWithContentDescription("Expand driver list").assertExists()
        rule.onNodeWithContentDescription("Expand driver list").performClick()
        rule.onNodeWithContentDescription("Show more map").assertExists()
    }
}
