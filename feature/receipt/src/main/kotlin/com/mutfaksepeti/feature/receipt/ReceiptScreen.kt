package com.mutfaksepeti.feature.receipt

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.mutfaksepeti.core.designsystem.R
import com.mutfaksepeti.core.designsystem.component.SectionHeader

/**
 * G2 shell for "Fiş Tara". G4 wires: ML Kit Document Scanner (no CAMERA permission), Photo Picker,
 * SAF for e-Arşiv PDF, on-device OCR + PII stripping (ADR-0005).
 */
@Composable
fun ReceiptRoute(modifier: Modifier = Modifier) {
    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.receipt_title), style = MaterialTheme.typography.headlineSmall)
        Text(
            stringResource(R.string.receipt_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        CaptureButton(Icons.Outlined.DocumentScanner, stringResource(R.string.receipt_scan_cta))
        CaptureButton(Icons.Outlined.Image, stringResource(R.string.receipt_gallery_cta))
        CaptureButton(Icons.Outlined.PictureAsPdf, stringResource(R.string.receipt_pdf_cta))

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Text(stringResource(R.string.receipt_privacy_note), style = MaterialTheme.typography.bodySmall)
        }

        SectionHeader(stringResource(R.string.inflation_title))
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                stringResource(R.string.receipt_inflation_placeholder),
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun CaptureButton(icon: ImageVector, label: String) {
    OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
        Icon(icon, contentDescription = null)
        Spacer(Modifier.width(8.dp))
        Text(label, modifier = Modifier.weight(1f))
        Text(stringResource(R.string.receipt_coming_soon), style = MaterialTheme.typography.labelSmall)
    }
}
