package com.example.hamkit.ui.cw

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.hamkit.R
import com.example.hamkit.ui.theme.LocalCardAlpha
import com.example.hamkit.ui.theme.Radii
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.ProgressIndicatorDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

data class TutorialLesson(
    val id: Int,
    val title: String,
    val description: String,
    val progress: Float,
    val totalLessons: Int = 1,
    val completedLessons: Int = 0
)

/** 课程图标：Miuix / Material 两套列表共用。 */
internal fun tutorialCourseIcon(courseId: Int): ImageVector = when (courseId) {
    1 -> Icons.Rounded.School
    2 -> Icons.Rounded.TextFields
    3 -> Icons.Rounded.RecordVoiceOver
    else -> Icons.Rounded.Article
}

/**
 * 四门课程的展示数据（标题、描述、进度换算），两套风格共用同一份定义，
 * 避免课程数量、文案或进度算法出现分叉。
 */
@Composable
internal fun rememberTutorialLessons(courseProgress: Map<Int, Float>): List<TutorialLesson> {
    val definitions = listOf(
        Triple(1, stringResource(R.string.koch_course), stringResource(R.string.cw_koch_course_desc)) to 26,
        Triple(2, stringResource(R.string.code_group), stringResource(R.string.cw_code_group_desc)) to 10,
        Triple(3, stringResource(R.string.callsign_training), stringResource(R.string.cw_callsign_desc)) to 10,
        Triple(4, stringResource(R.string.text_training), stringResource(R.string.cw_text_training_desc)) to 10
    )
    return definitions.map { (info, total) ->
        val (id, title, desc) = info
        val progress = (courseProgress[id] ?: 0f).coerceIn(0f, 1f)
        TutorialLesson(
            id = id,
            title = title,
            description = desc,
            progress = progress,
            totalLessons = total,
            completedLessons = (progress * total).toInt().coerceAtMost(total)
        )
    }
}

/** 教程课程列表的 Miuix（MIUI）风格实现。 */
@Composable
fun TutorialListScreenMiuix(
    onLessonClick: (Int) -> Unit,
    courseProgress: Map<Int, Float> = emptyMap(),
    contentPadding: PaddingValues
) {
    val lessons = rememberTutorialLessons(courseProgress)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(contentPadding),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(lessons, key = { it.id }) { lesson ->
            TutorialLessonItemMiuix(
                lesson = lesson,
                onClick = { onLessonClick(lesson.id) }
            )
        }
    }
}

@Composable
private fun TutorialLessonItemMiuix(
    lesson: TutorialLesson,
    onClick: () -> Unit
) {
    val finished = lesson.progress >= 0.999f
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.defaultColors(
            color = MiuixTheme.colorScheme.surface.copy(alpha = LocalCardAlpha.current),
            contentColor = MiuixTheme.colorScheme.onSurface
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(Radii.Control))
                    .background(MiuixTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = tutorialCourseIcon(lesson.id),
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = lesson.title,
                        style = MiuixTheme.textStyles.title4,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    if (finished) {
                        Text(
                            text = stringResource(R.string.completed),
                            style = MiuixTheme.textStyles.footnote2,
                            fontWeight = FontWeight.Bold,
                            color = MiuixTheme.colorScheme.primary
                        )
                    }
                }
                Text(
                    text = lesson.description,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary,
                    modifier = Modifier.padding(top = 2.dp)
                )
                Text(
                    text = stringResource(
                        R.string.cw_lesson_percent_format,
                        lesson.completedLessons,
                        lesson.totalLessons,
                        (lesson.progress * 100).toInt()
                    ),
                    style = MiuixTheme.textStyles.footnote2,
                    color = MiuixTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 6.dp)
                )
                LinearProgressIndicator(
                    progress = lesson.progress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    colors = ProgressIndicatorDefaults.progressIndicatorColors(
                        foregroundColor = MiuixTheme.colorScheme.primary,
                        backgroundColor = MiuixTheme.colorScheme.surfaceVariant
                    )
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.onSurfaceSecondary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
