package com.example.ui.icons

import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

private var _iconRestoreFromTrash: ImageVector? = null
internal fun buildRestoreFromTrash(): ImageVector {
    _iconRestoreFromTrash?.let { return it }
    val built = materialIcon(name = "Filled.RestoreFromTrash") {
        materialPath {
            moveTo(19f, 4f)
            horizontalLineToRelative(-3.5f)
            lineToRelative(-1f, -1f)
            horizontalLineToRelative(-5f)
            lineToRelative(-1f, 1f)
            lineTo(5f, 4f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(14f)
            close()
            moveTo(6f, 7f)
            verticalLineToRelative(12f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(8f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            lineTo(18f, 7f)
            lineTo(6f, 7f)
            close()
            moveTo(14f, 14f)
            verticalLineToRelative(4f)
            horizontalLineToRelative(-4f)
            verticalLineToRelative(-4f)
            lineTo(8f, 14f)
            lineToRelative(4f, -4f)
            lineToRelative(4f, 4f)
            horizontalLineToRelative(-2f)
            close()
        }
    }
    _iconRestoreFromTrash = built
    return built
}

private var _iconSchedule: ImageVector? = null
internal fun buildSchedule(): ImageVector {
    _iconSchedule?.let { return it }
    val built = materialIcon(name = "Filled.Schedule") {
        materialPath {
            moveTo(11.99f, 2f)
            curveTo(6.47f, 2f, 2f, 6.48f, 2f, 12f)
            reflectiveCurveToRelative(4.47f, 10f, 9.99f, 10f)
            curveTo(17.52f, 22f, 22f, 17.52f, 22f, 12f)
            reflectiveCurveTo(17.52f, 2f, 11.99f, 2f)
            close()
            moveTo(12f, 20f)
            curveToRelative(-4.42f, 0f, -8f, -3.58f, -8f, -8f)
            reflectiveCurveToRelative(3.58f, -8f, 8f, -8f)
            reflectiveCurveToRelative(8f, 3.58f, 8f, 8f)
            reflectiveCurveToRelative(-3.58f, 8f, -8f, 8f)
            close()
        }
        materialPath {
            moveTo(12.5f, 7f)
            horizontalLineTo(11f)
            verticalLineToRelative(6f)
            lineToRelative(5.25f, 3.15f)
            lineToRelative(0.75f, -1.23f)
            lineToRelative(-4.5f, -2.67f)
            close()
        }
    }
    _iconSchedule = built
    return built
}

private var _iconSecurity: ImageVector? = null
internal fun buildSecurity(): ImageVector {
    _iconSecurity?.let { return it }
    val built = materialIcon(name = "Filled.Security") {
        materialPath {
            moveTo(12f, 1f)
            lineTo(3f, 5f)
            verticalLineToRelative(6f)
            curveToRelative(0f, 5.55f, 3.84f, 10.74f, 9f, 12f)
            curveToRelative(5.16f, -1.26f, 9f, -6.45f, 9f, -12f)
            lineTo(21f, 5f)
            lineToRelative(-9f, -4f)
            close()
            moveTo(12f, 11.99f)
            horizontalLineToRelative(7f)
            curveToRelative(-0.53f, 4.12f, -3.28f, 7.79f, -7f, 8.94f)
            lineTo(12f, 12f)
            lineTo(5f, 12f)
            lineTo(5f, 6.3f)
            lineToRelative(7f, -3.11f)
            verticalLineToRelative(8.8f)
            close()
        }
    }
    _iconSecurity = built
    return built
}

private var _iconShoppingBag: ImageVector? = null
internal fun buildShoppingBag(): ImageVector {
    _iconShoppingBag?.let { return it }
    val built = materialIcon(name = "Filled.ShoppingBag") {
        materialPath {
            moveTo(18f, 6f)
            horizontalLineToRelative(-2f)
            curveToRelative(0f, -2.21f, -1.79f, -4f, -4f, -4f)
            reflectiveCurveTo(8f, 3.79f, 8f, 6f)
            horizontalLineTo(6f)
            curveTo(4.9f, 6f, 4f, 6.9f, 4f, 8f)
            verticalLineToRelative(12f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(12f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(8f)
            curveTo(20f, 6.9f, 19.1f, 6f, 18f, 6f)
            close()
            moveTo(10f, 10f)
            curveToRelative(0f, 0.55f, -0.45f, 1f, -1f, 1f)
            reflectiveCurveToRelative(-1f, -0.45f, -1f, -1f)
            verticalLineTo(8f)
            horizontalLineToRelative(2f)
            verticalLineTo(10f)
            close()
            moveTo(12f, 4f)
            curveToRelative(1.1f, 0f, 2f, 0.9f, 2f, 2f)
            horizontalLineToRelative(-4f)
            curveTo(10f, 4.9f, 10.9f, 4f, 12f, 4f)
            close()
            moveTo(16f, 10f)
            curveToRelative(0f, 0.55f, -0.45f, 1f, -1f, 1f)
            reflectiveCurveToRelative(-1f, -0.45f, -1f, -1f)
            verticalLineTo(8f)
            horizontalLineToRelative(2f)
            verticalLineTo(10f)
            close()
        }
    }
    _iconShoppingBag = built
    return built
}

private var _iconSort: ImageVector? = null
internal fun buildSort(): ImageVector {
    _iconSort?.let { return it }
    val built = materialIcon(name = "Filled.Sort", autoMirror = true) {
        materialPath {
            moveTo(3f, 18f)
            horizontalLineToRelative(6f)
            verticalLineToRelative(-2f)
            lineTo(3f, 16f)
            verticalLineToRelative(2f)
            close()
            moveTo(3f, 6f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(18f)
            lineTo(21f, 6f)
            lineTo(3f, 6f)
            close()
            moveTo(3f, 13f)
            horizontalLineToRelative(12f)
            verticalLineToRelative(-2f)
            lineTo(3f, 11f)
            verticalLineToRelative(2f)
            close()
        }
    }
    _iconSort = built
    return built
}

private var _iconSpa: ImageVector? = null
internal fun buildSpa(): ImageVector {
    _iconSpa?.let { return it }
    val built = materialIcon(name = "Filled.Spa") {
        materialPath {
            moveTo(8.55f, 12f)
            curveToRelative(-1.07f, -0.71f, -2.25f, -1.27f, -3.53f, -1.61f)
            curveToRelative(1.28f, 0.34f, 2.46f, 0.9f, 3.53f, 1.61f)
            close()
            moveTo(18.98f, 10.39f)
            curveToRelative(-1.29f, 0.34f, -2.49f, 0.91f, -3.57f, 1.64f)
            curveToRelative(1.08f, -0.73f, 2.28f, -1.3f, 3.57f, -1.64f)
            close()
        }
        materialPath {
            moveTo(15.49f, 9.63f)
            curveToRelative(-0.18f, -2.79f, -1.31f, -5.51f, -3.43f, -7.63f)
            curveToRelative(-2.14f, 2.14f, -3.32f, 4.86f, -3.55f, 7.63f)
            curveToRelative(1.28f, 0.68f, 2.46f, 1.56f, 3.49f, 2.63f)
            curveToRelative(1.03f, -1.06f, 2.21f, -1.94f, 3.49f, -2.63f)
            close()
            moveTo(8.99f, 12.28f)
            curveToRelative(-0.14f, -0.1f, -0.3f, -0.19f, -0.45f, -0.29f)
            curveToRelative(0.15f, 0.11f, 0.31f, 0.19f, 0.45f, 0.29f)
            close()
            moveTo(15.41f, 12.03f)
            curveToRelative(-0.13f, 0.09f, -0.27f, 0.16f, -0.4f, 0.26f)
            curveToRelative(0.13f, -0.1f, 0.27f, -0.17f, 0.4f, -0.26f)
            close()
            moveTo(12f, 15.45f)
            curveTo(9.85f, 12.17f, 6.18f, 10f, 2f, 10f)
            curveToRelative(0f, 5.32f, 3.36f, 9.82f, 8.03f, 11.49f)
            curveToRelative(0.63f, 0.23f, 1.29f, 0.4f, 1.97f, 0.51f)
            curveToRelative(0.68f, -0.12f, 1.33f, -0.29f, 1.97f, -0.51f)
            curveTo(18.64f, 19.82f, 22f, 15.32f, 22f, 10f)
            curveToRelative(-4.18f, 0f, -7.85f, 2.17f, -10f, 5.45f)
            close()
        }
    }
    _iconSpa = built
    return built
}

private var _iconSpeakerNotes: ImageVector? = null
internal fun buildSpeakerNotes(): ImageVector {
    _iconSpeakerNotes?.let { return it }
    val built = materialIcon(name = "Filled.SpeakerNotes") {
        materialPath {
            moveTo(20f, 2f)
            lineTo(4f, 2f)
            curveToRelative(-1.1f, 0f, -1.99f, 0.9f, -1.99f, 2f)
            lineTo(2f, 22f)
            lineToRelative(4f, -4f)
            horizontalLineToRelative(14f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            lineTo(22f, 4f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            close()
            moveTo(8f, 14f)
            lineTo(6f, 14f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(2f)
            close()
            moveTo(8f, 11f)
            lineTo(6f, 11f)
            lineTo(6f, 9f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(2f)
            close()
            moveTo(8f, 8f)
            lineTo(6f, 8f)
            lineTo(6f, 6f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(2f)
            close()
            moveTo(15f, 14f)
            horizontalLineToRelative(-5f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(5f)
            verticalLineToRelative(2f)
            close()
            moveTo(18f, 11f)
            horizontalLineToRelative(-8f)
            lineTo(10f, 9f)
            horizontalLineToRelative(8f)
            verticalLineToRelative(2f)
            close()
            moveTo(18f, 8f)
            horizontalLineToRelative(-8f)
            lineTo(10f, 6f)
            horizontalLineToRelative(8f)
            verticalLineToRelative(2f)
            close()
        }
    }
    _iconSpeakerNotes = built
    return built
}

private var _iconStarBorder: ImageVector? = null
internal fun buildStarBorder(): ImageVector {
    _iconStarBorder?.let { return it }
    val built = materialIcon(name = "Filled.StarBorder") {
        materialPath {
            moveTo(22f, 9.24f)
            lineToRelative(-7.19f, -0.62f)
            lineTo(12f, 2f)
            lineTo(9.19f, 8.63f)
            lineTo(2f, 9.24f)
            lineToRelative(5.46f, 4.73f)
            lineTo(5.82f, 21f)
            lineTo(12f, 17.27f)
            lineTo(18.18f, 21f)
            lineToRelative(-1.63f, -7.03f)
            lineTo(22f, 9.24f)
            close()
            moveTo(12f, 15.4f)
            lineToRelative(-3.76f, 2.27f)
            lineToRelative(1f, -4.28f)
            lineToRelative(-3.32f, -2.88f)
            lineToRelative(4.38f, -0.38f)
            lineTo(12f, 6.1f)
            lineToRelative(1.71f, 4.04f)
            lineToRelative(4.38f, 0.38f)
            lineToRelative(-3.32f, 2.88f)
            lineToRelative(1f, 4.28f)
            lineTo(12f, 15.4f)
            close()
        }
    }
    _iconStarBorder = built
    return built
}

private var _iconStop: ImageVector? = null
internal fun buildStop(): ImageVector {
    _iconStop?.let { return it }
    val built = materialIcon(name = "Filled.Stop") {
        materialPath {
            moveTo(6f, 6f)
            horizontalLineToRelative(12f)
            verticalLineToRelative(12f)
            horizontalLineTo(6f)
            close()
        }
    }
    _iconStop = built
    return built
}

private var _iconSync: ImageVector? = null
internal fun buildSync(): ImageVector {
    _iconSync?.let { return it }
    val built = materialIcon(name = "Filled.Sync") {
        materialPath {
            moveTo(12f, 4f)
            lineTo(12f, 1f)
            lineTo(8f, 5f)
            lineToRelative(4f, 4f)
            lineTo(12f, 6f)
            curveToRelative(3.31f, 0f, 6f, 2.69f, 6f, 6f)
            curveToRelative(0f, 1.01f, -0.25f, 1.97f, -0.7f, 2.8f)
            lineToRelative(1.46f, 1.46f)
            curveTo(19.54f, 15.03f, 20f, 13.57f, 20f, 12f)
            curveToRelative(0f, -4.42f, -3.58f, -8f, -8f, -8f)
            close()
            moveTo(12f, 18f)
            curveToRelative(-3.31f, 0f, -6f, -2.69f, -6f, -6f)
            curveToRelative(0f, -1.01f, 0.25f, -1.97f, 0.7f, -2.8f)
            lineTo(5.24f, 7.74f)
            curveTo(4.46f, 8.97f, 4f, 10.43f, 4f, 12f)
            curveToRelative(0f, 4.42f, 3.58f, 8f, 8f, 8f)
            verticalLineToRelative(3f)
            lineToRelative(4f, -4f)
            lineToRelative(-4f, -4f)
            verticalLineToRelative(3f)
            close()
        }
    }
    _iconSync = built
    return built
}

private var _iconSystemUpdate: ImageVector? = null
internal fun buildSystemUpdate(): ImageVector {
    _iconSystemUpdate?.let { return it }
    val built = materialIcon(name = "Filled.SystemUpdate") {
        materialPath {
            moveTo(17f, 1.01f)
            lineTo(7f, 1f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
            verticalLineToRelative(18f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(10f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            lineTo(19f, 3f)
            curveToRelative(0f, -1.1f, -0.9f, -1.99f, -2f, -1.99f)
            close()
            moveTo(17f, 19f)
            lineTo(7f, 19f)
            lineTo(7f, 5f)
            horizontalLineToRelative(10f)
            verticalLineToRelative(14f)
            close()
            moveTo(16f, 13f)
            horizontalLineToRelative(-3f)
            lineTo(13f, 8f)
            horizontalLineToRelative(-2f)
            verticalLineToRelative(5f)
            lineTo(8f, 13f)
            lineToRelative(4f, 4f)
            lineToRelative(4f, -4f)
            close()
        }
    }
    _iconSystemUpdate = built
    return built
}

