package com.lucaskivi.cream.screens.institutions.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import com.lucaskivi.cream.core.institution.model.LinkedInstitution
import com.lucaskivi.cream.ui.component.ErrorDialog

/**
 * The dialog shown over the Institutions screen.
 *
 * @param data Which dialog to show, and what it shows.
 * @param onConfirmDisconnect Called when the user confirms a disconnect.
 * @param onDismiss Called when the user cancels or dismisses the dialog.
 */
@Composable
fun InstitutionsDialog(
    data: InstitutionsDialogData,
    onConfirmDisconnect: () -> Unit,
    onDismiss: () -> Unit,
) {
    when (data) {
        is InstitutionsDialogData.ConfirmDisconnect -> {
            DisconnectDialog(
                institutionName = data.institutionName,
                onConfirm = onConfirmDisconnect,
                onDismiss = onDismiss,
            )
        }
        is InstitutionsDialogData.Error -> {
            ErrorDialog(
                message = data.message,
                onDismiss = onDismiss,
            )
        }
    }
}

/**
 * Confirms disconnecting the institution named [institutionName].
 *
 * @param institutionName Name of the institution to disconnect.
 * @param onConfirm Called when the user confirms.
 * @param onDismiss Called when the user cancels or dismisses the dialog.
 */
@Composable
private fun DisconnectDialog(
    institutionName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Disconnect $institutionName?") },
        text = { Text("Its accounts and transactions will be removed from CREAM.") },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Disconnect")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

/**
 * What an [InstitutionsDialog] shows.
 */
sealed interface InstitutionsDialogData {

    /**
     * Asks the user to confirm disconnecting an institution.
     *
     * @property institutionName Name of the institution to disconnect.
     * @property institution Payload for the disconnect once confirmed; never read for display.
     */
    data class ConfirmDisconnect(
        val institutionName: String,
        val institution: LinkedInstitution,
    ) : InstitutionsDialogData

    /**
     * Reports a failure until the user dismisses it.
     *
     * @property message Human-readable error message.
     */
    data class Error(
        val message: String,
    ) : InstitutionsDialogData
}
