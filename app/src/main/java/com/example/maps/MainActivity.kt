package com.example.maps

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.app.ActivityCompat
import com.example.maps.ui.theme.MapsTheme
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.*
import com.google.maps.android.compose.*
import okhttp3.*
import org.json.JSONObject

class MainActivity : ComponentActivity() {

    // 📍 CAMBIA AQUÍ TU CASA
    private val casaLat = 21.0190
    private val casaLng = -101.2574

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MapsTheme {
                AppMapa(casaLat, casaLng)
            }
        }
    }
}

@SuppressLint("MissingPermission")
@Composable
fun AppMapa(casaLat: Double, casaLng: Double) {

    val context = androidx.compose.ui.platform.LocalContext.current
    val fusedLocationClient = LocationServices.getFusedLocationProviderClient(context)

    var ubicacion by remember { mutableStateOf<LatLng?>(null) }
    var ruta by remember { mutableStateOf<List<LatLng>>(emptyList()) }

    val cameraPositionState = rememberCameraPositionState()

    // Obtener ubicación
    LaunchedEffect(Unit) {
        if (ActivityCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            fusedLocationClient.lastLocation.addOnSuccessListener { loc: Location? ->
                loc?.let {
                    val origen = LatLng(it.latitude, it.longitude)
                    ubicacion = origen

                    obtenerRuta(it.latitude, it.longitude, casaLat, casaLng) {
                        ruta = it
                    }
                }
            }
        }
    }

    // Mover cámara correctamente
    LaunchedEffect(ubicacion) {
        ubicacion?.let {
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(it, 14f)
            )
        }
    }

    Scaffold { padding ->

        GoogleMap(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            cameraPositionState = cameraPositionState
        ) {

            // 📍 Ubicación actual
            ubicacion?.let {
                Marker(
                    state = MarkerState(position = it),
                    title = "Estoy aquí"
                )
            }

            // 🏠 Casa
            val casa = LatLng(casaLat, casaLng)

            Marker(
                state = MarkerState(position = casa),
                title = "Mi casa"
            )

            // 🛣 Ruta
            if (ruta.isNotEmpty()) {
                Polyline(
                    points = ruta,
                    width = 10f,
                    color = androidx.compose.ui.graphics.Color.Blue
                )
            }
        }
    }
}

//////////////////////////
// 🌐 DIRECTIONS API
//////////////////////////
fun obtenerRuta(
    lat1: Double,
    lng1: Double,
    lat2: Double,
    lng2: Double,
    callback: (List<LatLng>) -> Unit
) {
    val url = "https://maps.googleapis.com/maps/api/directions/json?" +
            "origin=$lat1,$lng1&destination=$lat2,$lng2&key=TU_API_KEY_AQUI"

    val client = OkHttpClient()

    val request = Request.Builder().url(url).build()

    client.newCall(request).enqueue(object : Callback {
        override fun onFailure(call: Call, e: java.io.IOException) {}

        override fun onResponse(call: Call, response: Response) {
            val data = response.body?.string()
            val json = JSONObject(data!!)
            val routes = json.getJSONArray("routes")

            if (routes.length() > 0) {
                val points = routes.getJSONObject(0)
                    .getJSONObject("overview_polyline")
                    .getString("points")

                callback(decodePolyline(points))
            }
        }
    })
}

//////////////////////////
// 🔓 DECODIFICAR RUTA
//////////////////////////
fun decodePolyline(encoded: String): List<LatLng> {
    val poly = ArrayList<LatLng>()
    var index = 0
    val len = encoded.length
    var lat = 0
    var lng = 0

    while (index < len) {
        var b: Int
        var shift = 0
        var result = 0

        do {
            b = encoded[index++].code - 63
            result = result or (b and 0x1f shl shift)
            shift += 5
        } while (b >= 0x20)

        val dlat = if ((result and 1) != 0) (result shr 1).inv() else result shr 1
        lat += dlat

        shift = 0
        result = 0

        do {
            b = encoded[index++].code - 63
            result = result or (b and 0x1f shl shift)
            shift += 5
        } while (b >= 0x20)

        val dlng = if ((result and 1) != 0) (result shr 1).inv() else result shr 1
        lng += dlng

        poly.add(LatLng(lat / 1E5, lng / 1E5))
    }

    return poly
}