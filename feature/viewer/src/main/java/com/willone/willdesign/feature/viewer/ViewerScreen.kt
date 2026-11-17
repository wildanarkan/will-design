package com.willone.willdesign.feature.viewer

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.view.SurfaceView
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.willone.willdesign.core.designsystem.WdColors
import com.willone.willdesign.core.designsystem.WdType
import com.willone.willdesign.core.designsystem.component.MessageState
import com.willone.willdesign.core.model.Vec3
import com.willone.willdesign.render.PinScreenPosition
import com.willone.willdesign.render.RenderLoadState
import com.willone.willdesign.render.SceneRenderer
import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun ViewerRoute(onBack: () -> Unit, onOpenDetail: (String) -> Unit, viewModel: ViewerViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val renderer = viewModel.renderer
    val context = LocalContext.current

    LockLandscape()
    RendererLifecycle(renderer)

    LaunchedEffect(state.message) {
        state.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.consumeMessage()
        }
    }

    Box(Modifier.fillMaxSize().background(WdColors.ViewerBackground)) {
        when (val setup = state.setup) {
            is ViewerSetup.Unavailable -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                DarkPanel(Modifier.widthIn(max = 420.dp)) {
                    MessageState(
                        icon = Icons.Rounded.ViewInAr,
                        title = "Can't open 3D view",
                        message = setup.message,
                        actionLabel = "Go to design page",
                        onAction = { onOpenDetail(viewModel.designId) },
                    )
                }
            }
            else -> SceneLayer(renderer, state, viewModel)
        }
        TopBar(state, renderer, onBack, viewModel::setMode)
    }
}

@Composable
private fun SceneLayer(renderer: SceneRenderer, state: ViewerUiState, viewModel: ViewerViewModel) {
    val load by renderer.loadState.collectAsStateWithLifecycle()
    val positions by renderer.pinPositions.collectAsStateWithLifecycle()
    val touchSlop = LocalViewConfiguration.current.touchSlop

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { ctx -> SurfaceView(ctx).also(renderer::attach) },
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(renderer) {
                    detectTapGestures(
                        onDoubleTap = { renderer.resetCamera() },
                        onTap = { viewModel.onSceneTap(it.x, it.y) },
                    )
                }
                .pointerInput(renderer) { detectCameraGestures(renderer, touchSlop) },
        )

        if (load is RenderLoadState.Ready) {
            PinOverlay(state, positions, viewModel::onPinTap)
        }

        when (val l = load) {
            is RenderLoadState.Loading, RenderLoadState.Idle -> LoadingOverlay((l as? RenderLoadState.Loading)?.progress ?: 0f)
            is RenderLoadState.Error -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                DarkPanel(Modifier.widthIn(max = 420.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp)) {
                        Text("Couldn't open this model", style = WdType.CardTitle, color = Color.White)
                        Spacer(Modifier.height(8.dp))
                        Text(l.message, style = WdType.Body, color = Color.White.copy(alpha = 0.8f))
                    }
                }
            }
            RenderLoadState.Ready -> Unit
        }

        AnimatedVisibility(
            visible = state.selectedPin != null,
            enter = slideInVertically { it / 2 } + fadeIn(),
            exit = slideOutVertically { it / 2 } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            state.selectedPin?.let { PinInfoSheet(it, viewModel::dismissSheet) }
        }

        state.pendingPin?.let { AddPinDialog(it, viewModel::confirmPin, viewModel::dismissPinDialog) }
    }
}

/** One finger orbits; two fingers pan (centroid) and pinch-zoom (span). Consumes only after touch slop so taps still work. */
private suspend fun androidx.compose.ui.input.pointer.PointerInputScope.detectCameraGestures(renderer: SceneRenderer, touchSlop: Float) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var dragging = false
        var accumulated = Offset.Zero
        var lastCentroid: Offset? = null
        var lastSpan = 0f
        do {
            val event = awaitPointerEvent()
            val pressed = event.changes.filter { it.pressed }
            when {
                pressed.size == 1 -> {
                    lastCentroid = null
                    val change = pressed[0]
                    val delta = change.positionChange()
                    if (!dragging) {
                        accumulated += delta
                        if (accumulated.getDistance() > touchSlop) dragging = true
                    }
                    if (dragging) {
                        renderer.orbit(delta.x, delta.y)
                        change.consume()
                    }
                }
                pressed.size >= 2 -> {
                    dragging = true
                    val centroid = pressed.centroid()
                    val span = pressed.span(centroid)
                    lastCentroid?.let { prev ->
                        val d = centroid - prev
                        renderer.pan(d.x, d.y)
                        if (lastSpan > 0f && span > 0f) renderer.zoom(span / lastSpan)
                    }
                    lastCentroid = centroid
                    lastSpan = span
                    pressed.forEach(PointerInputChange::consume)
                }
            }
        } while (event.changes.any { it.pressed })
    }
}

private fun List<PointerInputChange>.centroid(): Offset {
    var x = 0f; var y = 0f
    forEach { x += it.position.x; y += it.position.y }
    return Offset(x / size, y / size)
}

private fun List<PointerInputChange>.span(c: Offset): Float = map { hypot(it.position.x - c.x, it.position.y - c.y) }.average().toFloat()

@Composable
private fun TopBar(state: ViewerUiState, renderer: SceneRenderer, onBack: () -> Unit, onModeChange: (ViewerMode) -> Unit) {
    val rotating by renderer.autoRotating.collectAsStateWithLifecycle()
    val ready = state.setup is ViewerSetup.Ready
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().safeDrawingPadding().padding(16.dp),
    ) {
        CircleButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
        Spacer(Modifier.weight(1f))
        if (ready) {
            val editor = state.mode == ViewerMode.EDITOR
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(WdColors.ViewerOverlay)
                    .clickable { onModeChange(if (editor) ViewerMode.VIEW else ViewerMode.EDITOR) }
                    .padding(start = 14.dp, end = 8.dp),
            ) {
                Icon(
                    if (editor) Icons.Rounded.Edit else Icons.Rounded.Visibility,
                    contentDescription = null,
                    tint = if (editor) WdColors.EditorAccent else Color.White,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(if (editor) "Editor Mode" else "View Mode", style = WdType.CaptionBold.copy(fontSize = WdType.Label.fontSize), color = Color.White)
                Spacer(Modifier.width(8.dp))
                Switch(
                    checked = editor,
                    onCheckedChange = { onModeChange(if (it) ViewerMode.EDITOR else ViewerMode.VIEW) },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = WdColors.EditorAccent,
                        checkedThumbColor = Color.White,
                        uncheckedTrackColor = Color.White.copy(alpha = 0.25f),
                        uncheckedThumbColor = Color.White,
                        uncheckedBorderColor = Color.Transparent,
                    ),
                    modifier = Modifier.height(28.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            CircleButton(
                if (rotating) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                if (rotating) "Stop auto-rotate" else "Auto-rotate",
            ) { renderer.setAutoRotate(!rotating) }
        }
    }
}

@Composable
private fun CircleButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).background(WdColors.ViewerOverlay).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(22.dp)) }
}

@Composable
private fun PinOverlay(state: ViewerUiState, positions: List<PinScreenPosition>, onPinTap: (ViewerPin) -> Unit) {
    val byKey = remember(positions) { positions.associateBy { it.key } }
    val half = with(LocalDensity.current) { 14.dp.toPx() }
    val editor = state.mode == ViewerMode.EDITOR
    Box(Modifier.fillMaxSize()) {
        state.pins.forEach { pin ->
            val p = byKey[pin.key] ?: return@forEach
            if (!p.visible) return@forEach
            val deletable = editor && pin.userPinId != null
            Box(
                Modifier
                    .offset { IntOffset((p.x - half).roundToInt(), (p.y - half).roundToInt()) }
                    .size(28.dp),
            ) {
                androidx.compose.animation.AnimatedVisibility(visible = true, enter = scaleIn(spring(Spring.DampingRatioMediumBouncy))) {
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(if (deletable) WdColors.EditorAccent else WdColors.PinView)
                            .border(2.dp, Color.Black.copy(alpha = 0.15f), CircleShape)
                            .clickable { onPinTap(pin) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            if (deletable) Icons.Rounded.Close else Icons.Rounded.LocationOn,
                            contentDescription = if (deletable) "Delete pin ${pin.title}" else pin.title,
                            tint = if (deletable) Color.White else WdColors.TextPrimary,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LoadingOverlay(progress: Float) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = Color.White, trackColor = Color.White.copy(alpha = 0.2f))
            Spacer(Modifier.height(12.dp))
            Text(
                // At 100 % the GPU is compiling shaders; only slow the first time on a device (driver cache).
                if (progress >= 1f) "Optimizing shaders for this device…" else "Preparing 3D scene… ${(progress * 100).roundToInt()}%",
                style = WdType.Body,
                color = Color.White.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun PinInfoSheet(pin: ViewerPin, onClose: () -> Unit) {
    val context = LocalContext.current
    val item = pin.furniture
    Column(
        Modifier
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .widthIn(max = 640.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(WdColors.ViewerSheet)
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(pin.title, style = WdType.CardTitle, color = Color.White, modifier = Modifier.weight(1f))
            Box(Modifier.size(28.dp).clip(CircleShape).clickable(onClick = onClose), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
            }
        }
        Spacer(Modifier.height(10.dp))
        Row {
            Box(
                Modifier.size(64.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.9f)),
                contentAlignment = Alignment.Center,
            ) {
                if (item?.thumbnail != null) {
                    AsyncImage(item.thumbnail, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    Icon(Icons.Rounded.Image, contentDescription = null, tint = WdColors.TextTertiary)
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(
                item?.description ?: "Custom pin at ${pin.local.format()}",
                style = WdType.Body,
                color = Color.White.copy(alpha = 0.92f),
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
        val url = item?.productUrl
        if (url != null) {
            Spacer(Modifier.height(12.dp))
            val label = item.priceUsd?.let { "Buy Furniture - $$it" } ?: "View Furniture"
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.22f))
                    .clickable {
                        try {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(context, "No browser available", Toast.LENGTH_SHORT).show()
                        }
                    },
            ) {
                Icon(Icons.Rounded.ShoppingCart, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(label, style = WdType.Label, color = Color.White)
            }
        }
    }
}

@Composable
private fun AddPinDialog(at: Vec3, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var title by rememberSaveable { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    Box(
        Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).clickable(onClick = onDismiss).imePadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .widthIn(max = 360.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(WdColors.ViewerDialog)
                .clickable(enabled = false) {}
                .padding(24.dp),
        ) {
            Text("Add 3D Furniture Pin", style = WdType.TopBarTitle, color = Color.White)
            Spacer(Modifier.height(8.dp))
            Text("Enter a label for this pin location:", style = WdType.Body, color = Color.White.copy(alpha = 0.8f))
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(40) },
                singleLine = true,
                label = { Text("Pin Title") },
                placeholder = { Text("e.g. Cushion, Leg, Armrest") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { if (title.isNotBlank()) onConfirm(title) }),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.5f),
                    focusedLabelColor = Color.White,
                    unfocusedLabelColor = Color.White.copy(alpha = 0.7f),
                    cursorColor = Color.White,
                    focusedPlaceholderColor = Color.White.copy(alpha = 0.5f),
                    unfocusedPlaceholderColor = Color.White.copy(alpha = 0.5f),
                ),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
            Spacer(Modifier.height(8.dp))
            Text("Local Coordinates:\n${at.format()}", style = WdType.Caption, color = Color.White.copy(alpha = 0.6f))
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) { Text("Cancel", style = WdType.Label, color = Color.White) }
                Spacer(Modifier.width(8.dp))
                val enabled = title.isNotBlank()
                Box(
                    Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = if (enabled) 0.9f else 0.2f))
                        .clickable(enabled = enabled) { onConfirm(title) }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Text("Add Pin", style = WdType.Label, color = if (enabled) WdColors.TextPrimary else Color.White.copy(alpha = 0.5f))
                }
            }
        }
    }
}

@Composable
private fun DarkPanel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .safeDrawingPadding()
            .padding(24.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White.copy(alpha = 0.92f)),
    ) { content() }
}

private fun Vec3.format() = String.format(Locale.US, "(%.3f, %.3f, %.3f)", x, y, z)

/** The reference viewer is landscape and full-screen; restore orientation and system bars when leaving. */
@Composable
private fun LockLandscape() {
    val activity = LocalContext.current as? Activity ?: return
    DisposableEffect(activity) {
        val previous = activity.requestedOrientation
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        // Immersive black viewer, as in the reference; bars come back with a swipe.
        val insets = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        insets.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insets.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            insets.show(WindowInsetsCompat.Type.systemBars())
            activity.requestedOrientation = previous
        }
    }
}

/** Frames only render while the screen is resumed. */
@Composable
private fun RendererLifecycle(renderer: SceneRenderer) {
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner, renderer) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> renderer.resume()
                Lifecycle.Event.ON_PAUSE -> renderer.pause()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) renderer.resume()
        onDispose {
            owner.lifecycle.removeObserver(observer)
            renderer.pause()
        }
    }
}
