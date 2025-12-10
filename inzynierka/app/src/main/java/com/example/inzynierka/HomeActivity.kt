
package com.example.inzynierka

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.inzynierka.ui.components.AppTopBar
import com.example.inzynierka.ui.components.BottomNavigationBar
import com.example.inzynierka.ui.theme.AppTheme
import com.example.inzynierka.ui.theme.ThemeManager
import com.google.firebase.auth.FirebaseAuth
import androidx.compose.material3.*
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.inzynierka.ui.theme.ActivityItem
import com.example.inzynierka.ui.theme.NoteItem
import com.google.firebase.firestore.FirebaseFirestore


class HomeActivity : ComponentActivity() {
    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()
        ThemeManager.loadTheme(this)

        setContent {
            val darkMode by ThemeManager.isDarkMode.collectAsState()

            AppTheme(darkTheme = darkMode) {
                Scaffold(
                    topBar = {
                        AppTopBar(
                            userName = auth.currentUser?.displayName
                                ?: auth.currentUser?.email?.substringBefore('@')
                                ?: "User"
                        ) },
                    bottomBar = {
                        BottomNavigationBar(currentRoute = "Home")
                    }
                ) { padding ->
                    HomeScreen(
                        auth = FirebaseAuth.getInstance(),
                        db = FirebaseFirestore.getInstance(),
                        modifier = Modifier.padding(padding)
                    )
                }
            }
        }





    }
}

@Composable
fun HomeScreen(auth: FirebaseAuth, db: FirebaseFirestore, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val user = auth.currentUser ?: return

    var allActivities by remember { mutableStateOf(listOf<ActivityItem>()) }

    // Load my activities + followed users' activities
    DisposableEffect(Unit) {
        val myActivitiesListener = db.collection("users")
            .document(user.uid)
            .collection("activities")
            .addSnapshotListener { mySnapshot, _ ->
                val myActivities = mySnapshot?.documents?.mapNotNull { doc ->
                    ActivityItem(
                        id = doc.id,
                        title = doc.getString("title") ?: "Untitled Run",
                        userName = doc.getString("userName") ?: (user.displayName ?: "You"),
                        distanceMeters = doc.getDouble("distanceMeters") ?: 0.0,
                        durationSeconds = doc.getLong("durationSeconds") ?: 0L,
                        averagePace = doc.getDouble("averagePace") ?: 0.0,
                        startTime = doc.getDate("startTime")?.toString() ?: ""
                    )
                } ?: emptyList()

                // Fetch followed users and their activities
                db.collection("users").document(user.uid)
                    .collection("following")
                    .get()
                    .addOnSuccessListener { following ->
                        val followedIds = following.documents.map { it.id }

                        if (followedIds.isEmpty()) {
                            // Only my activities
                            allActivities = myActivities.sortedByDescending { it.startTime }
                            return@addOnSuccessListener
                        }

                        val combined = mutableListOf<ActivityItem>()
                        combined.addAll(myActivities)

                        var loadedCount = 0
                        followedIds.forEach { followedId ->
                            db.collection("users").document(followedId)
                                .collection("activities")
                                .get()
                                .addOnSuccessListener { result ->
                                    result.documents.mapNotNullTo(combined) { doc ->
                                        ActivityItem(
                                            id = doc.id,
                                            title = doc.getString("title") ?: "Untitled Run",
                                            userName = doc.getString("userName") ?: "Unknown",
                                            distanceMeters = doc.getDouble("distanceMeters") ?: 0.0,
                                            durationSeconds = doc.getLong("durationSeconds") ?: 0L,
                                            averagePace = doc.getDouble("averagePace") ?: 0.0,
                                            startTime = doc.getDate("startTime")?.toString() ?: ""
                                        )
                                    }
                                    loadedCount++
                                    if (loadedCount == followedIds.size) {
                                        allActivities = combined.sortedByDescending { it.startTime }
                                    }
                                }
                        }
                    }
            }

        onDispose {
            myActivitiesListener.remove()
        }
    }

    // UI
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.Top,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("🏃 Your Feed", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(16.dp))

        if (allActivities.isEmpty()) {
            Text("No activities yet!", style = MaterialTheme.typography.bodyLarge)
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(allActivities) { activity ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        onClick = {
                            val intent = Intent(ctx, ShowPhysicalRecordWindowActivity::class.java)
                            intent.putExtra("activityId", activity.id)
                            ctx.startActivity(intent)
                        }
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(activity.title, style = MaterialTheme.typography.titleMedium)
                            Text("User: ${activity.userName}", style = MaterialTheme.typography.bodyMedium)
                            Text("Date: ${activity.startTime}", style = MaterialTheme.typography.bodyLarge)
                            Text(
                                "Distance: %.2f km".format(activity.distanceMeters / 1000),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                "Duration: ${formatTime(activity.durationSeconds)}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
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


