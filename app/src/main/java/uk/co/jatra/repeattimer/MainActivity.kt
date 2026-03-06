package uk.co.jatra.repeattimer

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import uk.co.jatra.repeattimer.ui.theme.RepeatTimerTheme
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RepeatTimerTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    TimerScreen(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }

    override fun onDestroy() {
        TimerService.stopService(this)
        super.onDestroy()
    }
}

@Composable
fun TimerScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settingsManager = remember { SettingsManager(context) }

    var minutesStr by remember { mutableStateOf("0") }
    var secondsStr by remember { mutableStateOf("10") }
    var selectedRingtoneUri by remember { mutableStateOf<Uri?>(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)) }
    var ringtoneName by remember { mutableStateOf("Default Alarm") }

    val savedMinutes by settingsManager.minutesFlow.collectAsState(initial = "0")
    val savedSeconds by settingsManager.secondsFlow.collectAsState(initial = "10")
    val savedRingtoneUriStr by settingsManager.ringtoneUriFlow.collectAsState(initial = null)
    val savedRingtoneName by settingsManager.ringtoneNameFlow.collectAsState(initial = "Default Alarm")

    LaunchedEffect(savedMinutes) { minutesStr = savedMinutes }
    LaunchedEffect(savedSeconds) { secondsStr = savedSeconds }
    LaunchedEffect(savedRingtoneUriStr) { 
        selectedRingtoneUri = savedRingtoneUriStr?.let { Uri.parse(it) } ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
    }
    LaunchedEffect(savedRingtoneName) { ringtoneName = savedRingtoneName }

    val timeLeft by TimerService.timeLeft.collectAsStateWithLifecycle()
    val isRunning by TimerService.isRunning.collectAsStateWithLifecycle()

    val ringtonePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val uri = result.data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
                selectedRingtoneUri = uri
                ringtoneName = uri?.let { 
                    RingtoneManager.getRingtone(context, it).getTitle(context) 
                } ?: "Silent"
                
                scope.launch {
                    settingsManager.saveSettings(minutesStr, secondsStr, selectedRingtoneUri?.toString(), ringtoneName)
                }
            }
        }
    )

    var hasNotificationPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted ->
            hasNotificationPermission = isGranted
        }
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Button(onClick = {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }) {
                Text("Grant Notification Permission")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = minutesStr,
                onValueChange = { 
                    val filtered = it.filter { char -> char.isDigit() }
                    if (filtered.length <= 3) {
                        minutesStr = filtered
                        scope.launch {
                            settingsManager.saveSettings(minutesStr, secondsStr, selectedRingtoneUri?.toString(), ringtoneName)
                        }
                    }
                },
                label = { Text("Min") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(100.dp)
            )
            Text(" : ", fontSize = 24.sp)
            OutlinedTextField(
                value = secondsStr,
                onValueChange = { 
                    val filtered = it.filter { char -> char.isDigit() }
                    if (filtered.length <= 2) {
                        secondsStr = filtered
                        scope.launch {
                            settingsManager.saveSettings(minutesStr, secondsStr, selectedRingtoneUri?.toString(), ringtoneName)
                        }
                    }
                },
                label = { Text("Sec") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.width(100.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(onClick = {
            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select Alarm Sound")
                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, selectedRingtoneUri)
            }
            ringtonePickerLauncher.launch(intent)
        }) {
            Text("Sound: $ringtoneName")
        }

        Spacer(modifier = Modifier.height(32.dp))

        val displayMinutes = (timeLeft / 1000) / 60
        val displaySeconds = (timeLeft / 1000) % 60
        Text(
            text = String.format(Locale.getDefault(), "%02d:%02d", displayMinutes, displaySeconds),
            fontSize = 64.sp
        )

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = {
                if (isRunning) {
                    TimerService.stopService(context)
                } else {
                    val m = minutesStr.toLongOrNull() ?: 0L
                    val s = secondsStr.toLongOrNull() ?: 0L
                    val totalMillis = (m * 60 + s) * 1000
                    if (totalMillis > 0) {
                        TimerService.startService(context, totalMillis, selectedRingtoneUri)
                    }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (isRunning) "STOP" else "START")
        }
    }
}
