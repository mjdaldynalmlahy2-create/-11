package com.example.ui.icons

import androidx.compose.material.icons.materialIcon
import androidx.compose.material.icons.materialPath
import androidx.compose.ui.graphics.vector.ImageVector

private var _iconMic: ImageVector? = null
internal fun buildMic(): ImageVector {
    _iconMic?.let { return it }
    val built = materialIcon(name = "Filled.Mic") {
        materialPath {
            moveTo(12f, 14f)
            curveToRelative(1.66f, 0f, 2.99f, -1.34f, 2.99f, -3f)
            lineTo(15f, 5f)
            curveToRelative(0f, -1.66f, -1.34f, -3f, -3f, -3f)
            reflectiveCurveTo(9f, 3.34f, 9f, 5f)
            verticalLineToRelative(6f)
            curveToRelative(0f, 1.66f, 1.34f, 3f, 3f, 3f)
            close()
            moveTo(17.3f, 11f)
            curveToRelative(0f, 3f, -2.54f, 5.1f, -5.3f, 5.1f)
            reflectiveCurveTo(6.7f, 14f, 6.7f, 11f)
            lineTo(5f, 11f)
            curveToRelative(0f, 3.41f, 2.72f, 6.23f, 6f, 6.72f)
            lineTo(11f, 21f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(-3.28f)
            curveToRelative(3.28f, -0.48f, 6f, -3.3f, 6f, -6.72f)
            horizontalLineToRelative(-1.7f)
            close()
        }
    }
    _iconMic = built
    return built
}

private var _iconNoteAlt: ImageVector? = null
internal fun buildNoteAlt(): ImageVector {
    _iconNoteAlt?.let { return it }
    val built = materialIcon(name = "Filled.NoteAlt") {
        materialPath {
            moveTo(19f, 3f)
            horizontalLineToRelative(-4.18f)
            curveTo(14.4f, 1.84f, 13.3f, 1f, 12f, 1f)
            reflectiveCurveTo(9.6f, 1.84f, 9.18f, 3f)
            horizontalLineTo(5f)
            curveTo(3.9f, 3f, 3f, 3.9f, 3f, 5f)
            verticalLineToRelative(14f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(14f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            verticalLineTo(5f)
            curveTo(21f, 3.9f, 20.1f, 3f, 19f, 3f)
            close()
            moveTo(12f, 2.75f)
            curveToRelative(0.41f, 0f, 0.75f, 0.34f, 0.75f, 0.75f)
            reflectiveCurveTo(12.41f, 4.25f, 12f, 4.25f)
            reflectiveCurveToRelative(-0.75f, -0.34f, -0.75f, -0.75f)
            reflectiveCurveTo(11.59f, 2.75f, 12f, 2.75f)
            close()
            moveTo(9.1f, 17f)
            horizontalLineTo(7f)
            verticalLineToRelative(-2.14f)
            lineToRelative(5.96f, -5.96f)
            lineToRelative(2.12f, 2.12f)
            lineTo(9.1f, 17f)
            close()
            moveTo(16.85f, 9.27f)
            lineToRelative(-1.06f, 1.06f)
            lineToRelative(-2.12f, -2.12f)
            lineToRelative(1.06f, -1.06f)
            curveToRelative(0.2f, -0.2f, 0.51f, -0.2f, 0.71f, 0f)
            lineToRelative(1.41f, 1.41f)
            curveTo(17.05f, 8.76f, 17.05f, 9.07f, 16.85f, 9.27f)
            close()
        }
    }
    _iconNoteAlt = built
    return built
}

private var _iconPalette: ImageVector? = null
internal fun buildPalette(): ImageVector {
    _iconPalette?.let { return it }
    val built = materialIcon(name = "Filled.Palette") {
        materialPath {
            moveTo(12f, 2f)
            curveTo(6.49f, 2f, 2f, 6.49f, 2f, 12f)
            reflectiveCurveToRelative(4.49f, 10f, 10f, 10f)
            curveToRelative(1.38f, 0f, 2.5f, -1.12f, 2.5f, -2.5f)
            curveToRelative(0f, -0.61f, -0.23f, -1.2f, -0.64f, -1.67f)
            curveToRelative(-0.08f, -0.1f, -0.13f, -0.21f, -0.13f, -0.33f)
            curveToRelative(0f, -0.28f, 0.22f, -0.5f, 0.5f, -0.5f)
            horizontalLineTo(16f)
            curveToRelative(3.31f, 0f, 6f, -2.69f, 6f, -6f)
            curveTo(22f, 6.04f, 17.51f, 2f, 12f, 2f)
            close()
            moveTo(17.5f, 13f)
            curveToRelative(-0.83f, 0f, -1.5f, -0.67f, -1.5f, -1.5f)
            curveToRelative(0f, -0.83f, 0.67f, -1.5f, 1.5f, -1.5f)
            reflectiveCurveToRelative(1.5f, 0.67f, 1.5f, 1.5f)
            curveTo(19f, 12.33f, 18.33f, 13f, 17.5f, 13f)
            close()
            moveTo(14.5f, 9f)
            curveTo(13.67f, 9f, 13f, 8.33f, 13f, 7.5f)
            curveTo(13f, 6.67f, 13.67f, 6f, 14.5f, 6f)
            reflectiveCurveTo(16f, 6.67f, 16f, 7.5f)
            curveTo(16f, 8.33f, 15.33f, 9f, 14.5f, 9f)
            close()
            moveTo(5f, 11.5f)
            curveTo(5f, 10.67f, 5.67f, 10f, 6.5f, 10f)
            reflectiveCurveTo(8f, 10.67f, 8f, 11.5f)
            curveTo(8f, 12.33f, 7.33f, 13f, 6.5f, 13f)
            reflectiveCurveTo(5f, 12.33f, 5f, 11.5f)
            close()
            moveTo(11f, 7.5f)
            curveTo(11f, 8.33f, 10.33f, 9f, 9.5f, 9f)
            reflectiveCurveTo(8f, 8.33f, 8f, 7.5f)
            curveTo(8f, 6.67f, 8.67f, 6f, 9.5f, 6f)
            reflectiveCurveTo(11f, 6.67f, 11f, 7.5f)
            close()
        }
    }
    _iconPalette = built
    return built
}

private var _iconPayments: ImageVector? = null
internal fun buildPayments(): ImageVector {
    _iconPayments?.let { return it }
    val built = materialIcon(name = "Filled.Payments") {
        materialPath {
            moveTo(19f, 14f)
            lineTo(19f, 6f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            lineTo(3f, 4f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
            verticalLineToRelative(8f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(14f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            close()
            moveTo(10f, 13f)
            curveToRelative(-1.66f, 0f, -3f, -1.34f, -3f, -3f)
            reflectiveCurveToRelative(1.34f, -3f, 3f, -3f)
            reflectiveCurveToRelative(3f, 1.34f, 3f, 3f)
            reflectiveCurveToRelative(-1.34f, 3f, -3f, 3f)
            close()
            moveTo(23f, 7f)
            verticalLineToRelative(11f)
            curveToRelative(0f, 1.1f, -0.9f, 2f, -2f, 2f)
            lineTo(4f, 20f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(17f)
            lineTo(21f, 7f)
            horizontalLineToRelative(2f)
            close()
        }
    }
    _iconPayments = built
    return built
}

private var _iconPhoneAndroid: ImageVector? = null
internal fun buildPhoneAndroid(): ImageVector {
    _iconPhoneAndroid?.let { return it }
    val built = materialIcon(name = "Filled.PhoneAndroid") {
        materialPath {
            moveTo(16f, 1f)
            lineTo(8f, 1f)
            curveTo(6.34f, 1f, 5f, 2.34f, 5f, 4f)
            verticalLineToRelative(16f)
            curveToRelative(0f, 1.66f, 1.34f, 3f, 3f, 3f)
            horizontalLineToRelative(8f)
            curveToRelative(1.66f, 0f, 3f, -1.34f, 3f, -3f)
            lineTo(19f, 4f)
            curveToRelative(0f, -1.66f, -1.34f, -3f, -3f, -3f)
            close()
            moveTo(14f, 21f)
            horizontalLineToRelative(-4f)
            verticalLineToRelative(-1f)
            horizontalLineToRelative(4f)
            verticalLineToRelative(1f)
            close()
            moveTo(17.25f, 18f)
            lineTo(6.75f, 18f)
            lineTo(6.75f, 4f)
            horizontalLineToRelative(10.5f)
            verticalLineToRelative(14f)
            close()
        }
    }
    _iconPhoneAndroid = built
    return built
}

private var _iconPhotoLibrary: ImageVector? = null
internal fun buildPhotoLibrary(): ImageVector {
    _iconPhotoLibrary?.let { return it }
    val built = materialIcon(name = "Filled.PhotoLibrary") {
        materialPath {
            moveTo(22f, 16f)
            lineTo(22f, 4f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            lineTo(8f, 2f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
            verticalLineToRelative(12f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(12f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            close()
            moveTo(11f, 12f)
            lineToRelative(2.03f, 2.71f)
            lineTo(16f, 11f)
            lineToRelative(4f, 5f)
            lineTo(8f, 16f)
            lineToRelative(3f, -4f)
            close()
            moveTo(2f, 6f)
            verticalLineToRelative(14f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(14f)
            verticalLineToRelative(-2f)
            lineTo(4f, 20f)
            lineTo(4f, 6f)
            lineTo(2f, 6f)
            close()
        }
    }
    _iconPhotoLibrary = built
    return built
}

private var _iconPictureAsPdf: ImageVector? = null
internal fun buildPictureAsPdf(): ImageVector {
    _iconPictureAsPdf?.let { return it }
    val built = materialIcon(name = "Filled.PictureAsPdf") {
        materialPath {
            moveTo(20f, 2f)
            lineTo(8f, 2f)
            curveToRelative(-1.1f, 0f, -2f, 0.9f, -2f, 2f)
            verticalLineToRelative(12f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(12f)
            curveToRelative(1.1f, 0f, 2f, -0.9f, 2f, -2f)
            lineTo(22f, 4f)
            curveToRelative(0f, -1.1f, -0.9f, -2f, -2f, -2f)
            close()
            moveTo(11.5f, 9.5f)
            curveToRelative(0f, 0.83f, -0.67f, 1.5f, -1.5f, 1.5f)
            lineTo(9f, 11f)
            verticalLineToRelative(2f)
            lineTo(7.5f, 13f)
            lineTo(7.5f, 7f)
            lineTo(10f, 7f)
            curveToRelative(0.83f, 0f, 1.5f, 0.67f, 1.5f, 1.5f)
            verticalLineToRelative(1f)
            close()
            moveTo(16.5f, 11.5f)
            curveToRelative(0f, 0.83f, -0.67f, 1.5f, -1.5f, 1.5f)
            horizontalLineToRelative(-2.5f)
            lineTo(12.5f, 7f)
            lineTo(15f, 7f)
            curveToRelative(0.83f, 0f, 1.5f, 0.67f, 1.5f, 1.5f)
            verticalLineToRelative(3f)
            close()
            moveTo(20.5f, 8.5f)
            lineTo(19f, 8.5f)
            verticalLineToRelative(1f)
            horizontalLineToRelative(1.5f)
            lineTo(20.5f, 11f)
            lineTo(19f, 11f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(-1.5f)
            lineTo(17.5f, 7f)
            horizontalLineToRelative(3f)
            verticalLineToRelative(1.5f)
            close()
            moveTo(9f, 9.5f)
            horizontalLineToRelative(1f)
            verticalLineToRelative(-1f)
            lineTo(9f, 8.5f)
            verticalLineToRelative(1f)
            close()
            moveTo(4f, 6f)
            lineTo(2f, 6f)
            verticalLineToRelative(14f)
            curveToRelative(0f, 1.1f, 0.9f, 2f, 2f, 2f)
            horizontalLineToRelative(14f)
            verticalLineToRelative(-2f)
            lineTo(4f, 20f)
            lineTo(4f, 6f)
            close()
            moveTo(14f, 11.5f)
            horizontalLineToRelative(1f)
            verticalLineToRelative(-3f)
            horizontalLineToRelative(-1f)
            verticalLineToRelative(3f)
            close()
        }
    }
    _iconPictureAsPdf = built
    return built
}

private var _iconReceiptLong: ImageVector? = null
internal fun buildReceiptLong(): ImageVector {
    _iconReceiptLong?.let { return it }
    val built = materialIcon(name = "Filled.ReceiptLong") {
        materialPath {
            moveTo(19.5f, 3.5f)
            lineTo(18f, 2f)
            lineToRelative(-1.5f, 1.5f)
            lineTo(15f, 2f)
            lineToRelative(-1.5f, 1.5f)
            lineTo(12f, 2f)
            lineToRelative(-1.5f, 1.5f)
            lineTo(9f, 2f)
            lineTo(7.5f, 3.5f)
            lineTo(6f, 2f)
            verticalLineToRelative(14f)
            horizontalLineTo(3f)
            verticalLineToRelative(3f)
            curveToRelative(0f, 1.66f, 1.34f, 3f, 3f, 3f)
            horizontalLineToRelative(12f)
            curveToRelative(1.66f, 0f, 3f, -1.34f, 3f, -3f)
            verticalLineTo(2f)
            lineTo(19.5f, 3.5f)
            close()
            moveTo(19f, 19f)
            curveToRelative(0f, 0.55f, -0.45f, 1f, -1f, 1f)
            reflectiveCurveToRelative(-1f, -0.45f, -1f, -1f)
            verticalLineToRelative(-3f)
            horizontalLineTo(8f)
            verticalLineTo(5f)
            horizontalLineToRelative(11f)
            verticalLineTo(19f)
            close()
        }
        materialPath {
            moveTo(9f, 7f)
            horizontalLineToRelative(6f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(-6f)
            close()
        }
        materialPath {
            moveTo(16f, 7f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(-2f)
            close()
        }
        materialPath {
            moveTo(9f, 10f)
            horizontalLineToRelative(6f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(-6f)
            close()
        }
        materialPath {
            moveTo(16f, 10f)
            horizontalLineToRelative(2f)
            verticalLineToRelative(2f)
            horizontalLineToRelative(-2f)
            close()
        }
    }
    _iconReceiptLong = built
    return built
}

private var _iconRemove: ImageVector? = null
internal fun buildRemove(): ImageVector {
    _iconRemove?.let { return it }
    val built = materialIcon(name = "Filled.Remove") {
        materialPath {
            moveTo(19f, 13f)
            horizontalLineTo(5f)
            verticalLineToRelative(-2f)
            horizontalLineToRelative(14f)
            verticalLineToRelative(2f)
            close()
        }
    }
    _iconRemove = built
    return built
}

private var _iconRepeat: ImageVector? = null
internal fun buildRepeat(): ImageVector {
    _iconRepeat?.let { return it }
    val built = materialIcon(name = "Filled.Repeat") {
        materialPath {
            moveTo(7f, 7f)
            horizontalLineToRelative(10f)
            verticalLineToRelative(3f)
            lineToRelative(4f, -4f)
            lineToRelative(-4f, -4f)
            verticalLineToRelative(3f)
            lineTo(5f, 5f)
            verticalLineToRelative(6f)
            horizontalLineToRelative(2f)
            lineTo(7f, 7f)
            close()
            moveTo(17f, 17f)
            lineTo(7f, 17f)
            verticalLineToRelative(-3f)
            lineToRelative(-4f, 4f)
            lineToRelative(4f, 4f)
            verticalLineToRelative(-3f)
            horizontalLineToRelative(12f)
            verticalLineToRelative(-6f)
            horizontalLineToRelative(-2f)
            verticalLineToRelative(4f)
            close()
        }
    }
    _iconRepeat = built
    return built
}

private var _iconReply: ImageVector? = null
internal fun buildReply(): ImageVector {
    _iconReply?.let { return it }
    val built = materialIcon(name = "Filled.Reply") {
        materialPath {
            moveTo(10f, 9f)
            verticalLineTo(5f)
            lineToRelative(-7f, 7f)
            lineToRelative(7f, 7f)
            verticalLineToRelative(-4.1f)
            curveToRelative(5f, 0f, 8.5f, 1.6f, 11f, 5.1f)
            curveToRelative(-1f, -5f, -4f, -10f, -11f, -11f)
            close()
        }
    }
    _iconReply = built
    return built
}

