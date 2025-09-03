package com.androdevsatyam.dialer.utils

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class PermissionHandler(private val activity: AppCompatActivity) {
    
    companion object {
        const val REQUEST_CODE_PERMISSIONS = 1001
        
        val REQUIRED_PERMISSIONS = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.READ_MEDIA_AUDIO
            )
        } else {
            arrayOf(
                Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.WRITE_EXTERNAL_STORAGE,
                Manifest.permission.READ_EXTERNAL_STORAGE
            )
        }
    }
    
    interface PermissionCallback {
        fun onPermissionsGranted()
        fun onPermissionsDenied(deniedPermissions: List<String>)
    }
    
    private var permissionCallback: PermissionCallback? = null
    private lateinit var permissionLauncher: ActivityResultLauncher<Array<String>>
    
    fun initialize() {
        permissionLauncher = activity.registerForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) { permissions ->
            val deniedPermissions = permissions.filterValues { !it }.keys.toList()
            
            if (deniedPermissions.isEmpty()) {
                permissionCallback?.onPermissionsGranted()
            } else {
                permissionCallback?.onPermissionsDenied(deniedPermissions)
            }
        }
    }
    
    fun checkAndRequestPermissions(callback: PermissionCallback) {
        this.permissionCallback = callback
        
        val missingPermissions = REQUIRED_PERMISSIONS.filter { permission ->
            ContextCompat.checkSelfPermission(activity, permission) != PackageManager.PERMISSION_GRANTED
        }
        
        if (missingPermissions.isEmpty()) {
            callback.onPermissionsGranted()
        } else {
            permissionLauncher.launch(missingPermissions.toTypedArray())
        }
    }
    
    fun hasAllPermissions(): Boolean {
        return REQUIRED_PERMISSIONS.all { permission ->
            ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED
        }
    }
    
    fun hasCallPermission(): Boolean {
        return ContextCompat.checkSelfPermission(activity, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
    }
    
    fun hasRecordPermission(): Boolean {
        return ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }
    
    fun hasPhoneStatePermission(): Boolean {
        return ContextCompat.checkSelfPermission(activity, Manifest.permission.READ_PHONE_STATE) == PackageManager.PERMISSION_GRANTED
    }
    
    fun getPermissionExplanation(permission: String): String {
        return when (permission) {
            Manifest.permission.CALL_PHONE -> "This permission is required to make phone calls from the app."
            Manifest.permission.READ_PHONE_STATE -> "This permission is required to monitor call states."
            Manifest.permission.RECORD_AUDIO -> "This permission is required to record phone conversations."
            Manifest.permission.WRITE_EXTERNAL_STORAGE -> "This permission is required to save call recordings."
            Manifest.permission.READ_EXTERNAL_STORAGE -> "This permission is required to access saved recordings."
            Manifest.permission.READ_MEDIA_AUDIO -> "This permission is required to access audio files on newer Android versions."
            else -> "This permission is required for the app to function properly."
        }
    }
}