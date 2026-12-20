package com.lamidaz.ume.core.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

enum class UMeNavKey {
    UP, DOWN, PAGE_UP, PAGE_DOWN, HOME, END, ESCAPE
}

/**
 * Lightweight keyboard event bridge so Arrow/Page/Home/End/Escape keys work
 * on Web (wasmJs) even when no Compose node holds focus, while never interfering
 * with text inputs, cursor movement, or Ctrl+C / Ctrl+V clipboard shortcuts.
 */
object UMeKeyboardBridge {
    private val _events = MutableSharedFlow<UMeNavKey>(extraBufferCapacity = 32)
    val events = _events.asSharedFlow()

    private var focusedTextInputs by mutableIntStateOf(0)

    val isTextInputFocused: Boolean
        get() = focusedTextInputs > 0

    fun onTextInputFocusChanged(focused: Boolean) {
        focusedTextInputs = if (focused) {
            focusedTextInputs + 1
        } else {
            max(0, focusedTextInputs - 1)
        }
    }

    fun dispatch(key: UMeNavKey) {
        _events.tryEmit(key)
    }
}

/**
 * Provides native smooth mouse-wheel/touch scrolling (no duplicate wheel listener),
 * smooth keyboard scrolling (Up/Down/PageUp/PageDown/Home/End),
 * and a clean draggable vertical scrollbar for a [LazyListState].
 */
@Composable
fun UMeLazyScrollContainer(
    state: LazyListState,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()

    LaunchedEffect(state) {
        UMeKeyboardBridge.events.collect { navKey ->
            if (UMeKeyboardBridge.isTextInputFocused) return@collect
            when (navKey) {
                UMeNavKey.DOWN -> state.animateScrollBy(180f)
                UMeNavKey.UP -> state.animateScrollBy(-180f)
                UMeNavKey.PAGE_DOWN -> state.animateScrollBy(520f)
                UMeNavKey.PAGE_UP -> state.animateScrollBy(-520f)
                UMeNavKey.HOME -> state.animateScrollToItem(0)
                UMeNavKey.END -> {
                    val last = (state.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                    state.animateScrollToItem(last)
                }
                UMeNavKey.ESCAPE -> {}
            }
        }
    }

    Box(
        modifier = modifier
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                // Never intercept Ctrl/Meta/Alt shortcuts (Ctrl+C, Ctrl+V, Ctrl+A, Ctrl+X, etc.) or typing
                if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false
                if (UMeKeyboardBridge.isTextInputFocused) return@onPreviewKeyEvent false

                when (event.key) {
                    Key.DirectionDown -> {
                        scope.launch { state.animateScrollBy(180f) }
                        true
                    }
                    Key.DirectionUp -> {
                        scope.launch { state.animateScrollBy(-180f) }
                        true
                    }
                    Key.PageDown -> {
                        scope.launch { state.animateScrollBy(520f) }
                        true
                    }
                    Key.PageUp -> {
                        scope.launch { state.animateScrollBy(-520f) }
                        true
                    }
                    Key.MoveHome -> {
                        scope.launch { state.animateScrollToItem(0) }
                        true
                    }
                    Key.MoveEnd -> {
                        val last = (state.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
                        scope.launch { state.animateScrollToItem(last) }
                        true
                    }
                    else -> false
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            content()
        }

        val showBar by remember {
            derivedStateOf {
                val info = state.layoutInfo
                info.totalItemsCount > 0 && info.visibleItemsInfo.size < info.totalItemsCount
            }
        }
        if (showBar) {
            BoxWithConstraints(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(12.dp)
                    .padding(vertical = 6.dp, horizontal = 3.dp)
            ) {
                val trackHeightPx = with(LocalDensity.current) { maxHeight.toPx() }.coerceAtLeast(1f)
                val info = state.layoutInfo
                val total = info.totalItemsCount.coerceAtLeast(1)
                val visible = info.visibleItemsInfo.size.coerceAtLeast(1)
                val thumbFraction = (visible.toFloat() / total.toFloat()).coerceIn(0.12f, 0.9f)
                val thumbHeightPx = (trackHeightPx * thumbFraction).coerceAtLeast(36f)
                val maxOffsetPx = max(0f, trackHeightPx - thumbHeightPx)
                val progress = if (total > visible) {
                    (state.firstVisibleItemIndex.toFloat() / (total - visible).toFloat()).coerceIn(0f, 1f)
                } else 0f
                val offsetPx = maxOffsetPx * progress
                val thumbHeightDp = with(LocalDensity.current) { thumbHeightPx.toDp() }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(0, offsetPx.roundToInt()) }
                        .width(6.dp)
                        .height(thumbHeightDp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f))
                        .pointerInput(state, maxOffsetPx) {
                            detectVerticalDragGestures { change, dragAmount ->
                                change.consume()
                                if (maxOffsetPx > 0f) {
                                    val approxTotalHeight = trackHeightPx / thumbFraction
                                    val scrollDelta = (dragAmount / trackHeightPx) * approxTotalHeight
                                    state.dispatchRawDelta(scrollDelta)
                                }
                            }
                        }
                )
            }
        }
    }
}

/**
 * Provides native smooth mouse-wheel/touch scrolling (no duplicate wheel listener),
 * smooth keyboard scrolling (Up/Down/PageUp/PageDown/Home/End),
 * and a clean draggable vertical scrollbar for a [ScrollState].
 */
@Composable
fun UMeVerticalScrollContainer(
    state: ScrollState,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()

    LaunchedEffect(state) {
        UMeKeyboardBridge.events.collect { navKey ->
            if (UMeKeyboardBridge.isTextInputFocused) return@collect
            when (navKey) {
                UMeNavKey.DOWN -> state.animateScrollBy(180f)
                UMeNavKey.UP -> state.animateScrollBy(-180f)
                UMeNavKey.PAGE_DOWN -> state.animateScrollBy(520f)
                UMeNavKey.PAGE_UP -> state.animateScrollBy(-520f)
                UMeNavKey.HOME -> state.animateScrollTo(0)
                UMeNavKey.END -> state.animateScrollTo(state.maxValue)
                UMeNavKey.ESCAPE -> {}
            }
        }
    }

    Box(
        modifier = modifier
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) return@onPreviewKeyEvent false
                if (UMeKeyboardBridge.isTextInputFocused) return@onPreviewKeyEvent false

                when (event.key) {
                    Key.DirectionDown -> {
                        scope.launch { state.animateScrollBy(180f) }
                        true
                    }
                    Key.DirectionUp -> {
                        scope.launch { state.animateScrollBy(-180f) }
                        true
                    }
                    Key.PageDown -> {
                        scope.launch { state.animateScrollBy(520f) }
                        true
                    }
                    Key.PageUp -> {
                        scope.launch { state.animateScrollBy(-520f) }
                        true
                    }
                    Key.MoveHome -> {
                        scope.launch { state.animateScrollTo(0) }
                        true
                    }
                    Key.MoveEnd -> {
                        scope.launch { state.animateScrollTo(state.maxValue) }
                        true
                    }
                    else -> false
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            content()
        }

        if (state.maxValue > 0) {
            BoxWithConstraints(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(12.dp)
                    .padding(vertical = 6.dp, horizontal = 3.dp)
            ) {
                val trackHeightPx = with(LocalDensity.current) { maxHeight.toPx() }.coerceAtLeast(1f)
                val totalPx = trackHeightPx + state.maxValue.toFloat()
                val thumbFraction = (trackHeightPx / totalPx).coerceIn(0.12f, 0.9f)
                val thumbHeightPx = (trackHeightPx * thumbFraction).coerceAtLeast(36f)
                val maxOffsetPx = max(0f, trackHeightPx - thumbHeightPx)
                val progress = (state.value.toFloat() / state.maxValue.toFloat()).coerceIn(0f, 1f)
                val offsetPx = maxOffsetPx * progress
                val thumbHeightDp = with(LocalDensity.current) { thumbHeightPx.toDp() }

                Box(
                    modifier = Modifier
                        .offset { IntOffset(0, offsetPx.roundToInt()) }
                        .width(6.dp)
                        .height(thumbHeightDp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f))
                        .pointerInput(state, maxOffsetPx) {
                            detectVerticalDragGestures { change, dragAmount ->
                                change.consume()
                                if (maxOffsetPx > 0f) {
                                    val deltaScroll = (dragAmount / maxOffsetPx) * state.maxValue
                                    state.dispatchRawDelta(deltaScroll)
                                }
                            }
                        }
                )
            }
        }
    }
}

data class UMeContextMenuAction(
    val label: String,
    val icon: UMeIconType? = null,
    val isDestructive: Boolean = false,
    val onClick: () -> Unit
)

/**
 * Wraps specific interactive items/cards with a right-click context menu.
 * Does NOT block native right-click menus inside text fields or browser chrome.
 */
@Composable
fun UMeContextMenuBox(
    actions: List<UMeContextMenuAction>,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    var menuOffset by remember { mutableStateOf(DpOffset.Zero) }
    val density = LocalDensity.current

    Box(
        modifier = modifier.pointerInput(actions) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.type == PointerEventType.Press && event.buttons.isSecondaryPressed) {
                        val pos = event.changes.firstOrNull()?.position
                        if (pos != null) {
                            menuOffset = with(density) { DpOffset(pos.x.toDp(), pos.y.toDp()) }
                            expanded = true
                        }
                    }
                }
            }
        }
    ) {
        content()
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            offset = menuOffset
        ) {
            actions.forEach { action ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = action.label,
                            color = if (action.isDestructive) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurface
                        )
                    },
                    leadingIcon = action.icon?.let { iconType ->
                        {
                            UMeIcon(
                                type = iconType,
                                size = 18.dp,
                                tint = if (action.isDestructive) MaterialTheme.colorScheme.error
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    onClick = {
                        expanded = false
                        action.onClick()
                    }
                )
            }
        }
    }
}
