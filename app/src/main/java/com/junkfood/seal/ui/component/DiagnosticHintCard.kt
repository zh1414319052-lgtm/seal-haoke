package com.junkfood.seal.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.junkfood.seal.ui.theme.LocalDeepSeaPalette
import com.junkfood.seal.util.DiagnosticAction
import com.junkfood.seal.util.ErrorDiagnostic

@Composable
fun DiagnosticHintCard(
    throwable: Throwable?,
    modifier: Modifier = Modifier,
    onActionClick: ((DiagnosticAction) -> Unit)? = null,
) {
    val diagnosis = remember(throwable) { ErrorDiagnostic.diagnose(throwable) } ?: return
    val palette = LocalDeepSeaPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = palette.surfaceCardElevated,
        contentColor = palette.textPrimary,
        border = BorderStroke(1.dp, palette.borderSubtle),
        tonalElevation = 0.dp,
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Lightbulb,
                    contentDescription = null,
                    tint = palette.accentPrimary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(diagnosis.titleRes),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.textPrimary,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(diagnosis.suggestionRes),
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary,
            )
            if (
                onActionClick != null &&
                    diagnosis.action != DiagnosticAction.NONE &&
                    diagnosis.actionLabelRes != null
            ) {
                Spacer(Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = { onActionClick(diagnosis.action) },
                    colors =
                        ButtonDefaults.filledTonalButtonColors(
                            containerColor = palette.accentActivePill,
                            contentColor = palette.accentPrimary,
                        ),
                ) {
                    Text(stringResource(diagnosis.actionLabelRes))
                }
            }
        }
    }
}
