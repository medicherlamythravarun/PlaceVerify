package com.example.placeverify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

class PlaceVerifyMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        if (FirebaseAuth.getInstance().currentUser != null) {
            FirebaseFunctions.getInstance("us-central1").getHttpsCallable("registerDeviceToken")
                .call(mapOf("token" to token))
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        if (FirebaseAuth.getInstance().currentUser == null) return
        val title = message.notification?.title ?: return
        val body = message.notification?.body.orEmpty()
        createChannel()
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra("notificationRoute", "notifications")
        }
        val pending = PendingIntent.getActivity(this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(this, "placement_updates")
            .setSmallIcon(R.mipmap.ic_launcher).setContentTitle(title).setContentText(body)
            .setAutoCancel(true).setContentIntent(pending).build()
        try { NotificationManagerCompat.from(this).notify(message.data["notificationId"]?.hashCode() ?: 0, notification) }
        catch (_: SecurityException) { /* Permission was declined. The in-app record remains available. */ }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel("placement_updates", "Placement updates", NotificationManager.IMPORTANCE_DEFAULT))
        }
    }
}
