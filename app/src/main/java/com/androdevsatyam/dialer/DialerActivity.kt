package com.androdevsatyam.dialer

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.text.set
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.androdevsatyam.dialer.adapters.RecordingsAdapter
import com.androdevsatyam.dialer.call.CallManager
import com.androdevsatyam.dialer.call.CallRecordingManager
import com.androdevsatyam.dialer.utils.PermissionHandler
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import java.io.File

class DialerActivity : AppCompatActivity() {

    private lateinit var etPhoneNumber: TextInputEditText
    private lateinit var tvCallStatus: TextView
    private lateinit var tvRecordingStatus: TextView
    private lateinit var ivRecordingIndicator: ImageView
    private lateinit var btnCall: MaterialButton
    private lateinit var btnEndCall: MaterialButton
    private lateinit var btnStartRecording: MaterialButton
    private lateinit var btnStopRecording: MaterialButton
    private lateinit var rvRecordings: RecyclerView
    private lateinit var recordingsAdapter: RecordingsAdapter

    private lateinit var permissionHandler: PermissionHandler
    private lateinit var callManager: CallManager
    private lateinit var recordingManager: CallRecordingManager

    private var isCallInProgress = false
    private var isRecordingInProgress = false
    private var isRecordingAllow=false
    private var callingPhoneNumber = ""

    companion object {
        private const val TAG = "DialerActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dialer)

        initializeViews()
        initializeManagers()
        setupClickListeners()
        setupRecyclerView()
        checkPermissionsAndInitialize()
    }

    private fun initializeViews() {
        etPhoneNumber = findViewById(R.id.etPhoneNumber)
        tvCallStatus = findViewById(R.id.tvCallStatus)
        tvRecordingStatus = findViewById(R.id.tvRecordingStatus)
        ivRecordingIndicator = findViewById(R.id.ivRecordingIndicator)
        btnCall = findViewById(R.id.btnCall)
        btnEndCall = findViewById(R.id.btnEndCall)
        btnStartRecording = findViewById(R.id.btnStartRecording)
        btnStopRecording = findViewById(R.id.btnStopRecording)
        rvRecordings = findViewById(R.id.rvRecordings)
    }

    private fun initializeManagers() {
        permissionHandler = PermissionHandler(this)
        permissionHandler.initialize()

        callManager = CallManager(this)
        callManager.setCallStateListener(object : CallManager.CallStateListener {
            override fun onCallStarted(phoneNumber: String) {
                runOnUiThread {
                    updateCallUI(true)
                    tvCallStatus.text = "Call in progress: $phoneNumber"
//                    if(isRecordingAllow)
//                    showRecordingConsentDialog()
                }
            }

            override fun onCallEnded() {
                runOnUiThread {
                    updateCallUI(false)
                    tvCallStatus.text = "Call ended"
                    if (isRecordingInProgress) {
                        stopRecording()
                    }
                }
            }

            override fun onCallFailed(error: String) {
                runOnUiThread {
                    updateCallUI(false)
                    tvCallStatus.text = "Call failed: $error"
                    Toast.makeText(this@DialerActivity, error, Toast.LENGTH_LONG).show()
                }
            }

            override fun onIncomingCall(phoneNumber: String) {
                runOnUiThread {
                    tvCallStatus.text = "Incoming call: $phoneNumber"
                }
            }
        })

        recordingManager = CallRecordingManager(this)
        recordingManager.setRecordingListener(object : CallRecordingManager.RecordingListener {
            override fun onRecordingStarted(fileName: String) {
                runOnUiThread {
                    updateRecordingUI(true)
                    tvRecordingStatus.text = "Recording: ON"
                    tvRecordingStatus.setTextColor(ContextCompat.getColor(this@DialerActivity, R.color.red))
                    Toast.makeText(this@DialerActivity, "Recording started: $fileName", Toast.LENGTH_SHORT).show()
                }
            }

            override fun onRecordingStopped(filePath: String) {
                runOnUiThread {
                    updateRecordingUI(false)
                    tvRecordingStatus.text = "Recording: OFF"
                    tvRecordingStatus.setTextColor(ContextCompat.getColor(this@DialerActivity, R.color.gray))
                    Toast.makeText(this@DialerActivity, "Recording saved", Toast.LENGTH_SHORT).show()
                    refreshRecordingsList()
                }
            }

            override fun onRecordingError(error: String) {
                runOnUiThread {
                    updateRecordingUI(false)
                    tvRecordingStatus.text = "Recording: ERROR"
                    tvRecordingStatus.setTextColor(ContextCompat.getColor(this@DialerActivity, R.color.red))
                    Toast.makeText(this@DialerActivity, "Recording error: $error", Toast.LENGTH_LONG).show()
                }
            }
        })
    }

    private fun setupClickListeners() {
        btnCall.setOnClickListener {
            val phoneNumber = etPhoneNumber.text?.toString()?.trim()
            if (!phoneNumber.isNullOrEmpty()) {
                callingPhoneNumber=phoneNumber
                showRecordingConsentDialog();
            } else {
                Toast.makeText(this, "Please enter a phone number", Toast.LENGTH_SHORT).show()
            }
        }

        btnEndCall.setOnClickListener {
            endCall()
        }

        btnStartRecording.setOnClickListener {
            startRecording()
        }

        btnStopRecording.setOnClickListener {
            stopRecording()
        }
    }

    private fun setupRecyclerView() {
        recordingsAdapter = RecordingsAdapter()
        rvRecordings.layoutManager = LinearLayoutManager(this)
        rvRecordings.adapter = recordingsAdapter

        recordingsAdapter.setClickListener(object : RecordingsAdapter.RecordingClickListener {
            override fun onPlayClick(file: File) {
                playRecording(file)
            }

            override fun onDeleteClick(file: File) {
                showDeleteConfirmationDialog(file)
            }

            override fun onShareClick(file: File) {
                shareRecording(file)
            }
        })

        refreshRecordingsList()
    }

    private fun checkPermissionsAndInitialize() {
        permissionHandler.checkAndRequestPermissions(object : PermissionHandler.PermissionCallback {
            override fun onPermissionsGranted() {
                callManager.initializeTelephonyManager()
                refreshRecordingsList()
                Toast.makeText(this@DialerActivity, "All permissions granted", Toast.LENGTH_SHORT).show()
            }

            override fun onPermissionsDenied(deniedPermissions: List<String>) {
                showPermissionExplanationDialog(deniedPermissions)
            }
        })
    }

    private fun showPermissionExplanationDialog(deniedPermissions: List<String>) {
        val explanations = deniedPermissions.map { permission ->
            "• ${permissionHandler.getPermissionExplanation(permission)}"
        }.joinToString("\n")

        AlertDialog.Builder(this)
            .setTitle("Permissions Required")
            .setMessage("The following permissions are needed for the app to work properly:\n\n$explanations")
            .setPositiveButton("Grant Permissions") { _, _ ->
                checkPermissionsAndInitialize()
            }
            .setNegativeButton("Cancel") { _, _ ->
                Toast.makeText(this, "App may not function properly without permissions", Toast.LENGTH_LONG).show()
            }
            .show()
    }

    private fun showRecordingConsentDialog() {
        AlertDialog.Builder(this)
            .setTitle("Call Recording")
            .setMessage("Do you want to record this call? \n\nNote: Both parties will be notified that the call is being recorded as required by law.")
            .setPositiveButton("Start Recording") { _, _ ->
                isRecordingAllow=true
                makeCall()
            }
            .setNegativeButton("No") { _, _ ->
                isRecordingAllow=false
                makeCall()
            }
            .show()
    }

    private fun makeCall() {
        if (!permissionHandler.hasCallPermission()) {
            Toast.makeText(this, "Call permission is required", Toast.LENGTH_SHORT).show()
            return
        }

        tvCallStatus.text = "Initiating call to $callingPhoneNumber..."
        callManager.makeCall(callingPhoneNumber)
    }

    private fun endCall() {
        if (isRecordingInProgress) {
            stopRecording()
        }
        callManager.endCall()
        updateCallUI(false)
        tvCallStatus.text = "Call ended"
    }

    private fun startRecording() {
        if (!permissionHandler.hasRecordPermission()) {
            Toast.makeText(this, "Recording permission is required", Toast.LENGTH_SHORT).show()
            return
        }

        if (!isCallInProgress) {
            Toast.makeText(this, "No active call to record", Toast.LENGTH_SHORT).show()
            return
        }
        val phoneNumber = callManager.getCurrentPhoneNumber() ?: "unknown"
        recordingManager.startRecording(phoneNumber)
    }

    private fun stopRecording() {
        isRecordingAllow=false
        recordingManager.stopRecording()
    }

    private fun updateCallUI(callActive: Boolean) {
        isCallInProgress = callActive
        btnCall.isEnabled = !callActive
        btnEndCall.isEnabled = callActive
        btnStartRecording.isEnabled = callActive && !isRecordingInProgress
        btnStopRecording.isEnabled = callActive && isRecordingInProgress
        if(isRecordingAllow)
            startRecording()
    }

    private fun updateRecordingUI(recording: Boolean) {
        isRecordingInProgress = recording
        btnStartRecording.isEnabled = isCallInProgress && !recording
        btnStopRecording.isEnabled = recording

        if (recording) {
            ivRecordingIndicator.visibility = ImageView.VISIBLE
        } else {
            ivRecordingIndicator.visibility = ImageView.GONE
        }
    }

    private fun refreshRecordingsList() {
        val recordings = recordingManager.getRecordingsList()
        recordingsAdapter.updateRecordings(recordings)
        Log.d(TAG, "Found ${recordings.size} recordings")
    }

    private fun playRecording(file: File) {
        try {
            val intent = Intent(Intent.ACTION_VIEW)
            val uri = FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                file
            )
            intent.setDataAndType(uri, "audio/*")
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Error playing recording", e)
            Toast.makeText(this, "Unable to play recording", Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareRecording(file: File) {
        try {
            val intent = Intent(Intent.ACTION_SEND)
            val uri = FileProvider.getUriForFile(
                this,
                "${packageName}.fileprovider",
                file
            )
            intent.type = "audio/*"
            intent.putExtra(Intent.EXTRA_STREAM, uri)
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            startActivity(Intent.createChooser(intent, "Share Recording"))
        } catch (e: Exception) {
            Log.e(TAG, "Error sharing recording", e)
            Toast.makeText(this, "Unable to share recording", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showDeleteConfirmationDialog(file: File) {
        AlertDialog.Builder(this)
            .setTitle("Delete Recording")
            .setMessage("Are you sure you want to delete this recording? This action cannot be undone.")
            .setPositiveButton("Delete") { _, _ ->
                deleteRecording(file)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun deleteRecording(file: File) {
        try {
            if (file.delete()) {
                Toast.makeText(this, "Recording deleted", Toast.LENGTH_SHORT).show()
                refreshRecordingsList()
            } else {
                Toast.makeText(this, "Failed to delete recording", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error deleting recording", e)
            Toast.makeText(this, "Error deleting recording", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        callManager.cleanup()
        recordingManager.cleanup()
    }

    override fun onResume() {
        super.onResume()
        // Check if call is still active when returning to the activity
        if (callManager.isCallActive() != isCallInProgress) {
            updateCallUI(callManager.isCallActive())
        }
    }
}