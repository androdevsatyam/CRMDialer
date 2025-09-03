package com.androdevsatyam.dialer.call

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.telecom.TelecomManager
import android.telephony.PhoneStateListener
import android.telephony.TelephonyManager
import android.util.Log
import android.os.Build

class CallManager(private val context: Context) {
    
    private var telephonyManager: TelephonyManager? = null
    private var phoneStateListener: PhoneStateListener? = null
    private var currentPhoneNumber: String? = null
    
    companion object {
        private const val TAG = "CallManager"
    }
    
    interface CallStateListener {
        fun onCallStarted(phoneNumber: String)
        fun onCallEnded()
        fun onCallFailed(error: String)
        fun onIncomingCall(phoneNumber: String)
    }
    
    private var callStateListener: CallStateListener? = null
    
    fun setCallStateListener(listener: CallStateListener) {
        this.callStateListener = listener
    }
    
    fun initializeTelephonyManager() {
        telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager
        
        phoneStateListener = object : PhoneStateListener() {
            override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                super.onCallStateChanged(state, phoneNumber)
                
                when (state) {
                    TelephonyManager.CALL_STATE_IDLE -> {
                        Log.d(TAG, "Call state: IDLE")
                        callStateListener?.onCallEnded()
                    }
                    TelephonyManager.CALL_STATE_OFFHOOK -> {
                        Log.d(TAG, "Call state: OFFHOOK")
                        currentPhoneNumber?.let {
                            callStateListener?.onCallStarted(it)
                        }
                    }
                    TelephonyManager.CALL_STATE_RINGING -> {
                        Log.d(TAG, "Call state: RINGING - Incoming: $phoneNumber")
                        phoneNumber?.let {
                            callStateListener?.onIncomingCall(it)
                        }
                    }
                }
            }
        }
        
        // Register the listener
        try {
            telephonyManager?.listen(phoneStateListener, PhoneStateListener.LISTEN_CALL_STATE)
        } catch (e: SecurityException) {
            Log.e(TAG, "Permission denied for phone state listener", e)
            callStateListener?.onCallFailed("Permission denied for monitoring calls")
        }
    }
    
    fun makeCall(phoneNumber: String): Boolean {
        if (phoneNumber.isBlank()) {
            callStateListener?.onCallFailed("Phone number is empty")
            return false
        }
        
        return try {
            currentPhoneNumber = phoneNumber.replace(Regex("[^0-9+]"), "") // Clean phone number
            
            val callIntent = Intent(Intent.ACTION_CALL).apply {
                data = Uri.parse("tel:$currentPhoneNumber")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            
            context.startActivity(callIntent)
            Log.d(TAG, "Call initiated to: $currentPhoneNumber")
            true
        } catch (e: SecurityException) {
            Log.e(TAG, "Permission denied for making calls", e)
            callStateListener?.onCallFailed("Permission denied for making calls")
            false
        } catch (e: Exception) {
            Log.e(TAG, "Failed to make call", e)
            callStateListener?.onCallFailed("Failed to make call: ${e.message}")
            false
        }
    }
    
    fun endCall(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
                telecomManager.endCall()
                true
            } else {
                // For older versions, we can't programmatically end calls due to security restrictions
                // The user must manually end the call
                Log.w(TAG, "Cannot programmatically end call on Android versions < 28")
                callStateListener?.onCallFailed("Cannot end call programmatically on this Android version")
                false
            }
        } catch (e: SecurityException) {
            Log.e(TAG, "Permission denied for ending calls", e)
            callStateListener?.onCallFailed("Permission denied for ending calls")
            false
        } catch (e: Exception) {
            Log.e(TAG, "Failed to end call", e)
            callStateListener?.onCallFailed("Failed to end call: ${e.message}")
            false
        }
    }
    
    fun getCurrentPhoneNumber(): String? = currentPhoneNumber
    
    fun isCallActive(): Boolean {
        return try {
            telephonyManager?.callState == TelephonyManager.CALL_STATE_OFFHOOK
        } catch (e: Exception) {
            Log.e(TAG, "Error checking call state", e)
            false
        }
    }
    
    fun cleanup() {
        try {
            phoneStateListener?.let {
                telephonyManager?.listen(it, PhoneStateListener.LISTEN_NONE)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error during cleanup", e)
        }
        phoneStateListener = null
        telephonyManager = null
    }
}