package com.pranay.stgmanager.ui.auth

import com.pranay.stgmanager.data.workspace.Workspace
import com.pranay.stgmanager.data.local.STGDatabase
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException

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
private val CloudStatus = compositionLocalOf { "Not connected" }
private val CurrentAccount = compositionLocalOf<FirebaseUser?> { null }

@Composable
fun AccountGate(offlineContent: @Composable () -> Unit) {
    val context = LocalContext.current
    val prefs = remember(context) { context.getSharedPreferences("stg_account_mode", Context.MODE_PRIVATE) }
    val auth = remember { runCatching { FirebaseAuth.getInstance() }.getOrNull() }
    var user by remember { mutableStateOf(auth?.currentUser) }
    var offline by remember { mutableStateOf(prefs.getBoolean("offline", false)) }
    var ready by remember { mutableStateOf(auth == null) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { user = it.currentUser; ready = true }
        auth?.addAuthStateListener(listener)
        onDispose { auth?.removeAuthStateListener(listener) }
    }
    val target = if (!ready) null else user?.uid?.let(Workspace::accountToken)
        ?: if (offline) Workspace.GUEST else Workspace.NONE
    var loaded by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf("") }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(target, retry) {
        loaded = null
        error = ""
        if (target != null) {
            try {
                Workspace.activate(context, target)
                loaded = target
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) { error = "Unable to open workspace. Please retry." }
        }
    }
    when {
        error.isNotEmpty() -> Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(error)
            Button(onClick = { retry++ }) { Text("Retry") }
            TextButton(onClick = { auth?.signOut(); user = null; offline = false; prefs.edit().putBoolean("offline", false).apply(); retry++ }) { Text("Back to Login") }
        }
        target == null || loaded != target -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        target == Workspace.NONE -> AuthForm(auth) {
            offline = true
            prefs.edit().putBoolean("offline", true).apply()
        }
        else -> key(target) {
            val workspace = remember(context, target) { Workspace.scoped(context, target) }
            val owner = remember { object : ViewModelStoreOwner { override val viewModelStore = ViewModelStore() } }
            DisposableEffect(owner) { onDispose { owner.viewModelStore.clear() } }
            var syncStatus by remember(target) { mutableStateOf("Connecting to cloud...") }
            LaunchedEffect(target) {
                while (true) {
                    try { com.pranay.stgmanager.widget.ProgressWidget.refresh(workspace) }
                    catch (e: CancellationException) { throw e }
                    catch (_: Exception) { }
                    kotlinx.coroutines.delay(5000L)
                }
            }
            val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
            val uid = user?.uid
            LaunchedEffect(target, uid, lifecycle) {
                if (uid != null) {
                    val sync = com.pranay.stgmanager.data.cloud.CloudSync(workspace, uid)
                    lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
                        while (true) {
                            syncStatus = "Syncing..."
                            syncStatus = try { sync.sync() }
                            catch (e: CancellationException) { throw e }
                            catch (e: Exception) { "Sync unavailable. Local data saved. Will retry." }
                            kotlinx.coroutines.delay(60000L)
                        }
                    }
                }
            }
            CompositionLocalProvider(
                CloudStatus provides syncStatus,
                LocalWorkspace provides workspace,
                LocalViewModelStoreOwner provides owner,
                CurrentAccount provides user,
                LeaveOffline provides {
                    prefs.edit().putBoolean("offline", false).apply()
                    offline = false
                    auth?.signOut()
                    user = null
                }
            ) { offlineContent() }
        }
    }
}

@Composable
fun OfflineAccountCard() {
    val leave = LeaveOffline.current
    val user = CurrentAccount.current
    val workspace = workspaceContext()
    val scope = rememberCoroutineScope()
    var confirm by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("My Account", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            if (user != null) {
                Text(user.displayName.orEmpty().ifBlank { "Signed in" })
                Text(user.email.orEmpty())
                Text("Cloud Sync: ${CloudStatus.current}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Tasks and completed work sync while the app is open. Keep a local backup.", fontSize = 12.sp)
            } else Text("Offline Mode - your tasks stay on this phone.")
            OutlinedButton(onClick = { confirm = true }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(if (user == null) "Login or Create Account" else "Logout")
            }
            if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
        }
    }
    if (confirm) AlertDialog(
        onDismissRequest = { if (!busy) confirm = false },
        title = { Text(if (user == null) "Open account setup?" else "Logout?") },
        text = { Text("Your data stays in this workspace on this phone. Its alarms will pause until you return.") },
        confirmButton = { TextButton(enabled = !busy, onClick = {
            busy = true
            scope.launch {
                try {
                    check(STGDatabase.getDatabase(workspace).taskDao().getFocusSession() == null) { "Finish or cancel your active task first." }
                    Workspace.activate(workspace, Workspace.NONE)
                    confirm = false
                    leave()
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { message = e.message ?: "Unable to leave workspace."; confirm = false }
                finally { busy = false }
            }
        }) { Text("Continue") } },
        dismissButton = { TextButton(enabled = !busy, onClick = { confirm = false }) { Text("Cancel") } }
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
