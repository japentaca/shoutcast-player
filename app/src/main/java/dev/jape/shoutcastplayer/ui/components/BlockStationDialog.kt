package dev.jape.shoutcastplayer.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.jape.shoutcastplayer.R
import dev.jape.shoutcastplayer.data.model.StationDto

@Composable
fun BlockStationDialog(
    station: StationDto,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.blacklist_block_dialog_title)) },
        text = { Text(stringResource(R.string.blacklist_block_dialog_text, station.name)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.blacklist_block_dialog_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.blacklist_block_dialog_cancel))
            }
        }
    )
}
