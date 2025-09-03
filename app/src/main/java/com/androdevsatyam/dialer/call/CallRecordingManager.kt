package com.androdevsatyam.dialer.call

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.os.Environment
import android.util.Log
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.*

class CallRecordingManager(private val context: Context) {
    
    private var mediaRecorder: MediaRecorder? = null
    private var currentRecordingFile: File? = null
    private var isRecording = false
    
    companion object {
        private const val TAG = "CallRecordingManager"
        private const val RECORDINGS_FOLDER = "CRM_Call_Recordings"
    }
    
    interface RecordingListener {
        fun onRecordingStarted(fileName: String)
        fun onRecordingStopped(filePath: String)
        fun onRecordingError(error: String)
    }
    
    private var recordingListener: RecordingListener? = null
    
    fun setRecordingListener(listener: RecordingListener) {
        this.recordingListener = listener
    }
    
    fun startRecording(phoneNumber: String): Boolean {
        if (isRecording) {
            Log.w(TAG, "Recording is already in progress")
            return false
        }
        
        try {
            // Create recordings directory
            val recordingsDir = createRecordingsDirectory()
            if (recordingsDir == null) {
                recordingListener?.onRecordingError("Failed to create recordings directory")
                return false
            }
            
            // Generate filename with timestamp
            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
            val fileName = "call_${phoneNumber}_$timestamp.3gp"
            currentRecordingFile = File(recordingsDir, fileName)
            
            // Initialize MediaRecorder
            mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            
            mediaRecorder?.apply {
                // Set audio source - Note: VOICE_CALL might not work on all devices due to security restrictions
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP)
                setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB)
                setOutputFile(currentRecordingFile?.absolutePath)
                
                try {
                    prepare()
                    start()
                    isRecording = true
                    recordingListener?.onRecordingStarted(fileName)
                    Log.d(TAG, "Recording started: ${currentRecordingFile?.absolutePath}")
                    return true
                } catch (e: IOException) {
                    Log.e(TAG, "Failed to start recording", e)
                    recordingListener?.onRecordingError("Failed to start recording: ${e.message}")
                    release()
                    return false
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error starting recording", e)
            recordingListener?.onRecordingError("Error starting recording: ${e.message}")
            return false
        }
        return false
    }
    
    fun stopRecording(): String? {
        if (!isRecording || mediaRecorder == null) {
            Log.w(TAG, "No recording in progress")
            return null
        }
        
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
            mediaRecorder = null
            isRecording = false
            
            val filePath = currentRecordingFile?.absolutePath
            filePath?.let { recordingListener?.onRecordingStopped(it) }
            Log.d(TAG, "Recording stopped: $filePath")
            return filePath
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping recording", e)
            recordingListener?.onRecordingError("Error stopping recording: ${e.message}")
            return null
        }
    }
    
    fun isRecording(): Boolean = isRecording
    
    private fun createRecordingsDirectory(): File? {
        return try {
            val recordingsDir = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // For Android 10+, use app-specific external storage
                File(context.getExternalFilesDir(Environment.DIRECTORY_MUSIC), RECORDINGS_FOLDER)
            } else {
                // For older versions, use external storage
                File(Environment.getExternalStorageDirectory(), "Documents/$RECORDINGS_FOLDER")
            }
            
            if (!recordingsDir.exists()) {
                recordingsDir.mkdirs()
            }
            
            if (recordingsDir.exists() && recordingsDir.canWrite()) {
                recordingsDir
            } else {
                Log.e(TAG, "Cannot write to recordings directory")
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error creating recordings directory", e)
            null
        }
    }
    
    fun getRecordingsList(): List<File> {
        val recordingsDir = createRecordingsDirectory()
        return recordingsDir?.listFiles { file ->
            file.isFile && (file.extension == "3gp" || file.extension == "mp4" || file.extension == "wav")
        }?.sortedByDescending { it.lastModified() } ?: emptyList()
    }
    
    fun cleanup() {
        if (isRecording) {
            stopRecording()
        }
        mediaRecorder?.release()
        mediaRecorder = null
    }
}