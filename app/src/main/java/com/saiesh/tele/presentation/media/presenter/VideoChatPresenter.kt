package com.saiesh.tele.presentation.media.presenter

import android.graphics.Color
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.leanback.widget.Presenter
import com.saiesh.tele.R
import com.saiesh.tele.domain.model.VideoChatItem

private const val ITEM_MARGIN_DP = 6f
private const val TEXT_SIZE_SP = 18f
private const val TEXT_PADDING_HORIZONTAL_DP = 18f
private const val TEXT_PADDING_VERTICAL_DP = 13f

class VideoChatPresenter : Presenter() {
    override fun onCreateViewHolder(parent: ViewGroup): Presenter.ViewHolder {
        val context = parent.context

        fun dp(value: Float): Int =
            TypedValue
                .applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, context.resources.displayMetrics)
                .toInt()
        val marginPx = dp(ITEM_MARGIN_DP)
        val textView =
            TextView(context).apply {
                isFocusable = true
                isFocusableInTouchMode = true
                setTextSize(TypedValue.COMPLEX_UNIT_SP, TEXT_SIZE_SP)
                setPadding(
                    dp(TEXT_PADDING_HORIZONTAL_DP),
                    dp(TEXT_PADDING_VERTICAL_DP),
                    dp(TEXT_PADDING_HORIZONTAL_DP),
                    dp(TEXT_PADDING_VERTICAL_DP),
                )
                gravity = Gravity.CENTER_VERTICAL
                layoutParams =
                    ViewGroup
                        .MarginLayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                        ).apply {
                            bottomMargin = marginPx
                        }
                setOnFocusChangeListener { _, hasFocus ->
                    setTextColor(if (hasFocus) Color.BLACK else Color.WHITE)
                }
            }
        return ViewHolder(textView)
    }

    override fun onBindViewHolder(
        viewHolder: Presenter.ViewHolder,
        item: Any?,
    ) {
        val chat = item as? VideoChatItem ?: return
        val textView = viewHolder.view as TextView
        textView.text = chat.title
        if (chat.isSelected) {
            textView.background = ContextCompat.getDrawable(textView.context, R.drawable.chat_item_selected_background)
        } else {
            textView.background = ContextCompat.getDrawable(textView.context, R.drawable.chat_item_background)
        }
        textView.setTextColor(if (textView.isFocused) Color.BLACK else Color.WHITE)
    }

    override fun onUnbindViewHolder(viewHolder: Presenter.ViewHolder) = Unit
}
