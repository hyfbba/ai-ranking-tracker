package com.hyfbba.airanking.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.hyfbba.airanking.R
import com.hyfbba.airanking.data.BoardId

/** 榜单显示名：中英文两套字符串资源，切换语言时一起换。 */
@Composable
fun boardName(board: BoardId): String = stringResource(
    when (board) {
        BoardId.TEXT -> R.string.board_text
        BoardId.AGENT -> R.string.board_agent
        BoardId.WEBDEV -> R.string.board_webdev
        BoardId.VISION -> R.string.board_vision
        BoardId.SEARCH -> R.string.board_search
        BoardId.SUPERCLUE -> R.string.board_superclue
        BoardId.OPENCOMPASS -> R.string.board_opencompass
    },
)

/** 中文习惯的日期格式：2026年12月6日。 */
fun formatChineseDate(year: Int, month: Int, day: Int): String = "${year}年${month}月${day}日"
