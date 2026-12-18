package com.junkfood.seal.ui.component

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.junkfood.seal.R
import com.junkfood.seal.ui.theme.LocalDeepSeaPalette
import com.junkfood.seal.ui.theme.SealTheme

@Composable
fun SealSearchBar(
    modifier: Modifier = Modifier,
    text: String,
    placeholderText: String,
    autoFocus: Boolean = true,
    onValueChange: (String) -> Unit,
) {
    val view = LocalView.current
    val palette = LocalDeepSeaPalette.current
    val transparentColors =
        TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            cursorColor = palette.accentPrimary,
            focusedTextColor = palette.textPrimary,
            unfocusedTextColor = palette.textPrimary,
            focusedPlaceholderColor = palette.textSecondary,
            unfocusedPlaceholderColor = palette.textSecondary,
        )

    Surface(
        modifier = modifier.widthIn(min = 240.dp, max = 720.dp).heightIn(min = 48.dp),
        shape = RoundedCornerShape(24.dp),
        color = palette.surfaceTrack,
        border = BorderStroke(1.dp, palette.borderSubtle),
        tonalElevation = 0.dp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(modifier = Modifier.width(16.dp))
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = palette.textSecondary,
                modifier = Modifier.size(20.dp),
            )
            val trailing: @Composable () -> Unit = {
                if (text.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            onValueChange("")
                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                        }
                    ) {
                        Icon(
                            modifier = Modifier.size(20.dp),
                            imageVector = Icons.Outlined.Clear,
                            contentDescription = stringResource(id = R.string.clear),
                            tint = palette.textSecondary,
                        )
                    }
                }
            }
            if (autoFocus) {
                SealAutoFocusTextField(
                    value = text,
                    onValueChange = onValueChange,
                    placeholder = { Text(text = placeholderText) },
                    modifier = Modifier.weight(1f),
                    contentDescription = stringResource(id = R.string.search),
                    trailingIcon = trailing,
                )
            } else {
                SealTextField(
                    value = text,
                    onValueChange = onValueChange,
                    placeholder = { Text(text = placeholderText) },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    colors = transparentColors,
                    contentDescription = stringResource(id = R.string.search),
                    trailingIcon = trailing,
                )
            }
        }
    }
}

@Preview
@Composable
private fun SearchBarPreview() {
    var text by remember { mutableStateOf("") }
    SealTheme {
        Surface {
            SealSearchBar(
                text = text,
                placeholderText = stringResource(R.string.search_in_downloads),
            ) {
                text = it
            }
        }
    }
}
