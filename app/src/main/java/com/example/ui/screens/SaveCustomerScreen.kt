package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CurrencyRupee
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Straighten
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BlouseDesignConcept
import com.example.model.DesignImageState
import com.example.model.DesignOptions
import com.example.ui.components.FlowStepIndicator
import com.example.ui.components.FriendlyErrorCard
import com.example.ui.components.PrimaryActionButton
import com.example.ui.components.StudioTopBar
import com.example.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SaveCustomerScreen(
    fabricBitmap: Bitmap?,
    selectedDesign: BlouseDesignConcept?,
    options: DesignOptions,
    defaultDeliveryDateMillis: Long,
    isSaving: Boolean,
    errorMessage: String?,
    onBack: () -> Unit,
    onSaveOrder: (
        customerName: String,
        phoneNumber: String,
        measurementsNotes: String,
        deliveryDateMillis: Long,
        stitchingPrice: String
    ) -> Unit,
    modifier: Modifier = Modifier
) {
    var customerName by rememberSaveable { mutableStateOf("") }
    var phoneNumber by rememberSaveable { mutableStateOf("") }
    var measurementsNotes by rememberSaveable { mutableStateOf("") }
    var stitchingPrice by rememberSaveable { mutableStateOf("") }
    var deliveryDateMillis by rememberSaveable { mutableLongStateOf(defaultDeliveryDateMillis) }
    var showDatePicker by remember { mutableStateOf(false) }

    var nameError by rememberSaveable { mutableStateOf<String?>(null) }
    var phoneError by rememberSaveable { mutableStateOf<String?>(null) }

    val requiredNameMsg = stringResource(R.string.save_error_name)
    val requiredPhoneMsg = stringResource(R.string.save_error_phone)
    val quickLabels = remember {
        listOf("Bust: ", "Waist: ", "Length: ", "Sleeve: ", "Shoulder: ", "Armhole: ", "Back Hook")
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = deliveryDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { deliveryDateMillis = it }
                        showDatePicker = false
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDatePicker = false },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        StudioTopBar(
            title = stringResource(R.string.save_title),
            subtitle = stringResource(R.string.save_subtitle),
            onBack = onBack
        )
        FlowStepIndicator(currentStep = 4, totalSteps = 4)

        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Selected design + fabric preview card
            if (selectedDesign != null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val designBitmap = (selectedDesign.imageState as? DesignImageState.Ready)?.bitmap
                        if (designBitmap != null) {
                            Image(
                                bitmap = designBitmap.asImageBitmap(),
                                contentDescription = selectedDesign.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 68.dp, height = 84.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        } else if (fabricBitmap != null) {
                            Image(
                                bitmap = fabricBitmap.asImageBitmap(),
                                contentDescription = stringResource(R.string.preview_fabric_cd),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(width = 68.dp, height = 84.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.save_selected_design),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = selectedDesign.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = options.summaryLine(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (errorMessage != null) {
                FriendlyErrorCard(
                    title = "Save Failed",
                    message = errorMessage
                )
            }

            // Customer Name
            OutlinedTextField(
                value = customerName,
                onValueChange = {
                    customerName = it
                    if (nameError != null) nameError = null
                },
                label = { Text(stringResource(R.string.save_customer_name)) },
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                isError = nameError != null,
                supportingText = nameError?.let { msg -> { Text(msg) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_name_input")
            )

            // Phone Number
            OutlinedTextField(
                value = phoneNumber,
                onValueChange = {
                    phoneNumber = it
                    if (phoneError != null) phoneError = null
                },
                label = { Text(stringResource(R.string.save_phone_number)) },
                leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                isError = phoneError != null,
                supportingText = phoneError?.let { msg -> { Text(msg) } },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_phone_input")
            )

            // Measurements & Notes
            OutlinedTextField(
                value = measurementsNotes,
                onValueChange = { measurementsNotes = it },
                label = { Text(stringResource(R.string.save_measurements)) },
                placeholder = { Text(stringResource(R.string.save_measurements_hint)) },
                leadingIcon = { Icon(Icons.Filled.Straighten, contentDescription = null) },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customer_measurements_input")
            )

            // Quick measurement chips for fast tapping without heavy typing
            Text(
                text = stringResource(R.string.save_quick_insert_label),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickLabels.forEach { label ->
                    Surface(
                        onClick = {
                            measurementsNotes = if (measurementsNotes.isBlank()) {
                                label
                            } else {
                                "${measurementsNotes.trimEnd()}\n$label"
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Text(
                            text = "+ ${label.trimEnd(':', ' ')}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            // Delivery Date Picker row
            OutlinedButton(
                onClick = { showDatePicker = true },
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .testTag("pick_delivery_date_button")
            ) {
                Icon(
                    imageVector = Icons.Filled.CalendarToday,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "${stringResource(R.string.save_delivery_date)}: ${FormatUtils.formatDate(deliveryDateMillis)}",
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = stringResource(R.string.save_pick_date),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Stitching Price
            OutlinedTextField(
                value = stitchingPrice,
                onValueChange = { stitchingPrice = it },
                label = { Text(stringResource(R.string.save_stitching_price)) },
                leadingIcon = { Icon(Icons.Filled.CurrencyRupee, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stitching_price_input")
            )

            Spacer(modifier = Modifier.height(10.dp))
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                contentAlignment = Alignment.Center
            ) {
                PrimaryActionButton(
                    text = if (isSaving) "Saving Order…" else stringResource(R.string.save_button),
                    icon = Icons.Filled.CheckCircle,
                    enabled = !isSaving && selectedDesign != null,
                    onClick = {
                        var valid = true
                        if (customerName.isBlank()) {
                            nameError = requiredNameMsg
                            valid = false
                        }
                        if (phoneNumber.isBlank()) {
                            phoneError = requiredPhoneMsg
                            valid = false
                        }
                        if (valid) {
                            onSaveOrder(
                                customerName,
                                phoneNumber,
                                measurementsNotes,
                                deliveryDateMillis,
                                stitchingPrice
                            )
                        }
                    },
                    modifier = Modifier.widthIn(max = 600.dp),
                    testTag = "save_order_submit_button"
                )
            }
        }
    }
}
