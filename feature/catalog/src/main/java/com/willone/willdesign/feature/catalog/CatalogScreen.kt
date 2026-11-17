package com.willone.willdesign.feature.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.willone.willdesign.core.designsystem.WdColors
import com.willone.willdesign.core.designsystem.WdType
import com.willone.willdesign.core.designsystem.component.FilterPill
import com.willone.willdesign.core.designsystem.component.LoadingState
import com.willone.willdesign.core.designsystem.component.MessageState
import com.willone.willdesign.core.designsystem.component.PhotoPill
import com.willone.willdesign.core.designsystem.component.TonalPill
import com.willone.willdesign.core.designsystem.component.WdLogo
import com.willone.willdesign.core.model.Design
import com.willone.willdesign.core.model.DesignCategory

@Composable
fun CatalogRoute(
    onOpenDetail: (String) -> Unit,
    onOpenViewer: (String) -> Unit,
    viewModel: CatalogViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) {
        viewModel.eventFlow.collect { e ->
            when (e) {
                is CatalogEvent.OpenDetail -> onOpenDetail(e.designId)
                is CatalogEvent.OpenViewer -> onOpenViewer(e.designId)
            }
        }
    }
    CatalogScreen(
        state = state,
        onQueryChange = viewModel::onQueryChange,
        onCategorySelected = viewModel::onCategorySelected,
        onOpenDetail = viewModel::onOpenDetail,
        onView3D = viewModel::onView3D,
        onRetry = viewModel::retry,
    )
}

@Composable
fun CatalogScreen(
    state: CatalogUiState,
    onQueryChange: (String) -> Unit,
    onCategorySelected: (DesignCategory?) -> Unit,
    onOpenDetail: (Design) -> Unit,
    onView3D: (Design) -> Unit,
    onRetry: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(WdColors.Background).statusBarsPadding(),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(key = "header") { CatalogHeader() }
        item(key = "search") { SearchField(state.query, onQueryChange, Modifier.padding(horizontal = 16.dp)) }
        item(key = "chips") { CategoryChips(state.category, onCategorySelected) }

        when (val content = state.content) {
            CatalogUiState.Content.Loading -> item(key = "loading") { LoadingState(label = "Loading designs…") }
            is CatalogUiState.Content.Error -> item(key = "error") {
                MessageState(
                    icon = Icons.Rounded.CloudOff,
                    title = "Couldn't load catalog",
                    message = content.message,
                    actionLabel = "Retry",
                    onAction = onRetry,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            is CatalogUiState.Content.Loaded -> {
                if (content.designs.isEmpty()) {
                    item(key = "empty") {
                        val searching = state.query.isNotBlank()
                        MessageState(
                            icon = Icons.Rounded.SearchOff,
                            title = if (searching) "No designs match \"${state.query.trim()}\"" else "No designs here yet",
                            message = if (searching) "Try another title or style." else "This category has no designs in the catalog.",
                            actionLabel = if (searching) "Clear search" else "Show all",
                            onAction = { if (searching) onQueryChange("") else onCategorySelected(null) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                } else {
                    items(content.designs, key = { it.id }) { design ->
                        DesignCard(
                            design = design,
                            onOpenDetail = { onOpenDetail(design) },
                            onView3D = { onView3D(design) },
                            modifier = Modifier.padding(horizontal = 16.dp).animateItem(),
                        )
                    }
                }
            }
        }
        item(key = "navbar") { Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars)) }
    }
}

@Composable
private fun CatalogHeader() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
    ) {
        WdLogo(size = 32.dp)
        Spacer(Modifier.width(12.dp))
        Column {
            Text("WILL DESIGN", style = WdType.Logo, color = WdColors.TextPrimary)
            Text("Interior & Architectural Catalog", style = WdType.LogoSub, color = WdColors.TextTertiary)
        }
    }
}

@Composable
private fun SearchField(query: String, onQueryChange: (String) -> Unit, modifier: Modifier = Modifier) {
    BasicTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        textStyle = WdType.BodyLarge.copy(color = WdColors.TextPrimary),
        cursorBrush = SolidColor(WdColors.Primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        modifier = modifier.fillMaxWidth().semantics { contentDescription = "Search design title" },
        decorationBox = { inner ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(WdColors.Surface)
                    .border(1.dp, WdColors.OutlineVariant, RoundedCornerShape(16.dp))
                    .padding(start = 16.dp, end = 4.dp),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = WdColors.TextSecondary, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) Text("Search design title…", style = WdType.BodyLarge, color = WdColors.TextTertiary)
                    inner()
                }
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = WdColors.TextSecondary)
                    }
                }
            }
        },
    )
}

@Composable
private fun CategoryChips(selected: DesignCategory?, onSelected: (DesignCategory?) -> Unit) {
    val options = listOf<DesignCategory?>(null) + DesignCategory.entries
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(options, key = { it?.name ?: "ALL" }) { c ->
            FilterPill(text = c?.label ?: "All", selected = c == selected, onClick = { onSelected(c) })
        }
    }
}

@Composable
private fun DesignCard(design: Design, onOpenDetail: () -> Unit, onView3D: () -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(3.dp, shape, ambientColor = Color.Black.copy(alpha = 0.12f), spotColor = Color.Black.copy(alpha = 0.12f))
            .clip(shape)
            .background(WdColors.Surface)
            .clickable(onClick = onOpenDetail),
    ) {
        Box(Modifier.fillMaxWidth().height(200.dp)) {
            AsyncImage(
                model = design.heroImage,
                contentDescription = design.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().background(WdColors.SecondaryContainer),
            )
            PhotoPill(design.category.label, WdColors.Badge, Modifier.align(Alignment.TopStart).padding(12.dp))
            PhotoPill(
                text = "Tap to View 3D",
                background = WdColors.PhotoPill,
                icon = Icons.Rounded.ViewInAr,
                onClick = onView3D,
                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
            )
        }
        Column(Modifier.padding(16.dp)) {
            Text(design.title, style = WdType.CardTitle, color = WdColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(6.dp))
            Text(design.summary, style = WdType.Body, color = WdColors.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.height(14.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Style: ${design.style}",
                    style = WdType.CaptionBold.copy(fontSize = WdType.Label.fontSize * 0.92f),
                    color = WdColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(8.dp))
                TonalPill("Explore Details", onOpenDetail, trailing = Icons.AutoMirrored.Rounded.ArrowForward)
            }
        }
    }
}
