package com.local.lifebook.feature.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.local.lifebook.feature.focus.domain.FocusStatus
import com.local.lifebook.feature.focus.domain.FocusTimerMath
import com.local.lifebook.feature.focus.domain.FocusTimerState
import com.local.lifebook.feature.focus.timer.FocusTimerController
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

/** 只暴露迷你计时条需要的计时状态，不额外加载习惯和统计。 */
@HiltViewModel
class FocusMiniViewModel @Inject constructor(
    controller: FocusTimerController,
) : ViewModel() {
    val timer: StateFlow<FocusTimerState> = controller.state
}

/**
 * 专注计时运行中的迷你计时条：显示在底栏上方 / 二级页底部，
 * 点击直接回到沉浸式专注页，不打断计时。
 */
@Composable
fun FocusMiniTimerBar(
    timer: FocusTimerState,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val running = timer.status == FocusStatus.RUNNING
    val shape = RoundedCornerShape(24.dp)
    Surface(
        onClick = onClick,
        modifier = modifier
            .shadow(elevation = 10.dp, shape = shape, clip = false)
            .height(48.dp),
        shape = shape,
        color = Color(0xFF232729),
        contentColor = Color(0xFFF7F4EE),
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(start = 14.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(
                        color = if (running) Color(0xFFC99C6D) else Color(0xFF909A98),
                        shape = CircleShape,
                    ),
            )
            Icon(
                imageVector = Icons.Rounded.Timer,
                contentDescription = null,
                tint = Color(0xFFC99C6D),
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = if (running) "专注中" else "已暂停",
                fontSize = 13.sp,
                color = Color(0xFFD9DEDA),
                maxLines = 1,
            )
            Text(
                text = FocusTimerMath.formatTime(timer.remainingSeconds),
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFF7F4EE),
                maxLines = 1,
            )
            Text(
                text = "回到专注",
                fontSize = 12.sp,
                color = Color(0xFFC99C6D),
                maxLines = 1,
            )
        }
    }
}