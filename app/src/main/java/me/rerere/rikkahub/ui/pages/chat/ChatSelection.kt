package me.rerere.rikkahub.ui.pages.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import me.rerere.hugeicons.HugeIcons
import me.rerere.hugeicons.stroke.Cancel01
import me.rerere.hugeicons.stroke.Tick01
import me.rerere.rikkahub.R
import me.rerere.ui.components.Tooltip
import kotlin.uuid.Uuid

/**
 * 消息多选（用于导出）的状态。放在外面是为了让顶栏菜单也能直接进入多选。
 */
@Stable
class ChatSelectionState {
    var selecting by mutableStateOf(false)
    val selectedItems = mutableStateListOf<Uuid>()

    fun start(ids: List<Uuid>) {
        selectedItems.clear()
        selectedItems.addAll(ids)
        selecting = true
    }

    fun cancel() {
        selecting = false
        selectedItems.clear()
    }

    fun isAllSelected(ids: List<Uuid>): Boolean =
        selectedItems.isNotEmpty() && ids.all { it in selectedItems }

    // 全部选中时清空，否则补齐成全选
    fun toggleAll(ids: List<Uuid>) {
        val allSelected = isAllSelected(ids)
        selectedItems.clear()
        if (!allSelected) {
            selectedItems.addAll(ids)
        }
    }
}

@Composable
fun rememberChatSelectionState(): ChatSelectionState = remember { ChatSelectionState() }

/**
 * 对话地图（概览页）的批量编辑状态：从顶栏菜单进入编辑后，可以勾选多轮对话一起删除。
 * 选中项存的是每轮第一张卡片的 id。
 */
@Stable
class ChatPreviewEditState {
    var editing by mutableStateOf(false)
    val selectedIds = mutableStateListOf<Uuid>()

    // 连选：点第一个卡片记锚点，再点第二个，两者之间的卡片（含两端）全部选上
    var rangeSelecting by mutableStateOf(false)
        private set

    // 连选的起点，第一次点击时记下
    private var rangeAnchor by mutableStateOf<Uuid?>(null)

    fun start() {
        selectedIds.clear()
        rangeSelecting = false
        rangeAnchor = null
        editing = true
    }

    fun cancel() {
        editing = false
        selectedIds.clear()
        rangeSelecting = false
        rangeAnchor = null
    }

    fun isSelected(id: Uuid): Boolean = id in selectedIds

    fun toggle(id: Uuid) {
        if (!selectedIds.remove(id)) {
            selectedIds.add(id)
        }
    }

    // 开/关连选；切换时把上次的锚点清掉
    fun toggleRangeSelect() {
        rangeSelecting = !rangeSelecting
        rangeAnchor = null
    }

    /** 卡片被点：连选模式走区间选择，平时就是普通勾选/取消 */
    fun onItemClick(allIds: List<Uuid>, id: Uuid) {
        if (rangeSelecting) selectRange(allIds, id) else toggle(id)
    }

    // [allIds] 是当前列表的顺序（搜索结果），区间按这个顺序取
    private fun selectRange(allIds: List<Uuid>, id: Uuid) {
        val anchor = rangeAnchor
        if (anchor == null) {
            // 第一次点击：记起点，起点也算选中
            rangeAnchor = id
            if (!selectedIds.contains(id)) selectedIds.add(id)
            return
        }
        val from = allIds.indexOf(anchor)
        val to = allIds.indexOf(id)
        if (from == -1 || to == -1) {
            // 列表变了（搜索/删掉了），锚点失效，把这次当成新的起点
            rangeAnchor = id
            if (!selectedIds.contains(id)) selectedIds.add(id)
            return
        }
        val start = minOf(from, to)
        val end = maxOf(from, to)
        for (i in start..end) {
            val item = allIds[i]
            if (!selectedIds.contains(item)) selectedIds.add(item)
        }
        // 区间选完就退出连选，后续点击回到普通勾选
        rangeSelecting = false
        rangeAnchor = null
    }

    fun isAllSelected(ids: List<Uuid>): Boolean =
        selectedIds.isNotEmpty() && ids.all { it in selectedIds }

    // 全部选中时清空，否则补齐成全选
    fun toggleAll(ids: List<Uuid>) {
        val allSelected = isAllSelected(ids)
        selectedIds.clear()
        if (!allSelected) {
            selectedIds.addAll(ids)
        }
    }
}

@Composable
fun rememberChatPreviewEditState(): ChatPreviewEditState = remember { ChatPreviewEditState() }

/**
 * 多选时浮在底部的工具栏：取消、全选/取消全选、确认。
 */
@Composable
internal fun ChatSelectionToolbar(
    state: ChatSelectionState,
    allIds: List<Uuid>,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = state.selecting,
        modifier = modifier,
        enter = slideInVertically(
            initialOffsetY = { it * 2 },
        ),
        exit = slideOutVertically(
            targetOffsetY = { it * 2 },
        ),
    ) {
        // 进入多选只是底部多出一条工具栏，读屏用户察觉不到；标成窗格让 TalkBack 出现时播报
        val paneName = stringResource(R.string.chat_page_select_messages_to_export)
        HorizontalFloatingToolbar(
            expanded = true,
            modifier = Modifier.semantics { paneTitle = paneName },
        ) {
            Tooltip(
                tooltip = {
                    Text(stringResource(R.string.chat_page_clear_selection))
                }
            ) {
                IconButton(onClick = { state.cancel() }) {
                    Icon(HugeIcons.Cancel01, stringResource(R.string.chat_page_clear_selection))
                }
            }
            // 图标看不出是全选，直接写文字；全部选中时变成取消全选
            TextButton(onClick = { state.toggleAll(allIds) }) {
                Text(
                    stringResource(
                        if (state.isAllSelected(allIds)) R.string.chat_page_deselect_all
                        else R.string.chat_page_select_all
                    )
                )
            }
            Tooltip(
                tooltip = {
                    Text(stringResource(R.string.confirm))
                }
            ) {
                FilledIconButton(onClick = onConfirm) {
                    Icon(HugeIcons.Tick01, stringResource(R.string.confirm))
                }
            }
        }
    }
}
