package com.dbuconnect.presentation.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import com.dbuconnect.presentation.theme.BackgroundWhite
import com.dbuconnect.presentation.theme.PrimaryGreen
import com.dbuconnect.presentation.theme.TextPrimary
import com.dbuconnect.presentation.theme.TextSecondary

/**
 * Issue #8: shown when a limited-browsing user tries a gated action
 * (liking someone or sending a message) before finishing their profile.
 */
@Composable
fun ProfileGateDialog(
    actionDescription: String,
    onCompleteProfile: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BackgroundWhite,
        title = {
            Text("Finish your profile first", color = TextPrimary, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Text(
                "You're browsing in preview mode. Add your name, college, department and year " +
                    "to $actionDescription — it only takes a minute.",
                color = TextSecondary
            )
        },
        confirmButton = {
            TextButton(onClick = onCompleteProfile) {
                Text("Complete profile", color = PrimaryGreen, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Keep browsing", color = TextSecondary)
            }
        }
    )
}
