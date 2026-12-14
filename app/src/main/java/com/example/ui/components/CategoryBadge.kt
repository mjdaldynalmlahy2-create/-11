package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.common.CategoryIconMapper

/**
 * Rich, layered semantic badge combining a tinted Material vector icon and a crisp
 * mini semantic glyph so items look refined and distinguishable at a glance.
 */
@Composable
fun CategoryIconBadge(
    itemName: String,
    categoryGroup: String = "",
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    shape: Shape = RoundedCornerShape(14.dp),
    showEmojiCorner: Boolean = true,
    onDarkSurface: Boolean = false
) {
    val style = remember(itemName, categoryGroup) {
        CategoryIconMapper.visualFor(itemName, categoryGroup)
    }
    val tint = if (onDarkSurface) Color.White else style.accentColor
    val bgBrush = remember(style, onDarkSurface) {
        if (onDarkSurface) {
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.14f))
            )
        } else {
            Brush.linearGradient(
                listOf(style.accentColor.copy(alpha = 0.18f), style.accentColor.copy(alpha = 0.08f))
            )
        }
    }
    val borderColor = remember(style, onDarkSurface) {
        if (onDarkSurface) {
            Color.White.copy(alpha = 0.38f)
        } else {
            style.accentColor.copy(alpha = 0.28f)
        }
    }

    Box(modifier = modifier.size(size)) {
        Surface(
            shape = shape,
            color = Color.Transparent,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .matchParentSize()
                .clip(shape)
                .background(bgBrush)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = style.vector,
                    contentDescription = itemName.ifBlank { categoryGroup.ifBlank { "مصروف" } },
                    tint = tint,
                    modifier = Modifier.size(size * 0.52f)
                )
            }
        }
        if (showEmojiCorner) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, borderColor),
                shadowElevation = 1.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 2.dp, y = 2.dp)
            ) {
                Text(
                    text = style.emoji,
                    fontSize = (size.value * 0.26f).coerceIn(10f, 14f).sp,
                    modifier = Modifier.padding(horizontal = 2.5.dp, vertical = 1.dp)
                )
            }
        }
    }
}
