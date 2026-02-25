package com.example.correctloc.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.correctloc.MockLocationService
import com.example.correctloc.data.LocationDatabase
import com.example.correctloc.data.SavedLocation
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val context: Context get() = getApplication<Application>().applicationContext
    private val dao = LocationDatabase.getDatabase(context).locationDao()

    val savedLocations: StateFlow<List<SavedLocation>> = dao.getAllLocations()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    private val _selectedLocation = MutableStateFlow<SavedLocation?>(null)
    val selectedLocation: StateFlow<SavedLocation?> = _selectedLocation.asStateFlow()

    private val _isMocking = MutableStateFlow(false)
    val isMocking: StateFlow<Boolean> = _isMocking.asStateFlow()

    private val _uiMessage = MutableStateFlow<String?>(null)
    val uiMessage: StateFlow<String?> = _uiMessage.asStateFlow()

    private val _devOptionsRequired = MutableStateFlow(false)
    val devOptionsRequired: StateFlow<Boolean> = _devOptionsRequired.asStateFlow()

    init {
        viewModelScope.launch {
            MockLocationService.permissionDeniedEvent.collect {
                _isMocking.value = false
                _devOptionsRequired.value = true
            }
        }
    }

    fun selectLocation(location: SavedLocation) {
        _selectedLocation.value = location
    }

    fun addCurrentLocation(name: String) {
        viewModelScope.launch {
            try {
                val fusedClient = LocationServices.getFusedLocationProviderClient(context)
                val location = fusedClient.getCurrentLocation(
                    Priority.PRIORITY_HIGH_ACCURACY, null
                ).await()
                if (location == null) {
                    _uiMessage.value = "Could not get current location. Try again."
                    return@launch
                }
                val saved = SavedLocation(
                    name = name.trim().ifEmpty { "Location ${System.currentTimeMillis()}" },
                    latitude = location.latitude,
                    longitude = location.longitude
                )
                dao.insertLocation(saved)
                _uiMessage.value = "Saved: ${saved.name}"
            } catch (e: SecurityException) {
                _uiMessage.value = "Location permission denied."
            }
        }
    }

    fun addManualLocation(name: String, latitude: Double, longitude: Double) {
        viewModelScope.launch {
            val saved = SavedLocation(
                name = name.trim().ifEmpty { "Manual Location" },
                latitude = latitude,
                longitude = longitude
            )
            dao.insertLocation(saved)
            _uiMessage.value = "Saved: ${saved.name}"
        }
    }

    fun deleteLocation(location: SavedLocation) {
        viewModelScope.launch {
            dao.deleteLocation(location)
            if (_selectedLocation.value?.id == location.id) {
                _selectedLocation.value = null
            }
        }
    }

    fun activateMockLocation() {
        val location = _selectedLocation.value ?: return
        val intent = Intent(context, MockLocationService::class.java).apply {
            putExtra(MockLocationService.EXTRA_LATITUDE, location.latitude)
            putExtra(MockLocationService.EXTRA_LONGITUDE, location.longitude)
            putExtra(MockLocationService.EXTRA_NAME, location.name)
        }
        context.startForegroundService(intent)
        _isMocking.value = true
    }

    fun deactivateMockLocation() {
        context.stopService(Intent(context, MockLocationService::class.java))
        _isMocking.value = false
    }

    fun clearMessage() {
        _uiMessage.value = null
    }

    fun dismissDevOptionsDialog() {
        _devOptionsRequired.value = false
    }
}
