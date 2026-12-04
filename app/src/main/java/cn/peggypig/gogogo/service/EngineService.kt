package cn.peggypig.gogogo.service

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import cn.peggypig.gogogo.gogogoApp
import cn.peggypig.gogogo.core.EngineState
import cn.peggypig.gogogo.core.EngineStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.launch

class EngineService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observerJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var forwardCount = 0
    private var exposeCount = 0
    private var finishing = false

    override fun onCreate() {
        super.onCreate()
        NotificationFactory.createChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                setDesiredRunning(false)
                startForegroundNow(
                    EngineStatus(
                        state = EngineState.STOPPING,
                        message = getString(cn.peggypig.gogogo.R.string.notification_state_stopping),
                    )
                )
                serviceScope.launch {
                    gogogoApp.engineRuntime.stop()
                    finishService()
                }
                return START_NOT_STICKY
            }

            ACTION_START, null -> {
                if (intent == null && !isDesiredRunning()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                setDesiredRunning(true)
                finishing = false
                acquireWakeLock()
                startForegroundNow(currentStatus())
                observeStatus()
                serviceScope.launch {
                    val config = gogogoApp.configRepository.current()
                    forwardCount = config.forwards.size
                    exposeCount = config.exposes.size
                    updateNotification(gogogoApp.engineRuntime.status.value)
                    gogogoApp.engineRuntime.start(config)
                }
                return START_STICKY
            }
        }

        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        observerJob?.cancel()
        serviceScope.cancel()
        releaseWakeLock()
        super.onDestroy()
    }

    private fun observeStatus() {
        if (observerJob != null) return
        observerJob = serviceScope.launch {
            gogogoApp.engineRuntime.status
                .dropWhile { it.state == EngineState.STOPPED }
                .collect { status ->
                    updateNotification(status)
                    when (status.state) {
                        EngineState.ERROR -> {
                            setDesiredRunning(false)
                            showErrorNotification(status)
                            finishService()
                        }

                        EngineState.STOPPED -> {
                            setDesiredRunning(false)
                            finishService()
                        }

                        else -> Unit
                    }
                }
        }
    }

    private fun currentStatus(): EngineStatus {
        val status = gogogoApp.engineRuntime.status.value
        return if (status.state == EngineState.STOPPED) {
            EngineStatus(
                state = EngineState.STARTING,
                message = getString(cn.peggypig.gogogo.R.string.notification_state_starting),
            )
        } else {
            status
        }
    }

    private fun startForegroundNow(status: EngineStatus) {
        val notification = NotificationFactory.runningNotification(this, status, forwardCount, exposeCount)
        startForeground(
            NotificationFactory.NOTIFICATION_STATUS,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
        )
    }

    private fun updateNotification(status: EngineStatus) {
        if (finishing) return
        runCatching {
            NotificationManagerCompat.from(this).notify(
                NotificationFactory.NOTIFICATION_STATUS,
                NotificationFactory.runningNotification(this, status, forwardCount, exposeCount),
            )
        }
    }

    private fun showErrorNotification(status: EngineStatus) {
        runCatching {
            NotificationManagerCompat.from(this).notify(
                NotificationFactory.NOTIFICATION_ERROR,
                NotificationFactory.errorNotification(this, status),
            )
        }
    }

    private fun finishService() {
        if (finishing) return
        finishing = true
        observerJob?.cancel()
        observerJob = null
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val powerManager = getSystemService(PowerManager::class.java) ?: return
        wakeLock = powerManager.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "gogogo:local-forward",
        ).apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { lock ->
            if (lock.isHeld) lock.release()
        }
        wakeLock = null
    }

    private fun isDesiredRunning(): Boolean =
        getSharedPreferences(PREFS, MODE_PRIVATE).getBoolean(KEY_DESIRED, false)

    private fun setDesiredRunning(value: Boolean) {
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putBoolean(KEY_DESIRED, value).apply()
    }

    companion object {
        const val ACTION_START = "cn.peggypig.gogogo.action.START"
        const val ACTION_STOP = "cn.peggypig.gogogo.action.STOP"

        private const val PREFS = "engine_service"
        private const val KEY_DESIRED = "desired_running"

        fun start(context: Context) {
            val intent = Intent(context, EngineService::class.java).setAction(ACTION_START)
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, EngineService::class.java).setAction(ACTION_STOP)
            context.startForegroundService(intent)
        }
    }
}
