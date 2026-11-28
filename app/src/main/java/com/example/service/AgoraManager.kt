package com.example.service

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.TextureView
import com.example.BuildConfig
import com.example.data.model.BroadcastMode
import io.agora.rtc2.ChannelMediaOptions
import io.agora.rtc2.Constants
import io.agora.rtc2.IRtcEngineEventHandler
import io.agora.rtc2.RtcEngine
import io.agora.rtc2.RtcEngineConfig
import io.agora.rtc2.ScreenCaptureParameters
import io.agora.rtc2.video.VideoCanvas
import io.agora.rtc2.video.VideoEncoderConfiguration
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ConnectionStatus {
    IDLE,
    NOT_CONFIGURED,
    INITIALIZING,
    JOINING,
    CONNECTED,
    RECONNECTING,
    ERROR
}

enum class NetworkQuality {
    UNKNOWN,
    GOOD,
    FAIR,
    POOR
}

data class AgoraStreamState(
    val isInitialized: Boolean = false,
    val connectionStatus: ConnectionStatus = ConnectionStatus.IDLE,
    val channelName: String? = null,
    val localUid: Int = 0,
    val isBroadcaster: Boolean = false,
    val isAudioMuted: Boolean = false,
    val isVideoMuted: Boolean = false,
    val isScreenSharing: Boolean = false,
    val remoteUids: List<Int> = emptyList(),
    val activeRemoteUid: Int? = null,
    val remoteVideoAvailable: Boolean = false,
    val networkQuality: NetworkQuality = NetworkQuality.UNKNOWN,
    val errorMessage: String? = null
)

class AgoraManager {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var rtcEngine: RtcEngine? = null
    private var appContext: Context? = null
    private var initializedAppId: String? = null
    private var activeMode: BroadcastMode = BroadcastMode.CAMERA

    private val _streamState = MutableStateFlow(AgoraStreamState())
    val streamState: StateFlow<AgoraStreamState> = _streamState.asStateFlow()

    private val rtcEventHandler = object : IRtcEngineEventHandler() {
        override fun onJoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) {
            mainHandler.post {
                _streamState.update {
                    it.copy(
                        connectionStatus = ConnectionStatus.CONNECTED,
                        channelName = channel ?: it.channelName,
                        localUid = uid,
                        errorMessage = null
                    )
                }
            }
        }

        override fun onRejoinChannelSuccess(channel: String?, uid: Int, elapsed: Int) {
            mainHandler.post {
                _streamState.update {
                    it.copy(
                        connectionStatus = ConnectionStatus.CONNECTED,
                        errorMessage = null
                    )
                }
            }
        }

        override fun onConnectionStateChanged(state: Int, reason: Int) {
            mainHandler.post {
                val mapped = when (state) {
                    Constants.CONNECTION_STATE_CONNECTED -> ConnectionStatus.CONNECTED
                    Constants.CONNECTION_STATE_RECONNECTING -> ConnectionStatus.RECONNECTING
                    Constants.CONNECTION_STATE_CONNECTING -> ConnectionStatus.JOINING
                    Constants.CONNECTION_STATE_FAILED -> ConnectionStatus.ERROR
                    else -> _streamState.value.connectionStatus
                }
                _streamState.update { it.copy(connectionStatus = mapped) }
            }
        }

        override fun onUserJoined(uid: Int, elapsed: Int) {
            mainHandler.post {
                _streamState.update { current ->
                    val updatedList = (current.remoteUids + uid).distinct()
                    current.copy(
                        remoteUids = updatedList,
                        activeRemoteUid = current.activeRemoteUid ?: uid
                    )
                }
            }
        }

        override fun onFirstRemoteVideoDecoded(uid: Int, width: Int, height: Int, elapsed: Int) {
            mainHandler.post {
                _streamState.update { current ->
                    val updatedList = (current.remoteUids + uid).distinct()
                    current.copy(
                        remoteUids = updatedList,
                        activeRemoteUid = current.activeRemoteUid ?: uid,
                        remoteVideoAvailable = true
                    )
                }
            }
        }

        override fun onRemoteVideoStateChanged(uid: Int, state: Int, reason: Int, elapsed: Int) {
            mainHandler.post {
                when (state) {
                    Constants.REMOTE_VIDEO_STATE_STARTING,
                    Constants.REMOTE_VIDEO_STATE_DECODING -> {
                        _streamState.update { current ->
                            val updatedList = (current.remoteUids + uid).distinct()
                            current.copy(
                                remoteUids = updatedList,
                                activeRemoteUid = current.activeRemoteUid ?: uid,
                                remoteVideoAvailable = true
                            )
                        }
                    }
                    Constants.REMOTE_VIDEO_STATE_STOPPED -> {
                        _streamState.update { current ->
                            if (current.activeRemoteUid == uid) {
                                current.copy(remoteVideoAvailable = false)
                            } else current
                        }
                    }
                }
            }
        }

        override fun onUserOffline(uid: Int, reason: Int) {
            mainHandler.post {
                _streamState.update { current ->
                    val remaining = current.remoteUids.filterNot { it == uid }
                    val nextActive = if (current.activeRemoteUid == uid) remaining.firstOrNull() else current.activeRemoteUid
                    current.copy(
                        remoteUids = remaining,
                        activeRemoteUid = nextActive,
                        remoteVideoAvailable = nextActive != null && current.remoteVideoAvailable
                    )
                }
            }
        }

        override fun onNetworkQuality(uid: Int, txQuality: Int, rxQuality: Int) {
            if (uid != 0) return
            val qualityScore = maxOf(txQuality, rxQuality)
            val mapped = when (qualityScore) {
                Constants.QUALITY_EXCELLENT, Constants.QUALITY_GOOD -> NetworkQuality.GOOD
                Constants.QUALITY_POOR, Constants.QUALITY_BAD -> NetworkQuality.FAIR
                Constants.QUALITY_VBAD, Constants.QUALITY_DOWN -> NetworkQuality.POOR
                else -> NetworkQuality.UNKNOWN
            }
            mainHandler.post {
                _streamState.update { it.copy(networkQuality = mapped) }
            }
        }

        override fun onLocalVideoStateChanged(
            source: Constants.VideoSourceType?,
            state: Int,
            error: Int
        ) {
            mainHandler.post {
                if (source == Constants.VideoSourceType.VIDEO_SOURCE_SCREEN_PRIMARY) {
                    when (state) {
                        Constants.LOCAL_VIDEO_STREAM_STATE_CAPTURING,
                        Constants.LOCAL_VIDEO_STREAM_STATE_ENCODING -> {
                            _streamState.update {
                                it.copy(isScreenSharing = true, errorMessage = null)
                            }
                        }
                        Constants.LOCAL_VIDEO_STREAM_STATE_STOPPED -> {
                            _streamState.update {
                                it.copy(isScreenSharing = false)
                            }
                        }
                        Constants.LOCAL_VIDEO_STREAM_STATE_FAILED -> {
                            Log.w(TAG, "Local screen video failed error=$error")
                            _streamState.update {
                                it.copy(
                                    isScreenSharing = false,
                                    errorMessage = "Screen share stopped or permission declined (code $error)."
                                )
                            }
                        }
                    }
                } else if (state == Constants.LOCAL_VIDEO_STREAM_STATE_FAILED) {
                    Log.w(TAG, "Local camera video failed error=$error")
                    _streamState.update {
                        it.copy(errorMessage = "Camera video capture issue (code $error). Check camera permission.")
                    }
                }
            }
        }

        override fun onError(err: Int) {
            mainHandler.post {
                Log.w(TAG, "Agora RTC error code=$err")
                when (err) {
                    Constants.ERR_INVALID_APP_ID,
                    Constants.ERR_INVALID_TOKEN,
                    Constants.ERR_TOKEN_EXPIRED,
                    Constants.ERR_INVALID_CHANNEL_NAME,
                    Constants.ERR_NOT_INITIALIZED -> {
                        _streamState.update {
                            it.copy(
                                connectionStatus = ConnectionStatus.ERROR,
                                errorMessage = "Agora connection error (code $err). Verify AGORA_APP_ID is in Testing Mode or token is valid."
                            )
                        }
                    }
                    Constants.ERR_NO_PERMISSION -> {
                        _streamState.update {
                            it.copy(
                                errorMessage = "Microphone, camera, or screen share permission denied (code $err)."
                            )
                        }
                    }
                    else -> {
                        _streamState.update {
                            it.copy(
                                errorMessage = it.errorMessage ?: "Agora live stream warning (code $err)."
                            )
                        }
                    }
                }
            }
        }
    }

    fun initialize(context: Context, appId: String = BuildConfig.AGORA_APP_ID): Boolean {
        val cleanAppId = appId.trim()
        if (!isValidAppId(cleanAppId)) {
            _streamState.update {
                it.copy(
                    isInitialized = false,
                    connectionStatus = ConnectionStatus.NOT_CONFIGURED,
                    errorMessage = "Add AGORA_APP_ID in AI Studio Secrets to enable real-time live streaming."
                )
            }
            return false
        }

        if (rtcEngine != null && initializedAppId == cleanAppId) {
            return true
        }

        destroyEngineOnly()

        val ctx = context.applicationContext
        appContext = ctx
        _streamState.update { it.copy(connectionStatus = ConnectionStatus.INITIALIZING, errorMessage = null) }

        return runCatching {
            val config = RtcEngineConfig().apply {
                mContext = ctx
                mAppId = cleanAppId
                mEventHandler = rtcEventHandler
                mChannelProfile = Constants.CHANNEL_PROFILE_LIVE_BROADCASTING
            }
            val engine = RtcEngine.create(config)
            engine.enableVideo()
            engine.enableAudio()
            engine.setVideoEncoderConfiguration(
                VideoEncoderConfiguration(
                    VideoEncoderConfiguration.VD_1280x720,
                    VideoEncoderConfiguration.FRAME_RATE.FRAME_RATE_FPS_24,
                    VideoEncoderConfiguration.STANDARD_BITRATE,
                    VideoEncoderConfiguration.ORIENTATION_MODE.ORIENTATION_MODE_ADAPTIVE
                )
            )
            rtcEngine = engine
            initializedAppId = cleanAppId
            _streamState.update {
                it.copy(
                    isInitialized = true,
                    connectionStatus = ConnectionStatus.IDLE,
                    errorMessage = null
                )
            }
            true
        }.getOrElse { err ->
            Log.e(TAG, "Failed to initialize Agora RtcEngine", err)
            _streamState.update {
                it.copy(
                    isInitialized = false,
                    connectionStatus = ConnectionStatus.ERROR,
                    errorMessage = err.localizedMessage ?: "Failed to initialize Agora SDK"
                )
            }
            false
        }
    }

    fun joinChannel(
        context: Context,
        channelName: String,
        isBroadcaster: Boolean,
        mode: BroadcastMode = BroadcastMode.CAMERA,
        micEnabled: Boolean = true,
        cameraEnabled: Boolean = true,
        token: String? = null,
        uid: Int = 0
    ) {
        if (channelName.isBlank()) return
        val current = _streamState.value
        if (current.channelName == channelName &&
            current.isBroadcaster == isBroadcaster &&
            activeMode == mode &&
            rtcEngine != null &&
            (current.connectionStatus == ConnectionStatus.CONNECTED || current.connectionStatus == ConnectionStatus.JOINING)
        ) {
            return
        }

        if (!initialize(context)) return

        val engine = rtcEngine ?: return
        if (current.channelName != null) {
            runCatching {
                if (current.isScreenSharing) engine.stopScreenCapture()
                engine.stopPreview()
                engine.leaveChannel()
            }
        }

        activeMode = mode
        val isScreenMode = isBroadcaster && (mode == BroadcastMode.SCREEN || mode == BroadcastMode.SCREEN_FACECAM)

        _streamState.update {
            it.copy(
                connectionStatus = ConnectionStatus.JOINING,
                channelName = channelName,
                isBroadcaster = isBroadcaster,
                isAudioMuted = !micEnabled,
                isVideoMuted = !cameraEnabled,
                isScreenSharing = false,
                remoteUids = emptyList(),
                activeRemoteUid = null,
                remoteVideoAvailable = false,
                errorMessage = null
            )
        }

        runCatching {
            val options = ChannelMediaOptions().apply {
                if (isBroadcaster) {
                    clientRoleType = Constants.CLIENT_ROLE_BROADCASTER
                    publishMicrophoneTrack = micEnabled
                    autoSubscribeAudio = false
                    autoSubscribeVideo = false
                    if (isScreenMode) {
                        publishCameraTrack = false
                        publishScreenCaptureVideo = true
                        publishScreenCaptureAudio = true
                    } else {
                        publishCameraTrack = cameraEnabled
                        publishScreenCaptureVideo = false
                        publishScreenCaptureAudio = false
                    }
                } else {
                    clientRoleType = Constants.CLIENT_ROLE_AUDIENCE
                    autoSubscribeAudio = true
                    autoSubscribeVideo = true
                    publishMicrophoneTrack = false
                    publishCameraTrack = false
                    publishScreenCaptureVideo = false
                    publishScreenCaptureAudio = false
                }
            }

            if (isBroadcaster) {
                if (isScreenMode) {
                    startInternalScreenCapture(context.applicationContext, engine)
                } else {
                    engine.enableLocalVideo(cameraEnabled)
                    engine.muteLocalVideoStream(!cameraEnabled)
                }
                engine.muteLocalAudioStream(!micEnabled)
            }

            val resultCode = engine.joinChannel(token?.takeIf { it.isNotBlank() }, channelName, uid, options)
            if (resultCode != 0) {
                throw IllegalStateException("Agora joinChannel returned error code $resultCode")
            }
        }.onFailure { err ->
            Log.e(TAG, "Failed to join Agora channel $channelName", err)
            _streamState.update {
                it.copy(
                    connectionStatus = ConnectionStatus.ERROR,
                    errorMessage = err.localizedMessage ?: "Failed to join channel"
                )
            }
        }
    }

    private fun startInternalScreenCapture(ctx: Context, engine: RtcEngine) {
        val dm = ctx.resources.displayMetrics
        val maxDim = 1280
        val scale = if (maxOf(dm.widthPixels, dm.heightPixels) > maxDim) {
            maxDim.toFloat() / maxOf(dm.widthPixels, dm.heightPixels).toFloat()
        } else 1f
        val targetWidth = ((dm.widthPixels * scale).toInt().coerceAtLeast(360) / 2) * 2
        val targetHeight = ((dm.heightPixels * scale).toInt().coerceAtLeast(360) / 2) * 2

        val params = ScreenCaptureParameters().apply {
            captureVideo = true
            captureAudio = true
            videoCaptureParameters.width = targetWidth
            videoCaptureParameters.height = targetHeight
            videoCaptureParameters.framerate = 15
            videoCaptureParameters.bitrate = 1500
            audioCaptureParameters.captureSignalVolume = 100
        }
        val res = engine.startScreenCapture(params)
        if (res == 0) {
            _streamState.update { it.copy(isScreenSharing = true, errorMessage = null) }
        } else {
            Log.w(TAG, "startScreenCapture returned code $res")
            _streamState.update {
                it.copy(
                    isScreenSharing = false,
                    errorMessage = "Screen share permission declined or unavailable (code $res)."
                )
            }
        }
    }

    fun startScreenShare(context: Context) {
        val engine = rtcEngine ?: return
        if (!_streamState.value.isBroadcaster) return
        val ctx = context.applicationContext
        runCatching {
            startInternalScreenCapture(ctx, engine)
            engine.updateChannelMediaOptions(
                ChannelMediaOptions().apply {
                    clientRoleType = Constants.CLIENT_ROLE_BROADCASTER
                    publishScreenCaptureVideo = true
                    publishScreenCaptureAudio = true
                    publishCameraTrack = false
                    publishMicrophoneTrack = !_streamState.value.isAudioMuted
                }
            )
        }
    }

    fun stopScreenShare() {
        val engine = rtcEngine ?: return
        if (!_streamState.value.isBroadcaster) return
        runCatching {
            engine.stopScreenCapture()
            engine.updateChannelMediaOptions(
                ChannelMediaOptions().apply {
                    clientRoleType = Constants.CLIENT_ROLE_BROADCASTER
                    publishScreenCaptureVideo = false
                    publishScreenCaptureAudio = false
                    publishMicrophoneTrack = !_streamState.value.isAudioMuted
                }
            )
            _streamState.update { it.copy(isScreenSharing = false) }
        }
    }

    fun setMicEnabled(enabled: Boolean) {
        _streamState.update { it.copy(isAudioMuted = !enabled) }
        val engine = rtcEngine ?: return
        if (!_streamState.value.isBroadcaster) return
        runCatching {
            engine.muteLocalAudioStream(!enabled)
            engine.updateChannelMediaOptions(
                ChannelMediaOptions().apply {
                    clientRoleType = Constants.CLIENT_ROLE_BROADCASTER
                    publishMicrophoneTrack = enabled
                }
            )
        }
    }

    fun setCameraEnabled(enabled: Boolean) {
        _streamState.update { it.copy(isVideoMuted = !enabled) }
        val engine = rtcEngine ?: return
        if (!_streamState.value.isBroadcaster) return
        if (activeMode == BroadcastMode.SCREEN || activeMode == BroadcastMode.SCREEN_FACECAM) return
        runCatching {
            engine.enableLocalVideo(enabled)
            engine.muteLocalVideoStream(!enabled)
            engine.updateChannelMediaOptions(
                ChannelMediaOptions().apply {
                    clientRoleType = Constants.CLIENT_ROLE_BROADCASTER
                    publishCameraTrack = enabled
                }
            )
            if (enabled) engine.startPreview() else engine.stopPreview()
        }
    }

    fun switchCamera() {
        val engine = rtcEngine ?: return
        if (!_streamState.value.isBroadcaster) return
        if (activeMode == BroadcastMode.SCREEN || activeMode == BroadcastMode.SCREEN_FACECAM) return
        runCatching {
            engine.switchCamera()
        }
    }

    fun selectRemoteUid(uid: Int) {
        _streamState.update { current ->
            if (uid in current.remoteUids) current.copy(activeRemoteUid = uid) else current
        }
    }

    fun setupLocalVideo(view: TextureView, renderMode: Int = VideoCanvas.RENDER_MODE_HIDDEN) {
        val engine = rtcEngine ?: return
        runCatching {
            engine.setupLocalVideo(VideoCanvas(view, renderMode, 0))
            engine.startPreview()
        }
    }

    fun clearLocalVideo() {
        val engine = rtcEngine ?: return
        runCatching {
            engine.stopPreview()
            engine.setupLocalVideo(VideoCanvas(null, VideoCanvas.RENDER_MODE_HIDDEN, 0))
        }
    }

    fun setupRemoteVideo(view: TextureView, uid: Int, renderMode: Int = VideoCanvas.RENDER_MODE_FIT) {
        val engine = rtcEngine ?: return
        runCatching {
            engine.setupRemoteVideo(VideoCanvas(view, renderMode, uid))
        }
    }

    fun clearRemoteVideo(uid: Int) {
        val engine = rtcEngine ?: return
        runCatching {
            engine.setupRemoteVideo(VideoCanvas(null, VideoCanvas.RENDER_MODE_FIT, uid))
        }
    }

    fun leaveChannel() {
        val engine = rtcEngine ?: return
        runCatching {
            engine.stopPreview()
            if (_streamState.value.isScreenSharing) {
                engine.stopScreenCapture()
            }
            engine.leaveChannel()
        }
        _streamState.update {
            it.copy(
                connectionStatus = ConnectionStatus.IDLE,
                channelName = null,
                localUid = 0,
                isScreenSharing = false,
                remoteUids = emptyList(),
                activeRemoteUid = null,
                remoteVideoAvailable = false
            )
        }
    }

    private fun destroyEngineOnly() {
        val engine = rtcEngine
        rtcEngine = null
        initializedAppId = null
        if (engine != null) {
            runCatching {
                engine.stopPreview()
                if (_streamState.value.isScreenSharing) {
                    engine.stopScreenCapture()
                }
                engine.leaveChannel()
                RtcEngine.destroy()
            }
        }
    }

    fun destroy() {
        destroyEngineOnly()
        appContext?.let { ctx ->
            runCatching { ScreenBroadcastService.stop(ctx) }
        }
        appContext = null
        _streamState.value = AgoraStreamState()
    }

    companion object {
        private const val TAG = "AgoraManager"

        fun isValidAppId(appId: String): Boolean {
            val clean = appId.trim()
            return clean.isNotEmpty() && clean != "MY_AGORA_APP_ID"
        }

        fun isConfigured(): Boolean = isValidAppId(BuildConfig.AGORA_APP_ID)
    }
}
