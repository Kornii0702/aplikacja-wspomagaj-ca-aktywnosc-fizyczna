package com.example.inzynierka

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.inzynierka.ui.components.AppTopBar
import com.example.inzynierka.ui.components.BottomNavigationBar
import com.example.inzynierka.ui.theme.AppTheme
import com.example.inzynierka.ui.theme.ThemeManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import org.osmdroid.config.Configuration
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Polyline

class ShowPhysicalRecordWindowActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val activityId = intent.getStringExtra("activityId")

        Configuration.getInstance().load(
            applicationContext,
            applicationContext.getSharedPreferences("osm_prefs", MODE_PRIVATE)
        )

        ThemeManager.loadTheme(this)

        setContent {
            val darkMode by ThemeManager.isDarkMode.collectAsState()
            AppTheme(darkTheme = darkMode) {
                Scaffold(
                    topBar = { AppTopBar(userName = "Your Record") },
                    bottomBar = { BottomNavigationBar(currentRoute = "Home") }
                ) { padding ->
                    if (activityId != null)
                        ShowPhysicalRecordScreen(activityId, Modifier.padding(padding))
                    else
                        Text("No activity selected", Modifier.padding(16.dp))
                }
            }
        }
    }
}
@Composable
fun ShowPhysicalRecordScreen(activityId: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val auth = FirebaseAuth.getInstance()
    val db = FirebaseFirestore.getInstance()
    val user = auth.currentUser ?: return

    var title by remember { mutableStateOf("") }
    var userName by remember { mutableStateOf("") }
    var distance by remember { mutableStateOf(0.0) }
    var duration by remember { mutableStateOf(0L) }
    var pace by remember { mutableStateOf(0.0) }
    var startTime by remember { mutableStateOf("") }
    val routePoints = remember { mutableStateListOf<GeoPoint>() }

    val mapView = remember {
        MapView(context).apply {
            setTileSource(org.osmdroid.tileprovider.tilesource.TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            // ✅ Allow full map movement
            setScrollableAreaLimitDouble(null)
            // Optional: smoother animations
            isHorizontalMapRepetitionEnabled = true
            isVerticalMapRepetitionEnabled = false
        }
    }



    var editMode by remember { mutableStateOf(false) }

    // 🔄 Load data
    // 🔄 Load data and center map
    LaunchedEffect(activityId) {
        db.collection("users").document(user.uid)
            .collection("activities").document(activityId)
            .get()
            .addOnSuccessListener { doc ->
                title = doc.getString("title") ?: "Untitled Run"
                distance = doc.getDouble("distanceMeters") ?: 0.0
                userName = doc.getString("userName") ?: "error"
                duration = doc.getLong("durationSeconds") ?: 0L
                pace = doc.getDouble("averagePace") ?: 0.0
                startTime = doc.getDate("startTime")?.toString() ?: ""
                val route = doc.get("route") as? List<Map<String, Double>>

                routePoints.clear()
                route?.forEach {
                    routePoints.add(GeoPoint(it["lat"] ?: 0.0, it["lng"] ?: 0.0))
                }

                mapView.overlays.clear()

                if (routePoints.isNotEmpty()) {
                    // Draw the route
                    val line = Polyline().apply {
                        color = android.graphics.Color.RED
                        width = 8f
                        setPoints(routePoints)
                    }
                    mapView.overlays.add(line)

                    // ✅ Center on the *starting* point (first coordinate)
                    val startPoint = routePoints.first()
                    mapView.controller.setZoom(16.0)
                    mapView.controller.animateTo(startPoint)

                    // Optional: Add a small delay to ensure map fully loads tiles before focusing
                    mapView.postDelayed({
                        mapView.controller.setCenter(startPoint)
                        mapView.invalidate()
                    }, 500)
                } else {
                    Toast.makeText(context, "No route points found.", Toast.LENGTH_SHORT).show()
                }
            }
            .addOnFailureListener {
                Toast.makeText(context, "Failed to load activity.", Toast.LENGTH_SHORT).show()
            }
    }


    // ✅ Use LazyColumn so content scrolls and never overlaps
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            // 🗺 Map with fixed height
            AndroidView(
                factory = { mapView },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(300.dp)
                    .background(Color.Gray)
            )
            Spacer(Modifier.height(80.dp))
        }

        item {
            if (!editMode) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(title, style = MaterialTheme.typography.headlineSmall)
                    Text("User:  $userName")
                    Text("Date: $startTime")
                    Text("Distance: %.2f km".format(distance / 1000))
                    Text("Duration: ${formatTime(duration)}")
                    Text("Average pace: %.2f min/km".format(pace))

                    Spacer(Modifier.height(8.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { editMode = true }) { Text("Edit") }

                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                            onClick = {
                                db.collection("users").document(user.uid)
                                    .collection("activities").document(activityId)
                                    .delete()
                                    .addOnSuccessListener {
                                        Toast.makeText(context, "Record deleted", Toast.LENGTH_SHORT).show()
                                        (context as? ComponentActivity)?.finish()
                                    }
                                    .addOnFailureListener {
                                        Toast.makeText(context, "Failed to delete", Toast.LENGTH_SHORT).show()
                                    }
                            }
                        ) { Text("Delete", color = Color.White) }

                        // 🏠 Return button
                        Button(
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6200EE)),
                            onClick = {
                                val intent = android.content.Intent(context, HomeActivity::class.java)
                                context.startActivity(intent)
                                (context as? ComponentActivity)?.finish()
                            }
                        ) {
                            Text("Return", color = Color.White)
                        }
                    }

                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            val updates = mapOf("title" to title)
                            db.collection("users").document(user.uid)
                                .collection("activities").document(activityId)
                                .update(updates)
                                .addOnSuccessListener {
                                    editMode = false
                                    Toast.makeText(context, "Updated!", Toast.LENGTH_SHORT).show()
                                }
                                .addOnFailureListener {
                                    Toast.makeText(context, "Update failed", Toast.LENGTH_SHORT).show()
                                }
                        }) { Text("Save") }

                        Button(onClick = { editMode = false }) { Text("Cancel") }
                    }
                }
            }
        }
    }
}


private fun formatTime(seconds: Long): String {
    val minutes = seconds / 60
    val sec = seconds % 60
    return String.format("%02d:%02d", minutes, sec)
}
