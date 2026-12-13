package com.example.ui.icons

import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

private var _iconAccountBalanceWallet: ImageVector? = null
internal fun buildAccountBalanceWallet(): ImageVector {
    _iconAccountBalanceWallet?.let { return it }
    val built = materialIcon(name = "Filled.AccountBalanceWallet") {
        materialPath {
            moveTo(21f, 18f)
            verticalLineToRelative(1f)
            curveToRelative(0f, 1.1f, -0.9f, 2f, -2f, 2f)
            lineTo(5f, 21f)
            curveToRelative(-1.11f, 0f, -2f, -0.9f, -2f, -2f)
            lineTo(3f, 5f)
            curveToRelative(0f, -1.1f, 0.89f, -2f, 2f, -2f)
            horizontalLineToRelative(14f)
            curveToRelative(1.1f, 0f, 2f, 0.9f, 2f, 2f)
            verticalLineToRelative(1f)
            horizontalLineToRelative(-9f)
            curveToRelative(-1.11f, 0f, -2f, 0.9f, -2f, 2f)
            verticalLineToRelative(8f)
            curveToRelative(0f, 1.1f, 0.89f, 2f, 2f, 2f)
            horizontalLineToRelative(9f)
            close()
            moveTo(12f, 16f)
            horizontalLineToRelative(10f)
            lineTo(22f, 8f)
            lineTo(12f, 8f)
            verticalLineToRelative(8f)
            close()
            moveTo(16f, 13.5f)
            curveToRelative(-0.83f, 0f, -1.5f, -0.67f, -1.5f, -1.5f)
            reflectiveCurveToRelative(0.67f, -1.5f, 1.5f, -1.5f)
            reflectiveCurveToRelative(1.5f, 0.67f, 1.5f, 1.5f)
            reflectiveCurveToRelative(-0.67f, 1.5f, -1.5f, 1.5f)
            close()
        }
    }
    _iconAccountBalanceWallet = built
    return built
}

private var _iconAddBusiness: ImageVector? = null
internal fun buildAddBusiness(): ImageVector {
    _iconAddBusiness?.let { return it }
    val built = materialIcon(name = "Filled.AddBusiness") {
        materialPath {
            moveTo(15f, 17f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(-3f)
            horizontalLineToRelative(1f)
            verticalLineToRelative(-2f)
            lineToRelative(-1f, -5f)
            horizontalLineTo(2f)
            lineToRelative(-1f, 5f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(1f)
            verticalLineToRelative(6f)
            horizontalLineToRelative(9f)
            verticalLineToRelative(-6f)
            horizontalLineToRelative(4f)
            verticalLineTo(17f)
            close()
            moveTo(9f, 18f)
            horizontalLineTo(4f)
            verticalLineToRelative(-4f)
            horizontalLineToRelative(5f)
            verticalLineTo(18f)
            close()
        }
        materialPath {
            moveTo(2f, 4f)
            horizontalLineToRelative(15f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(-15f)
            close()
        }
        materialPath {
            moveTo(20f, 18f)
            lineToRelative(0f, -3f)
            lineToRelative(-2f, 0f)
            lineToRelative(0f, 3f)
            lineToRelative(-3f, 0f)
            lineToRelative(0f, 2f)
            lineToRelative(3f, 0f)
            lineToRelative(0f, 3f)
            lineToRelative(2f, 0f)
            lineToRelative(0f, -3f)
            lineToRelative(3f, 0f)
            lineToRelative(0f, -2f)
            close()
        }
    }
    _iconAddBusiness = built
    return built
}

private var _iconAttachFile: ImageVector? = null
internal fun buildAttachFile(): ImageVector {
    _iconAttachFile?.let { return it }
    val built = materialIcon(name = "Filled.AttachFile") {
        materialPath {
            moveTo(16.5f, 6f)
            verticalLineToRelative(11.5f)
            curveToRelative(0f, 2.21f, -1.79f, 4f, -4f, 4f)
            reflectiveCurveToRelative(-4f, -1.79f, -4f, -4f)
            verticalLineTo(5f)
            curveToRelative(0f, -1.38f, 1.12f, -2.5f, 2.5f, -2.5f)
            reflectiveCurveToRelative(2.5f, 1.12f, 2.5f, 2.5f)
            verticalLineToRelative(10.5f)
            curveToRelative(0f, 0.55f, -0.45f, 1f, -1f, 1f)
            reflectiveCurveToRelative(-1f, -0.45f, -1f, -1f)
            verticalLineTo(6f)
            horizontalLineTo(10f)
            verticalLineToRelative(9.5f)
            curveToRelative(0f, 1.38f, 1.12f, 2.5f, 2.5f, 2.5f)
            reflectiveCurveToRelative(2.5f, -1.12f, 2.5f, -2.5f)
            verticalLineTo(5f)
            curveToRelative(0f, -2.21f, -1.79f, -4f, -4f, -4f)
            reflectiveCurveTo(7f, 2.79f, 7f, 5f)
            verticalLineToRelative(12.5f)
            curveToRelative(0f, 3.04f, 2.46f, 5.5f, 5.5f, 5.5f)
            reflectiveCurveToRelative(5.5f, -2.46f, 5.5f, -5.5f)
            verticalLineTo(6f)
            horizontalLineToRelative(-1.5f)
            close()
        }
    }
    _iconAttachFile = built
    return built
}

private var _iconAutoAwesome: ImageVector? = null
internal fun buildAutoAwesome(): ImageVector {
    _iconAutoAwesome?.let { return it }
    val built = materialIcon(name = "Filled.AutoAwesome") {
        materialPath {
            moveTo(19f, 9f)
            lineToRelative(1.25f, -2.75f)
            lineTo(23f, 5f)
            lineToRelative(-2.75f, -1.25f)
            lineTo(19f, 1f)
            lineToRelative(-1.25f, 2.75f)
            lineTo(15f, 5f)
            lineToRelative(2.75f, 1.25f)
            lineTo(19f, 9f)
            close()
            moveTo(11.5f, 9.5f)
            lineTo(9f, 4f)
            lineTo(6.5f, 9.5f)
            lineTo(1f, 12f)
            lineToRelative(5.5f, 2.5f)
            lineTo(9f, 20f)
            lineToRelative(2.5f, -5.5f)
            lineTo(17f, 12f)
            lineToRelative(-5.5f, -2.5f)
            close()
            moveTo(19f, 15f)
            lineToRelative(-1.25f, 2.75f)
            lineTo(15f, 19f)
            lineToRelative(2.75f, 1.25f)
            lineTo(19f, 23f)
            lineToRelative(1.25f, -2.75f)
            lineTo(23f, 19f)
            lineToRelative(-2.75f, -1.25f)
            lineTo(19f, 15f)
            close()
        }
    }
    _iconAutoAwesome = built
    return built
}

private var _iconAutoFixHigh: ImageVector? = null
internal fun buildAutoFixHigh(): ImageVector {
    _iconAutoFixHigh?.let { return it }
    val built = materialIcon(name = "Filled.AutoFixHigh") {
        materialPath {
            moveTo(7.5f, 5.6f)
            lineTo(10f, 7f)
            lineTo(8.6f, 4.5f)
            lineTo(10f, 2f)
            lineTo(7.5f, 3.4f)
            lineTo(5f, 2f)
            lineToRelative(1.4f, 2.5f)
            lineTo(5f, 7f)
            close()
            moveTo(19.5f, 15.4f)
            lineTo(17f, 14f)
            lineToRelative(1.4f, 2.5f)
            lineTo(17f, 19f)
            lineToRelative(2.5f, -1.4f)
            lineTo(22f, 19f)
            lineToRelative(-1.4f, -2.5f)
            lineTo(22f, 14f)
            close()
            moveTo(22f, 2f)
            lineToRelative(-2.5f, 1.4f)
            lineTo(17f, 2f)
            lineToRelative(1.4f, 2.5f)
            lineTo(17f, 7f)
            lineToRelative(2.5f, -1.4f)
            lineTo(22f, 7f)
            lineToRelative(-1.4f, -2.5f)
            close()
            moveTo(14.37f, 7.29f)
            curveToRelative(-0.39f, -0.39f, -1.02f, -0.39f, -1.41f, 0f)
            lineTo(1.29f, 18.96f)
            curveToRelative(-0.39f, 0.39f, -0.39f, 1.02f, 0f, 1.41f)
            lineToRelative(2.34f, 2.34f)
            curveToRelative(0.39f, 0.39f, 1.02f, 0.39f, 1.41f, 0f)
            lineTo(16.7f, 11.05f)
            curveToRelative(0.39f, -0.39f, 0.39f, -1.02f, 0f, -1.41f)
            lineToRelative(-2.33f, -2.35f)
            close()
            moveTo(13.34f, 12.78f)
            lineToRelative(-2.12f, -2.12f)
            lineToRelative(2.44f, -2.44f)
            lineToRelative(2.12f, 2.12f)
            lineToRelative(-2.44f, 2.44f)
            close()
        }
    }
    _iconAutoFixHigh = built
    return built
}

private var _iconBackup: ImageVector? = null
internal fun buildBackup(): ImageVector {
    _iconBackup?.let { return it }
    val built = materialIcon(name = "Filled.Backup") {
        materialPath {
            moveTo(19.35f, 10.04f)
            curveTo(18.67f, 6.59f, 15.64f, 4f, 12f, 4f)
            curveTo(9.11f, 4f, 6.6f, 5.64f, 5.35f, 8.04f)
            curveTo(2.34f, 8.36f, 0f, 10.91f, 0f, 14f)
            curveToRelative(0f, 3.31f, 2.69f, 6f, 6f, 6f)
            horizontalLineToRelative(13f)
            curveToRelative(2.76f, 0f, 5f, -2.24f, 5f, -5f)
            curveToRelative(0f, -2.64f, -2.05f, -4.78f, -4.65f, -4.96f)
            close()
            moveTo(14f, 13f)
            verticalLineToRelative(4f)
            horizontalLineToRelative(-4f)
            verticalLineToRelative(-4f)
            horizontalLineTo(7f)
            lineToRelative(5f, -5f)
            lineToRelative(5f, 5f)
            horizontalLineToRelative(-3f)
            close()
        }
    }
    _iconBackup = built
    return built
}

private var _iconBarChart: ImageVector? = null
internal fun buildBarChart(): ImageVector {
    _iconBarChart?.let { return it }
    val built = materialIcon(name = "Filled.BarChart") {
        materialPath {
            moveTo(4f, 9f)
            horizontalLineToRelative(4f)
            verticalLineToRelative(11f)
            horizontalLineToRelative(-4f)
            close()
        }
        materialPath {
            moveTo(16f, 13f)
            horizontalLineToRelative(4f)
            verticalLineToRelative(7f)
            horizontalLineToRelative(-4f)
            close()
        }
        materialPath {
            moveTo(10f, 4f)
            horizontalLineToRelative(4f)
            verticalLineToRelative(16f)
            horizontalLineToRelative(-4f)
            close()
        }
    }
    _iconBarChart = built
    return built
}

private var _iconBedtime: ImageVector? = null
internal fun buildBedtime(): ImageVector {
    _iconBedtime?.let { return it }
    val built = materialIcon(name = "Filled.Bedtime") {
        materialPath {
            moveTo(12.34f, 2.02f)
            curveTo(6.59f, 1.82f, 2f, 6.42f, 2f, 12f)
            curveToRelative(0f, 5.52f, 4.48f, 10f, 10f, 10f)
            curveToRelative(3.71f, 0f, 6.93f, -2.02f, 8.66f, -5.02f)
            curveTo(13.15f, 16.73f, 8.57f, 8.55f, 12.34f, 2.02f)
            close()
        }
    }
    _iconBedtime = built
    return built
}

private var _iconBugReport: ImageVector? = null
internal fun buildBugReport(): ImageVector {
    _iconBugReport?.let { return it }
    val built = materialIcon(name = "Filled.BugReport") {
        materialPath {
            moveTo(20f, 8f)
            horizontalLineToRelative(-2.81f)
            curveToRelative(-0.45f, -0.78f, -1.07f, -1.45f, -1.82f, -1.96f)
            lineTo(17f, 4.41f)
            lineTo(15.59f, 3f)
            lineToRelative(-2.17f, 2.17f)
            curveTo(12.96f, 5.06f, 12.49f, 5f, 12f, 5f)
            curveToRelative(-0.49f, 0f, -0.96f, 0.06f, -1.41f, 0.17f)
            lineTo(8.41f, 3f)
            lineTo(7f, 4.41f)
            lineToRelative(1.62f, 1.63f)
            curveTo(7.88f, 6.55f, 7.26f, 7.22f, 6.81f, 8f)
            lineTo(4f, 8f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(2.09f)
            curveToRelative(-0.05f, 0.33f, -0.09f, 0.66f, -0.09f, 1f)
            verticalLineToRelative(1f)
            lineTo(4f, 12f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(1f)
            curveToRelative(0f, 0.34f, 0.04f, 0.67f, 0.09f, 1f)
            lineTo(4f, 16f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(2.81f)
            curveToRelative(1.04f, 1.79f, 2.97f, 3f, 5.19f, 3f)
            reflectiveCurveToRelative(4.15f, -1.21f, 5.19f, -3f)
            lineTo(20f, 18f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(-2.09f)
            curveToRelative(0.05f, -0.33f, 0.09f, -0.66f, 0.09f, -1f)
            verticalLineToRelative(-1f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(-2f)
            verticalLineToRelative(-1f)
            curveToRelative(0f, -0.34f, -0.04f, -0.67f, -0.09f, -1f)
            lineTo(20f, 10f)
            lineTo(20f, 8f)
            close()
            moveTo(14f, 16f)
            horizontalLineToRelative(-4f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(4f)
            verticalLineToRelative(2f)
            close()
            moveTo(14f, 12f)
            horizontalLineToRelative(-4f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(4f)
            verticalLineToRelative(2f)
            close()
        }
    }
    _iconBugReport = built
    return built
}

private var _iconCalendarToday: ImageVector? = null
internal fun buildCalendarToday(): ImageVector {
    _iconCalendarToday?.let { return it }
    val built = materialIcon(name = "Filled.CalendarToday") {
        materialPath {
            moveTo(20f, 3f)
            horizontalLineToRelative(-1f)
            lineTo(19f, 1f)
            horizontalLineToRelative(-2f)
            verticalLineToRelative(2f)
            lineTo(7f, 3f)
            lineTo(7f, 1f)
            lineTo(5f, 1f)
            verticalLineToRelative(2f)
            lineTo(4f, 3f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
            verticalLineToRelative(16f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(16f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            lineTo(22f, 5f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            close()
            moveTo(20f, 21f)
            lineTo(4f, 21f)
            lineTo(4f, 8f)
            horizontalLineToRelative(16f)
            verticalLineToRelative(13f)
            close()
        }
    }
    _iconCalendarToday = built
    return built
}

private var _iconCameraAlt: ImageVector? = null
internal fun buildCameraAlt(): ImageVector {
    _iconCameraAlt?.let { return it }
    val built = materialIcon(name = "Filled.CameraAlt") {
        materialPath {
            moveTo(12f, 12f)
            moveToRelative(-3.2f, 0f)
            arcToRelative(3.2f, 3.2f, 0f, true, true, 6.4f, 0f)
            arcToRelative(3.2f, 3.2f, 0f, true, true, -6.4f, 0f)
        }
        materialPath {
            moveTo(9f, 2f)
            lineTo(7.17f, 4f)
            lineTo(4f, 4f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
            verticalLineToRelative(12f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(16f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            lineTo(22f, 6f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            horizontalLineToRelative(-3.17f)
            lineTo(15f, 2f)
            lineTo(9f, 2f)
            close()
            moveTo(12f, 17f)
            curveToRelative(-2.76f, 0f, -5f, -2.24f, -5f, -5f)
            reflectiveCurveToRelative(2.24f, -5f, 5f, -5f)
            reflectiveCurveToRelative(5f, 2.24f, 5f, 5f)
            reflectiveCurveToRelative(-2.24f, 5f, -5f, 5f)
            close()
        }
    }
    _iconCameraAlt = built
    return built
}

