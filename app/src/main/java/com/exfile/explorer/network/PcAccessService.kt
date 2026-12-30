package com.exfile.explorer.network

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.net.Inet4Address
import java.net.NetworkInterface

class PcAccessService : Service() {

    private var server: PcAccessServer? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopServer()
            stopSelf()
            return START_NOT_STICKY
        }
        val port = intent?.getIntExtra(EXTRA_PORT, 8080) ?: 8080
        startForeground(NOTIFICATION_ID, createNotification(port))
        startServer(port)
        return START_STICKY
    }

    private fun startServer(port: Int) {
        if (server != null) return
        val pin = (100000..999999).random().toString()
        val s = PcAccessServer(port = port, accessPin = pin)
        runCatching {
            s.start()
            server = s
            val ip = getLocalIpAddress(this)
            _serverUrl.value = "http://$ip:$port"
            _accessPin.value = pin
            _isRunning.value = true
        }.onFailure {
            _serverUrl.value = null
            _accessPin.value = null
            _isRunning.value = false
        }
    }

    private fun stopServer() {
        runCatching { server?.stop() }
        server = null
        _isRunning.value = false
        _serverUrl.value = null
        _accessPin.value = null
    }

    override fun onDestroy() {
        stopServer()
        super.onDestroy()
    }

    private fun createNotification(port: Int): Notification {
        val channelId = "exfile_pc_access"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(channelId, "Access from PC", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val ip = getLocalIpAddress(this)
        return NotificationCompat.Builder(this, channelId)
            .setContentTitle("ExFile PC Access Active")
            .setContentText("Open http://$ip:$port on your PC browser")
            .setSmallIcon(android.R.drawable.stat_sys_upload_done)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val ACTION_START = "com.exfile.explorer.START_PC_ACCESS"
        const val ACTION_STOP = "com.exfile.explorer.STOP_PC_ACCESS"
        const val EXTRA_PORT = "port"
        private const val NOTIFICATION_ID = 9001

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning

        private val _serverUrl = MutableStateFlow<String?>(null)
        val serverUrl: StateFlow<String?> = _serverUrl

        private val _accessPin = MutableStateFlow<String?>(null)
        val accessPin: StateFlow<String?> = _accessPin

        fun getLocalIpAddress(context: Context): String {
            runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces()
                while (interfaces.hasMoreElements()) {
                    val nif = interfaces.nextElement()
                    if (!nif.isUp || nif.isLoopback) continue
                    val addrs = nif.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            return addr.hostAddress ?: "127.0.0.1"
                        }
                    }
                }
            }
            val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            val ipInt = wm?.connectionInfo?.ipAddress ?: 0
            return if (ipInt != 0) {
                "${ipInt and 0xff}.${ipInt shr 8 and 0xff}.${ipInt shr 16 and 0xff}.${ipInt shr 24 and 0xff}"
            } else "127.0.0.1"
        }
    }
}
