package com.safarsaathi.rides

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.safarsaathi.rides.m01.LanguageStore
import com.safarsaathi.rides.m01.M01ViewModel
import androidx.lifecycle.ViewModelProvider
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class M01LaunchTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Before fun useEnglish() {
        rule.runOnUiThread {
            ViewModelProvider(rule.activity)[M01ViewModel::class.java].signOut()
            LanguageStore.save(rule.activity, "en")
            rule.activity.recreate()
        }
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText("Welcome to\nSafarSaathi").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test fun signedOutLaunchOpensPhoneEntry() {
        rule.onNodeWithText("Welcome to\nSafarSaathi").assertExists()
        rule.onNodeWithText("Continue").performClick()
        rule.onNodeWithText("Sign in with\nyour phone").assertExists()
        rule.onNodeWithContentDescription("10-digit Indian mobile number").assertExists()
    }

    @Test fun phoneEntryLimitsDigitsAndValidatesLength() {
        rule.onNodeWithText("Continue").performClick()
        val phoneField = rule.onNodeWithContentDescription("10-digit Indian mobile number")
        rule.onNodeWithText("+91", useUnmergedTree = true).assertExists()
        phoneField.performTextInput("987654321012")
        assertEquals("9876543210", phoneField.fetchSemanticsNode().config[SemanticsProperties.EditableText].text)
        phoneField.performTextReplacement("987654321")
        rule.onNodeWithText("Send code").performClick()
        rule.onNodeWithText("Enter a 10-digit Indian mobile number.").assertExists()
    }

    @Test fun protectedApplicationLinkRequiresSignIn() {
        rule.runOnUiThread {
            rule.activity.handleExternalIntent(Intent(Intent.ACTION_VIEW,
                Uri.parse("safarsaathi://app/driver-application/some-owner")))
        }
        rule.onNodeWithText("Sign in with\nyour phone").assertExists()
        rule.onNodeWithContentDescription("10-digit Indian mobile number").assertExists()
    }
}
