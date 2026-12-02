package com.safarsaathi.rides.m01

import android.app.Application
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig

/** Holds audio outside the Compose screen so fare confirmation does not leave the channel. */
internal class M06CallController(private val application: Application) {
    private val main = Handler(Looper.getMainLooper())
    private var engine: RtcEngine? = null
    private var onState: ((String) -> Unit)? = null

    fun prepare(): Boolean = try {
        val intent = Intent(application, M06CallService::class.java)
        if (Build.VERSION.SDK_INT >= 26) application.startForegroundService(intent)
        else application.startService(intent)
        true
    } catch (_: Exception) {
        false
    }

    fun join(credentials: CallCredentials, onState: (String) -> Unit) {
        disposeEngine()
        this.onState = onState
        try {
            val handler = object : IRtcEngineEventHandler() {
                override fun onJoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) {
                    main.post { this@M06CallController.onState?.invoke("ringing") }
                }

                override fun onUserJoined(uid: Int, elapsed: Int) {
                    main.post { this@M06CallController.onState?.invoke("connected") }
                }

                override fun onUserOffline(uid: Int, reason: Int) {
                    main.post { this@M06CallController.onState?.invoke("disconnected") }
                }

                override fun onError(err: Int) {
                    main.post { this@M06CallController.onState?.invoke("failed") }
                }
            }
            val config = RtcEngineConfig().apply {
                mContext = application.applicationContext
                mAppId = credentials.appId
                mEventHandler = handler
            }
            val rtc = RtcEngine.create(config)
            engine = rtc
            rtc.enableAudio()
            val options = ChannelMediaOptions().apply {
                clientRoleType = Constants.CLIENT_ROLE_BROADCASTER
                channelProfile = Constants.CHANNEL_PROFILE_COMMUNICATION
                publishMicrophoneTrack = true
                autoSubscribeAudio = true
            }
            val result = rtc.joinChannel(credentials.token, credentials.channel, credentials.rtcUid, options)
            if (result < 0) {
                leave()
                onState("failed")
            }
        } catch (_: Exception) {
            leave()
            onState("failed")
        }
    }

    fun mute(muted: Boolean) { engine?.muteLocalAudioStream(muted) }

    fun renew(token: String) { engine?.renewToken(token) }

    fun leave() {
        disposeEngine()
        application.stopService(Intent(application, M06CallService::class.java))
    }

    private fun disposeEngine() {
        engine?.leaveChannel()
        if (engine != null) RtcEngine.destroy()
        engine = null
        onState = null
    }
}
