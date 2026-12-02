package com.safarsaathi.rides

import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.printToString
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.lifecycle.ViewModelProvider
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.safarsaathi.rides.m01.LanguageStore
import com.safarsaathi.rides.m01.M01ViewModel
import org.json.JSONObject
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.net.URL

@RunWith(AndroidJUnit4::class)
class M01PhoneEmulatorTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    @Before fun startSignedOutInEnglish() {
        rule.runOnUiThread {
            ViewModelProvider(rule.activity)[M01ViewModel::class.java].signOut()
            LanguageStore.save(rule.activity, "en")
            rule.activity.recreate()
        }
        rule.waitUntil(10_000) {
            rule.onAllNodesWithText("Welcome to\nSafarSaathi").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test fun phoneVerificationCreatesPassengerAndDriverDraft() {
        assumeTrue(BuildConfig.USE_FIREBASE_EMULATORS)
        val nationalNumber = "90000" + (System.currentTimeMillis() % 100000).toString().padStart(5, '0')
        val phone = "+91$nationalNumber"
        rule.onNodeWithText("Continue").performClick()
        rule.onNodeWithContentDescription("10-digit Indian mobile number").performTextInput(nationalNumber)
        rule.onNodeWithText("Send code").performClick()
        rule.waitUntil(30_000) {
            rule.onAllNodesWithText("Enter verification\ncode").fetchSemanticsNodes().isNotEmpty()
        }

        val sms = JSONObject(
            URL("http://${BuildConfig.FIREBASE_EMULATOR_HOST}:9099/emulator/v1/projects/demo-safarsaathi/verificationCodes")
                .readText()
        ).getJSONArray("verificationCodes")
        val code = (0 until sms.length()).map { sms.getJSONObject(it) }
            .last { it.getString("phoneNumber") == phone }.getString("code")
        rule.onNodeWithContentDescription("Verification code").performTextInput(code)
        rule.onNodeWithText("Verify").performClick()
        try {
            rule.waitUntil(30_000) {
                rule.onAllNodesWithText("What should we\ncall you?").fetchSemanticsNodes().isNotEmpty()
            }
        } catch (error: Throwable) {
            throw AssertionError("After OTP verification: ${rule.onRoot().printToString()}", error)
        }
        rule.onNodeWithContentDescription("Your name").performTextInput("Test Passenger")
        rule.onNodeWithText("Save name").performClick()
        rule.waitUntil(30_000) {
            rule.onAllNodesWithText("Nearby e-rickshaws").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithText("Check location access").performClick()
        rule.onNodeWithText("Location for pickup").assertExists()
        rule.onNodeWithText("Continue without location").performClick()
        rule.waitUntil(30_000) {
            rule.onAllNodesWithText("Nearby e-rickshaws").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithContentDescription("Apply for driver").performClick()
        rule.waitUntil(30_000) {
            rule.onAllNodesWithText("ROLE ACCESS").fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitUntil(30_000) {
            rule.onAllNodes(hasText("Apply for driver") and hasClickAction() and isEnabled())
                .fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNode(hasText("Apply for driver") and hasClickAction()).performClick()
        try {
            rule.waitUntil(30_000) {
                rule.onAllNodesWithText("Create driver profile").fetchSemanticsNodes().isNotEmpty() ||
                    rule.onAllNodesWithText("Continue to identity").fetchSemanticsNodes().isNotEmpty()
            }
        } catch (error: Throwable) {
            throw AssertionError("After opening driver application: ${rule.onRoot().printToString()}", error)
        }
        rule.onNodeWithText("Documents you’ll need").assertExists()
        rule.onNodeWithText("Have these ready before you start. You’ll upload them during the application.").assertExists()
        rule.onNodeWithText("Profile photo").assertExists()
        rule.onNodeWithText("Masked Aadhaar").assertExists()
        rule.onNodeWithText("Driving licence (front and back)").assertExists()
        rule.onNodeWithText("Vehicle registration certificate (RC)").assertExists()
        rule.onNodeWithText("If the vehicle is registered to someone else, you’ll also need the owner’s authorization.").assertExists()
        if (rule.onAllNodesWithText("Create driver profile").fetchSemanticsNodes().isNotEmpty()) {
            rule.onNodeWithText("Create driver profile").performClick()
        } else {
            rule.onNodeWithText("Continue to identity").performClick()
        }
        rule.waitUntil(30_000) {
            rule.onAllNodesWithText("Identity evidence").fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitUntil(30_000) {
            rule.onAllNodesWithText("Masked Aadhaar is required. No separate live selfie.")
                .fetchSemanticsNodes().isNotEmpty()
        }
        rule.waitUntil(30_000) {
            rule.onAllNodes(hasContentDescription("Profile photo: No file added. Upload") and isEnabled())
                .fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithContentDescription("Profile photo: No file added. Upload").assertIsEnabled()
        val uid = FirebaseAuth.getInstance(
            FirebaseApp.getApps(rule.activity).first { it.name == "m01-demo" }).currentUser!!.uid
        rule.runOnUiThread {
            rule.activity.handleExternalIntent(Intent(Intent.ACTION_VIEW,
                Uri.parse("safarsaathi://app/driver-application/$uid")))
        }
        rule.waitUntil(30_000) {
            rule.onAllNodesWithText("Continue to identity").fetchSemanticsNodes().isNotEmpty()
        }
        rule.runOnUiThread {
            ViewModelProvider(rule.activity)[M01ViewModel::class.java].restore()
        }
        rule.waitUntil(30_000) {
            rule.onAllNodesWithText("Continue to identity").fetchSemanticsNodes().isNotEmpty()
        }
        rule.runOnUiThread {
            rule.activity.handleExternalIntent(Intent(Intent.ACTION_VIEW,
                Uri.parse("safarsaathi://app/driver-application/another-account")))
        }
        rule.waitUntil(30_000) {
            rule.onAllNodesWithText("This link belongs to another account. Your current home is shown.")
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test fun signedOutLinkContinuesThroughVerificationToCurrentAccount() {
        assumeTrue(BuildConfig.USE_FIREBASE_EMULATORS)
        val nationalNumber = "90000" + (System.currentTimeMillis() % 100000).toString().padStart(5, '0')
        val phone = "+91$nationalNumber"
        rule.runOnUiThread {
            rule.activity.handleExternalIntent(Intent(Intent.ACTION_VIEW,
                Uri.parse("safarsaathi://app/driver-application/another-account")))
        }
        rule.onNodeWithContentDescription("10-digit Indian mobile number").performTextInput(nationalNumber)
        rule.onNodeWithText("Send code").performClick()
        rule.waitUntil(30_000) {
            rule.onAllNodesWithText("Enter verification\ncode").fetchSemanticsNodes().isNotEmpty()
        }
        val sms = JSONObject(
            URL("http://${BuildConfig.FIREBASE_EMULATOR_HOST}:9099/emulator/v1/projects/demo-safarsaathi/verificationCodes")
                .readText()
        ).getJSONArray("verificationCodes")
        val code = (0 until sms.length()).map { sms.getJSONObject(it) }
            .last { it.getString("phoneNumber") == phone }.getString("code")
        rule.onNodeWithContentDescription("Verification code").performTextInput(code)
        rule.onNodeWithText("Verify").performClick()
        rule.waitUntil(30_000) {
            rule.onAllNodesWithText("What should we\ncall you?").fetchSemanticsNodes().isNotEmpty()
        }
        rule.onNodeWithContentDescription("Your name").performTextInput("Link Passenger")
        rule.onNodeWithText("Save name").performClick()
        rule.waitUntil(30_000) {
            rule.onAllNodesWithText("This link belongs to another account. Your current home is shown.")
                .fetchSemanticsNodes().isNotEmpty()
        }
    }
}
