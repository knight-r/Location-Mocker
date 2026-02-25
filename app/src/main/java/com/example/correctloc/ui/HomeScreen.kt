package com.example.correctloc.ui

import android.Manifest
import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.correctloc.data.SavedLocation
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberMultiplePermissionsState
import com.google.accompanist.permissions.rememberPermissionState

@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel = viewModel()
) {
    val savedLocations by viewModel.savedLocations.collectAsStateWithLifecycle()
    val selectedLocation by viewModel.selectedLocation.collectAsStateWithLifecycle()
    val isMocking by viewModel.isMocking.collectAsStateWithLifecycle()
    val uiMessage by viewModel.uiMessage.collectAsStateWithLifecycle()
    val devOptionsRequired by viewModel.devOptionsRequired.collectAsStateWithLifecycle()

    val locationPermissionState = rememberMultiplePermissionsState(
        permissions = listOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
    )

    val notificationPermissionState = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        rememberPermissionState(Manifest.permission.POST_NOTIFICATIONS)
    } else {
        null
    }

    val hasLocationPermission = locationPermissionState.permissions
        .any { it.permission == Manifest.permission.ACCESS_FINE_LOCATION && it.status.isGranted }

    var showAddDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiMessage) {
        uiMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(title = { Text("CorrectLoc") })
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp)
        ) {
            if (!hasLocationPermission) {
                PermissionBanner(
                    onRequest = { locationPermissionState.launchMultiplePermissionRequest() }
                )
                Spacer(Modifier.height(16.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Saved Locations", style = MaterialTheme.typography.titleMedium)
                Button(onClick = { showAddDialog = true }) {
                    Icon(Icons.Default.LocationOn, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Add Location")
                }
            }

            Spacer(Modifier.height(12.dp))

            if (savedLocations.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No saved locations.\nTap \"Add Location\" to start.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.weight(1f)) {
                    items(savedLocations, key = { it.id }) { location ->
                        LocationListItem(
                            location = location,
                            isSelected = selectedLocation?.id == location.id,
                            onClick = { viewModel.selectLocation(location) },
                            onDelete = { viewModel.deleteLocation(location) }
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            if (isMocking) {
                AssistChip(
                    onClick = {},
                    label = { Text("Mock GPS Active: ${selectedLocation?.name}") },
                    leadingIcon = {
                        Icon(Icons.Default.LocationOn, contentDescription = null)
                    }
                )
                Spacer(Modifier.height(8.dp))
            }

            Button(
                onClick = {
                    if (isMocking) {
                        viewModel.deactivateMockLocation()
                    } else {
                        val notifPerm = notificationPermissionState
                        if (notifPerm != null && !notifPerm.status.isGranted) {
                            notifPerm.launchPermissionRequest()
                        } else {
                            viewModel.activateMockLocation()
                        }
                    }
                },
                enabled = isMocking || selectedLocation != null,
                modifier = Modifier.fillMaxWidth(),
                colors = if (isMocking) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    )
                } else {
                    ButtonDefaults.buttonColors()
                }
            ) {
                Text(if (isMocking) "Deactivate Mock GPS" else "Activate Mock GPS")
            }
        }
    }

    if (showAddDialog) {
        AddLocationDialog(
            hasLocationPermission = hasLocationPermission,
            onDismiss = { showAddDialog = false },
            onAddCurrent = { name ->
                showAddDialog = false
                viewModel.addCurrentLocation(name)
            },
            onAddManual = { name, lat, lng ->
                showAddDialog = false
                viewModel.addManualLocation(name, lat, lng)
            },
            onRequestLocationPermission = {
                locationPermissionState.launchMultiplePermissionRequest()
            }
        )
    }

    if (devOptionsRequired) {
        DeveloperOptionsDialog(onDismiss = { viewModel.dismissDevOptionsDialog() })
    }
}

@Composable
private fun LocationListItem(
    location: SavedLocation,
    isSelected: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val containerColor = if (isSelected)
        MaterialTheme.colorScheme.primaryContainer
    else
        MaterialTheme.colorScheme.surface

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = containerColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(location.name, style = MaterialTheme.typography.bodyLarge)
                Text(
                    text = "%.6f, %.6f".format(location.latitude, location.longitude),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete ${location.name}")
            }
        }
    }
}

@Composable
private fun PermissionBanner(onRequest: () -> Unit) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Location permission needed to save your current position.",
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium
            )
            TextButton(onClick = onRequest) { Text("Grant") }
        }
    }
}

@Composable
private fun AddLocationDialog(
    hasLocationPermission: Boolean,
    onDismiss: () -> Unit,
    onAddCurrent: (name: String) -> Unit,
    onAddManual: (name: String, lat: Double, lng: Double) -> Unit,
    onRequestLocationPermission: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var latText by remember { mutableStateOf("") }
    var lngText by remember { mutableStateOf("") }
    var isManual by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Location") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = isManual, onCheckedChange = { isManual = it })
                    Text("Enter coordinates manually")
                }
                if (isManual) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = latText,
                        onValueChange = { latText = it },
                        label = { Text("Latitude") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(4.dp))
                    OutlinedTextField(
                        value = lngText,
                        onValueChange = { lngText = it },
                        label = { Text("Longitude") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (isManual) {
                        val lat = latText.toDoubleOrNull() ?: return@TextButton
                        val lng = lngText.toDoubleOrNull() ?: return@TextButton
                        onAddManual(name, lat, lng)
                    } else {
                        if (!hasLocationPermission) {
                            onRequestLocationPermission()
                            onDismiss()
                        } else {
                            onAddCurrent(name)
                        }
                    }
                }
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun DeveloperOptionsDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Developer Options Required") },
        text = {
            Text(
                "This app needs to be set as the Mock Location App.\n\n" +
                "Steps:\n" +
                "1. Open Settings → About Phone\n" +
                "2. Tap Build Number 7 times to enable Developer Options\n" +
                "3. Go to Settings → Developer Options\n" +
                "4. Tap \"Select mock location app\"\n" +
                "5. Choose CorrectLoc\n\n" +
                "Then come back and try activating again."
            )
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Got it") }
        }
    )
}
