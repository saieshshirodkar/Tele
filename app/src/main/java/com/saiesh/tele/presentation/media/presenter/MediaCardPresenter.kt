package com.saiesh.tele.presentation.media.presenter

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.util.TypedValue
import android.view.ViewGroup
import androidx.leanback.widget.ImageCardView
import androidx.leanback.widget.Presenter
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.engine.bitmap_recycle.BitmapPool
import com.bumptech.glide.load.resource.bitmap.BitmapTransformation
import com.bumptech.glide.load.resource.bitmap.CenterCrop
import com.bumptech.glide.signature.ObjectKey
import com.saiesh.tele.R
import com.saiesh.tele.domain.model.MediaItem
import com.saiesh.tele.domain.model.MediaType
import com.saiesh.tele.domain.model.formatDuration
import java.io.File
import java.security.MessageDigest

private const val CARD_MARGIN_DP = 8f
private const val CARD_WIDTH_DP = 260f
private const val CARD_HEIGHT_DP = 146f
private const val CARD_CORNER_RADIUS_DP = 12f

class MediaCardPresenter(
    private val onLongPress: (MediaItem) -> Unit,
) : Presenter() {
    private class MediaViewHolder(
        view: ImageCardView,
        val widthPx: Int,
        val heightPx: Int,
        val cornerTransform: TopRoundedCorners,
    ) : ViewHolder(view)

    override fun onCreateViewHolder(parent: ViewGroup): Presenter.ViewHolder {
        val context = parent.context
        val metrics = context.resources.displayMetrics

        fun dp(value: Float): Int =
            TypedValue
                .applyDimension(TypedValue.COMPLEX_UNIT_DIP, value, metrics)
                .toInt()
        val marginPx = dp(CARD_MARGIN_DP)
        val widthPx = dp(CARD_WIDTH_DP)
        val heightPx = dp(CARD_HEIGHT_DP)
        val cardView =
            ImageCardView(context).apply {
                isFocusable = true
                isFocusableInTouchMode = true
                setMainImageDimensions(widthPx, heightPx)
                setBackgroundResource(R.drawable.rounded_card_background)
                setInfoAreaBackgroundColor(android.graphics.Color.TRANSPARENT)
                layoutParams =
                    ViewGroup
                        .MarginLayoutParams(
                            widthPx,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                        ).apply {
                            leftMargin = marginPx
                            rightMargin = marginPx
                        }
            }
        return MediaViewHolder(cardView, widthPx, heightPx, TopRoundedCorners(dp(CARD_CORNER_RADIUS_DP)))
    }

    override fun onBindViewHolder(
        viewHolder: Presenter.ViewHolder,
        item: Any?,
    ) {
        val media = item as? MediaItem ?: return
        val holder = viewHolder as? MediaViewHolder ?: return
        val cardView = viewHolder.view as ImageCardView
        cardView.setOnLongClickListener {
            onLongPress(media)
            true
        }
        cardView.titleText = media.title
        cardView.contentText =
            if (media.type == MediaType.Video && media.durationSeconds > 0) {
                formatDuration(media.durationSeconds)
            } else {
                ""
            }
        val imageView = cardView.mainImageView ?: return
        Glide.with(cardView).clear(imageView)
        val miniBytes = media.miniThumbnailBytes
        val thumbnailPath = media.thumbnailPath
        when {
            !thumbnailPath.isNullOrBlank() -> {
                val request =
                    Glide
                        .with(cardView)
                        .load(File(thumbnailPath))
                        .format(DecodeFormat.PREFER_ARGB_8888)
                        .override(holder.widthPx, holder.heightPx)
                        .transform(CenterCrop(), holder.cornerTransform)
                        .signature(ObjectKey("${media.chatId}:${media.messageId}"))
                        .diskCacheStrategy(DiskCacheStrategy.RESOURCE)
                if (miniBytes != null) {
                    request
                        .thumbnail(
                            Glide
                                .with(cardView)
                                .load(miniBytes)
                                .override(holder.widthPx, holder.heightPx),
                        ).into(imageView)
                } else {
                    request.placeholder(R.drawable.no_thumbnail).into(imageView)
                }
            }

            miniBytes != null -> {
                Glide
                    .with(cardView)
                    .load(miniBytes)
                    .format(DecodeFormat.PREFER_ARGB_8888)
                    .override(holder.widthPx, holder.heightPx)
                    .transform(CenterCrop(), holder.cornerTransform)
                    .into(imageView)
            }

            else -> {
                imageView.setImageResource(R.drawable.no_thumbnail)
            }
        }
    }

    override fun onUnbindViewHolder(viewHolder: Presenter.ViewHolder) {
        val cardView = viewHolder.view as ImageCardView
        cardView.mainImageView?.let { imageView ->
            Glide.with(cardView).clear(imageView)
        }
        cardView.mainImage = null
    }
}

private class TopRoundedCorners(
    private val radius: Int,
) : BitmapTransformation() {
    override fun transform(
        pool: BitmapPool,
        toTransform: Bitmap,
        outWidth: Int,
        outHeight: Int,
    ): Bitmap {
        val result = pool.get(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rect = RectF(0f, 0f, outWidth.toFloat(), outHeight.toFloat())
        val radii =
            floatArrayOf(
                radius.toFloat(),
                radius.toFloat(),
                radius.toFloat(),
                radius.toFloat(),
                0f,
                0f,
                0f,
                0f,
            )
        val path = Path().apply { addRoundRect(rect, radii, Path.Direction.CW) }
        paint.shader =
            BitmapShader(toTransform, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(
                    Matrix().apply {
                        setRectToRect(
                            RectF(0f, 0f, toTransform.width.toFloat(), toTransform.height.toFloat()),
                            RectF(0f, 0f, outWidth.toFloat(), outHeight.toFloat()),
                            Matrix.ScaleToFit.CENTER,
                        )
                    },
                )
            }
        canvas.drawPath(path, paint)
        return result
    }

    override fun updateDiskCacheKey(messageDigest: MessageDigest) {
        messageDigest.update("com.saiesh.tele.TopRoundedCorners$radius".toByteArray())
    }

    override fun equals(other: Any?): Boolean = other is TopRoundedCorners && other.radius == radius

    override fun hashCode(): Int = radius.hashCode()
}
