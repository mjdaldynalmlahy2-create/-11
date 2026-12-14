package com.example.ui.icons

import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

private var _iconBolt: ImageVector? = null
internal fun buildBolt(): ImageVector {
    _iconBolt?.let { return it }
    val built = materialIcon(name = "Filled.Bolt") {
        materialPath {
            moveTo(11f, 21f)
            horizontalLineToRelative(-1f)
            lineToRelative(1f, -7f)
            horizontalLineTo(7.5f)
            curveToRelative(-0.58f, 0f, -0.57f, -0.32f, -0.38f, -0.66f)
            curveToRelative(0.19f, -0.34f, 0.05f, -0.08f, 0.07f, -0.12f)
            curveTo(8.48f, 10.94f, 10.42f, 7.54f, 13f, 3f)
            horizontalLineToRelative(1f)
            lineToRelative(-1f, 7f)
            horizontalLineToRelative(3.5f)
            curveToRelative(0.49f, 0f, 0.56f, 0.33f, 0.47f, 0.51f)
            lineToRelative(-0.07f, 0.15f)
            curveTo(12.96f, 17.55f, 11f, 21f, 11f, 21f)
            close()
        }
    }
    _iconBolt = built
    return built
}

private var _iconDirectionsCar: ImageVector? = null
internal fun buildDirectionsCar(): ImageVector {
    _iconDirectionsCar?.let { return it }
    val built = materialIcon(name = "Filled.DirectionsCar") {
        materialPath {
            moveTo(18.92f, 6.01f)
            curveTo(18.72f, 5.42f, 18.16f, 5f, 17.5f, 5f)
            horizontalLineToRelative(-11f)
            curveToRelative(-0.66f, 0f, -1.21f, 0.42f, -1.42f, 1.01f)
            lineTo(3f, 12f)
            verticalLineToRelative(8f)
            curveToRelative(0f, 0.55f, 0.45f, 1f, 1f, 1f)
            horizontalLineToRelative(1f)
            curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1f)
            verticalLineToRelative(-1f)
            horizontalLineToRelative(12f)
            verticalLineToRelative(1f)
            curveToRelative(0f, 0.55f, 0.45f, 1f, 1f, 1f)
            horizontalLineToRelative(1f)
            curveToRelative(0.55f, 0f, 1f, -0.45f, 1f, -1f)
            verticalLineToRelative(-8f)
            lineToRelative(-2.08f, -5.99f)
            close()
            moveTo(6.5f, 16f)
            curveToRelative(-0.83f, 0f, -1.5f, -0.67f, -1.5f, -1.5f)
            reflectiveCurveTo(5.67f, 13f, 6.5f, 13f)
            reflectiveCurveToRelative(1.5f, 0.67f, 1.5f, 1.5f)
            reflectiveCurveTo(7.33f, 16f, 6.5f, 16f)
            close()
            moveTo(17.5f, 16f)
            curveToRelative(-0.83f, 0f, -1.5f, -0.67f, -1.5f, -1.5f)
            reflectiveCurveToRelative(0.67f, -1.5f, 1.5f, -1.5f)
            reflectiveCurveToRelative(1.5f, 0.67f, 1.5f, 1.5f)
            reflectiveCurveToRelative(-0.67f, 1.5f, -1.5f, 1.5f)
            close()
            moveTo(5f, 11f)
            lineToRelative(1.5f, -4.5f)
            horizontalLineToRelative(11f)
            lineTo(19f, 11f)
            horizontalLineTo(5f)
            close()
        }
    }
    _iconDirectionsCar = built
    return built
}

private var _iconLocalCafe: ImageVector? = null
internal fun buildLocalCafe(): ImageVector {
    _iconLocalCafe?.let { return it }
    val built = materialIcon(name = "Filled.LocalCafe") {
        materialPath {
            moveTo(20f, 3f)
            horizontalLineTo(4f)
            verticalLineToRelative(10f)
            curveToRelative(0f, 2.21f, 1.79f, 4f, 4f, 4f)
            horizontalLineToRelative(6f)
            curveToRelative(2.21f, 0f, 4f, -1.79f, 4f, -4f)
            verticalLineToRelative(-3f)
            horizontalLineToRelative(2f)
            curveToRelative(1.11f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(5f)
            curveToRelative(0f, -1.11f, -0.89f, -2f, -2f, -2f)
            close()
            moveTo(20f, 8f)
            horizontalLineToRelative(-2f)
            verticalLineTo(5f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(3f)
            close()
            moveTo(4f, 19f)
            horizontalLineToRelative(16f)
            verticalLineToRelative(2f)
            horizontalLineTo(4f)
            close()
        }
    }
    _iconLocalCafe = built
    return built
}

private var _iconLocalGasStation: ImageVector? = null
internal fun buildLocalGasStation(): ImageVector {
    _iconLocalGasStation?.let { return it }
    val built = materialIcon(name = "Filled.LocalGasStation") {
        materialPath {
            moveTo(19.77f, 7.23f)
            lineToRelative(0.01f, -0.01f)
            lineToRelative(-3.72f, -3.72f)
            lineTo(15f, 4.56f)
            lineToRelative(2.11f, 2.11f)
            curveToRelative(-0.94f, 0.36f, -1.61f, 1.26f, -1.61f, 2.33f)
            curveToRelative(0f, 1.38f, 1.12f, 2.5f, 2.5f, 2.5f)
            curveToRelative(0.36f, 0f, 0.69f, -0.08f, 1f, -0.21f)
            verticalLineToRelative(7.21f)
            curveToRelative(0f, 0.55f, -0.45f, 1f, -1f, 1f)
            reflectiveCurveToRelative(-1f, -0.45f, -1f, -1f)
            verticalLineTo(14f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            horizontalLineToRelative(-1f)
            verticalLineTo(5f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            horizontalLineTo(6f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
            verticalLineToRelative(16f)
            horizontalLineToRelative(10f)
            verticalLineToRelative(-7.5f)
            horizontalLineToRelative(1.5f)
            verticalLineToRelative(5f)
            curveToRelative(0f, 1.38f, 1.12f, 2.5f, 2.5f, 2.5f)
            reflectiveCurveToRelative(2.5f, -1.12f, 2.5f, -2.5f)
            verticalLineTo(9f)
            curveToRelative(0f, -0.69f, -0.28f, -1.32f, -0.73f, -1.77f)
            close()
            moveTo(12f, 10f)
            horizontalLineTo(6f)
            verticalLineTo(5f)
            horizontalLineToRelative(6f)
            verticalLineToRelative(5f)
            close()
        }
    }
    _iconLocalGasStation = built
    return built
}

private var _iconLocalPharmacy: ImageVector? = null
internal fun buildLocalPharmacy(): ImageVector {
    _iconLocalPharmacy?.let { return it }
    val built = materialIcon(name = "Filled.LocalPharmacy") {
        materialPath {
            moveTo(21f, 5f)
            horizontalLineToRelative(-2.64f)
            lineToRelative(1.14f, -3.14f)
            lineTo(17.15f, 1f)
            lineToRelative(-1.46f, 4f)
            horizontalLineTo(3f)
            verticalLineToRelative(2f)
            lineToRelative(2f, 6f)
            lineToRelative(-2f, 6f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(18f)
            verticalLineToRelative(-2f)
            lineToRelative(-2f, -6f)
            lineToRelative(2f, -6f)
            verticalLineTo(5f)
            close()
            moveTo(16f, 14f)
            horizontalLineToRelative(-3f)
            verticalLineToRelative(3f)
            horizontalLineToRelative(-2f)
            verticalLineToRelative(-3f)
            horizontalLineTo(8f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(3f)
            verticalLineTo(9f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(3f)
            horizontalLineToRelative(3f)
            verticalLineToRelative(2f)
            close()
        }
    }
    _iconLocalPharmacy = built
    return built
}

private var _iconRestaurant: ImageVector? = null
internal fun buildRestaurant(): ImageVector {
    _iconRestaurant?.let { return it }
    val built = materialIcon(name = "Filled.Restaurant") {
        materialPath {
            moveTo(11f, 9f)
            horizontalLineTo(9f)
            verticalLineTo(2f)
            horizontalLineTo(7f)
            verticalLineToRelative(7f)
            horizontalLineTo(5f)
            verticalLineTo(2f)
            horizontalLineTo(3f)
            verticalLineToRelative(7f)
            curveToRelative(0f, 2.12f, 1.66f, 3.84f, 3.75f, 3.97f)
            verticalLineTo(22f)
            horizontalLineToRelative(2.5f)
            verticalLineToRelative(-9.03f)
            curveTo(11.34f, 12.84f, 13f, 11.12f, 13f, 9f)
            verticalLineTo(2f)
            horizontalLineToRelative(-2f)
            verticalLineToRelative(7f)
            close()
            moveTo(16f, 6f)
            verticalLineToRelative(8f)
            horizontalLineToRelative(2.5f)
            verticalLineToRelative(8f)
            horizontalLineTo(21f)
            verticalLineTo(2f)
            curveToRelative(-2.76f, 0f, -5f, 2.24f, -5f, 4f)
            close()
        }
    }
    _iconRestaurant = built
    return built
}

private var _iconSchool: ImageVector? = null
internal fun buildSchool(): ImageVector {
    _iconSchool?.let { return it }
    val built = materialIcon(name = "Filled.School") {
        materialPath {
            moveTo(5f, 13.18f)
            verticalLineToRelative(4f)
            lineTo(12f, 21f)
            lineToRelative(7f, -3.82f)
            verticalLineToRelative(-4f)
            lineTo(12f, 17f)
            lineToRelative(-7f, -3.82f)
            close()
            moveTo(12f, 3f)
            lineTo(1f, 9f)
            lineToRelative(11f, 6f)
            lineToRelative(9f, -4.91f)
            verticalLineTo(17f)
            horizontalLineToRelative(2f)
            verticalLineTo(9f)
            lineTo(12f, 3f)
            close()
        }
    }
    _iconSchool = built
    return built
}

private var _iconWaterDrop: ImageVector? = null
internal fun buildWaterDrop(): ImageVector {
    _iconWaterDrop?.let { return it }
    val built = materialIcon(name = "Filled.WaterDrop") {
        materialPath {
            moveTo(12f, 2f)
            curveToRelative(-5.33f, 4.55f, -8f, 8.48f, -8f, 11.8f)
            curveToRelative(0f, 4.98f, 3.8f, 8.2f, 8f, 8.2f)
            reflectiveCurveToRelative(8f, -3.22f, 8f, -8.2f)
            curveToRelative(0f, -3.32f, -2.67f, -7.25f, -8f, -11.8f)
            close()
        }
    }
    _iconWaterDrop = built
    return built
}

private var _iconWifi: ImageVector? = null
internal fun buildWifi(): ImageVector {
    _iconWifi?.let { return it }
    val built = materialIcon(name = "Filled.Wifi") {
        materialPath {
            moveTo(1f, 9f)
            lineToRelative(2f, 2f)
            curveToRelative(4.97f, -4.97f, 13.03f, -4.97f, 18f, 0f)
            lineToRelative(2f, -2f)
            curveTo(16.93f, 2.93f, 7.08f, 2.93f, 1f, 9f)
            close()
            moveTo(9f, 17f)
            lineToRelative(3f, 3f)
            lineToRelative(3f, -3f)
            curveToRelative(-1.65f, -1.66f, -4.34f, -1.66f, -6f, 0f)
            close()
            moveTo(5f, 13f)
            lineToRelative(2f, 2f)
            curveToRelative(2.76f, -2.76f, 7.24f, -2.76f, 10f, 0f)
            lineToRelative(2f, -2f)
            curveTo(15.14f, 9.14f, 8.87f, 9.14f, 5f, 13f)
            close()
        }
    }
    _iconWifi = built
    return built
}

private var _iconTimeline: ImageVector? = null
internal fun buildTimeline(): ImageVector {
    _iconTimeline?.let { return it }
    val built = materialIcon(name = "Filled.Timeline") {
        materialPath {
            moveTo(23f, 8f)
            curveToRelative(0f, 1.1f, -0.9f, 2f, -2f, 2f)
            curveToRelative(-0.18f, 0f, -0.35f, -0.02f, -0.51f, -0.07f)
            lineToRelative(-3.56f, 3.55f)
            curveToRelative(0.05f, 0.16f, 0.07f, 0.34f, 0.07f, 0.52f)
            curveToRelative(0f, 1.1f, -0.9f, 2f, -2f, 2f)
            reflectiveCurveToRelative(-2f, -0.9f, -2f, -2f)
            curveToRelative(0f, -0.18f, 0.02f, -0.36f, 0.07f, -0.52f)
            lineToRelative(-2.55f, -2.55f)
            curveToRelative(-0.16f, 0.05f, -0.34f, 0.07f, -0.52f, 0.07f)
            reflectiveCurveToRelative(-0.36f, -0.02f, -0.52f, -0.07f)
            lineToRelative(-4.55f, 4.56f)
            curveToRelative(0.05f, 0.16f, 0.07f, 0.33f, 0.07f, 0.51f)
            curveToRelative(0f, 1.1f, -0.9f, 2f, -2f, 2f)
            reflectiveCurveToRelative(-2f, -0.9f, -2f, -2f)
            reflectiveCurveToRelative(0.9f, -2f, 2f, -2f)
            curveToRelative(0.18f, 0f, 0.35f, 0.02f, 0.51f, 0.07f)
            lineToRelative(4.56f, -4.55f)
            curveTo(8.02f, 9.36f, 8f, 9.18f, 8f, 9f)
            curveToRelative(0f, -1.1f, 0.9f, -2f, 2f, -2f)
            reflectiveCurveToRelative(2f, 0.9f, 2f, 2f)
            curveToRelative(0f, 0.18f, -0.02f, 0.36f, -0.07f, 0.52f)
            lineToRelative(2.55f, 2.55f)
            curveToRelative(0.16f, -0.05f, 0.34f, -0.07f, 0.52f, -0.07f)
            reflectiveCurveToRelative(0.36f, 0.02f, 0.52f, 0.07f)
            lineToRelative(3.55f, -3.56f)
            curveTo(19.02f, 8.35f, 19f, 8.18f, 19f, 8f)
            curveToRelative(0f, -1.1f, 0.9f, -2f, 2f, -2f)
            reflectiveCurveToRelative(2f, 0.9f, 2f, 2f)
            close()
        }
    }
    _iconTimeline = built
    return built
}

private var _iconHistory: ImageVector? = null
internal fun buildHistory(): ImageVector {
    _iconHistory?.let { return it }
    val built = materialIcon(name = "Filled.History") {
        materialPath {
            moveTo(13f, 3f)
            curveToRelative(-4.97f, 0f, -9f, 4.03f, -9f, 9f)
            horizontalLineTo(1f)
            lineToRelative(3.89f, 3.89f)
            lineToRelative(0.07f, 0.14f)
            lineTo(9f, 12f)
            horizontalLineTo(6f)
            curveToRelative(0f, -3.87f, 3.13f, -7f, 7f, -7f)
            reflectiveCurveToRelative(7f, 3.13f, 7f, 7f)
            reflectiveCurveToRelative(-3.13f, 7f, -7f, 7f)
            curveToRelative(-1.93f, 0f, -3.68f, -0.79f, -4.94f, -2.06f)
            lineToRelative(-1.42f, 1.42f)
            curveTo(8.27f, 19.99f, 10.51f, 21f, 13f, 21f)
            curveToRelative(4.97f, 0f, 9f, -4.03f, 9f, -9f)
            reflectiveCurveToRelative(-4.03f, -9f, -9f, -9f)
            close()
            moveTo(12f, 8f)
            verticalLineToRelative(5f)
            lineToRelative(4.28f, 2.54f)
            lineToRelative(0.72f, -1.21f)
            lineToRelative(-3.5f, -2.08f)
            verticalLineTo(8f)
            horizontalLineTo(12f)
            close()
        }
    }
    _iconHistory = built
    return built
}

private var _iconExpandMore: ImageVector? = null
internal fun buildExpandMore(): ImageVector {
    _iconExpandMore?.let { return it }
    val built = materialIcon(name = "Filled.ExpandMore") {
        materialPath {
            moveTo(16.59f, 8.59f)
            lineTo(12f, 13.17f)
            lineTo(7.41f, 8.59f)
            lineTo(6f, 10f)
            lineToRelative(6f, 6f)
            lineToRelative(6f, -6f)
            close()
        }
    }
    _iconExpandMore = built
    return built
}

private var _iconExpandLess: ImageVector? = null
internal fun buildExpandLess(): ImageVector {
    _iconExpandLess?.let { return it }
    val built = materialIcon(name = "Filled.ExpandLess") {
        materialPath {
            moveTo(12f, 8f)
            lineToRelative(-6f, 6f)
            lineToRelative(1.41f, 1.41f)
            lineTo(12f, 10.83f)
            lineToRelative(4.59f, 4.58f)
            lineTo(18f, 14f)
            close()
        }
    }
    _iconExpandLess = built
    return built
}

private var _iconInsights: ImageVector? = null
internal fun buildInsights(): ImageVector {
    _iconInsights?.let { return it }
    val built = materialIcon(name = "Filled.Insights") {
        materialPath {
            moveTo(21f, 8f)
            curveToRelative(-1.45f, 0f, -2.26f, 1.44f, -1.93f, 2.51f)
            lineToRelative(-3.55f, 3.56f)
            curveToRelative(-0.3f, -0.09f, -0.74f, -0.09f, -1.04f, 0f)
            lineToRelative(-2.55f, -2.55f)
            curveTo(12.27f, 10.45f, 11.46f, 9f, 10f, 9f)
            curveToRelative(-1.45f, 0f, -2.27f, 1.44f, -1.93f, 2.52f)
            lineToRelative(-4.56f, 4.55f)
            curveTo(2.44f, 15.74f, 1f, 16.55f, 1f, 18f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            curveToRelative(1.45f, 0f, 2.26f, -1.44f, 1.93f, -2.51f)
            lineToRelative(4.55f, -4.56f)
            curveToRelative(0.3f, 0.09f, 0.74f, 0.09f, 1.04f, 0f)
            lineToRelative(2.55f, 2.55f)
            curveTo(12.73f, 16.55f, 13.54f, 18f, 15f, 18f)
            curveToRelative(1.45f, 0f, 2.27f, -1.44f, 1.93f, -2.52f)
            lineToRelative(3.56f, -3.55f)
            curveTo(21.56f, 12.26f, 23f, 11.45f, 23f, 10f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            close()
            moveTo(15f, 9f)
            lineToRelative(0.94f, -2.07f)
            lineTo(18f, 6f)
            lineToRelative(-2.06f, -0.93f)
            lineTo(15f, 3f)
            lineToRelative(-0.92f, 2.07f)
            lineTo(12f, 6f)
            lineToRelative(2.08f, 0.93f)
            close()
            moveTo(3.5f, 11f)
            lineTo(4f, 9f)
            lineToRelative(2f, -0.5f)
            lineTo(4f, 8f)
            lineTo(3.5f, 6f)
            lineTo(3f, 8f)
            lineTo(1f, 8.5f)
            lineTo(3f, 9f)
            close()
        }
    }
    _iconInsights = built
    return built
}
