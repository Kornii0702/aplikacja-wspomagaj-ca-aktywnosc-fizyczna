package com.example.inzynierka

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.inzynierka.ui.theme.AppTheme
import com.example.inzynierka.ui.theme.ThemeManager
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class RegisterActivity : ComponentActivity() {
    private lateinit var auth: FirebaseAuth

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseApp.initializeApp(this)
        auth = FirebaseAuth.getInstance()
        ThemeManager.loadTheme(this)

        setContent {
            val darkMode by ThemeManager.isDarkMode.collectAsState()

            AppTheme(darkTheme = darkMode) {
                RegisterScreen(
                    auth = auth,
                    onSuccess = {
                        finish() // ✅ Go back to LoginActivity after successful registration
                    }
                )
            }
        }
    }
}

@Composable
fun RegisterScreen(auth: FirebaseAuth, onSuccess: () -> Unit) {
    val ctx = LocalContext.current
    val db = FirebaseFirestore.getInstance()

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("Create Account", style = MaterialTheme.typography.h5)
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Full name") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Password") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(12.dp))

        Button(
            onClick = {
                if (email.isBlank() || password.isBlank() || name.isBlank()) {
                    Toast.makeText(ctx, "Enter name, email and password", Toast.LENGTH_SHORT).show()
                    return@Button
                }

                loading = true
                auth.createUserWithEmailAndPassword(email.trim(), password)
                    .addOnCompleteListener { task ->
                        if (task.isSuccessful) {
                            val user = task.result?.user
                            if (user != null) {
                                val userData = mapOf(
                                    "uid" to user.uid,
                                    "name" to name.trim(),
                                    "email" to email.trim()
                                )

                                // ✅ Add user to Firestore "users" collection
                                db.collection("users")
                                    .document(user.uid)
                                    .set(userData)
                                    .addOnSuccessListener {
                                        loading = false
                                        Toast.makeText(ctx, "Account created!", Toast.LENGTH_SHORT).show()
                                        ctx.startActivity(Intent(ctx, LoginActivity::class.java))
                                        onSuccess()
                                    }
                                    .addOnFailureListener { e ->
                                        loading = false
                                        Toast.makeText(ctx, "Failed to save user: ${e.message}", Toast.LENGTH_LONG).show()
                                    }
                            }
                        } else {
                            loading = false
                            Toast.makeText(
                                ctx,
                                "Registration failed: ${task.exception?.localizedMessage}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            if (loading)
                CircularProgressIndicator(modifier = Modifier.height(20.dp))
            else
                Text("Register")
        }

        Spacer(Modifier.height(8.dp))

        TextButton(onClick = { (ctx as? ComponentActivity)?.finish() }) {
            Text("Back")
        }
    }
}
