package co.aospa.glyph.Services

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import co.aospa.glyph.Manager.AnimationManager
import co.aospa.glyph.Manager.StatusManager
import com.nothing.thirdparty.IGlyphService

class ThirdPartyService : Service() {

    private val lock = Any()
    private var wakeLock: PowerManager.WakeLock? = null
    private var sessionOpen = false

    private val binder = object : IGlyphService.Stub() {
        override fun setFrameColors(iArray: IntArray?) {
            Log.d("ThirdPartyService", "received data: ${iArray.contentToString()}")
            synchronized(lock) {
                if (sessionOpen) {
                    acquireWakeLockLocked()
                }
            }
            AnimationManager.updateLedFrame(iArray)
        }

        override fun openSession() {
            Log.d("IGlyphServiceImpl", "openSession")
            synchronized(lock) {
                sessionOpen = true
                acquireWakeLockLocked() // Acquire the wake lock when opening the session
            }
            StatusManager.setAnimationActive(true)
        }

        override fun closeSession() {
            Log.d("IGlyphServiceImpl", "closeSession")
            closeSessionInternal()
        }

        override fun register(str: String) = true
        override fun registerSDK(str1: String, str2: String) = true
    }

    override fun onCreate() {
        super.onCreate()
    }

    override fun onBind(intent: Intent?): IBinder {
        return binder
    }

    override fun onUnbind(intent: Intent?): Boolean {
        closeSessionInternal()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        closeSessionInternal()
        super.onDestroy()
    }

    private fun closeSessionInternal() {
        StatusManager.setAnimationActive(false)
        synchronized(lock) {
            sessionOpen = false
            releaseWakeLockLocked() // Release the wake lock when closing the session
        }
    }

    private fun acquireWakeLockLocked() {
        if (wakeLock == null) {
            val powerManager = getSystemService(Context.POWER_SERVICE) as PowerManager
            wakeLock = powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "ThirdPartyService::WakeLock"
            ).apply {
                setReferenceCounted(false)
            }
            Log.d("ThirdPartyService", "WakeLock created")
        }
        wakeLock?.acquire(SESSION_WAKELOCK_TIMEOUT_MS)
    }

    private fun releaseWakeLockLocked() {
        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
            Log.d("ThirdPartyService", "WakeLock released")
        }
        wakeLock = null
    }

    companion object {
        private const val SESSION_WAKELOCK_TIMEOUT_MS = 60_000L
    }
}
