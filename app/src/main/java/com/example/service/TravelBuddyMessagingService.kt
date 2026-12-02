package com.example.service

import android.util.Log
import com.example.util.TravelBuddyNotificationManager
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage

/**
 * Background push notification receiver (0 Firestore reads).
 * Delivers instant ride & passenger need notifications even when the app is closed.
 */
class TravelBuddyMessagingService : FirebaseMessagingService() {

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "TravelBuddy Update"
        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["body"]
            ?: "New ride activity available."
        val eventId = remoteMessage.data["eventId"]
            ?: "fcm_${remoteMessage.messageId ?: System.currentTimeMillis()}"

        TravelBuddyNotificationManager.showHeadsUpNotification(
            context = applicationContext,
            eventId = eventId,
            title = title,
            message = body
        )
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "FCM token refreshed")
        subscribeToBroadcastTopics()
    }

    companion object {
        private const val TAG = "TravelBuddyFCM"

        fun subscribeToBroadcastTopics() {
            try {
                val fcm = FirebaseMessaging.getInstance()
                fcm.subscribeToTopic("all_rides")
                fcm.subscribeToTopic("all_needs")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to subscribe to FCM topics", e)
            }
        }
    }
}
