package com.solarmonitor.local.ui.screens.plantedit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.solarmonitor.local.SolarMonitorApp
import com.solarmonitor.local.data.PlantRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PlantEditViewModel(
    private val plantId: Long,
    private val plantRepository: PlantRepository,
) : ViewModel() {

    val isEditing: Boolean get() = plantId >= 0

    private val _form = MutableStateFlow(PlantForm())
    val form: StateFlow<PlantForm> = _form.asStateFlow()

    init {
        if (isEditing) {
            viewModelScope.launch {
                plantRepository.observe(plantId).first()?.let { plant ->
                    _form.value = PlantForm(
                        name = plant.name,
                        ratedPowerText = if (plant.ratedPowerKw > 0) plant.ratedPowerKw.toString() else "",
                    )
                }
            }
        }
    }

    fun setName(value: String) = update { it.copy(name = value) }
    fun setRatedPower(value: String) = update { it.copy(ratedPowerText = value.filter { c -> c.isDigit() || c == '.' }) }

    fun save(onDone: () -> Unit) {
        val form = _form.value
        if (!form.canSave) return
        viewModelScope.launch {
            plantRepository.save(plantId.takeIf { isEditing }, form.name, form.ratedPowerKw)
            onDone()
        }
    }

    fun deletePlant(onDone: () -> Unit) {
        if (!isEditing) return
        viewModelScope.launch {
            plantRepository.delete(plantId)
            onDone()
        }
    }

    private fun update(transform: (PlantForm) -> PlantForm) {
        _form.value = transform(_form.value)
    }

    companion object {
        fun factory(plantId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SolarMonitorApp
                PlantEditViewModel(
                    plantId = plantId,
                    plantRepository = app.container.plantRepository,
                )
            }
        }
    }
}
