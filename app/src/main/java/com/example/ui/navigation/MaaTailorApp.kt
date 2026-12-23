package com.example.ui.navigation

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.screens.DesignOptionsScreen
import com.example.ui.screens.FabricPreviewScreen
import com.example.ui.screens.GeneratedDesignsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OrdersScreen
import com.example.ui.screens.SaveCustomerScreen
import com.example.ui.viewmodel.TailorStudioViewModel

enum class AppScreen {
    HOME,
    FABRIC_PREVIEW,
    DESIGN_OPTIONS,
    GENERATED_DESIGNS,
    SAVE_CUSTOMER,
    ORDERS
}

@Composable
fun MaaTailorApp(
    viewModel: TailorStudioViewModel
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val savedOrders by viewModel.savedOrders.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentScreen by remember { mutableStateOf(AppScreen.HOME) }
    var showCameraRationale by remember { mutableStateOf(false) }
    var showCameraDeniedDialog by remember { mutableStateOf(false) }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        viewModel.onCameraCaptureResult(success)
        if (success) {
            currentScreen = AppScreen.FABRIC_PREVIEW
        }
    }

    val launchCamera = {
        val outputUri = viewModel.prepareCameraCapture()
        takePictureLauncher.launch(outputUri)
    }

    // Zero-permission Android Photo Picker (Google Play compliant!)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.onFabricSelected(uri)
            currentScreen = AppScreen.FABRIC_PREVIEW
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCamera()
        } else {
            showCameraDeniedDialog = true
        }
    }

    val requestCameraWithExplanation = {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            launchCamera()
        } else {
            showCameraRationale = true
        }
    }

    val launchGalleryPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    // Confirmation snackbar after saving a customer order
    val savedMessageTemplate = stringResource(R.string.save_success_message)
    LaunchedEffect(uiState.saveMessage) {
        val customer = uiState.saveMessage
        if (!customer.isNullOrBlank()) {
            snackbarHostState.showSnackbar(savedMessageTemplate.format(customer))
            viewModel.clearSaveMessage()
        }
    }

    // Back button handling for secondary screens
    BackHandler(enabled = currentScreen != AppScreen.HOME) {
        currentScreen = when (currentScreen) {
            AppScreen.FABRIC_PREVIEW -> AppScreen.HOME
            AppScreen.DESIGN_OPTIONS -> AppScreen.FABRIC_PREVIEW
            AppScreen.GENERATED_DESIGNS -> AppScreen.DESIGN_OPTIONS
            AppScreen.SAVE_CUSTOMER -> AppScreen.GENERATED_DESIGNS
            AppScreen.ORDERS -> AppScreen.HOME
            AppScreen.HOME -> AppScreen.HOME
        }
    }

    val showTopLevelNav = currentScreen == AppScreen.HOME || currentScreen == AppScreen.ORDERS

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (showTopLevelNav && !useNavRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        NavigationBarItem(
                            selected = currentScreen == AppScreen.HOME,
                            onClick = { currentScreen = AppScreen.HOME },
                            icon = {
                                Icon(
                                    imageVector = if (currentScreen == AppScreen.HOME)
                                        Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome,
                                    contentDescription = stringResource(R.string.nav_studio)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_studio)) },
                            modifier = Modifier.testTag("nav_studio_tab")
                        )
                        NavigationBarItem(
                            selected = currentScreen == AppScreen.ORDERS,
                            onClick = { currentScreen = AppScreen.ORDERS },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (savedOrders.isNotEmpty()) {
                                            Badge { Text("${savedOrders.size}") }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (currentScreen == AppScreen.ORDERS)
                                            Icons.Filled.ReceiptLong else Icons.Outlined.ReceiptLong,
                                        contentDescription = stringResource(R.string.nav_orders)
                                    )
                                }
                            },
                            label = { Text(stringResource(R.string.nav_orders)) },
                            modifier = Modifier.testTag("nav_orders_tab")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (showTopLevelNav && useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        NavigationRailItem(
                            selected = currentScreen == AppScreen.HOME,
                            onClick = { currentScreen = AppScreen.HOME },
                            icon = {
                                Icon(
                                    imageVector = if (currentScreen == AppScreen.HOME)
                                        Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome,
                                    contentDescription = stringResource(R.string.nav_studio)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_studio)) }
                        )
                        NavigationRailItem(
                            selected = currentScreen == AppScreen.ORDERS,
                            onClick = { currentScreen = AppScreen.ORDERS },
                            icon = {
                                BadgedBox(
                                    badge = {
                                        if (savedOrders.isNotEmpty()) {
                                            Badge { Text("${savedOrders.size}") }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (currentScreen == AppScreen.ORDERS)
                                            Icons.Filled.ReceiptLong else Icons.Outlined.ReceiptLong,
                                        contentDescription = stringResource(R.string.nav_orders)
                                    )
                                }
                            },
                            label = { Text(stringResource(R.string.nav_orders)) }
                        )
                    }
                }

                Crossfade(
                    targetState = currentScreen,
                    label = "screenTransition",
                    modifier = Modifier.weight(1f)
                ) { screen ->
                    when (screen) {
                        AppScreen.HOME -> HomeScreen(
                            savedOrderCount = savedOrders.size,
                            onTakePhotoClick = requestCameraWithExplanation,
                            onChooseGalleryClick = launchGalleryPicker,
                            onOpenOrdersClick = { currentScreen = AppScreen.ORDERS }
                        )

                        AppScreen.FABRIC_PREVIEW -> FabricPreviewScreen(
                            fabricBitmap = uiState.fabricBitmap,
                            isLoading = uiState.isLoadingFabric,
                            errorMessage = uiState.fabricLoadError,
                            onBack = { currentScreen = AppScreen.HOME },
                            onRotate = { viewModel.rotateFabricPhoto() },
                            onChangePhoto = { currentScreen = AppScreen.HOME },
                            onContinue = { currentScreen = AppScreen.DESIGN_OPTIONS }
                        )

                        AppScreen.DESIGN_OPTIONS -> DesignOptionsScreen(
                            fabricBitmap = uiState.fabricBitmap,
                            options = uiState.designOptions,
                            onBack = { currentScreen = AppScreen.FABRIC_PREVIEW },
                            onSelectOccasion = viewModel::updateOccasion,
                            onSelectBlouseStyle = viewModel::updateBlouseStyle,
                            onSelectSleeveStyle = viewModel::updateSleeveStyle,
                            onSelectNeckStyle = viewModel::updateNeckStyle,
                            onGenerateDesigns = {
                                viewModel.generateDesigns()
                                currentScreen = AppScreen.GENERATED_DESIGNS
                            }
                        )

                        AppScreen.GENERATED_DESIGNS -> GeneratedDesignsScreen(
                            fabricBitmap = uiState.fabricBitmap,
                            options = uiState.designOptions,
                            generationState = uiState.generationState,
                            selectedDesignId = uiState.selectedDesignId,
                            onBack = { currentScreen = AppScreen.DESIGN_OPTIONS },
                            onSelectDesign = viewModel::selectDesign,
                            onRetryImage = viewModel::retryConceptImage,
                            onRegenerate = { viewModel.generateDesigns() },
                            onProceedToSave = { currentScreen = AppScreen.SAVE_CUSTOMER }
                        )

                        AppScreen.SAVE_CUSTOMER -> SaveCustomerScreen(
                            fabricBitmap = uiState.fabricBitmap,
                            selectedDesign = uiState.selectedDesign,
                            options = uiState.designOptions,
                            defaultDeliveryDateMillis = viewModel.defaultDeliveryDateMillis(),
                            isSaving = uiState.isSavingOrder,
                            errorMessage = uiState.lastErrorMessage,
                            onBack = { currentScreen = AppScreen.GENERATED_DESIGNS },
                            onSaveOrder = { name, phone, notes, dateMillis, price ->
                                viewModel.saveCustomerOrder(
                                    customerName = name,
                                    phoneNumber = phone,
                                    measurementsNotes = notes,
                                    deliveryDateMillis = dateMillis,
                                    stitchingPrice = price,
                                    onSaved = {
                                        viewModel.resetStudio()
                                        currentScreen = AppScreen.ORDERS
                                    }
                                )
                            }
                        )

                        AppScreen.ORDERS -> OrdersScreen(
                            orders = savedOrders,
                            onStartNewDesign = {
                                viewModel.resetStudio()
                                currentScreen = AppScreen.HOME
                            },
                            onCycleStatus = viewModel::cycleOrderStatus,
                            onDeleteOrder = viewModel::deleteOrder
                        )
                    }
                }
            }
        }
    }

    // Camera permission explanation dialog before prompting Android OS
    if (showCameraRationale) {
        AlertDialog(
            onDismissRequest = { showCameraRationale = false },
            title = { Text(stringResource(R.string.camera_permission_title)) },
            text = { Text(stringResource(R.string.camera_permission_rationale)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCameraRationale = false
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(stringResource(R.string.camera_permission_allow))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showCameraRationale = false },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    // Graceful camera permission denial dialog with Gallery fallback + Settings shortcut
    if (showCameraDeniedDialog) {
        AlertDialog(
            onDismissRequest = { showCameraDeniedDialog = false },
            title = { Text(stringResource(R.string.camera_permission_denied_title)) },
            text = { Text(stringResource(R.string.camera_permission_denied_message)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showCameraDeniedDialog = false
                        launchGalleryPicker()
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(stringResource(R.string.action_use_gallery))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showCameraDeniedDialog = false
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        context.startActivity(intent)
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(stringResource(R.string.action_open_settings))
                }
            }
        )
    }
}
