package com.junkfood.seal.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.util.AudioExtractFormat

@Composable
fun ExtractAudioDialog(
    onDismissRequest: () -> Unit,
    onConfirm: (AudioExtractFormat) -> Unit,
) {
    var selected by remember { mutableStateOf(AudioExtractFormat.MP3) }
    SealDialog(
        onDismissRequest = onDismissRequest,
        icon = { Icon(Icons.Outlined.AudioFile, null) },
        title = { Text(stringResource(R.string.extract_audio_local)) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.extract_audio_local_desc),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
                AudioExtractFormat.entries.forEach { format ->
                    DialogSingleChoiceItem(
                        text = format.label,
                        selected = selected == format,
                    ) {
                        selected = format
                    }
                }
            }
        },
        dismissButton = { DismissButton { onDismissRequest() } },
        confirmButton = {
            ConfirmButton(stringResource(R.string.extract_audio_local_confirm)) {
                onConfirm(selected)
                onDismissRequest()
            }
        },
    )
}
