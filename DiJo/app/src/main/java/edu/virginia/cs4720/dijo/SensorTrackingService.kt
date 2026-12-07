
package edu.virginia.cs4720.dijo

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.LocationManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import edu.virginia.cs4720.dijo.data.repositories.LiveSensorManager

class SensorTrackingService : Service() {

    companion object {

        private const val CHANNEL_ID = "dijo_tracking"
        private const val NOTIFICATION_ID = 1001
        private const val ACTION_STOP = "dijo.STOP_TRACKING"

        private fun hasPermission(
            context: Context,
            permission: String
        ): Boolean {
            return ContextCompat.checkSelfPermission(
                context,
                permission
            ) == PackageManager.PERMISSION_GRANTED
        }

        private fun canTrackSteps(context: Context): Boolean {
            return Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                    hasPermission(
                        context,
                        Manifest.permission.ACTIVITY_RECOGNITION
                    )
        }

        private fun canTrackLocation(context: Context): Boolean {
            val manager = context.getSystemService(
                Context.LOCATION_SERVICE
            ) as LocationManager

            val enabled = if (
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
            ) {
                manager.isLocationEnabled
            } else {
                manager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                        manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }

            return enabled && hasPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }

        fun start(context: Context) {

            if (FirebaseAuth.getInstance().currentUser == null) {
                return
            }

            if (!canTrackSteps(context) &&
                !canTrackLocation(context)
            ) {
                stop(context)
                return
            }

            val intent = Intent(
                context,
                SensorTrackingService::class.java
            )

            try {
                ContextCompat.startForegroundService(
                    context,
                    intent
                )
            } catch (e: Exception) {
                Log.e("DiJoTracking", "Unable to start tracking", e)
            }
        }

        fun stop(context: Context) {

            LiveSensorManager.stop()

            context.stopService(
                Intent(
                    context,
                    SensorTrackingService::class.java
                )
            )
        }
    }

    private val auth = FirebaseAuth.getInstance()

    private var trackingUid: String? = null

    private val authListener =
        FirebaseAuth.AuthStateListener { firebaseAuth ->

            if (
                trackingUid != null &&
                firebaseAuth.currentUser?.uid != trackingUid
            ) {
                LiveSensorManager.stop()
                stopSelf()
            }
        }

    override fun onCreate() {
        super.onCreate()

        createNotificationChannel()

        auth.addAuthStateListener(authListener)
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int
    ): Int {

        if (intent?.action == ACTION_STOP) {

            LiveSensorManager.stop()
            stopSelf()

            return START_NOT_STICKY
        }

        trackingUid = auth.currentUser?.uid

        if (trackingUid == null) {
            stopSelf()
            return START_NOT_STICKY
        }

        val trackSteps = canTrackSteps(this)
        val trackLocation = canTrackLocation(this)

        if (!trackSteps && !trackLocation) {
            stopSelf()
            return START_NOT_STICKY
        }

        var serviceTypes = 0

        if (
            trackLocation &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        ) {
            serviceTypes = serviceTypes or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        }

        if (
            trackSteps &&
            Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        ) {
            serviceTypes = serviceTypes or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
        }

        try {

            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                createNotification(trackSteps, trackLocation),
                serviceTypes
            )

        } catch (e: Exception) {

            Log.e("DiJoTracking", "Foreground service failed", e)

            LiveSensorManager.stop()
            stopSelf()

            return START_NOT_STICKY
        }

        LiveSensorManager.init(application)

        LiveSensorManager.restartStepTracking()

        LiveSensorManager.refreshLocationAvailability(this)

        return START_NOT_STICKY
    }

    private fun createNotificationChannel() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            val channel = NotificationChannel(
                CHANNEL_ID,
                "DiJo wellness tracking",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description =
                    "Background step and location tracking"
                setShowBadge(false)
            }

            val manager = getSystemService(
                NotificationManager::class.java
            )

            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(
        trackSteps: Boolean,
        trackLocation: Boolean
    ): Notification {

        val openIntent = Intent(
            this,
            MainActivity::class.java
        ).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
        }

        val openPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(
            this,
            SensorTrackingService::class.java
        ).apply {
            action = ACTION_STOP
        }

        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                    PendingIntent.FLAG_IMMUTABLE
        )

        val description = when {
            trackSteps && trackLocation ->
                "Tracking steps and time away from home"

            trackSteps ->
                "Tracking your daily steps"

            else ->
                "Tracking time away from home"
        }

        return NotificationCompat.Builder(
            this,
            CHANNEL_ID
        )
            .setContentTitle("DiJo wellness tracking")
            .setContentText(description)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentIntent(openPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Stop tracking",
                stopPendingIntent
            )
            .build()
    }

    override fun onDestroy() {

        auth.removeAuthStateListener(authListener)

        LiveSensorManager.stop()

        stopForeground(STOP_FOREGROUND_REMOVE)

        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }
}
