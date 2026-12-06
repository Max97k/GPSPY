package com.gpsspy.gpstracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.wear.compose.foundation.lazy.TransformingLazyColumn
import androidx.wear.compose.foundation.lazy.rememberTransformingLazyColumnState
import androidx.wear.compose.material3.AppScaffold
import androidx.wear.compose.material3.Button
import androidx.wear.compose.material3.ButtonDefaults
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.ScreenScaffold
import androidx.wear.compose.material3.SurfaceTransformation
import androidx.wear.compose.material3.Text
import androidx.wear.compose.material3.lazy.rememberTransformationSpec
import androidx.wear.compose.material3.lazy.transformedHeight
import com.gpsspy.gpstracker.wear.R
import java.util.Locale

@Composable
fun DashboardScreen(
    isAmbient: Boolean = false,
    viewModel: DashboardViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberTransformingLazyColumnState()
    val transformationSpec = rememberTransformationSpec()

    MaterialTheme {
        AppScaffold {
            ScreenScaffold(
                scrollState = listState
            ) { contentPadding ->
                val backgroundColor = if (isAmbient) Color.Black else MaterialTheme.colorScheme.background
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(backgroundColor),
                    contentAlignment = Alignment.Center
                ) {
                    TransformingLazyColumn(
                        state = listState,
                        contentPadding = contentPadding,
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        item {
                            Text(
                                text = stringResource(R.string.wear_app_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (isAmbient) Color.White.copy(alpha = 0.7f) else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }

                        item {
                            Text(
                                text = String.format(
                                    Locale.getDefault(),
                                    stringResource(R.string.wear_alt_format),
                                    uiState.altitude
                                ),
                                style = MaterialTheme.typography.displayMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isAmbient) Color.White else MaterialTheme.colorScheme.onBackground
                            )
                        }

                        item {
                            Text(
                                text = String.format(
                                    Locale.getDefault(),
                                    stringResource(R.string.wear_lat_lon_format),
                                    uiState.latitude,
                                    uiState.longitude
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                color = if (isAmbient) Color.White.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                                modifier = Modifier.padding(bottom = 16.dp)
                            )
                        }

                        // When in ambient mode, hide the button to protect battery and prevent burn-in
                        if (!isAmbient) {
                            item {
                                Button(
                                    onClick = { viewModel.toggleTracking() },
                                    transformation = SurfaceTransformation(transformationSpec),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (uiState.isTracking) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth(0.8f)
                                        .transformedHeight(this, transformationSpec)
                                        .padding(bottom = 16.dp)
                                ) {
                                    Text(
                                        text = if (uiState.isTracking) stringResource(R.string.wear_stop) else stringResource(R.string.wear_start),
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        item {
                            Text(
                                text = if (uiState.isTracking) stringResource(R.string.wear_recording) else stringResource(R.string.wear_ready),
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isAmbient) {
                                    Color.White.copy(alpha = 0.6f)
                                } else if (uiState.isTracking) {
                                    MaterialTheme.colorScheme.tertiary
                                } else {
                                    MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
