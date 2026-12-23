package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.ai.BlouseAiService
import com.example.data.AppDatabase
import com.example.data.CustomerOrderEntity
import com.example.data.CustomerOrderRepository
import com.example.media.FabricImageManager
import com.example.model.BlouseDesignConcept
import com.example.model.BlouseStyle
import com.example.model.DesignImageState
import com.example.model.DesignOptions
import com.example.model.FabricAnalysis
import com.example.model.GenerationUiState
import com.example.model.NeckStyle
import com.example.model.Occasion
import com.example.model.OrderStatus
import com.example.model.SleeveStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.TimeUnit

private const val TAG = "TailorStudioViewModel"

data class StudioUiState(
    val fabricUri: Uri? = null,
    val fabricBitmap: Bitmap? = null,
    val fabricRotationDegrees: Float = 0f,
    val isLoadingFabric: Boolean = false,
    val fabricLoadError: String? = null,
    val designOptions: DesignOptions = DesignOptions(),
    val generationState: GenerationUiState = GenerationUiState.Idle,
    val selectedDesignId: String? = null,
    val pendingCameraUri: Uri? = null,
    val isSavingOrder: Boolean = false,
    val saveMessage: String? = null,
    val lastErrorMessage: String? = null
) {
    val selectedDesign: BlouseDesignConcept?
        get() = (generationState as? GenerationUiState.Ready)
            ?.concepts
            ?.firstOrNull { it.id == selectedDesignId }
}

class TailorStudioViewModel(
    application: Application,
    private val repository: CustomerOrderRepository,
    private val aiService: BlouseAiService
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(StudioUiState())
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    val savedOrders: StateFlow<List<CustomerOrderEntity>> = repository.orders
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private var generationJob: Job? = null
    private val imageGenerationSemaphore = Semaphore(2)

    fun prepareCameraCapture(): Uri {
        val uri = FabricImageManager.createCameraPhotoUri(getApplication())
        _uiState.update { it.copy(pendingCameraUri = uri) }
        return uri
    }

    fun onCameraCaptureResult(success: Boolean) {
        val uri = _uiState.value.pendingCameraUri
        if (success && uri != null) {
            onFabricSelected(uri)
        }
    }

    fun onFabricSelected(uri: Uri) {
        generationJob?.cancel()
        _uiState.update {
            it.copy(
                fabricUri = uri,
                fabricBitmap = null,
                fabricRotationDegrees = 0f,
                isLoadingFabric = true,
                fabricLoadError = null,
                generationState = GenerationUiState.Idle,
                selectedDesignId = null
            )
        }
        viewModelScope.launch {
            val bitmap = FabricImageManager.loadScaledBitmap(getApplication(), uri, rotationDegrees = 0f)
            _uiState.update {
                if (bitmap != null) {
                    it.copy(fabricBitmap = bitmap, isLoadingFabric = false, fabricLoadError = null)
                } else {
                    it.copy(
                        isLoadingFabric = false,
                        fabricLoadError = "Could not open this photo. Please try another image."
                    )
                }
            }
        }
    }

    fun rotateFabricPhoto() {
        val uri = _uiState.value.fabricUri ?: return
        val newRotation = (_uiState.value.fabricRotationDegrees + 90f) % 360f
        _uiState.update { it.copy(isLoadingFabric = true, fabricRotationDegrees = newRotation) }
        viewModelScope.launch {
            val bitmap = FabricImageManager.loadScaledBitmap(getApplication(), uri, rotationDegrees = newRotation)
            _uiState.update {
                it.copy(
                    fabricBitmap = bitmap ?: it.fabricBitmap,
                    isLoadingFabric = false
                )
            }
        }
    }

    fun updateOccasion(occasion: Occasion) {
        _uiState.update { it.copy(designOptions = it.designOptions.copy(occasion = occasion)) }
    }

    fun updateBlouseStyle(style: BlouseStyle) {
        _uiState.update { it.copy(designOptions = it.designOptions.copy(blouseStyle = style)) }
    }

    fun updateSleeveStyle(sleeve: SleeveStyle) {
        _uiState.update { it.copy(designOptions = it.designOptions.copy(sleeveStyle = sleeve)) }
    }

    fun updateNeckStyle(neck: NeckStyle) {
        _uiState.update { it.copy(designOptions = it.designOptions.copy(neckStyle = neck)) }
    }

    fun generateDesigns() {
        val fabricBitmap = _uiState.value.fabricBitmap
        if (fabricBitmap == null) {
            _uiState.update {
                it.copy(generationState = GenerationUiState.Error("Please select a fabric photo first."))
            }
            return
        }

        val options = _uiState.value.designOptions
        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    generationState = GenerationUiState.AnalyzingFabric,
                    selectedDesignId = null
                )
            }
            try {
                val plan = aiService.analyzeFabricAndPlanDesigns(fabricBitmap, options)
                _uiState.update {
                    it.copy(
                        generationState = GenerationUiState.Ready(
                            analysis = plan.analysis,
                            concepts = plan.concepts
                        )
                    )
                }
                // Generate all 4 matching blouse images (2 concurrent to stay snappy & safe)
                plan.concepts.forEach { concept ->
                    launch {
                        renderConceptImage(
                            fabricBitmap = fabricBitmap,
                            analysis = plan.analysis,
                            options = options,
                            conceptId = concept.id
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Fabric analysis timed out", e)
                _uiState.update {
                    it.copy(generationState = GenerationUiState.Error(aiService.readableError(e)))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Fabric analysis failed", e)
                _uiState.update {
                    it.copy(generationState = GenerationUiState.Error(aiService.readableError(e)))
                }
            }
        }
    }

    fun retryConceptImage(conceptId: String) {
        val state = _uiState.value
        val fabricBitmap = state.fabricBitmap ?: return
        val ready = state.generationState as? GenerationUiState.Ready ?: return
        updateConceptImageState(conceptId, DesignImageState.Loading)
        viewModelScope.launch {
            renderConceptImage(
                fabricBitmap = fabricBitmap,
                analysis = ready.analysis,
                options = state.designOptions,
                conceptId = conceptId
            )
        }
    }

    private suspend fun renderConceptImage(
        fabricBitmap: Bitmap,
        analysis: FabricAnalysis,
        options: DesignOptions,
        conceptId: String
    ) {
        val concept = (_uiState.value.generationState as? GenerationUiState.Ready)
            ?.concepts
            ?.firstOrNull { it.id == conceptId }
            ?: return

        imageGenerationSemaphore.withPermit {
            try {
                val bitmap = aiService.generateBlouseImage(
                    fabricBitmap = fabricBitmap,
                    concept = concept,
                    analysis = analysis,
                    options = options
                )
                updateConceptImageState(conceptId, DesignImageState.Ready(bitmap))
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Image generation timed out for $conceptId", e)
                updateConceptImageState(
                    conceptId,
                    DesignImageState.Error("Timed out. Tap Retry Image to try again.")
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed for $conceptId", e)
                updateConceptImageState(
                    conceptId,
                    DesignImageState.Error(aiService.readableError(e))
                )
            }
        }
    }

    private fun updateConceptImageState(conceptId: String, newImageState: DesignImageState) {
        _uiState.update { current ->
            val ready = current.generationState as? GenerationUiState.Ready ?: return@update current
            val updatedConcepts = ready.concepts.map { concept ->
                if (concept.id == conceptId) concept.copy(imageState = newImageState) else concept
            }
            current.copy(generationState = ready.copy(concepts = updatedConcepts))
        }
    }

    fun selectDesign(conceptId: String) {
        _uiState.update { it.copy(selectedDesignId = conceptId) }
    }

    fun defaultDeliveryDateMillis(): Long =
        System.currentTimeMillis() + TimeUnit.DAYS.toMillis(7)

    fun saveCustomerOrder(
        customerName: String,
        phoneNumber: String,
        measurementsNotes: String,
        deliveryDateMillis: Long,
        stitchingPrice: String,
        onSaved: () -> Unit
    ) {
        val current = _uiState.value
        val selected = current.selectedDesign ?: return
        val designBitmap = (selected.imageState as? DesignImageState.Ready)?.bitmap

        _uiState.update { it.copy(isSavingOrder = true, saveMessage = null, lastErrorMessage = null) }
        viewModelScope.launch {
            try {
                repository.saveOrder(
                    customerName = customerName,
                    phoneNumber = phoneNumber,
                    measurementsNotes = measurementsNotes,
                    designTitle = selected.title,
                    designDescription = selected.shortDescription,
                    designTailorNotes = buildString {
                        appendLine("Neck: ${selected.neckDetail}")
                        appendLine("Sleeves: ${selected.sleeveDetail}")
                        appendLine("Back: ${selected.backDesign}")
                        appendLine("Border: ${selected.borderUsage}")
                        appendLine("Trim: ${selected.contrastTrim}")
                        append(selected.tailorNotes)
                    }.trim(),
                    optionsSummary = current.designOptions.summaryLine(),
                    deliveryDateMillis = deliveryDateMillis,
                    stitchingPrice = stitchingPrice,
                    fabricBitmap = current.fabricBitmap,
                    designBitmap = designBitmap
                )
                _uiState.update {
                    it.copy(
                        isSavingOrder = false,
                        saveMessage = customerName.trim()
                    )
                }
                onSaved()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to save customer order", e)
                _uiState.update {
                    it.copy(
                        isSavingOrder = false,
                        lastErrorMessage = "Could not save order locally. Please try again."
                    )
                }
            }
        }
    }

    fun cycleOrderStatus(order: CustomerOrderEntity) {
        val next = OrderStatus.fromStored(order.status).next()
        viewModelScope.launch {
            repository.updateStatus(order.id, next)
        }
    }

    fun deleteOrder(order: CustomerOrderEntity) {
        viewModelScope.launch {
            repository.deleteOrder(order)
        }
    }

    fun clearSaveMessage() {
        _uiState.update { it.copy(saveMessage = null) }
    }

    fun resetStudio() {
        generationJob?.cancel()
        _uiState.update {
            StudioUiState(
                designOptions = it.designOptions
            )
        }
    }

    companion object {
        fun provideFactory(application: Application): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val database = AppDatabase.getInstance(application)
                val repository = CustomerOrderRepository(application, database.customerOrderDao())
                val aiService = BlouseAiService()
                TailorStudioViewModel(application, repository, aiService)
            }
        }
    }
}
