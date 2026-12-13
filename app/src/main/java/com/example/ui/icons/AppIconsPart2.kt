package com.example.ui.icons

import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

private var _iconCategory: ImageVector? = null
internal fun buildCategory(): ImageVector {
    _iconCategory?.let { return it }
    val built = materialIcon(name = "Filled.Category") {
        materialPath {
            moveTo(12f, 2f)
            lineToRelative(-5.5f, 9f)
            horizontalLineToRelative(11f)
            close()
        }
        materialPath {
            moveTo(17.5f, 17.5f)
            moveToRelative(-4.5f, 0f)
            arcToRelative(4.5f, 4.5f, 0f, true, true, 9f, 0f)
            arcToRelative(4.5f, 4.5f, 0f, true, true, -9f, 0f)
        }
        materialPath {
            moveTo(3f, 13.5f)
            horizontalLineToRelative(8f)
            verticalLineToRelative(8f)
            horizontalLineTo(3f)
            close()
        }
    }
    _iconCategory = built
    return built
}

private var _iconChecklist: ImageVector? = null
internal fun buildChecklist(): ImageVector {
    _iconChecklist?.let { return it }
    val built = materialIcon(name = "Filled.Checklist") {
        materialPath {
            moveTo(22f, 7f)
            horizontalLineToRelative(-9f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(9f)
            verticalLineTo(7f)
            close()
            moveTo(22f, 15f)
            horizontalLineToRelative(-9f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(9f)
            verticalLineTo(15f)
            close()
            moveTo(5.54f, 11f)
            lineTo(2f, 7.46f)
            lineToRelative(1.41f, -1.41f)
            lineToRelative(2.12f, 2.12f)
            lineToRelative(4.24f, -4.24f)
            lineToRelative(1.41f, 1.41f)
            lineTo(5.54f, 11f)
            close()
            moveTo(5.54f, 19f)
            lineTo(2f, 15.46f)
            lineToRelative(1.41f, -1.41f)
            lineToRelative(2.12f, 2.12f)
            lineToRelative(4.24f, -4.24f)
            lineToRelative(1.41f, 1.41f)
            lineTo(5.54f, 19f)
            close()
        }
    }
    _iconChecklist = built
    return built
}

private var _iconCloudDone: ImageVector? = null
internal fun buildCloudDone(): ImageVector {
    _iconCloudDone?.let { return it }
    val built = materialIcon(name = "Filled.CloudDone") {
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
            moveTo(10f, 17f)
            lineToRelative(-3.5f, -3.5f)
            lineToRelative(1.41f, -1.41f)
            lineTo(10f, 14.17f)
            lineTo(15.18f, 9f)
            lineToRelative(1.41f, 1.41f)
            lineTo(10f, 17f)
            close()
        }
    }
    _iconCloudDone = built
    return built
}

private var _iconCloudDownload: ImageVector? = null
internal fun buildCloudDownload(): ImageVector {
    _iconCloudDownload?.let { return it }
    val built = materialIcon(name = "Filled.CloudDownload") {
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
            moveTo(17f, 13f)
            lineToRelative(-5f, 5f)
            lineToRelative(-5f, -5f)
            horizontalLineToRelative(3f)
            verticalLineTo(9f)
            horizontalLineToRelative(4f)
            verticalLineToRelative(4f)
            horizontalLineToRelative(3f)
            close()
        }
    }
    _iconCloudDownload = built
    return built
}

private var _iconCloudQueue: ImageVector? = null
internal fun buildCloudQueue(): ImageVector {
    _iconCloudQueue?.let { return it }
    val built = materialIcon(name = "Filled.CloudQueue") {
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
            moveTo(19f, 18f)
            horizontalLineTo(6f)
            curveToRelative(-2.21f, 0f, -4f, -1.79f, -4f, -4f)
            reflectiveCurveToRelative(1.79f, -4f, 4f, -4f)
            horizontalLineToRelative(0.71f)
            curveTo(7.37f, 7.69f, 9.48f, 6f, 12f, 6f)
            curveToRelative(3.04f, 0f, 5.5f, 2.46f, 5.5f, 5.5f)
            verticalLineToRelative(0.5f)
            horizontalLineTo(19f)
            curveToRelative(1.66f, 0f, 3f, 1.34f, 3f, 3f)
            reflectiveCurveToRelative(-1.34f, 3f, -3f, 3f)
            close()
        }
    }
    _iconCloudQueue = built
    return built
}

private var _iconContentCopy: ImageVector? = null
internal fun buildContentCopy(): ImageVector {
    _iconContentCopy?.let { return it }
    val built = materialIcon(name = "Filled.ContentCopy") {
        materialPath {
            moveTo(16f, 1f)
            lineTo(4f, 1f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
            verticalLineToRelative(14f)
            horizontalLineToRelative(2f)
            lineTo(4f, 3f)
            horizontalLineToRelative(12f)
            lineTo(16f, 1f)
            close()
            moveTo(19f, 5f)
            lineTo(8f, 5f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
            verticalLineToRelative(14f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(11f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            lineTo(21f, 7f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            close()
            moveTo(19f, 21f)
            lineTo(8f, 21f)
            lineTo(8f, 7f)
            horizontalLineToRelative(11f)
            verticalLineToRelative(14f)
            close()
        }
    }
    _iconContentCopy = built
    return built
}

private var _iconCrop: ImageVector? = null
internal fun buildCrop(): ImageVector {
    _iconCrop?.let { return it }
    val built = materialIcon(name = "Filled.Crop") {
        materialPath {
            moveTo(17f, 15f)
            horizontalLineToRelative(2f)
            verticalLineTo(7f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            horizontalLineTo(9f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(8f)
            verticalLineToRelative(8f)
            close()
            moveTo(7f, 17f)
            verticalLineTo(1f)
            horizontalLineTo(5f)
            verticalLineToRelative(4f)
            horizontalLineTo(1f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(4f)
            verticalLineToRelative(10f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(10f)
            verticalLineToRelative(4f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(-4f)
            horizontalLineToRelative(4f)
            verticalLineToRelative(-2f)
            horizontalLineTo(7f)
            close()
        }
    }
    _iconCrop = built
    return built
}

private var _iconDeleteForever: ImageVector? = null
internal fun buildDeleteForever(): ImageVector {
    _iconDeleteForever?.let { return it }
    val built = materialIcon(name = "Filled.DeleteForever") {
        materialPath {
            moveTo(6f, 19f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(8f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            lineTo(18f, 7f)
            lineTo(6f, 7f)
            verticalLineToRelative(12f)
            close()
            moveTo(8.46f, 11.88f)
            lineToRelative(1.41f, -1.41f)
            lineTo(12f, 12.59f)
            lineToRelative(2.12f, -2.12f)
            lineToRelative(1.41f, 1.41f)
            lineTo(13.41f, 14f)
            lineToRelative(2.12f, 2.12f)
            lineToRelative(-1.41f, 1.41f)
            lineTo(12f, 15.41f)
            lineToRelative(-2.12f, 2.12f)
            lineToRelative(-1.41f, -1.41f)
            lineTo(10.59f, 14f)
            lineToRelative(-2.13f, -2.12f)
            close()
            moveTo(15.5f, 4f)
            lineToRelative(-1f, -1f)
            horizontalLineToRelative(-5f)
            lineToRelative(-1f, 1f)
            lineTo(5f, 4f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(14f)
            lineTo(19f, 4f)
            close()
        }
    }
    _iconDeleteForever = built
    return built
}

private var _iconDeleteOutline: ImageVector? = null
internal fun buildDeleteOutline(): ImageVector {
    _iconDeleteOutline?.let { return it }
    val built = materialIcon(name = "Filled.DeleteOutline") {
        materialPath {
            moveTo(6f, 19f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(8f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            lineTo(18f, 7f)
            lineTo(6f, 7f)
            verticalLineToRelative(12f)
            close()
            moveTo(8f, 9f)
            horizontalLineToRelative(8f)
            verticalLineToRelative(10f)
            lineTo(8f, 19f)
            lineTo(8f, 9f)
            close()
            moveTo(15.5f, 4f)
            lineToRelative(-1f, -1f)
            horizontalLineToRelative(-5f)
            lineToRelative(-1f, 1f)
            lineTo(5f, 4f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(14f)
            lineTo(19f, 4f)
            close()
        }
    }
    _iconDeleteOutline = built
    return built
}

private var _iconEditNote: ImageVector? = null
internal fun buildEditNote(): ImageVector {
    _iconEditNote?.let { return it }
    val built = materialIcon(name = "Filled.EditNote") {
        materialPath {
            moveTo(3f, 10f)
            horizontalLineToRelative(11f)
            verticalLineToRelative(2f)
            horizontalLineTo(3f)
            verticalLineTo(10f)
            close()
            moveTo(3f, 8f)
            horizontalLineToRelative(11f)
            verticalLineTo(6f)
            horizontalLineTo(3f)
            verticalLineTo(8f)
            close()
            moveTo(3f, 16f)
            horizontalLineToRelative(7f)
            verticalLineToRelative(-2f)
            horizontalLineTo(3f)
            verticalLineTo(16f)
            close()
            moveTo(18.01f, 12.87f)
            lineToRelative(0.71f, -0.71f)
            curveToRelative(0.39f, -0.39f, 1.02f, -0.39f, 1.41f, 0f)
            lineToRelative(0.71f, 0.71f)
            curveToRelative(0.39f, 0.39f, 0.39f, 1.02f, 0f, 1.41f)
            lineToRelative(-0.71f, 0.71f)
            lineTo(18.01f, 12.87f)
            close()
            moveTo(17.3f, 13.58f)
            lineToRelative(-5.3f, 5.3f)
            verticalLineTo(21f)
            horizontalLineToRelative(2.12f)
            lineToRelative(5.3f, -5.3f)
            lineTo(17.3f, 13.58f)
            close()
        }
    }
    _iconEditNote = built
    return built
}

private var _iconEmojiEvents: ImageVector? = null
internal fun buildEmojiEvents(): ImageVector {
    _iconEmojiEvents?.let { return it }
    val built = materialIcon(name = "Filled.EmojiEvents") {
        materialPath {
            moveTo(19f, 5f)
            horizontalLineToRelative(-2f)
            verticalLineTo(3f)
            horizontalLineTo(7f)
            verticalLineToRelative(2f)
            horizontalLineTo(5f)
            curveTo(3.9f, 5f, 3f, 5.9f, 3f, 7f)
            verticalLineToRelative(1f)
            curveToRelative(0f, 2.55f, 1.92f, 4.63f, 4.39f, 4.94f)
            curveToRelative(0.63f, 1.5f, 1.98f, 2.63f, 3.61f, 2.96f)
            verticalLineTo(19f)
            horizontalLineTo(7f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(10f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(-4f)
            verticalLineToRelative(-3.1f)
            curveToRelative(1.63f, -0.33f, 2.98f, -1.46f, 3.61f, -2.96f)
            curveTo(19.08f, 12.63f, 21f, 10.55f, 21f, 8f)
            verticalLineTo(7f)
            curveTo(21f, 5.9f, 20.1f, 5f, 19f, 5f)
            close()
            moveTo(5f, 8f)
            verticalLineTo(7f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(3.82f)
            curveTo(5.84f, 10.4f, 5f, 9.3f, 5f, 8f)
            close()
            moveTo(19f, 8f)
            curveToRelative(0f, 1.3f, -0.84f, 2.4f, -2f, 2.82f)
            verticalLineTo(7f)
            horizontalLineToRelative(2f)
            verticalLineTo(8f)
            close()
        }
    }
    _iconEmojiEvents = built
    return built
}

