package com.gpsspy.gpstracker.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gpsspy.gpstracker.R
import com.gpsspy.gpstracker.ui.viewmodels.SettingsEvent
import com.gpsspy.gpstracker.ui.viewmodels.SettingsViewModel

@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val locale = LocalLocale.current.platformLocale
    val keyboardController = LocalSoftwareKeyboardController.current

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val homeLocation by viewModel.homeLocation.collectAsStateWithLifecycle()
    val workLocation by viewModel.workLocation.collectAsStateWithLifecycle()
    val analysisRadius by viewModel.analysisRadius.collectAsStateWithLifecycle()

    val homeAddressState = rememberTextFieldState()
    val workAddressState = rememberTextFieldState()

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                SettingsEvent.HomeLocationUpdated -> {
                    homeAddressState.clearText()
                    Toast.makeText(
                        context,
                        resources.getString(R.string.settings_toast_home_updated),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                SettingsEvent.WorkLocationUpdated -> {
                    workAddressState.clearText()
                    Toast.makeText(
                        context,
                        resources.getString(R.string.settings_toast_work_updated),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                SettingsEvent.GeocoderUnavailable -> {
                    Toast.makeText(
                        context,
                        resources.getString(R.string.settings_toast_geocoder_unavailable),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                SettingsEvent.AddressNotFound -> {
                    Toast.makeText(
                        context,
                        resources.getString(
                            R.string.settings_toast_error,
                            resources.getString(R.string.settings_toast_address_not_found)
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                SettingsEvent.CoordinatesNotFound -> {
                    Toast.makeText(
                        context,
                        resources.getString(
                            R.string.settings_toast_error,
                            resources.getString(R.string.settings_toast_coordinates_not_found)
                        ),
                        Toast.LENGTH_SHORT
                    ).show()
                }
                is SettingsEvent.GeocodeError -> {
                    val reason = event.message ?: resources.getString(R.string.settings_toast_unknown_error)
                    Toast.makeText(
                        context,
                        resources.getString(R.string.settings_toast_error, reason),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val performHomeSearch = {
        val query = homeAddressState.text.toString()
        if (query.isNotBlank() && !uiState.isGeocodingHome) {
            keyboardController?.hide()
            viewModel.geocodeAddress(query, isHome = true)
        }
    }

    val performWorkSearch = {
        val query = workAddressState.text.toString()
        if (query.isNotBlank() && !uiState.isGeocodingWork) {
            keyboardController?.hide()
            viewModel.geocodeAddress(query, isHome = false)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Text(
            text = stringResource(id = R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )

        // Home Location Section
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(id = R.string.settings_home_location),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                if (homeLocation.first != null && homeLocation.second != null) {
                    val lat = homeLocation.first!!
                    val lng = homeLocation.second!!
                    Text(
                        text = stringResource(
                            id = R.string.settings_location_current,
                            String.format(locale, "%.5f", lat),
                            String.format(locale, "%.5f", lng)
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                } else {
                    Text(
                        text = stringResource(id = R.string.settings_location_not_set),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                OutlinedTextField(
                    state = homeAddressState,
                    label = { Text(stringResource(id = R.string.settings_address_hint)) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onKeyboardAction = { performHomeSearch() },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { performHomeSearch() },
                    enabled = !uiState.isGeocodingHome && homeAddressState.text.isNotBlank(),
                    modifier = Modifier
                        .align(Alignment.End)
                        .heightIn(min = 48.dp)
                ) {
                    if (uiState.isGeocodingHome) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Text(stringResource(id = R.string.settings_search_save))
                    }
                }
            }
        }

        // Work Location Section
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(id = R.string.settings_work_location),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                if (workLocation.first != null && workLocation.second != null) {
                    val lat = workLocation.first!!
                    val lng = workLocation.second!!
                    Text(
                        text = stringResource(
                            id = R.string.settings_location_current,
                            String.format(locale, "%.5f", lat),
                            String.format(locale, "%.5f", lng)
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                } else {
                    Text(
                        text = stringResource(id = R.string.settings_location_not_set),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                OutlinedTextField(
                    state = workAddressState,
                    label = { Text(stringResource(id = R.string.settings_address_hint)) },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    onKeyboardAction = { performWorkSearch() },
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = { performWorkSearch() },
                    enabled = !uiState.isGeocodingWork && workAddressState.text.isNotBlank(),
                    modifier = Modifier
                        .align(Alignment.End)
                        .heightIn(min = 48.dp)
                ) {
                    if (uiState.isGeocodingWork) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = MaterialTheme.colorScheme.onPrimary)
                    } else {
                        Text(stringResource(id = R.string.settings_search_save))
                    }
                }
            }
        }

        // Analysis Radius Section
        ElevatedCard(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.elevatedCardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(id = R.string.settings_analysis_radius),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                Text(
                    text = stringResource(id = R.string.settings_radius_meters, analysisRadius.toInt()),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                val sliderState = rememberSliderState(
                    value = analysisRadius.coerceIn(50f, 500f),
                    steps = 8,
                    trackRange = 50f..500f
                )
                LaunchedEffect(analysisRadius) {
                    val target = analysisRadius.coerceIn(50f, 500f)
                    if (!sliderState.isDragging && sliderState.value != target) {
                        sliderState.value = target
                    }
                }

                Slider(
                    state = sliderState,
                    onValueChange = { newValue ->
                        sliderState.value = newValue
                        viewModel.updateAnalysisRadius(newValue)
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
