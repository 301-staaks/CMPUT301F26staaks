package com.example.staaks_campsite_app

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.rememberMarkerState
import org.maplibre.compose.camera.CameraPosition
import org.maplibre.compose.expressions.dsl.const
import org.maplibre.compose.layers.CircleLayer
import org.maplibre.compose.map.MaplibreMap
import org.maplibre.compose.map.rememberMapState
import org.maplibre.compose.sources.GeoJsonData
import org.maplibre.compose.sources.rememberGeoJsonSource
import org.maplibre.compose.style.BaseStyle
import org.maplibre.spatialk.geojson.Position

fun isMapsApiKeyConfigured(context: Context): Boolean {
    return try {
        val appInfo = context.packageManager.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
        val apiKey = appInfo.metaData?.getString("com.google.android.geo.API_KEY")
        !apiKey.isNullOrBlank() && apiKey != "\${MAPS_API_KEY}" && !apiKey.startsWith("YOUR_")
    } catch (e: Exception) {
        false
    }
}

@Composable
fun PinMap(position: LatLng, title: String?, snippet: String? = null, modifier: Modifier = Modifier) {
    val pinCoord = Position(longitude = position.longitude, latitude = position.latitude)

    val mapState = rememberMapState(
        initialCameraPosition = CameraPosition(target = pinCoord, zoom = 10.0),
        baseStyle = BaseStyle.Uri("https://tiles.openfreemap.org/styles/liberty")
    ) {
        val point = rememberGeoJsonSource(
            data = GeoJsonData.JsonString("""{"type":"Point","coordinates":[${position.longitude},${position.latitude}]}""")
        )

        CircleLayer(
            id = "pin",
            source = point,
            radius = const(8.dp),
            color = const(Color.Red),
            strokeWidth = const(2.dp),
            strokeColor = const(Color.White)
        )
    }
//    LaunchedEffect(position) {
//        camera.animate(CameraUpdateFactory.newLatLngZoom(position, 15f))
//    }

    val markerState = rememberMarkerState(position = position)
    LaunchedEffect(position) { markerState.position = position }

    Text("lat = ${position.latitude}, lng = ${position.longitude}")

    MaplibreMap(
        modifier = modifier,
        state = mapState
    )
}