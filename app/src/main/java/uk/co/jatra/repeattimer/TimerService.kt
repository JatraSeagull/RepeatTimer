package uk.co.jatra.repeattimer

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.Ringtone
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.CountDownTimer
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class TimerService : Service() {

    private var countDownTimer: CountDownTimer? = null
    private var durationMillis: Long = 0
    private var ringtoneUri: Uri? = null
    private var currentRingtone: Ringtone? = null
    private val handler = Handler(Looper.getMainLooper())

    companion object {
        private val _timeLeft = MutableStateFlow(0L)
        val timeLeft: StateFlow<Long> = _timeLeft

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning

        private const val CHANNEL_ID = "TimerServiceChannel"
        private const val NOTIFICATION_ID = 1

        fun startService(context: Context, durationMillis: Long, ringtoneUri: Uri?) {
            val intent = Intent(context, TimerService::class.java).apply {
                putExtra("duration", durationMillis)
                putExtra("ringtoneUri", ringtoneUri?.toString())
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, TimerService::class.java)
            context.stopService(intent)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        durationMillis = intent?.getLongExtra("duration", 0) ?: 0
        val uriStr = intent?.getStringExtra("ringtoneUri")
        ringtoneUri = if (uriStr != null) Uri.parse(uriStr) else RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        
        if (durationMillis > 0) {
            createNotificationChannel()
            startForeground(NOTIFICATION_ID, createNotification("Timer running..."))
            startTimer(durationMillis)
            _isRunning.value = true
        }
        return START_STICKY
    }

    private fun startTimer(millis: Long) {
        countDownTimer?.cancel()
        countDownTimer = object : CountDownTimer(millis, 1000) {
            override fun onTick(millisUntilFinished: Long) {
                _timeLeft.value = millisUntilFinished
                updateNotification("Time left: ${millisUntilFinished / 1000}s")
            }

            override fun onFinish() {
                playAlarmShort()
                startTimer(durationMillis) // Restart
            }
        }.start()
    }

    private fun playAlarmShort() {
        try {
            currentRingtone?.stop()
            currentRingtone = RingtoneManager.getRingtone(applicationContext, ringtoneUri)
            currentRingtone?.play()
            handler.postDelayed({
                currentRingtone?.stop()
                currentRingtone = null
            }, 3000) // Stop after 3 second
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                CHANNEL_ID,
                "Timer Service Channel",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(serviceChannel)
        }
    }

    private fun createNotification(content: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Repeat Timer")
            .setContentText(content)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .build()
    }

    private fun updateNotification(content: String) {
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, createNotification(content))
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        countDownTimer?.cancel()
        currentRingtone?.stop()
        currentRingtone = null
        handler.removeCallbacksAndMessages(null)
        _isRunning.value = false
        _timeLeft.value = 0
        super.onDestroy()
    }
}
