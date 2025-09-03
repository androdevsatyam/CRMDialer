package com.androdevsatyam.dialer.adapters

import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.androdevsatyam.dialer.R
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class RecordingsAdapter : RecyclerView.Adapter<RecordingsAdapter.RecordingViewHolder>() {
    
    private var recordings = listOf<File>()
    private val dateFormat = SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault())
    
    interface RecordingClickListener {
        fun onPlayClick(file: File)
        fun onDeleteClick(file: File)
        fun onShareClick(file: File)
    }
    
    private var clickListener: RecordingClickListener? = null
    
    fun setClickListener(listener: RecordingClickListener) {
        this.clickListener = listener
    }
    
    fun updateRecordings(newRecordings: List<File>) {
        recordings = newRecordings
        notifyDataSetChanged()
    }
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecordingViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_recording, parent, false)
        return RecordingViewHolder(view)
    }
    
    override fun onBindViewHolder(holder: RecordingViewHolder, position: Int) {
        holder.bind(recordings[position])
    }
    
    override fun getItemCount(): Int = recordings.size
    
    inner class RecordingViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val tvFileName: TextView = itemView.findViewById(R.id.tvFileName)
        private val tvFileDate: TextView = itemView.findViewById(R.id.tvFileDate)
        private val tvFileSize: TextView = itemView.findViewById(R.id.tvFileSize)
        private val btnPlay: ImageButton = itemView.findViewById(R.id.btnPlay)
        private val btnDelete: ImageButton = itemView.findViewById(R.id.btnDelete)
        private val btnShare: ImageButton = itemView.findViewById(R.id.btnShare)
        
        fun bind(file: File) {
            // Extract phone number from filename if available
            val fileName = file.nameWithoutExtension
            val displayName = when {
                fileName.contains("call_") -> {
                    val parts = fileName.split("_")
                    if (parts.size >= 3) {
                        "Call with ${parts[1]}"
                    } else {
                        fileName
                    }
                }
                else -> fileName
            }
            
            tvFileName.text = displayName
            tvFileDate.text = dateFormat.format(Date(file.lastModified()))
            tvFileSize.text = formatFileSize(file.length())
            
            btnPlay.setOnClickListener {
                clickListener?.onPlayClick(file)
            }
            
            btnDelete.setOnClickListener {
                clickListener?.onDeleteClick(file)
            }
            
            btnShare.setOnClickListener {
                clickListener?.onShareClick(file)
            }
        }
        
        private fun formatFileSize(sizeInBytes: Long): String {
            return when {
                sizeInBytes < 1024 -> "$sizeInBytes B"
                sizeInBytes < 1024 * 1024 -> "${sizeInBytes / 1024} KB"
                else -> String.format("%.1f MB", sizeInBytes / (1024.0 * 1024.0))
            }
        }
    }
}