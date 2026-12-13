package com.lucaskivi.cream.link

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.lucaskivi.cream.link.model.InstitutionLinkResult

/**
 * Remembers a launcher that links an institution for the link token it's launched with, and
 * reports the outcome to [onResult].
 *
 * @param onResult Called once per launch with the outcome of the link flow.
 */
@Composable
fun rememberInstitutionLinkLauncher(
    onResult: (InstitutionLinkResult) -> Unit,
): ActivityResultLauncher<String> =
    rememberLauncherForActivityResult(
        contract = remember { LinkInstitution() },
        onResult = onResult,
    )
