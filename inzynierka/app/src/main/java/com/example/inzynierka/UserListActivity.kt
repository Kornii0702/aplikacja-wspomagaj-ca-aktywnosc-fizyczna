package com.example.inzynierka

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.example.inzynierka.ui.components.AppTopBar
import com.example.inzynierka.ui.components.BottomNavigationBar
import com.example.inzynierka.ui.theme.AppTheme
import com.example.inzynierka.ui.theme.ThemeManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

data class AppUser(
    val uid: String = "",
    val name: String = "",
    val email: String = ""
)
private lateinit var auth: FirebaseAuth
class UserListActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        ThemeManager.loadTheme(this)

        setContent {
            val darkMode by ThemeManager.isDarkMode.collectAsState()
            AppTheme(darkTheme = darkMode) {
                Scaffold(
                    topBar = { AppTopBar(userName = "Users") },
                    bottomBar = { BottomNavigationBar(currentRoute = "Users") }
                ) { padding ->
                    UserListScreen(Modifier.padding(padding))
                }
            }
        }
    }
}

@Composable
fun UserListScreen(modifier: Modifier = Modifier) {
    val db = FirebaseFirestore.getInstance()
    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser ?: return

    var users by remember { mutableStateOf(listOf<AppUser>()) }
    var followingIds by remember { mutableStateOf(setOf<String>()) }

    // load all users
    LaunchedEffect(Unit) {
        db.collection("users").get().addOnSuccessListener { result ->
            users = result.documents.mapNotNull { doc ->
                AppUser(
                    uid = doc.id,
                    name = doc.getString("name") ?: "",
                    email = doc.getString("email") ?: ""
                )
            }
        }

        // load who I'm following
        db.collection("users").document(currentUser.uid)
            .collection("following")
            .get()
            .addOnSuccessListener { res ->
                followingIds = res.documents.map { it.id }.toSet()
            }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(users) { user ->
            if (user.uid != currentUser.uid) { // don't show yourself
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    ) {
                        Text(user.name, style = MaterialTheme.typography.titleMedium)
                        Text(user.email, style = MaterialTheme.typography.bodySmall)

                        val isFollowing = followingIds.contains(user.uid)

                        Spacer(Modifier.height(8.dp))
                        Button(
                            onClick = {
                                val docRef = db.collection("users")
                                    .document(currentUser.uid)
                                    .collection("following")
                                    .document(user.uid)

                                if (isFollowing) {
                                    // Unfollow
                                    docRef.delete()
                                    followingIds = followingIds - user.uid
                                } else {
                                    // Follow
                                    val followData = mapOf(
                                        "uid" to user.uid,
                                        "name" to user.name,
                                        "email" to user.email
                                    )
                                    docRef.set(followData)
                                    followingIds = followingIds + user.uid
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isFollowing) Color.Gray else Color(0xFF6200EE)
                            )
                        ) {
                            Text(if (isFollowing) "Unfollow" else "Follow")
                        }
                    }
                }
            }
        }
    }
}

