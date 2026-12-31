package com.namhs.cashnote.presentation.category

import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.namhs.cashnote.R
import com.namhs.cashnote.presentation.component.CategoryIcon
import com.namhs.cashnote.presentation.component.CategoryIconSpacer
import com.namhs.cashnote.presentation.component.CategoryIconSpec
import com.namhs.cashnote.presentation.component.categoryIcons
import com.namhs.cashnote.presentation.component.mainButtonColors
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import kotlinx.coroutines.launch

/**
 * 카테고리 추가·수정 바텀시트. [editor]가 null이면 닫혀 있다.
 *
 * 화면 아래를 덮으므로, 열려 있는 동안의 스낵바는 [snackbarHostState]로 시트 안에 띄운다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CategoryEditorSheet(
    editor: CategoryEditorState?,
    onIntent: (CategoryManageIntent) -> Unit,
    snackbarHostState: SnackbarHostState
) {
    // 저장·취소로 editor가 null이 된 뒤에도 내려가는 동안 그릴 마지막 내용
    var shownEditor by remember { mutableStateOf(editor) }
    if (editor != null) shownEditor = editor
    // 저장 중에는 ViewModel이 닫기를 무시하므로 시트만 먼저 내려가지 않게 막는다
    val canHide by rememberUpdatedState(editor?.isSaving != true)
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || canHide }
    )
    LaunchedEffect(editor == null) {
        if (editor == null && shownEditor != null) {
            sheetState.hide()
            shownEditor = null
        }
    }

    shownEditor?.let { shown ->
        ModalBottomSheet(
            onDismissRequest = { onIntent(CategoryManageIntent.EditorDismissed) },
            sheetState = sheetState,
            // 아이콘 칸을 스크롤하다가 시트가 닫혀 입력한 내용이 사라지지 않게 끌어서 닫기는 끈다
            sheetGesturesEnabled = false,
            dragHandle = null
        ) {
            CategoryEditorContent(
                editor = shown,
                onIntent = onIntent,
                snackbarHostState = snackbarHostState
            )
        }
    }
}

/** 제목, 스크롤되는 입력 칸, 늘 보이는 버튼. 유형은 보고 있는 탭을 따른다 */
@Composable
private fun CategoryEditorContent(
    editor: CategoryEditorState,
    onIntent: (CategoryManageIntent) -> Unit,
    snackbarHostState: SnackbarHostState
) {
    val titleRes = if (editor.isNew) R.string.category_add else R.string.category_edit
    val scrollState = rememberScrollState()
    Column(modifier = Modifier.padding(horizontal = 20.dp)) {
        Text(
            text = stringResource(titleRes),
            modifier = Modifier
                .padding(top = 24.dp, bottom = 16.dp)
                .semantics { heading() },
            style = MaterialTheme.typography.titleLarge
        )
        // 키보드가 올라오거나 글꼴이 크면 입력 칸만 줄어 스크롤되고 버튼은 늘 보인다
        Box(modifier = Modifier.weight(1f, fill = false)) {
            CategoryEditorFields(
                editor = editor,
                onIntent = onIntent,
                modifier = Modifier
                    .fadeBottomWhenMore(scrollState)
                    .verticalScroll(scrollState)
            )
            SnackbarHost(snackbarHostState, Modifier.align(Alignment.BottomCenter))
        }
        EditorButtons(editor = editor, onIntent = onIntent)
    }
}

@Composable
private fun CategoryEditorFields(
    editor: CategoryEditorState,
    onIntent: (CategoryManageIntent) -> Unit,
    modifier: Modifier = Modifier
) {
    val errorText = when (editor.nameError) {
        CategoryNameError.EMPTY -> stringResource(R.string.category_name_empty)
        CategoryNameError.DUPLICATE -> stringResource(R.string.category_name_duplicate)
        null -> null
    }
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        EditorPreview(editor)
        OutlinedTextField(
            value = editor.name,
            onValueChange = { onIntent(CategoryManageIntent.EditorNameChanged(it)) },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.category_name_label)) },
            isError = errorText != null,
            supportingText = errorText?.let { text -> { Text(text) } },
            singleLine = true
        )
        Text(
            text = stringResource(R.string.category_icon_label),
            style = MaterialTheme.typography.labelLarge
        )
        OptionGrid(categoryIcons.entries.toList()) { (icon, spec), cellModifier ->
            IconOption(
                spec = spec,
                selected = icon == editor.icon,
                onClick = { onIntent(CategoryManageIntent.EditorIconSelected(icon)) },
                modifier = cellModifier
            )
        }
        Text(
            text = stringResource(R.string.category_color_label),
            style = MaterialTheme.typography.labelLarge
        )
        OptionGrid(categoryColorPalette) { color, cellModifier ->
            ColorOption(
                color = color,
                selected = color == editor.color,
                onClick = { onIntent(CategoryManageIntent.EditorColorSelected(color)) },
                modifier = cellModifier
            )
        }
    }
}

/** 아래에 내용이 더 있으면 끝을 흐리게 해 스크롤할 수 있음을 알린다 */
private fun Modifier.fadeBottomWhenMore(scrollState: ScrollState): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        if (scrollState.canScrollForward) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Black, Color.Transparent),
                    startY = size.height - 32.dp.toPx(),
                    endY = size.height
                ),
                blendMode = BlendMode.DstIn
            )
        }
    }

/** 목록에 보일 모습. 이름이 비어 있으면 "이름"을 흐리게 보여 준다 */
@Composable
private fun EditorPreview(editor: CategoryEditorState) {
    val name = editor.name.ifBlank { stringResource(R.string.category_name_label) }
    // 화면에는 글자를 두지 않지만, 스크린리더로는 무엇인지 알 수 없으므로 "미리보기"를 붙여 읽는다
    val description = stringResource(R.string.category_preview_description, name)
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { contentDescription = description }
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CategoryIcon(icon = editor.icon, color = editor.color)
            CategoryIconSpacer()
            Text(
                text = name,
                modifier = Modifier.weight(1f),
                color = if (editor.name.isBlank()) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge
            )
        }
    }
}

/**
 * 아이콘·색상 선택지를 한 줄에 7개씩 가로를 채워 늘어놓는다. 두 칸의 세로줄이 맞고 색상 14개는 두 줄이 된다.
 *
 * 시트 본문과 따로 스크롤되지 않도록 Lazy 목록을 쓰지 않고 모두 펼친다.
 */
@Composable
private fun <T> OptionGrid(
    items: List<T>,
    option: @Composable (item: T, modifier: Modifier) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().selectableGroup()) {
        items.chunked(OPTIONS_PER_ROW).forEach { rowItems ->
            Row {
                rowItems.forEach { item -> option(item, Modifier.weight(1f).height(48.dp)) }
                // 마지막 줄도 칸 너비가 같도록 빈 자리를 채운다
                val emptyCells = OPTIONS_PER_ROW - rowItems.size
                if (emptyCells > 0) Spacer(Modifier.weight(emptyCells.toFloat()))
            }
        }
    }
}

@Composable
private fun IconOption(
    spec: CategoryIconSpec,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val name = stringResource(spec.nameRes)
    val scope = rememberCoroutineScope()
    val scale = remember { Animatable(1f) }
    OptionCell(
        name = name,
        selected = selected,
        onClick = {
            onClick()
            // 살짝 커졌다 돌아온다. 기기에서 애니메이션을 끄면 바로 끝난다
            scope.launch {
                scale.animateTo(PICKED_ICON_SCALE, tween(durationMillis = 100))
                scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy))
            }
        },
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(spec.drawableRes),
                contentDescription = null,
                modifier = Modifier
                    .size(22.dp)
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                    },
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ColorOption(
    color: Long,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val name = categoryColorNameRes(color)?.let { stringResource(it) }
    OptionCell(name = name, selected = selected, onClick = onClick, modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(color), CircleShape)
                // 밝은 색도 라이트 배경에서 모양이 보이게 얇은 외곽선을 두른다
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
        )
    }
}

/**
 * 선택지 한 칸. 칸 전체를 누를 수 있고 보이는 원은 테두리까지 44dp다. 고른 것은 테두리를 둘러 표시한다.
 *
 * 눌림 효과는 칸 모양(네모)이 아니라 원 안에만 그린다.
 */
@Composable
private fun OptionCell(
    name: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .selectable(
                selected = selected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick
            )
            .semantics { if (name != null) contentDescription = name },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .indication(interactionSource, LocalIndication.current)
                .border(2.dp, borderColor, CircleShape)
                .padding(4.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun EditorButtons(editor: CategoryEditorState, onIntent: (CategoryManageIntent) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // 새 카테고리는 아직 저장 전이라 지울 것이 없다
        if (!editor.isNew) {
            TextButton(
                onClick = { onIntent(CategoryManageIntent.EditorDeleteClicked) },
                enabled = !editor.isSaving
            ) {
                Text(
                    text = stringResource(R.string.action_delete),
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        Spacer(Modifier.weight(1f))
        TextButton(onClick = { onIntent(CategoryManageIntent.EditorDismissed) }) {
            Text(stringResource(R.string.action_cancel))
        }
        Button(
            onClick = { onIntent(CategoryManageIntent.EditorSaveClicked) },
            enabled = !editor.isSaving,
            colors = mainButtonColors()
        ) {
            Text(stringResource(R.string.action_save))
        }
    }
}

/** 아이콘·색상을 한 줄에 놓는 수 */
private const val OPTIONS_PER_ROW = 7

/** 아이콘을 고를 때 커지는 정도 */
private const val PICKED_ICON_SCALE = 1.25f

@Preview(name = "카테고리 추가", uiMode = Configuration.UI_MODE_NIGHT_NO)
@Composable
private fun CategoryEditorNewPreview() {
    CashNoteTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            CategoryEditorContent(
                editor = CategoryEditorState(name = "반려동물", color = 0xFF4DB6AC, icon = "pet"),
                onIntent = {},
                snackbarHostState = remember { SnackbarHostState() }
            )
        }
    }
}

@Preview(name = "카테고리 수정", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CategoryEditorEditPreview() {
    CashNoteTheme {
        Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
            CategoryEditorContent(
                editor = CategoryEditorState(
                    categoryId = 1,
                    name = "식비",
                    color = 0xFFFF8A65,
                    icon = "food",
                    nameError = CategoryNameError.DUPLICATE
                ),
                onIntent = {},
                snackbarHostState = remember { SnackbarHostState() }
            )
        }
    }
}
