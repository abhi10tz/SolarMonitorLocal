package com.solarmonitor.local.ui.screens.equipmentedit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.solarmonitor.local.SolarMonitorApp
import com.solarmonitor.local.data.EquipmentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class EquipmentEditViewModel(
    private val equipmentId: Long,
    private val plantId: Long,
    private val equipmentRepository: EquipmentRepository,
) : ViewModel() {

    val isEditing: Boolean get() = equipmentId >= 0

    private val _form = MutableStateFlow(EquipmentForm())
    val form: StateFlow<EquipmentForm> = _form.asStateFlow()

    init {
        if (isEditing) {
            viewModelScope.launch {
                equipmentRepository.observe(equipmentId).first()?.let { equipment ->
                    _form.value = EquipmentForm(
                        serial = equipment.serial,
                        alias = equipment.alias,
                        model = equipment.model,
                    )
                }
            }
        }
    }

    fun setSerial(value: String) = update { it.copy(serial = value.trim().uppercase()) }
    fun setAlias(value: String) = update { it.copy(alias = value) }
    fun setModel(value: String) = update { it.copy(model = value) }

    fun save(onDone: () -> Unit) {
        val form = _form.value
        if (!form.canSave) return
        // A new equipment with an invalid plantId would violate the Room
        // foreign key (SQLiteConstraintException). Refuse instead of crashing.
        if (!isEditing && plantId < 0) return
        viewModelScope.launch {
            equipmentRepository.save(
                id = equipmentId.takeIf { isEditing },
                plantId = plantId,
                serial = form.serial,
                model = form.model,
                alias = form.alias,
            )
            onDone()
        }
    }

    fun deleteEquipment(onDone: () -> Unit) {
        if (!isEditing) return
        viewModelScope.launch {
            equipmentRepository.delete(equipmentId)
            onDone()
        }
    }

    private fun update(transform: (EquipmentForm) -> EquipmentForm) {
        _form.value = transform(_form.value)
    }

    companion object {
        fun factory(equipmentId: Long, plantId: Long): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SolarMonitorApp
                EquipmentEditViewModel(
                    equipmentId = equipmentId,
                    plantId = plantId,
                    equipmentRepository = app.container.equipmentRepository,
                )
            }
        }
    }
}
