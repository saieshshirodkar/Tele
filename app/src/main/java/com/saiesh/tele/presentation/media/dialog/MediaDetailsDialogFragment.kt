package com.saiesh.tele.presentation.media.dialog

import android.os.Bundle
import android.text.format.Formatter
import android.view.View
import android.widget.TextView
import com.saiesh.tele.R
import com.saiesh.tele.domain.model.MediaItem
import com.saiesh.tele.domain.model.formatDuration
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val MILLIS_PER_SECOND = 1000L

class MediaDetailsDialogFragment : BaseMediaDialogFragment(R.layout.dialog_media_details) {
    override fun onViewCreated(
        view: View,
        savedInstanceState: Bundle?,
    ) {
        view.findViewById<View>(R.id.details_overlay).setOnClickListener { dismiss() }
        view.findViewById<TextView>(R.id.details_title).text = mediaItem.title
        view.findViewById<TextView>(R.id.details_body).text = buildDetailsText()
        view.findViewById<View>(R.id.details_panel).requestFocus()
    }

    private fun buildDetailsText(): String {
        val unknown = getString(R.string.details_unknown)
        val sizeLabel =
            if (mediaItem.fileSizeBytes > 0) {
                Formatter.formatShortFileSize(requireContext(), mediaItem.fileSizeBytes)
            } else {
                unknown
            }
        val durationLabel =
            if (mediaItem.durationSeconds > 0) {
                formatDuration(mediaItem.durationSeconds)
            } else {
                unknown
            }
        val dateLabel =
            if (mediaItem.date > 0) {
                val date = Date(mediaItem.date * MILLIS_PER_SECOND)
                SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(date)
            } else {
                unknown
            }
        return getString(
            R.string.details_summary,
            mediaItem.type.name,
            durationLabel,
            sizeLabel,
            dateLabel,
        )
    }

    companion object {
        fun newInstance(item: MediaItem): MediaDetailsDialogFragment =
            MediaDetailsDialogFragment().apply {
                arguments = Bundle().apply { putSerializable(ARG_ITEM, item) }
            }
    }
}
