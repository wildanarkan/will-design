package com.willone.willdesign.feature.detail

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SquareFoot
import androidx.compose.material.icons.rounded.Texture
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.willone.willdesign.core.designsystem.WdColors
import com.willone.willdesign.core.designsystem.WdType
import com.willone.willdesign.core.designsystem.component.LoadingState
import com.willone.willdesign.core.designsystem.component.MessageState
import com.willone.willdesign.core.designsystem.component.PhotoPill
import com.willone.willdesign.core.designsystem.component.PrimaryPillButton
import com.willone.willdesign.core.model.Design
import com.willone.willdesign.core.model.FailureReason
import com.willone.willdesign.core.model.ModelAssetState
import com.willone.willdesign.core.model.Spec
import com.willone.willdesign.core.model.SpecIcon
import java.util.Locale

@Composable
fun DetailRoute(
    onBack: () -> Unit,
    onViewIn3D: (String) -> Unit,
    viewModel: DetailViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        // The download runs either way; the permission only controls whether progress is visible in the shade.
        viewModel.download()
    }
    val startDownload = {
        val needsPermission = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) else viewModel.download()
    }
    DetailScreen(
        state = state,
        onBack = onBack,
        onDownload = startDownload,
        onCancel = viewModel::cancel,
        onViewIn3D = { onViewIn3D(viewModel.designId) },
    )
}

@Composable
fun DetailScreen(
    state: DetailUiState,
    onBack: () -> Unit,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onViewIn3D: () -> Unit,
) {
    val title = (state as? DetailUiState.Loaded)?.design?.title.orEmpty()
    Column(Modifier.fillMaxSize().background(WdColors.Background)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.background(WdColors.Background).statusBarsPadding().height(64.dp).padding(start = 4.dp, end = 16.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = WdColors.TextPrimary)
            }
            Spacer(Modifier.width(4.dp))
            Text(title, style = WdType.TopBarTitle, color = WdColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        when (state) {
            DetailUiState.Loading -> LoadingState(Modifier.padding(top = 48.dp))
            DetailUiState.NotFound -> MessageState(
                icon = Icons.Rounded.ErrorOutline,
                title = "Design not found",
                message = "It may have been removed from the catalog.",
                actionLabel = "Back to catalog",
                onAction = onBack,
                modifier = Modifier.fillMaxWidth(),
            )
            is DetailUiState.Loaded -> DetailContent(state.design, state.model, onDownload, onCancel, onViewIn3D)
        }
    }
}

@Composable
private fun DetailContent(
    design: Design,
    model: ModelAssetState,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onViewIn3D: () -> Unit,
) {
    val scroll = rememberScrollState()
    Column(Modifier.fillMaxSize().verticalScroll(scroll).navigationBarsPadding()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(220.dp)
                .graphicsLayer {
                    // Parallax: the photo moves at half speed as it scrolls under the top bar.
                    translationY = scroll.value * 0.5f
                    alpha = 1f - (scroll.value / 600f).coerceIn(0f, 0.6f)
                },
        ) {
            AsyncImage(
                model = design.heroImage,
                contentDescription = design.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().background(WdColors.SecondaryContainer),
            )
            PhotoPill(design.category.label, WdColors.Badge, Modifier.align(Alignment.BottomStart).padding(12.dp))
        }
        Column(
            Modifier.background(WdColors.Background).padding(horizontal = 16.dp).padding(top = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) {
            Text(design.title, style = WdType.DisplayTitle, color = WdColors.TextPrimary)
            Spacer(Modifier.height(8.dp))
            Text(design.summary, style = WdType.BodyLarge, color = WdColors.TextSecondary)
            Spacer(Modifier.height(16.dp))
            ModelStatusCard(model, design.model.sizeBytes, onDownload, onCancel, onViewIn3D)
            Spacer(Modifier.height(24.dp))
            Text("Design Description", style = WdType.SectionTitle, color = WdColors.TextPrimary)
            Spacer(Modifier.height(8.dp))
            Text(design.description, style = WdType.Body, color = WdColors.TextSecondary)
            if (design.specs.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                Text("Architectural Specifications", style = WdType.SectionTitle, color = WdColors.TextPrimary)
                Spacer(Modifier.height(12.dp))
                design.specs.forEach { spec ->
                    SpecTile(spec)
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

@Composable
private fun ModelStatusCard(
    state: ModelAssetState,
    sizeBytes: Long,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onViewIn3D: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .shadow(2.dp, shape, ambientColor = Color.Black.copy(alpha = 0.1f), spotColor = Color.Black.copy(alpha = 0.1f))
            .clip(shape)
            .background(WdColors.Surface)
            .padding(16.dp),
    ) {
        Text("3D Interactive Model", style = WdType.Label.copy(fontSize = WdType.Body.fontSize), color = WdColors.TextPrimary)
        Spacer(Modifier.height(8.dp))
        AnimatedContent(
            targetState = state,
            contentKey = { it::class },
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "modelState",
        ) { s ->
            Column {
                when (s) {
                    ModelAssetState.NotDownloaded -> {
                        StatusText("3D model file needs to be downloaded before viewing (${formatSize(sizeBytes)}).")
                        Spacer(Modifier.height(14.dp))
                        PrimaryPillButton("Download 3D Model", onDownload, icon = Icons.Rounded.CloudDownload)
                    }
                    is ModelAssetState.Queued -> {
                        StatusText(
                            if (s.retryAttempt > 0) "Connection lost. Retrying automatically; downloaded data is kept…"
                            else "Waiting to start download…",
                        )
                        Spacer(Modifier.height(12.dp))
                        ProgressBar(null)
                        CancelLink(onCancel)
                    }
                    is ModelAssetState.Downloading -> {
                        StatusText(
                            "Downloading 3D model in Foreground Service (${s.percent}%)… " +
                                "${formatSize(s.bytesDone)} / ${formatSize(s.bytesTotal)}",
                        )
                        Spacer(Modifier.height(12.dp))
                        ProgressBar(s.fraction)
                        CancelLink(onCancel)
                    }
                    ModelAssetState.Verifying -> {
                        StatusText("Verifying file integrity…")
                        Spacer(Modifier.height(12.dp))
                        ProgressBar(null)
                    }
                    is ModelAssetState.Ready -> {
                        StatusText("3D model is downloaded and cached locally on device.")
                        Spacer(Modifier.height(14.dp))
                        PrimaryPillButton("View in 3D", onViewIn3D, icon = Icons.Rounded.ViewInAr)
                    }
                    is ModelAssetState.Failed -> {
                        Text(failureText(s), style = WdType.Body, color = WdColors.Error)
                        Spacer(Modifier.height(14.dp))
                        if (s.reason != FailureReason.UNSUPPORTED) {
                            PrimaryPillButton("Retry Download", onDownload, icon = Icons.Rounded.Refresh)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusText(text: String) = Text(text, style = WdType.Body, color = WdColors.TextSecondary)

@Composable
private fun ProgressBar(fraction: Float?) {
    val mod = Modifier.fillMaxWidth().height(6.dp)
    if (fraction == null) {
        LinearProgressIndicator(mod, color = WdColors.Primary, trackColor = WdColors.SecondaryContainer, strokeCap = StrokeCap.Round)
    } else {
        val animated by animateFloatAsState(fraction, label = "progress")
        LinearProgressIndicator(
            progress = { animated },
            modifier = mod,
            color = WdColors.Primary,
            trackColor = WdColors.SecondaryContainer,
            strokeCap = StrokeCap.Round,
        )
    }
}

@Composable
private fun CancelLink(onCancel: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = onCancel) { Text("Cancel", style = WdType.Label, color = WdColors.TextSecondary) }
    }
}

@Composable
private fun SpecTile(spec: Spec) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .shadow(1.dp, shape, ambientColor = Color.Black.copy(alpha = 0.08f), spotColor = Color.Black.copy(alpha = 0.08f))
            .clip(shape)
            .background(WdColors.Surface)
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(WdColors.IconContainer), contentAlignment = Alignment.Center) {
            Icon(spec.icon.vector(), contentDescription = null, tint = WdColors.TextPrimary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(spec.label, style = WdType.Caption, color = WdColors.TextTertiary)
            Spacer(Modifier.height(2.dp))
            Text(spec.value, style = WdType.SpecValue, color = WdColors.TextPrimary)
        }
    }
}

private fun SpecIcon.vector(): ImageVector = when (this) {
    SpecIcon.DIMENSIONS -> Icons.Rounded.SquareFoot
    SpecIcon.STYLE -> Icons.Rounded.Palette
    SpecIcon.MATERIALS -> Icons.Rounded.Texture
    SpecIcon.LIGHTING -> Icons.Rounded.Lightbulb
}

private fun failureText(f: ModelAssetState.Failed): String = when (f.reason) {
    FailureReason.NETWORK -> "Download interrupted. Check your connection; progress is kept and will resume."
    FailureReason.SERVER -> "The server could not provide the model${f.message?.let { " ($it)" }.orEmpty()}."
    FailureReason.STORAGE_FULL -> "Not enough free storage${f.message?.let { ": $it" }.orEmpty()}."
    FailureReason.INTEGRITY -> "The downloaded file failed the integrity check and was discarded."
    FailureReason.UNSUPPORTED -> "Streaming delivery is not supported in this build."
    FailureReason.UNKNOWN -> "Download failed${f.message?.let { ": $it" }.orEmpty()}."
}

internal fun formatSize(bytes: Long): String {
    if (bytes <= 0) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1) String.format(Locale.US, "%.1f MB", mb) else String.format(Locale.US, "%d KB", bytes / 1024)
}
