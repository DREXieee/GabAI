package com.gabai.presentation.ui.clinics

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.gabai.presentation.theme.Dimens
import com.gabai.presentation.theme.GabAIShapes
import com.gabai.presentation.theme.screenContentPadding
import androidx.compose.ui.res.painterResource
import com.gabai.R
import com.gabai.presentation.ui.common.GabAILogoButton
import com.gabai.presentation.ui.common.SkeletonList
import com.gabai.presentation.ui.common.dialIntent
import com.gabai.domain.model.Clinic
import com.gabai.presentation.theme.GabAITheme

private val LOCATION_PERMISSIONS = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NearestClinicsScreen(navController: NavController? = null) {
    val context = LocalContext.current
    val viewModel: NearestClinicsViewModel = viewModel(factory = NearestClinicsViewModelFactory(context))

    val clinicsWithDistance by viewModel.clinics.collectAsState()
    val userLocation by viewModel.userLocation.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val error by viewModel.error.collectAsState()

    // Held by id so the open sheet keeps its clinic when distances re-sort the list.
    var selectedClinicId by remember { mutableStateOf<String?>(null) }
    val selectedEntry = clinicsWithDistance.firstOrNull { it.clinic.id == selectedClinicId }

    var permissionsGranted by remember {
        mutableStateOf(
            LOCATION_PERMISSIONS.any {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        permissionsGranted = results.values.any { it }
        if (permissionsGranted) viewModel.onLocationPermissionGranted()
    }

    LaunchedEffect(Unit) {
        if (permissionsGranted) {
            viewModel.onLocationPermissionGranted()
        } else {
            permissionLauncher.launch(LOCATION_PERMISSIONS)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Nearest Clinics", fontWeight = FontWeight.SemiBold) },
                navigationIcon = { GabAILogoButton(navController) }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .screenContentPadding(paddingValues)
        ) {
            Text(
                text = "We'll refer you to a nearby participating clinic in your city or municipality for professional support.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = Dimens.SpaceS)
            )

            if (!permissionsGranted) {
                Text(
                    text = "Location access is off, so clinics below aren't sorted by distance. " +
                        "You can still browse and get directions to any of them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = Dimens.SpaceS)
                )
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp),
                shape = GabAIShapes.large
            ) {
                ClinicMap(
                    clinics = clinicsWithDistance.map { it.clinic },
                    userLocation = userLocation,
                    modifier = Modifier.fillMaxSize(),
                    onClinicMarkerClick = { selectedClinicId = it.id }
                )
            }

            Spacer(modifier = Modifier.height(Dimens.SpaceM))

            when {
                isLoading && clinicsWithDistance.isEmpty() -> SkeletonList(
                    loadingDescription = "Loading clinics",
                    rowCount = 3,
                    showLeadingBadge = false
                )

                error != null && clinicsWithDistance.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) { Text(error.orEmpty(), color = MaterialTheme.colorScheme.error) }

                clinicsWithDistance.isEmpty() -> Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "No clinics available right now.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceS)) {
                    items(clinicsWithDistance, key = { it.clinic.id }) { entry ->
                        ClinicRow(
                            entry = entry,
                            onClick = { selectedClinicId = entry.clinic.id },
                            onGetDirections = { context.startActivity(clinicDirectionsIntent(entry.clinic)) },
                            onCall = { phone -> context.startActivity(dialIntent(phone)) }
                        )
                    }
                }
            }
        }
    }

    if (selectedEntry != null) {
        ModalBottomSheet(onDismissRequest = { selectedClinicId = null }) {
            ClinicDetails(
                entry = selectedEntry,
                onGetDirections = { context.startActivity(clinicDirectionsIntent(selectedEntry.clinic)) },
                onCall = { phone -> context.startActivity(dialIntent(phone)) },
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = Dimens.SpaceM)
                    .padding(bottom = Dimens.SpaceL)
            )
        }
    }
}

@Composable
private fun ClinicRow(
    entry: ClinicWithDistance,
    onClick: () -> Unit,
    onGetDirections: () -> Unit,
    onCall: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = GabAIShapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Dimens.SpaceM),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXS)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXS),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_lucide_map_pin),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(entry.clinic.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(entry.clinic.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            if (entry.distanceKm != null) {
                Text(
                    text = "%.1f km away".format(entry.distanceKm),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            ClinicActions(
                phone = entry.clinic.phone,
                onGetDirections = onGetDirections,
                onCall = onCall
            )
        }
    }
}

@Composable
private fun ClinicActions(
    phone: String?,
    onGetDirections: () -> Unit,
    onCall: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXS)
    ) {
        Button(
            onClick = onGetDirections,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = Dimens.SendButtonSize)
        ) {
            Icon(painterResource(R.drawable.ic_lucide_footprints), contentDescription = null)
            Text("Get Directions", modifier = Modifier.padding(start = Dimens.SpaceXS))
        }
        if (!phone.isNullOrBlank()) {
            OutlinedButton(
                onClick = { onCall(phone) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = Dimens.SendButtonSize)
            ) {
                Icon(painterResource(R.drawable.ic_lucide_phone), contentDescription = null)
                Text("Call $phone", modifier = Modifier.padding(start = Dimens.SpaceXS))
            }
        }
    }
}

@Composable
private fun ClinicDetails(
    entry: ClinicWithDistance,
    onGetDirections: () -> Unit,
    onCall: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clinic = entry.clinic
    val area = listOfNotNull(clinic.city, clinic.province).filter { it.isNotBlank() }.joinToString(", ")
    val hasPhone = !clinic.phone.isNullOrBlank()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.SpaceM)
    ) {
        Text(clinic.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)

        ClinicDetailLine(iconRes = R.drawable.ic_lucide_map_pin, label = "Address") {
            Text(clinic.address, style = MaterialTheme.typography.bodyMedium)
            if (area.isNotEmpty()) {
                Text(area, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (entry.distanceKm != null) {
                Text(
                    text = "%.1f km away".format(entry.distanceKm),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        ClinicDetailLine(iconRes = R.drawable.ic_lucide_phone, label = "Contact number") {
            Text(
                text = if (hasPhone) clinic.phone.orEmpty() else "No contact number listed",
                style = MaterialTheme.typography.bodyMedium,
                color = if (hasPhone) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp),
            shape = GabAIShapes.large
        ) {
            ClinicMap(clinics = listOf(clinic), userLocation = null, modifier = Modifier.fillMaxSize())
        }

        ClinicActions(phone = clinic.phone, onGetDirections = onGetDirections, onCall = onCall)
    }
}

@Composable
private fun ClinicDetailLine(
    iconRes: Int,
    label: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceS)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            content()
        }
    }
}

private val previewEntry = ClinicWithDistance(
    clinic = Clinic(
        id = "preview",
        name = "Sample Wellness Clinic",
        address = "123 Sample St., Brgy. Example",
        city = "Quezon City",
        province = "Metro Manila",
        latitude = 14.6760,
        longitude = 121.0437,
        phone = "(02) 8123-4567"
    ),
    distanceKm = 2.4
)

@Preview(name = "Clinic row - light", showBackground = true)
@Preview(name = "Clinic row - dark", showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ClinicRowPreview() {
    GabAITheme {
        ClinicRow(entry = previewEntry, onClick = {}, onGetDirections = {}, onCall = {})
    }
}
