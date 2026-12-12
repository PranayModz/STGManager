package com.pranay.stgmanager.ui.auth

import android.content.Context
import android.util.Patterns
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest

private val LeaveOffline = compositionLocalOf<() -> Unit> { {} }

@Composable
fun AccountGate(offlineContent: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("stg_account_mode", Context.MODE_PRIVATE) }
    val auth = remember { runCatching { FirebaseAuth.getInstance() }.getOrNull() }
    var user by remember { mutableStateOf(auth?.currentUser) }
    var offline by remember { mutableStateOf(prefs.getBoolean("offline", false)) }
    var ready by remember { mutableStateOf(auth == null) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener {
            user = it.currentUser
            ready = true
        }
        auth?.addAuthStateListener(listener)
        onDispose { auth?.removeAuthStateListener(listener) }
    }
    if (!ready) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    } else if (user != null && auth != null) {
        AccountPreview(auth, user!!) {
            auth.signOut()
            user = null
            offline = false
            prefs.edit().putBoolean("offline", false).apply()
        }
    } else if (offline) {
        CompositionLocalProvider(LeaveOffline provides {
            offline = false
            prefs.edit().putBoolean("offline", false).apply()
        }) { offlineContent() }
    } else {
        AuthForm(auth) {
            offline = true
            prefs.edit().putBoolean("offline", true).apply()
        }
    }
}

@Composable
fun OfflineAccountCard() {
    val leave = LeaveOffline.current
    var confirm by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Account", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            Text("Offline Mode - your tasks stay on this phone.")
            OutlinedButton(onClick = { confirm = true }, modifier = Modifier.fillMaxWidth()) {
                Text("Login or Create Account")
            }
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text("Open account setup?") },
        text = { Text("Your offline data stays on this phone. Finish any active task first. Cloud data sync is not ready yet.") },
        confirmButton = { TextButton(onClick = { confirm = false; leave() }) { Text("Continue") } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
    )
}

@Composable
private fun AuthForm(auth: FirebaseAuth?, onOffline: () -> Unit) {
    var page by remember { mutableStateOf("welcome") }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    fun navigate(next: String) {
        page = next; password = ""; confirm = ""; show = false; message = ""
    }
    BackHandler(enabled = page != "welcome" || busy) { if (!busy) navigate("welcome") }
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().imePadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp), horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(24.dp))
        Text("STG Manager", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        Text("Small Steps. Greater Growth.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(8.dp))
        if (page == "welcome") {
            Text("Manage your time. Achieve your goals.")
            Button(onClick = { navigate("signup") }, enabled = auth != null, modifier = Modifier.fillMaxWidth()) { Text("Create Account") }
            OutlinedButton(onClick = { navigate("login") }, enabled = auth != null, modifier = Modifier.fillMaxWidth()) { Text("Login") }
            HorizontalDivider()
            OutlinedButton(onClick = onOffline, modifier = Modifier.fillMaxWidth()) { Text("Continue Offline") }
            if (auth == null) Text("Account service unavailable. Offline mode is available.")

        } else {
            Text(when(page) { "signup" -> "Create Account"; "reset" -> "Reset Password"; else -> "Welcome Back" }, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            if (page == "signup") OutlinedTextField(name, { name = it }, label = { Text("Full Name") }, singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(email, { email = it }, label = { Text("Email Address") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true, enabled = !busy, modifier = Modifier.fillMaxWidth())
            if (page != "reset") {
                OutlinedTextField(password, { password = it }, label = { Text("Password") }, singleLine = true, enabled = !busy, visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), trailingIcon = { TextButton(onClick = { show = !show }) { Text(if (show) "Hide" else "Show") } }, modifier = Modifier.fillMaxWidth())
                if (page == "signup") OutlinedTextField(confirm, { confirm = it }, label = { Text("Confirm Password") }, singleLine = true, enabled = !busy, visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth())
            }
            Button(enabled = !busy && auth != null, modifier = Modifier.fillMaxWidth(), onClick = {
                val service = auth ?: return@Button
                val address = email.trim()
                message = when {
                    !Patterns.EMAIL_ADDRESS.matcher(address).matches() -> "Enter a valid email address."
                    page == "signup" && name.isBlank() -> "Enter your name."
                    page == "signup" && password.length < 6 -> "Use at least 6 characters."
                    page == "signup" && password != confirm -> "Passwords do not match."
                    page == "login" && password.isBlank() -> "Enter your password."
                    else -> ""
                }
                if (message.isNotEmpty()) return@Button
                busy = true
                when (page) {
                    "reset" -> service.sendPasswordResetEmail(address).addOnCompleteListener { task ->
                        busy = false
                        message = if (task.isSuccessful) "If the account exists, check your email for a reset link." else "Could not send the reset request. Try again."
                    }
                    "signup" -> {
                        val displayName = name.trim()
                        service.createUserWithEmailAndPassword(address, password).addOnCompleteListener { task ->
                            busy = false
                            if (task.isSuccessful) {
                                val created = task.result?.user
                                created?.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(displayName).build())
                                // Email and password are sufficient for sign-in.
                            } else message = "Could not create account. Check your details, connection or try logging in."
                        }
                    }
                    else -> service.signInWithEmailAndPassword(address, password).addOnCompleteListener { task ->
                        busy = false
                        if (!task.isSuccessful) message = "Login failed. Check email, password and internet connection."
                    }
                }
            }) { Text(if (busy) "Please wait..." else when(page) { "signup" -> "Sign Up"; "reset" -> "Send Reset Email"; else -> "Login" }) }
            if (busy) CircularProgressIndicator(Modifier.size(28.dp))
            if (message.isNotEmpty()) Text(message, color = MaterialTheme.colorScheme.onSurface)
            if (page == "login") {
                TextButton(enabled = !busy, onClick = { navigate("reset") }) { Text("Forgot Password?") }
                TextButton(enabled = !busy, onClick = { navigate("signup") }) { Text("Create an Account") }
            } else TextButton(enabled = !busy, onClick = { navigate("login") }) { Text("Back to Login") }
            TextButton(enabled = !busy, onClick = { navigate("welcome") }) { Text("Go Back") }
        }
    }
}

// STG_SIMPLE_AUTH_V1
@Composable
private fun AccountPreview(auth: FirebaseAuth, user: FirebaseUser, onLogout: () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("Signed in", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text(user.email.orEmpty())
        Text("Account storage is not connected yet. To use your existing tasks, log out and choose Continue Offline.")
        OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) { Text("Logout") }
    }
}