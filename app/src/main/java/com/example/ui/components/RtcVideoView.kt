package com.example.ui.components

import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.viewinterop.AndroidView
import com.example.service.AgoraManager
import io.agora.rtc2.video.VideoCanvas

@Composable
fun RtcVideoView(
    agoraManager: AgoraManager,
    uid: Int,
    isLocal: Boolean,
    modifier: Modifier = Modifier,
    renderMode: Int = if (isLocal) VideoCanvas.RENDER_MODE_HIDDEN else VideoCanvas.RENDER_MODE_FIT,
    contentDesc: String = if (isLocal) "Local live broadcast camera preview" else "Remote live stream video"
) {
    val bindKey = if (isLocal) "local_$renderMode" else "remote_${uid}_$renderMode"

    DisposableEffect(agoraManager, uid, isLocal) {
        onDispose {
            if (isLocal) {
                agoraManager.clearLocalVideo()
            } else {
                agoraManager.clearRemoteVideo(uid)
            }
        }
    }

    AndroidView(
        modifier = modifier.semantics { contentDescription = contentDesc },
        factory = { context ->
            TextureView(context).apply {
                tag = bindKey
                if (isLocal) {
                    agoraManager.setupLocalVideo(this, renderMode)
                } else {
                    agoraManager.setupRemoteVideo(this, uid, renderMode)
                }
            }
        },
        update = { textureView ->
            if (textureView.tag != bindKey) {
                textureView.tag = bindKey
                if (isLocal) {
                    agoraManager.setupLocalVideo(textureView, renderMode)
                } else {
                    agoraManager.setupRemoteVideo(textureView, uid, renderMode)
                }
            }
        }
    )
}
