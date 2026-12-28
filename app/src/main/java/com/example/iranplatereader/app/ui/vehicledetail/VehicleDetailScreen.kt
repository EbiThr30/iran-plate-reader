package com.example.iranplatereader.app.ui.vehicledetail

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.example.iranplatereader.app.ui.UiEmptyState
import com.example.iranplatereader.app.ui.UiPageScaffold
import com.example.iranplatereader.app.ui.UiSectionCard
import com.example.iranplatereader.app.ui.system.ConfidenceIndicator
import com.example.iranplatereader.app.ui.system.ConfidenceLevel
import com.example.iranplatereader.app.ui.system.DemoBanner

/**
 * Vehicle detail UI state: one recognized vehicle with plate, confidence, evidence, and review actions.
 */
internal data class VehicleDetailUiState(
    val vehicleId: String? = null,
    val plateText: String? = null,
    val confidence: Float = 0f,
    val vehicleDescription: String? = null,
    val frameImage: android.graphics.Bitmap? = null,
    val cropImage: android.graphics.Bitmap? = null,
    val status: String = "PENDING", // PENDING / APPROVED / REJECTED
    val violation: String? = null,
    val address: String? = null,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val demoMode: Boolean = false,
)

/**
 * Vehicle detail screen: shows evidence images, plate info, and review controls.
 *
 * Review actions (approve/reject/edit plate/violation/address) are exposed as callbacks;
 * the integrator wires them to the review repository.
 */
@Composable
internal fun VehicleDetailScreen(
    state: VehicleDetailUiState,
    onApprove: (VehicleDetailUiState) -> Unit = {},
    onReject: (VehicleDetailUiState) -> Unit = {},
    onSavePlate: (String) -> Unit = {},
    onSaveViolation: (String?) -> Unit = {},
    onSaveAddress: (String?) -> Unit = {},
    onBack: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    UiPageScaffold(title = "جزئیات خودرو", modifier = modifier) {
        if (state.demoMode) {
            DemoBanner()
        }

        when {
            state.isLoading -> {
                UiSectionCard(title = "در حال بارگذاری") {
                    Text("در حال دریافت اطلاعات خودرو…")
                }
            }
            state.errorMessage != null -> {
                UiSectionCard(title = "خطا") {
                    Text(state.errorMessage, color = MaterialTheme.colorScheme.error)
                }
            }
            state.vehicleId == null -> {
                UiEmptyState(
                    title = "خودرویی انتخاب نشده",
                    message = "برای مشاهده جزئیات، ابتدا یک نتیجه را از فهرست انتخاب کنید.",
                )
            }
            else -> {
                VehicleInfoCard(state)
                EvidenceCard(state)
                ReviewCard(
                    state = state,
                    onApprove = onApprove,
                    onReject = onReject,
                    onSavePlate = onSavePlate,
                    onSaveViolation = onSaveViolation,
                    onSaveAddress = onSaveAddress,
                )
                TextButton(onClick = onBack) { Text("بازگشت") }
            }
        }
    }
}

@Composable
private fun VehicleInfoCard(state: VehicleDetailUiState, modifier: Modifier = Modifier) {
    val confidenceLevel = when {
        state.confidence >= 0.8f -> ConfidenceLevel.HIGH
        state.confidence >= 0.5f -> ConfidenceLevel.MEDIUM
        else -> ConfidenceLevel.LOW
    }

    UiSectionCard(title = "اطلاعات پلاک", modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    state.plateText ?: "—",
                    style = MaterialTheme.typography.titleMedium,
                )
                ConfidenceIndicator(level = confidenceLevel)
            }
            state.vehicleDescription?.let {
                Text(it, style = MaterialTheme.typography.bodySmall)
            }
            val statusLabel = when (state.status.uppercase()) {
                "APPROVED" -> "تأییدشده"
                "REJECTED" -> "ردشده"
                else -> "در انتظار بازبینی"
            }
            Text("وضعیت: $statusLabel", style = MaterialTheme.typography.labelMedium)
            state.violation?.let { Text("تخلف: $it", style = MaterialTheme.typography.bodySmall) }
            state.address?.let { Text("آدرس: $it", style = MaterialTheme.typography.bodySmall) }
        }
    }
}

@Composable
private fun EvidenceCard(state: VehicleDetailUiState, modifier: Modifier = Modifier) {
    UiSectionCard(title = "شواهد", modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            state.frameImage?.let { bmp ->
                Text("فریم کامل", style = MaterialTheme.typography.labelMedium)
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "فریم کامل خودرو",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentScale = ContentScale.Fit,
                )
            }
            state.cropImage?.let { bmp ->
                Text("برش پلاک", style = MaterialTheme.typography.labelMedium)
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "برش پلاک",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentScale = ContentScale.Fit,
                )
            }
            if (state.frameImage == null && state.cropImage == null) {
                Text(
                    "تصویری برای این نتیجه ثبت نشده است.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ReviewCard(
    state: VehicleDetailUiState,
    onApprove: (VehicleDetailUiState) -> Unit,
    onReject: (VehicleDetailUiState) -> Unit,
    onSavePlate: (String) -> Unit,
    onSaveViolation: (String?) -> Unit,
    onSaveAddress: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var plateText by rememberSaveable(state.vehicleId) {
        mutableStateOf(state.plateText ?: "")
    }
    var violation by rememberSaveable(state.vehicleId) {
        mutableStateOf(state.violation ?: "")
    }
    var address by rememberSaveable(state.vehicleId) {
        mutableStateOf(state.address ?: "")
    }

    UiSectionCard(title = "بازبینی", modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = plateText,
                onValueChange = { plateText = it },
                label = { Text("متن پلاک") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Button(
                onClick = { onSavePlate(plateText) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("ذخیره پلاک")
            }

            OutlinedTextField(
                value = violation,
                onValueChange = { violation = it },
                label = { Text("نوع تخلف") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("آدرس / موقعیت") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        onSaveViolation(violation.ifBlank { null })
                        onSaveAddress(address.ifBlank { null })
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("ذخیره تخلف/آدرس")
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onApprove(state.copy(plateText = plateText.ifBlank { null })) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("تأیید")
                }
                OutlinedButton(
                    onClick = { onReject(state) },
                    modifier = Modifier.weight(1f),
                ) {
                    Text("رد", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
