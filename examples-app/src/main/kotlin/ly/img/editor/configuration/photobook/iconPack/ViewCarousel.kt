package ly.img.editor.configuration.photobook.iconPack

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType.Companion.NonZero
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap.Companion.Butt
import androidx.compose.ui.graphics.StrokeJoin.Companion.Miter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.ImageVector.Builder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp
import ly.img.editor.core.iconpack.IconPack

public val IconPack.ViewCarousel: ImageVector
    get() {
        if (viewCarousel != null) {
            return viewCarousel!!
        }
        viewCarousel = Builder(
            name = "ViewCarousel",
            defaultWidth = 24.0.dp,
            defaultHeight =
                24.0.dp,
            viewportWidth = 24.0f,
            viewportHeight = 24.0f,
        ).apply {
            path(
                fill = SolidColor(Color(0xFF000000)),
                stroke = null,
                strokeLineWidth = 0.0f,
                strokeLineCap = Butt,
                strokeLineJoin = Miter,
                strokeLineMiter = 4.0f,
                pathFillType = NonZero,
            ) {
                moveTo(7.0f, 19.0f)
                horizontalLineToRelative(10.0f)
                verticalLineTo(4.0f)
                horizontalLineTo(7.0f)
                verticalLineToRelative(15.0f)
                close()
                moveTo(2.0f, 17.0f)
                horizontalLineToRelative(4.0f)
                verticalLineTo(6.0f)
                horizontalLineTo(2.0f)
                verticalLineToRelative(11.0f)
                close()
                moveTo(18.0f, 6.0f)
                verticalLineToRelative(11.0f)
                horizontalLineToRelative(4.0f)
                verticalLineTo(6.0f)
                horizontalLineToRelative(-4.0f)
                close()
            }
        }
            .build()
        return viewCarousel!!
    }

private var viewCarousel: ImageVector? = null
