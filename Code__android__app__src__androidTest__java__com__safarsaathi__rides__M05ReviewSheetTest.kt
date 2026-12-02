package com.safarsaathi.rides

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.ViewModelProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.safarsaathi.rides.m01.M01UiState
import com.safarsaathi.rides.m01.M01ViewModel
import com.safarsaathi.rides.m01.M05UiState
import com.safarsaathi.rides.m01.NearbyDriver
import com.safarsaathi.rides.m01.PassengerM05Review
import com.safarsaathi.rides.m01.RidePoint
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class M05ReviewSheetTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Test fun reviewSheetEndsJustBelowRequestButton() {
        val pickup = RidePoint(26.1445, 91.7362)
        val destination = RidePoint(26.151, 91.741)
        val driver = NearbyDriver("driver-1", "Rahul", "AS01AB1234", pickup, 1.0)
        val state = M01UiState(ride = M05UiState(
            pickup = pickup, destination = destination, selectedDriver = driver))
        rule.runOnUiThread {
            val model = ViewModelProvider(rule.activity)[M01ViewModel::class.java]
            rule.activity.setContent {
                Column(Modifier.fillMaxSize()) { PassengerM05Review(state, model) }
            }
        }

        val sheetBottom = rule.onNodeWithTag("review_request_sheet")
            .fetchSemanticsNode().boundsInRoot.bottom
        val buttonBottom = rule.onNodeWithText(rule.activity.getString(R.string.m05_request_ride))
            .fetchSemanticsNode().boundsInRoot.bottom
        val maximumBottomSpacingPx = rule.activity.resources.displayMetrics.density * 96
        assertTrue("Review sheet should end near the request button",
            sheetBottom - buttonBottom in 0f..maximumBottomSpacingPx)
    }
}
