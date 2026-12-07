package ly.img.editor.configuration.photobook.sheet

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ly.img.editor.configuration.photobook.iconPack.TaskAlt
import ly.img.editor.configuration.photobook.validation.BlockKind
import ly.img.editor.configuration.photobook.validation.Finding
import ly.img.editor.configuration.photobook.validation.Severity
import ly.img.editor.core.iconpack.IconPack
import ly.img.editor.core.iconpack.Image
import ly.img.editor.core.iconpack.Pages
import ly.img.editor.core.iconpack.Shapes
import ly.img.editor.core.iconpack.TextFields
import ly.img.editor.core.ui.SheetHeader

/**
 * "Check Book": the findings of the design check, as the content of an editor sheet. "Select" shows the
 * block in the page editor. The check reports, it does not block the export.
 *
 * @param findings the findings, or null while the check runs.
 * @param blockName returns the name shown for a finding's block.
 */
@Composable
fun ChecksSheet(
    findings: List<Finding>?,
    blockName: (Finding) -> String,
    onSelect: (Finding) -> Unit,
    onClose: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().navigationBarsPadding()) {
        SheetHeader(
            title = when {
                findings == null -> "Check pending"
                findings.isEmpty() -> "Check successful"
                findings.size == 1 -> "1 Issue"
                else -> "${findings.size} Issues"
            },
            onClose = onClose,
        )
        when {
            findings == null -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(32.dp))
            }
            // Fills the sheet up to its maximum height, half the editor.
            findings.isEmpty() -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                modifier = Modifier.fillMaxSize().padding(24.dp),
            ) {
                Icon(
                    imageVector = IconPack.TaskAlt,
                    contentDescription = null,
                    tint = PassedColor,
                    modifier = Modifier.size(56.dp),
                )
                Text(
                    text = "The book is ready to print.",
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                )
            }
            else -> LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(findings) { finding ->
                    FindingRow(finding, blockName(finding)) { onSelect(finding) }
                }
            }
        }
    }
}

@Composable
private fun FindingRow(
    finding: Finding,
    blockName: String,
    onSelect: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1F)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier
                        .size(8.dp)
                        .background(if (finding.severity == Severity.Failed) FailedColor else WarningColor, CircleShape),
                )
                Text(finding.check.title, style = MaterialTheme.typography.bodyMedium)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(
                    imageVector = when (finding.kind) {
                        BlockKind.Image -> IconPack.Image
                        BlockKind.Text -> IconPack.TextFields
                        BlockKind.Page -> IconPack.Pages
                        BlockKind.Other -> IconPack.Shapes
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = blockName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        TextButton(onClick = onSelect) { Text("Select") }
    }
}

private val PassedColor = Color(0xFF2E9D4C)
private val FailedColor = Color(0xFFD32F2F)
private val WarningColor = Color(0xFFF2A10C)
