package com.example.model

import android.graphics.Bitmap

enum class Occasion(val label: String, val subtitle: String) {
    WEDDING("Wedding", "Bridal & grand functions"),
    PARTY("Party", "Receptions & evenings"),
    CASUAL("Casual", "Daily & office wear"),
    FESTIVAL("Festival", "Puja & family celebrations")
}

enum class BlouseStyle(val label: String, val subtitle: String) {
    TRADITIONAL("Traditional", "Classic zari & heritage cuts"),
    MODERN("Modern", "Chic contemporary tailoring"),
    DESIGNER("Designer", "Statement backs & detailing"),
    SIMPLE_ELEGANT("Simple/Elegant", "Clean refined silhouette")
}

enum class SleeveStyle(val label: String, val subtitle: String) {
    SHORT("Short", "Above mid-bicep"),
    ELBOW_LENGTH("Elbow length", "Classic grace to elbow"),
    FULL("Full", "Wrist-length fitted sleeve")
}

enum class NeckStyle(val label: String, val subtitle: String) {
    ROUND("Round", "Timeless curved neck"),
    V_NECK("V-neck", "Lengthening tapered line"),
    SQUARE("Square", "Structured broad frame"),
    BOAT_NECK("Boat neck", "Wide shoulder elegance"),
    DESIGNER("Designer", "Sweetheart, keyhole or potli")
}

data class DesignOptions(
    val occasion: Occasion = Occasion.WEDDING,
    val blouseStyle: BlouseStyle = BlouseStyle.TRADITIONAL,
    val sleeveStyle: SleeveStyle = SleeveStyle.ELBOW_LENGTH,
    val neckStyle: NeckStyle = NeckStyle.ROUND
) {
    fun summaryLine(): String =
        "${occasion.label} • ${blouseStyle.label} • ${sleeveStyle.label} • ${neckStyle.label}"
}

data class FabricColorSwatch(
    val name: String,
    val hex: String
)

data class FabricAnalysis(
    val mainColors: List<FabricColorSwatch>,
    val pattern: String,
    val texture: String,
    val border: String,
    val fabricSummary: String
)

sealed interface DesignImageState {
    data object Idle : DesignImageState
    data object Loading : DesignImageState
    data class Ready(val bitmap: Bitmap) : DesignImageState
    data class Error(val message: String) : DesignImageState
}

data class BlouseDesignConcept(
    val id: String,
    val title: String,
    val shortDescription: String,
    val neckDetail: String,
    val sleeveDetail: String,
    val backDesign: String,
    val borderUsage: String,
    val contrastTrim: String,
    val tailorNotes: String,
    val imagePrompt: String,
    val imageState: DesignImageState = DesignImageState.Loading
)

enum class OrderStatus(val label: String) {
    PENDING("Stitching"),
    READY("Ready"),
    DELIVERED("Delivered");

    fun next(): OrderStatus = when (this) {
        PENDING -> READY
        READY -> DELIVERED
        DELIVERED -> PENDING
    }

    companion object {
        fun fromStored(value: String): OrderStatus =
            entries.firstOrNull { it.name == value } ?: PENDING
    }
}

sealed interface GenerationUiState {
    data object Idle : GenerationUiState
    data object AnalyzingFabric : GenerationUiState
    data class Ready(
        val analysis: FabricAnalysis,
        val concepts: List<BlouseDesignConcept>
    ) : GenerationUiState
    data class Error(val message: String) : GenerationUiState
}
