package com.example.placeverify

import android.os.Bundle
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.placeverify.navigation.PlaceVerifyNavGraph
import com.example.placeverify.ui.theme.PlaceVerifyTheme
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.functions.FirebaseFunctions
import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

class MainActivity : ComponentActivity() {
    private val authListener = FirebaseAuth.AuthStateListener { auth ->
        if (auth.currentUser != null) FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
            if (auth.currentUser != null) FirebaseFunctions.getInstance("us-central1")
                .getHttpsCallable("registerDeviceToken").call(mapOf("token" to token))
        }
    }
    private var notificationRoute by androidx.compose.runtime.mutableStateOf<String?>(null)

    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private var wasConnected: Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseEnvironment.configure()
        notificationRoute = intent?.getStringExtra("notificationRoute") ?: intent?.getStringExtra("route")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("placement_updates", "Placement updates", NotificationManager.IMPORTANCE_DEFAULT))
        if ((Build.VERSION.SDK_INT >= 33) && (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED))
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 100)
        FirebaseAuth.getInstance().addAuthStateListener(authListener)

        registerNetworkMonitor()

        // Force dark status bar icons (time, wifi, battery) for light canvas backgrounds
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                Color.TRANSPARENT,
                Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                Color.TRANSPARENT,
                Color.TRANSPARENT
            )
        )

        setContent {
            PlaceVerifyTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = androidx.compose.material3.MaterialTheme.colorScheme.background,
                ) {
                    PlaceVerifyNavGraph(notificationRoute) { notificationRoute = null }
                }
            }
        }
    }

    private fun registerNetworkMonitor() {
        try {
            connectivityManager = getSystemService(ConnectivityManager::class.java)
            val networkRequest = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()

            networkCallback = object : ConnectivityManager.NetworkCallback() {
                override fun onLost(network: Network) {
                    wasConnected = false
                    Handler(Looper.getMainLooper()).post {
                        Toast.makeText(
                            applicationContext,
                            "Internet connection lost. Please check your network.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }

                override fun onAvailable(network: Network) {
                    if (!wasConnected) {
                        wasConnected = true
                        Handler(Looper.getMainLooper()).post {
                            Toast.makeText(
                                applicationContext,
                                "Internet connection restored.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                }
            }

            connectivityManager?.registerNetworkCallback(networkRequest, networkCallback!!)
        } catch (_: Exception) {}
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        notificationRoute = intent.getStringExtra("notificationRoute") ?: intent.getStringExtra("route")
    }

    override fun onDestroy() {
        FirebaseAuth.getInstance().removeAuthStateListener(authListener)
        try {
            networkCallback?.let { connectivityManager?.unregisterNetworkCallback(it) }
        } catch (_: Exception) {}
        super.onDestroy()
    }
}
