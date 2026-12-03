package com.dinenest.admin.ui.theme

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import java.util.Locale

private const val STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"

// Maharashtra's rough bounding box. The camera cannot leave it.
private val MAHARASHTRA_SW = LatLng(15.6, 72.6)
private val MAHARASHTRA_NE = LatLng(22.1, 80.9)

// Where the map starts when the place has no location yet (Mumbai-Pune route)
private val START_CENTER = LatLng(18.95, 73.25)

private val QUICK_PLACES = listOf(
    "Mumbai" to LatLng(19.0760, 72.8777),
    "Panvel" to LatLng(18.9894, 73.1175),
    "Khalapur" to LatLng(18.8200, 73.2900),
    "Lonavala" to LatLng(18.7500, 73.4100),
    "Talegaon" to LatLng(18.7300, 73.6800),
    "Pune" to LatLng(18.5308, 73.8475)
)

private fun coordText(v: Double): String = String.format(Locale.US, "%.5f", v)

private fun round6(v: Double): Double = Math.round(v * 1_000_000.0) / 1_000_000.0

private fun Context.findComponentActivity(): ComponentActivity {
    var current = this
    while (current is ContextWrapper) {
        if (current is ComponentActivity) return current
        current = current.baseContext
    }
    throw IllegalStateException("No activity found")
}

// A small card used inside the forms. Shows the saved coordinates (or "Not set yet")
// and the button that opens the map.
@Composable
fun LocationField(latitude: Double?, longitude: Double?, onPick: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text("Location on map", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(4.dp))
            if (latitude != null && longitude != null) {
                Text(
                    "${coordText(latitude)}, ${coordText(longitude)}",
                    style = MaterialTheme.typography.titleMedium
                )
            } else {
                Text("Not set yet", style = MaterialTheme.typography.titleMedium)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onPick, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (latitude != null && longitude != null) "Change location on map"
                    else "Pick location on map"
                )
            }
        }
    }
}

// Full-screen map. The pin stays in the middle of the screen and the admin moves the map
// underneath it. The coordinates are whatever is under the pin when "Confirm" is tapped.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationPickerScreen(
    initialLat: Double?,
    initialLng: Double?,
    onConfirm: (Double, Double) -> Unit,
    onCancel: () -> Unit
) {
    BackHandler { onCancel() }

    val context = LocalContext.current
    val activity = remember(context) { context.findComponentActivity() }
    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context)
    }

    var mapRef by remember { mutableStateOf<MapLibreMap?>(null) }
    var center by remember {
        mutableStateOf<LatLng?>(
            if (initialLat != null && initialLng != null) LatLng(initialLat, initialLng) else null
        )
    }

    // MapView needs the activity's lifecycle events forwarded to it.
    DisposableEffect(mapView) {
        val lifecycle = activity.lifecycle
        var destroyed = false
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_CREATE -> mapView.onCreate(null)
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> {
                    destroyed = true
                    mapView.onDestroy()
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            if (!destroyed) {
                val state = lifecycle.currentState
                if (state.isAtLeast(Lifecycle.State.RESUMED)) mapView.onPause()
                if (state.isAtLeast(Lifecycle.State.STARTED)) mapView.onStop()
                mapView.onDestroy()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Pick location") },
                navigationIcon = { TextButton(onClick = onCancel) { Text("Back") } }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {

            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                ChipRow(
                    options = QUICK_PLACES.map { it.first },
                    isSelected = { false },
                    onClick = { name ->
                        val target = QUICK_PLACES.first { it.first == name }.second
                        mapRef?.animateCamera(CameraUpdateFactory.newLatLngZoom(target, 12.0))
                    }
                )
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { _ ->
                        mapView.also { view ->
                            view.getMapAsync { m ->
                                mapRef = m
                                m.setStyle(STYLE_URL)
                                m.setLatLngBoundsForCameraTarget(
                                    LatLngBounds.Builder()
                                        .include(MAHARASHTRA_SW)
                                        .include(MAHARASHTRA_NE)
                                        .build()
                                )
                                m.setMinZoomPreference(5.5)
                                m.setMaxZoomPreference(19.0)
                                m.uiSettings.isRotateGesturesEnabled = false
                                m.uiSettings.isTiltGesturesEnabled = false

                                val start = center ?: START_CENTER
                                val zoom = if (center != null) 15.0 else 8.0
                                m.moveCamera(CameraUpdateFactory.newLatLngZoom(start, zoom))
                                m.addOnCameraMoveListener { center = m.cameraPosition.target }
                            }
                        }
                    }
                )

                // The pin. Its tip sits exactly on the centre of the map.
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = "Selected location",
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(44.dp)
                        .offset(y = (-22).dp)
                )
            }

            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    center?.let { "${coordText(it.latitude)}, ${coordText(it.longitude)}" }
                        ?: "Move the map to choose a spot",
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Move the map until the pin sits on the exact entrance, then confirm.",
                    style = MaterialTheme.typography.bodySmall
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        val target = mapRef?.cameraPosition?.target
                        if (target != null) {
                            onConfirm(round6(target.latitude), round6(target.longitude))
                        }
                    },
                    enabled = mapRef != null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Confirm location")
                }
            }
        }
    }
}