package com.pranay.stgmanager.ui.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pranay.stgmanager.R

@Suppress("DEPRECATION")
@Composable
fun BrandAboutCard() {
    val context = LocalContext.current
    val version = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "Unknown"
    }
    var expanded by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Image(painterResource(R.drawable.stg_brand_icon), contentDescription = null, modifier = Modifier.size(48.dp))
                Column(Modifier.weight(1f)) {
                    Text("STG Manager", fontWeight = FontWeight.Bold)
                    Text("Version $version", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text("Small steps. Greater growth.")
            OutlinedButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                Text(if (expanded) "Hide details" else "About App")
            }
            if (expanded) {
                Text("Smart Task & Growth Manager")
                Text("Plan tasks, track focus time, review progress and manage reminders.")
                Text("Offline mode stores data on this device. Signed-in task data can sync to Firebase. Custom alarm audio stays on this device.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
