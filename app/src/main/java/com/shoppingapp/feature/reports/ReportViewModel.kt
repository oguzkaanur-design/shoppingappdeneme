package com.shoppingapp.feature.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shoppingapp.data.model.PantryRow
import com.shoppingapp.data.model.PfandEntry
import com.shoppingapp.data.repository.ShoppingRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class ReportUiState(
    val pendingPfand: List<PfandEntry> = emptyList(),
    val returnedPfand: List<PfandEntry> = emptyList(),
    val pantry: List<PantryRow> = emptyList(),
    val loading: Boolean = true
) {
    val pendingUnits: Int get() = pendingPfand.sumOf { it.quantity }
    val pfandValue: Double get() = pendingPfand.sumOf { it.unitAmount * it.quantity }
    val pantryCount: Int get() = pantry.size
    val criticalCount: Int get() = pantry.count { it.currentQuantity <= it.minThreshold }
}

@HiltViewModel
class ReportViewModel @Inject constructor(
    repository: ShoppingRepository
) : ViewModel() {

    val uiState: StateFlow<ReportUiState> = combine(
        repository.pendingPfand,
        repository.returnedPfand,
        repository.pantryRows
    ) { pending, returned, pantry ->
        ReportUiState(
            pendingPfand = pending,
            returnedPfand = returned,
            pantry = pantry,
            loading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ReportUiState()
    )
}
