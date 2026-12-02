package com.example.service

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.model.PassengerNeed
import com.example.data.model.Ride
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

/**
 * Automatically deletes unaccepted rides or passenger needs after 1 hour
 * so stale pending requests never accumulate in Firestore.
 */
class RequestExpiryWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val docType = inputData.getString(KEY_DOC_TYPE) ?: return Result.success()
        val docId = inputData.getString(KEY_DOC_ID) ?: return Result.success()
        val db = FirebaseFirestore.getInstance()

        return try {
            when (docType) {
                TYPE_RIDE -> {
                    val ref = db.collection("rides").document(docId)
                    val snap = ref.get().await()
                    if (snap.exists()) {
                        val ride = snap.toObject(Ride::class.java)
                        if (ride != null &&
                            ride.status == Ride.STATUS_AVAILABLE &&
                            ride.acceptedPassengerIds.isEmpty()
                        ) {
                            ref.delete().await()
                            Log.i(TAG, "Auto-deleted expired unaccepted ride: $docId")
                        }
                    }
                }
                TYPE_NEED -> {
                    val ref = db.collection("passengerNeeds").document(docId)
                    val snap = ref.get().await()
                    if (snap.exists()) {
                        val need = snap.toObject(PassengerNeed::class.java)
                        if (need != null && need.status == PassengerNeed.STATUS_LOOKING) {
                            ref.delete().await()
                            Log.i(TAG, "Auto-deleted expired unaccepted passenger need: $docId")
                        }
                    }
                }
            }
            Result.success()
        } catch (e: Exception) {
            Log.w(TAG, "Expiry cleanup failed for $docType/$docId", e)
            Result.retry()
        }
    }

    companion object {
        private const val TAG = "RequestExpiryWorker"
        const val KEY_DOC_TYPE = "doc_type"
        const val KEY_DOC_ID = "doc_id"
        const val TYPE_RIDE = "ride"
        const val TYPE_NEED = "need"
        const val EXPIRY_DURATION_MS = 60 * 60 * 1000L // 1 hour

        fun scheduleExpiry(context: Context, docType: String, docId: String, delayMinutes: Long = 60L) {
            val data = Data.Builder()
                .putString(KEY_DOC_TYPE, docType)
                .putString(KEY_DOC_ID, docId)
                .build()

            val request = OneTimeWorkRequestBuilder<RequestExpiryWorker>()
                .setInitialDelay(delayMinutes, TimeUnit.MINUTES)
                .setInputData(data)
                .build()

            WorkManager.getInstance(context).enqueueUniqueWork(
                "expiry_${docType}_$docId",
                ExistingWorkPolicy.REPLACE,
                request
            )
        }
    }
}
