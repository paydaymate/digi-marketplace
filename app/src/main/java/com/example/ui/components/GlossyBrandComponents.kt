package com.example.ui.components

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.media.MediaPlayer
import android.net.Uri
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.VideoView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.media.MAX_PREVIEW_DURATION_MS
import com.example.model.AssetCategory
import com.example.ui.theme.AmberBright
import com.example.ui.theme.AmberGoldGloss
import com.example.ui.theme.CobaltBright
import com.example.ui.theme.CobaltGloss
import com.example.ui.theme.CoralBright
import com.example.ui.theme.CoralRedGloss
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldGloss
import com.example.ui.theme.IndigoAppGloss
import com.example.ui.theme.IrisPurpleGloss
import com.example.ui.theme.TealCyanGloss
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

fun AssetCategory.glossyColors(): Pair<Color, Color> = when (this) {
    AssetCategory.MUSIC -> CobaltGloss to CobaltBright
    AssetCategory.DOCUMENT -> TealCyanGloss to Color(0xFF2DD4BF)
    AssetCategory.IMAGE -> IrisPurpleGloss to Color(0xFFA78BFA)
    AssetCategory.VIDEO -> CoralRedGloss to CoralBright
    AssetCategory.GAME_2D -> AmberGoldGloss to AmberBright
    AssetCategory.GAME_3D -> IndigoAppGloss to Color(0xFF818CF8)
    AssetCategory.AI_PROMPT -> EmeraldGloss to EmeraldBright
}

fun AssetCategory.glossyIcon(): ImageVector = when (this) {
    AssetCategory.MUSIC -> Icons.Filled.MusicNote
    AssetCategory.DOCUMENT -> Icons.Filled.Description
    AssetCategory.IMAGE -> Icons.Filled.Image
    AssetCategory.VIDEO -> Icons.Filled.PlayCircle
    AssetCategory.GAME_2D -> Icons.Filled.SportsEsports
    AssetCategory.GAME_3D -> Icons.Filled.ViewInAr
    AssetCategory.AI_PROMPT -> Icons.Filled.AutoAwesome
}

/**
 * Glossy Google-style squircle category icon badge with specular glass top sheen.
 */
@Composable
fun GlossyCategoryIcon(
    category: AssetCategory,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val (primary, bright) = category.glossyColors()
    val corner = RoundedCornerShape(size * 0.30f)
    Box(
        modifier = modifier
            .size(size)
            .shadow(elevation = 6.dp, shape = corner, ambientColor = primary, spotColor = primary)
            .clip(corner)
            .background(
                Brush.linearGradient(
                    colors = listOf(bright, primary),
                    start = Offset(0f, 0f),
                    end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
                )
            )
            .drawBehind {
                // Glossy top specular glass sheen
                drawOval(
                    brush = Brush.verticalGradient(
                        colors = listOf(Color.White.copy(alpha = 0.45f), Color.Transparent)
                    ),
                    topLeft = Offset(this.size.width * 0.1f, -this.size.height * 0.25f),
                    size = androidx.compose.ui.geometry.Size(this.size.width * 0.8f, this.size.height * 0.65f)
                )
            }
            .border(1.dp, Color.White.copy(alpha = 0.35f), corner),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = category.glossyIcon(),
            contentDescription = category.displayName,
            tint = Color.White,
            modifier = Modifier.size(size * 0.54f)
        )
    }
}

/**
 * Glossy brand lockup featuring the open-hands green glossy dollar sign logo.
 */
@Composable
fun DigiBrandHeader(
    subtitle: String? = null,
    logoSize: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            modifier = Modifier.size(logoSize),
            shape = RoundedCornerShape(14.dp),
            color = Color.White,
            shadowElevation = 6.dp,
            border = BorderStroke(1.5.dp, EmeraldBright.copy(alpha = 0.45f))
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_digi_logo_1796684177477),
                contentDescription = "Digi Marketplace glossy logo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Digi Marketplace",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Icon(
                    imageVector = Icons.Filled.Verified,
                    contentDescription = "Verified marketplace",
                    tint = EmeraldGloss,
                    modifier = Modifier.size(18.dp)
                )
            }
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Interactive 30-second audio preview player with animated bars and hard 30-second gate.
 */
@Composable
fun ThirtySecondAudioPlayer(
    audioFilePath: String,
    trackTitle: String,
    modifier: Modifier = Modifier
) {
    var isPlaying by remember(audioFilePath) { mutableStateOf(false) }
    var positionMs by remember(audioFilePath) { mutableLongStateOf(0L) }
    var reachedLimit by remember(audioFilePath) { mutableStateOf(false) }
    var playbackError by remember(audioFilePath) { mutableStateOf<String?>(null) }

    val mediaPlayer = remember(audioFilePath) { MediaPlayer() }

    DisposableEffect(audioFilePath) {
        try {
            val file = File(audioFilePath)
            if (file.exists()) {
                mediaPlayer.setDataSource(file.absolutePath)
                mediaPlayer.prepare()
                mediaPlayer.setOnCompletionListener {
                    isPlaying = false
                    reachedLimit = true
                }
            } else {
                playbackError = "Audio preview file not found locally."
            }
        } catch (e: Exception) {
            playbackError = e.localizedMessage ?: "Audio preview unavailable."
        }
        onDispose {
            try {
                if (mediaPlayer.isPlaying) mediaPlayer.stop()
                mediaPlayer.release()
            } catch (_: Exception) {}
        }
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            val current = try { mediaPlayer.currentPosition.toLong() } catch (_: Exception) { 0L }
            positionMs = current.coerceAtMost(MAX_PREVIEW_DURATION_MS)
            if (current >= MAX_PREVIEW_DURATION_MS) {
                try {
                    mediaPlayer.pause()
                    mediaPlayer.seekTo(0)
                } catch (_: Exception) {}
                isPlaying = false
                reachedLimit = true
                break
            }
            delay(150L)
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "eq")
    val eqPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650, easing = LinearEasing), RepeatMode.Reverse),
        label = "eqPhase"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        border = BorderStroke(1.dp, CobaltGloss.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                IconButton(
                    onClick = {
                        if (playbackError != null) return@IconButton
                        try {
                            if (isPlaying) {
                                mediaPlayer.pause()
                                isPlaying = false
                            } else {
                                if (reachedLimit) {
                                    mediaPlayer.seekTo(0)
                                    reachedLimit = false
                                }
                                mediaPlayer.start()
                                isPlaying = true
                            }
                        } catch (e: Exception) {
                            playbackError = e.localizedMessage
                        }
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(CobaltBright, CobaltGloss)))
                        .testTag("audio_preview_play_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Pause 30s preview" else "Play 30s preview",
                        tint = Color.White
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = trackTitle,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "00:%02d / 00:30 • Extracted Preview",
                            (positionMs / 1000L).coerceAtMost(30L)
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = CobaltGloss
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.Bottom,
                    modifier = Modifier.height(22.dp)
                ) {
                    val heights = listOf(0.4f, 0.9f, 0.6f, 1f, 0.5f)
                    heights.forEachIndexed { idx, base ->
                        val factor = if (isPlaying) ((base + eqPhase * (idx % 2 + 1) * 0.35f) % 1f).coerceIn(0.25f, 1f) else 0.25f
                        Box(
                            modifier = Modifier
                                .width(4.dp)
                                .height((20 * factor).dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(CobaltGloss)
                        )
                    }
                }
            }

            LinearProgressIndicator(
                progress = { (positionMs.toFloat() / MAX_PREVIEW_DURATION_MS.toFloat()).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp)),
                color = CobaltGloss,
                trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
            )

            if (reachedLimit) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = AmberGoldGloss, modifier = Modifier.size(16.dp))
                    Text(
                        text = "30s preview complete. Buy, bid, or swap to unlock the full master audio.",
                        style = MaterialTheme.typography.bodySmall,
                        color = AmberGoldGloss
                    )
                }
            }
            if (playbackError != null) {
                Text(
                    text = playbackError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

/**
 * Watermarked video player enforcing a 30-second preview lock and persistent
 * "Digi Marketplace" diagonal + corner watermark overlay.
 */
@Composable
fun WatermarkedVideoPreviewPlayer(
    videoFilePath: String,
    modifier: Modifier = Modifier
) {
    var isPlaying by remember(videoFilePath) { mutableStateOf(false) }
    var elapsedSec by remember(videoFilePath) { mutableLongStateOf(0L) }
    var limitReached by remember(videoFilePath) { mutableStateOf(false) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            val posMs = videoViewRef?.currentPosition?.toLong() ?: 0L
            elapsedSec = (posMs / 1000L).coerceAtMost(30L)
            if (posMs >= MAX_PREVIEW_DURATION_MS) {
                videoViewRef?.pause()
                videoViewRef?.seekTo(0)
                isPlaying = false
                limitReached = true
                break
            }
            delay(200L)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color(0xFF0D1017))
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoURI(Uri.fromFile(File(videoFilePath)))
                    setOnPreparedListener { mp ->
                        mp.isLooping = false
                        seekTo(100)
                    }
                    setOnCompletionListener {
                        isPlaying = false
                        limitReached = true
                    }
                    videoViewRef = this
                }
            }
        )

        // Persistent diagonal "DIGI MARKETPLACE" video watermark overlay
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "DIGI MARKETPLACE • 30s PREVIEW",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White.copy(alpha = 0.48f),
                modifier = Modifier.graphicsLayer { rotationZ = -22f }
            )
        }

        // Top-left preview timer pill
        Surface(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp),
            shape = RoundedCornerShape(50),
            color = Color(0xCC0D1017)
        ) {
            Text(
                text = String.format(Locale.US, "00:%02d / 00:30 • Watermarked", elapsedSec),
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldBright,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }

        // Center play/pause control
        IconButton(
            onClick = {
                val vv = videoViewRef ?: return@IconButton
                if (isPlaying) {
                    vv.pause()
                    isPlaying = false
                } else {
                    if (limitReached) {
                        vv.seekTo(0)
                        limitReached = false
                    }
                    vv.start()
                    isPlaying = true
                }
            },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
                .size(48.dp)
                .clip(CircleShape)
                .background(CoralRedGloss)
                .testTag("video_preview_play_button")
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (isPlaying) "Pause video preview" else "Play 30s video preview",
                tint = Color.White
            )
        }
    }
}

/**
 * Watermarked image preview box displaying either a real decoded Bitmap or category artwork.
 */
@Composable
fun WatermarkedBitmapCard(
    bitmap: Bitmap?,
    category: AssetCategory,
    watermarked: Boolean,
    height: Dp = 180.dp,
    modifier: Modifier = Modifier
) {
    val (c1, c2) = category.glossyColors()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(c1.copy(alpha = 0.85f), c2.copy(alpha = 0.65f))))
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = "${category.displayName} preview",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                GlossyCategoryIcon(category = category, size = 64.dp)
            }
        }

        if (watermarked) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(10.dp),
                shape = RoundedCornerShape(50),
                color = Color(0xCC0B0F17),
                border = BorderStroke(1.dp, EmeraldBright.copy(alpha = 0.7f))
            ) {
                Text(
                    text = "© Digi Marketplace",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/**
 * Sandboxed local WebView dialog for playing AI-generated 2D & 3D HTML5 mini-games.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PlayableGamePreviewDialog(
    title: String,
    htmlContent: String,
    onDismiss: () -> Unit
) {
    val safeHtml = if (htmlContent.contains("<html", ignoreCase = true) || htmlContent.contains("<canvas", ignoreCase = true)) {
        htmlContent
    } else {
        """<!DOCTYPE html><html><body style="background:#0B0F17;color:#F8FAFC;font-family:sans-serif;padding:20px;">
            <h3>$title</h3><pre style="white-space:pre-wrap;">${htmlContent.replace("<", "&lt;")}</pre>
            </body></html>"""
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(
                            text = "Digi Marketplace • Interactive Game Sandbox",
                            style = MaterialTheme.typography.labelSmall,
                            color = EmeraldGloss
                        )
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
                        Icon(Icons.Filled.Close, contentDescription = "Close game preview")
                    }
                }
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            webViewClient = WebViewClient()
                            loadDataWithBaseURL(null, safeHtml, "text/html", "UTF-8", null)
                        }
                    }
                )
            }
        }
    }
}
