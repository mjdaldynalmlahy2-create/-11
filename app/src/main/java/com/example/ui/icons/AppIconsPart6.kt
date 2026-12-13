package com.example.ui.icons

import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

private var _iconTableView: ImageVector? = null
internal fun buildTableView(): ImageVector {
    _iconTableView?.let { return it }
    val built = materialIcon(name = "Filled.TableView") {
        materialPath {
            moveTo(19f, 7f)
            horizontalLineTo(9f)
            curveTo(7.9f, 7f, 7f, 7.9f, 7f, 9f)
            verticalLineToRelative(10f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(10f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(9f)
            curveTo(21f, 7.9f, 20.1f, 7f, 19f, 7f)
            close()
            moveTo(19f, 9f)
            verticalLineToRelative(2f)
            horizontalLineTo(9f)
            verticalLineTo(9f)
            horizontalLineTo(19f)
            close()
            moveTo(13f, 15f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(2f)
            horizontalLineTo(13f)
            close()
            moveTo(15f, 17f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(-2f)
            verticalLineToRelative(-2f)
            horizontalLineTo(15f)
            close()
            moveTo(11f, 15f)
            horizontalLineTo(9f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(2f)
            verticalLineTo(15f)
            close()
            moveTo(17f, 13f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(-2f)
            verticalLineTo(13f)
            close()
            moveTo(9f, 17f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(2f)
            horizontalLineTo(9f)
            verticalLineTo(17f)
            close()
            moveTo(17f, 19f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(2f)
            horizontalLineTo(17f)
            close()
            moveTo(6f, 17f)
            horizontalLineTo(5f)
            curveToRelative(-1.1f, 0f, -2f, -0.9f, -2f, -2f)
            verticalLineTo(5f)
            curveToRelative(0f, -1.1f, 0.9f, -2f, 2f, -2f)
            horizontalLineToRelative(10f)
            curveToRelative(1.1f, 0f, 2f, 0.9f, 2f, 2f)
            verticalLineToRelative(1f)
            horizontalLineToRelative(-2f)
            verticalLineTo(5f)
            horizontalLineTo(5f)
            verticalLineToRelative(10f)
            horizontalLineToRelative(1f)
            verticalLineTo(17f)
            close()
        }
    }
    _iconTableView = built
    return built
}

private var _iconTune: ImageVector? = null
internal fun buildTune(): ImageVector {
    _iconTune?.let { return it }
    val built = materialIcon(name = "Filled.Tune") {
        materialPath {
            moveTo(3f, 17f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(6f)
            verticalLineToRelative(-2f)
            lineTo(3f, 17f)
            close()
            moveTo(3f, 5f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(10f)
            lineTo(13f, 5f)
            lineTo(3f, 5f)
            close()
            moveTo(13f, 21f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(8f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(-8f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(-2f)
            verticalLineToRelative(6f)
            horizontalLineToRelative(2f)
            close()
            moveTo(7f, 9f)
            verticalLineToRelative(2f)
            lineTo(3f, 11f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(4f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(2f)
            lineTo(9f, 9f)
            lineTo(7f, 9f)
            close()
            moveTo(21f, 13f)
            verticalLineToRelative(-2f)
            lineTo(11f, 11f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(10f)
            close()
            moveTo(15f, 9f)
            horizontalLineToRelative(2f)
            lineTo(17f, 7f)
            horizontalLineToRelative(4f)
            lineTo(21f, 5f)
            horizontalLineToRelative(-4f)
            lineTo(17f, 3f)
            horizontalLineToRelative(-2f)
            verticalLineToRelative(6f)
            close()
        }
    }
    _iconTune = built
    return built
}

private var _iconUndo: ImageVector? = null
internal fun buildUndo(): ImageVector {
    _iconUndo?.let { return it }
    val built = materialIcon(name = "Filled.Undo") {
        materialPath {
            moveTo(12.5f, 8f)
            curveToRelative(-2.65f, 0f, -5.05f, 0.99f, -6.9f, 2.6f)
            lineTo(2f, 7f)
            verticalLineToRelative(9f)
            horizontalLineToRelative(9f)
            lineToRelative(-3.62f, -3.62f)
            curveToRelative(1.39f, -1.16f, 3.16f, -1.88f, 5.12f, -1.88f)
            curveToRelative(3.54f, 0f, 6.55f, 2.31f, 7.6f, 5.5f)
            lineToRelative(2.37f, -0.78f)
            curveTo(21.08f, 11.03f, 17.15f, 8f, 12.5f, 8f)
            close()
        }
    }
    _iconUndo = built
    return built
}

private var _iconVerifiedUser: ImageVector? = null
internal fun buildVerifiedUser(): ImageVector {
    _iconVerifiedUser?.let { return it }
    val built = materialIcon(name = "Filled.VerifiedUser") {
        materialPath {
            moveTo(12f, 1f)
            lineTo(3f, 5f)
            verticalLineToRelative(6f)
            curveToRelative(0f, 5.55f, 3.84f, 10.74f, 9f, 12f)
            curveToRelative(5.16f, -1.26f, 9f, -6.45f, 9f, -12f)
            lineTo(21f, 5f)
            lineToRelative(-9f, -4f)
            close()
            moveTo(10f, 17f)
            lineToRelative(-4f, -4f)
            lineToRelative(1.41f, -1.41f)
            lineTo(10f, 14.17f)
            lineToRelative(6.59f, -6.59f)
            lineTo(18f, 9f)
            lineToRelative(-8f, 8f)
            close()
        }
    }
    _iconVerifiedUser = built
    return built
}

private var _iconVibration: ImageVector? = null
internal fun buildVibration(): ImageVector {
    _iconVibration?.let { return it }
    val built = materialIcon(name = "Filled.Vibration") {
        materialPath {
            moveTo(0f, 15f)
            horizontalLineToRelative(2f)
            lineTo(2f, 9f)
            lineTo(0f, 9f)
            verticalLineToRelative(6f)
            close()
            moveTo(3f, 17f)
            horizontalLineToRelative(2f)
            lineTo(5f, 7f)
            lineTo(3f, 7f)
            verticalLineToRelative(10f)
            close()
            moveTo(22f, 9f)
            verticalLineToRelative(6f)
            horizontalLineToRelative(2f)
            lineTo(24f, 9f)
            horizontalLineToRelative(-2f)
            close()
            moveTo(19f, 17f)
            horizontalLineToRelative(2f)
            lineTo(21f, 7f)
            horizontalLineToRelative(-2f)
            verticalLineToRelative(10f)
            close()
            moveTo(16.5f, 3f)
            horizontalLineToRelative(-9f)
            curveTo(6.67f, 3f, 6f, 3.67f, 6f, 4.5f)
            verticalLineToRelative(15f)
            curveToRelative(0f, 0.83f, 0.67f, 1.5f, 1.5f, 1.5f)
            horizontalLineToRelative(9f)
            curveToRelative(0.83f, 0f, 1.5f, -0.67f, 1.5f, -1.5f)
            verticalLineToRelative(-15f)
            curveToRelative(0f, -0.83f, -0.67f, -1.5f, -1.5f, -1.5f)
            close()
            moveTo(16f, 19f)
            lineTo(8f, 19f)
            lineTo(8f, 5f)
            horizontalLineToRelative(8f)
            verticalLineToRelative(14f)
            close()
        }
    }
    _iconVibration = built
    return built
}

private var _iconViewList: ImageVector? = null
internal fun buildViewList(): ImageVector {
    _iconViewList?.let { return it }
    val built = materialIcon(name = "Filled.ViewList", autoMirror = true) {
        materialPath {
            moveTo(3f, 14f)
            horizontalLineToRelative(4f)
            verticalLineToRelative(-4f)
            horizontalLineTo(3f)
            verticalLineTo(14f)
            close()
            moveTo(3f, 19f)
            horizontalLineToRelative(4f)
            verticalLineToRelative(-4f)
            horizontalLineTo(3f)
            verticalLineTo(19f)
            close()
            moveTo(3f, 9f)
            horizontalLineToRelative(4f)
            verticalLineTo(5f)
            horizontalLineTo(3f)
            verticalLineTo(9f)
            close()
            moveTo(8f, 14f)
            horizontalLineToRelative(13f)
            verticalLineToRelative(-4f)
            horizontalLineTo(8f)
            verticalLineTo(14f)
            close()
            moveTo(8f, 19f)
            horizontalLineToRelative(13f)
            verticalLineToRelative(-4f)
            horizontalLineTo(8f)
            verticalLineTo(19f)
            close()
            moveTo(8f, 5f)
            verticalLineToRelative(4f)
            horizontalLineToRelative(13f)
            verticalLineTo(5f)
            horizontalLineTo(8f)
            close()
        }
    }
    _iconViewList = built
    return built
}

private var _iconViewModule: ImageVector? = null
internal fun buildViewModule(): ImageVector {
    _iconViewModule?.let { return it }
    val built = materialIcon(name = "Filled.ViewModule") {
        materialPath {
            moveTo(14.67f, 5f)
            verticalLineToRelative(6.5f)
            horizontalLineTo(9.33f)
            verticalLineTo(5f)
            horizontalLineTo(14.67f)
            close()
            moveTo(15.67f, 11.5f)
            horizontalLineTo(21f)
            verticalLineTo(5f)
            horizontalLineToRelative(-5.33f)
            verticalLineTo(11.5f)
            close()
            moveTo(14.67f, 19f)
            verticalLineToRelative(-6.5f)
            horizontalLineTo(9.33f)
            verticalLineTo(19f)
            horizontalLineTo(14.67f)
            close()
            moveTo(15.67f, 12.5f)
            verticalLineTo(19f)
            horizontalLineTo(21f)
            verticalLineToRelative(-6.5f)
            horizontalLineTo(15.67f)
            close()
            moveTo(8.33f, 12.5f)
            horizontalLineTo(3f)
            verticalLineTo(19f)
            horizontalLineToRelative(5.33f)
            verticalLineTo(12.5f)
            close()
            moveTo(8.33f, 11.5f)
            verticalLineTo(5f)
            horizontalLineTo(3f)
            verticalLineToRelative(6.5f)
            horizontalLineTo(8.33f)
            close()
        }
    }
    _iconViewModule = built
    return built
}

private var _iconVisibility: ImageVector? = null
internal fun buildVisibility(): ImageVector {
    _iconVisibility?.let { return it }
    val built = materialIcon(name = "Filled.Visibility") {
        materialPath {
            moveTo(12f, 4.5f)
            curveTo(7f, 4.5f, 2.73f, 7.61f, 1f, 12f)
            curveToRelative(1.73f, 4.39f, 6f, 7.5f, 11f, 7.5f)
            reflectiveCurveToRelative(9.27f, -3.11f, 11f, -7.5f)
            curveToRelative(-1.73f, -4.39f, -6f, -7.5f, -11f, -7.5f)
            close()
            moveTo(12f, 17f)
            curveToRelative(-2.76f, 0f, -5f, -2.24f, -5f, -5f)
            reflectiveCurveToRelative(2.24f, -5f, 5f, -5f)
            reflectiveCurveToRelative(5f, 2.24f, 5f, 5f)
            reflectiveCurveToRelative(-2.24f, 5f, -5f, 5f)
            close()
            moveTo(12f, 9f)
            curveToRelative(-1.66f, 0f, -3f, 1.34f, -3f, 3f)
            reflectiveCurveToRelative(1.34f, 3f, 3f, 3f)
            reflectiveCurveToRelative(3f, -1.34f, 3f, -3f)
            reflectiveCurveToRelative(-1.34f, -3f, -3f, -3f)
            close()
        }
    }
    _iconVisibility = built
    return built
}

private var _iconVisibilityOff: ImageVector? = null
internal fun buildVisibilityOff(): ImageVector {
    _iconVisibilityOff?.let { return it }
    val built = materialIcon(name = "Filled.VisibilityOff") {
        materialPath {
            moveTo(12f, 7f)
            curveToRelative(2.76f, 0f, 5f, 2.24f, 5f, 5f)
            curveToRelative(0f, 0.65f, -0.13f, 1.26f, -0.36f, 1.83f)
            lineToRelative(2.92f, 2.92f)
            curveToRelative(1.51f, -1.26f, 2.7f, -2.89f, 3.43f, -4.75f)
            curveToRelative(-1.73f, -4.39f, -6f, -7.5f, -11f, -7.5f)
            curveToRelative(-1.4f, 0f, -2.74f, 0.25f, -3.98f, 0.7f)
            lineToRelative(2.16f, 2.16f)
            curveTo(10.74f, 7.13f, 11.35f, 7f, 12f, 7f)
            close()
            moveTo(2f, 4.27f)
            lineToRelative(2.28f, 2.28f)
            lineToRelative(0.46f, 0.46f)
            curveTo(3.08f, 8.3f, 1.78f, 10.02f, 1f, 12f)
            curveToRelative(1.73f, 4.39f, 6f, 7.5f, 11f, 7.5f)
            curveToRelative(1.55f, 0f, 3.03f, -0.3f, 4.38f, -0.84f)
            lineToRelative(0.42f, 0.42f)
            lineTo(19.73f, 22f)
            lineTo(21f, 20.73f)
            lineTo(3.27f, 3f)
            lineTo(2f, 4.27f)
            close()
            moveTo(7.53f, 9.8f)
            lineToRelative(1.55f, 1.55f)
            curveToRelative(-0.05f, 0.21f, -0.08f, 0.43f, -0.08f, 0.65f)
            curveToRelative(0f, 1.66f, 1.34f, 3f, 3f, 3f)
            curveToRelative(0.22f, 0f, 0.44f, -0.03f, 0.65f, -0.08f)
            lineToRelative(1.55f, 1.55f)
            curveToRelative(-0.67f, 0.33f, -1.41f, 0.53f, -2.2f, 0.53f)
            curveToRelative(-2.76f, 0f, -5f, -2.24f, -5f, -5f)
            curveToRelative(0f, -0.79f, 0.2f, -1.53f, 0.53f, -2.2f)
            close()
            moveTo(11.84f, 9.02f)
            lineToRelative(3.15f, 3.15f)
            lineToRelative(0.02f, -0.16f)
            curveToRelative(0f, -1.66f, -1.34f, -3f, -3f, -3f)
            lineToRelative(-0.17f, 0.01f)
            close()
        }
    }
    _iconVisibilityOff = built
    return built
}

