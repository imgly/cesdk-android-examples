import java.io.File

data class PageShapesGuideSummary(
    val shapeTypes: List<String>,
    val stickers: List<File>,
    val heartWithBleed: File,
    val heartWithBleedPdf: File,
)
