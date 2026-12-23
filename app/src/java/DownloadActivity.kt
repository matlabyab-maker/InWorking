package com.inworking.browser

import android.app.Activity
import android.app.DownloadManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

/**
 * Downloader landing page.
 *
 * Reads app-owned Android DownloadManager records without changing the
 * existing Direct, Blob, or Save As download engines.
 */
class DownloadActivity : Activity() {

    private enum class DownloadFilter(val title: String, val emptyMessage: String) {
        ALL("All", "No downloads to display yet."),
        ACTIVE("Active", "There are no active downloads."),
        COMPLETED("Completed", "No completed downloads are available here yet."),
        FAILED("Failed", "There are no failed downloads.")
    }

    private lateinit var tabsContainer: LinearLayout
    private lateinit var emptyTitle: TextView
    private lateinit var emptyMessage: TextView
    private lateinit var countLabel: TextView
    private lateinit var downloadsContent: LinearLayout
    private lateinit var emptyCard: LinearLayout
    private var selectedFilter = DownloadFilter.ALL

    private data class DownloadEntry(
        val id: Long,
        val title: String,
        val description: String,
        val status: Int,
        val downloaded: Long,
        val total: Long,
        val modified: Long,
        val reason: Int,
        val mime: String
    )
    private val tabViews = linkedMapOf<DownloadFilter, TextView>()

    private val pageBackground = Color.rgb(250, 247, 239)
    private val navy = Color.rgb(27, 48, 78)
    private val orange = Color.rgb(255, 218, 155)
    private val paleOrange = Color.rgb(255, 241, 214)
    private val muted = Color.rgb(112, 119, 128)
    private val border = Color.rgb(231, 222, 204)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Hide only the top status bar; keep Android navigation buttons visible.
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN)
        buildPage()
        selectFilter(selectedFilter)
    }

    private fun buildPage() {
        window.statusBarColor = orange
        window.navigationBarColor = pageBackground
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(pageBackground)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(12))
            setBackgroundColor(orange)
        }

        val back = TextView(this).apply {
            text = "‹"
            textSize = 34f
            gravity = Gravity.CENTER
            setTextColor(navy)
            contentDescription = "Back"
            setOnClickListener { finish() }
        }
        header.addView(back, LinearLayout.LayoutParams(dp(42), dp(48)))

        val heading = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), 0, 0, 0)
        }
        heading.addView(TextView(this).apply {
            text = "Downloads"
            textSize = 21f
            setTypeface(null, Typeface.BOLD)
            setTextColor(navy)
        })
        heading.addView(TextView(this).apply {
            text = "Manage your browser downloads"
            textSize = 12f
            setTextColor(navy)
        })
        header.addView(heading, LinearLayout.LayoutParams(0, -2, 1f))

        root.addView(header, LinearLayout.LayoutParams(-1, -2))

        val systemButton = Button(this).apply {
            text = "System Downloads"
            textSize = 13f
            isAllCaps = false
            setTextColor(navy)
            background = roundedDrawable(Color.WHITE, border, 12)
            setOnClickListener { openSystemDownloads() }
        }
        val refreshButton = Button(this).apply {
            text = "Refresh"
            textSize = 13f
            isAllCaps = false
            setTextColor(navy)
            background = roundedDrawable(Color.WHITE, border, 12)
            setOnClickListener { refreshDownloads() }
        }
        val systemWrap = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(16), dp(14), dp(16), dp(8))
            addView(systemButton, LinearLayout.LayoutParams(0, dp(48), 1.4f).apply { marginEnd = dp(6) })
            addView(refreshButton, LinearLayout.LayoutParams(0, dp(48), 1f))
        }
        root.addView(systemWrap)

        val tabCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(8), dp(8), dp(4))
            background = roundedDrawable(Color.WHITE, border, 14)
        }
        tabsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        DownloadFilter.values().forEach { filter ->
            val tab = TextView(this).apply {
                text = filter.title
                textSize = 12f
                gravity = Gravity.CENTER
                setPadding(dp(3), dp(12), dp(3), dp(12))
                setOnClickListener { selectFilter(filter) }
            }
            tabViews[filter] = tab
            tabsContainer.addView(tab, LinearLayout.LayoutParams(0, dp(46), 1f))
        }
        tabCard.addView(tabsContainer)
        root.addView(
            LinearLayout(this).apply {
                setPadding(dp(16), dp(6), dp(16), dp(6))
                addView(tabCard, LinearLayout.LayoutParams(-1, -2))
            }
        )

        countLabel = TextView(this).apply {
            textSize = 12f
            setTextColor(muted)
            setPadding(dp(20), dp(12), dp(20), dp(4))
        }
        root.addView(countLabel)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(22), dp(24), dp(28))
        }

        val emptyCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(20), dp(28), dp(20), dp(28))
            background = roundedDrawable(Color.WHITE, border, 18)
        }
        val icon = TextView(this).apply {
            text = "↓"
            textSize = 42f
            gravity = Gravity.CENTER
            setTextColor(navy)
            background = roundedDrawable(paleOrange, paleOrange, 50)
        }
        emptyCard.addView(icon, LinearLayout.LayoutParams(dp(76), dp(76)).apply {
            gravity = Gravity.CENTER
            bottomMargin = dp(16)
        })

        emptyTitle = TextView(this).apply {
            text = "Your downloads will appear here"
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            setTextColor(navy)
            gravity = Gravity.CENTER
        }
        emptyCard.addView(emptyTitle, LinearLayout.LayoutParams(-1, -2))

        emptyMessage = TextView(this).apply {
            textSize = 13f
            setTextColor(muted)
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        }
        emptyCard.addView(emptyMessage, LinearLayout.LayoutParams(-1, -2))
        downloadsContent.addView(emptyCard, LinearLayout.LayoutParams(-1, -2))
        scroll.addView(downloadsContent)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val footer = TextView(this).apply {
            text = "این فهرست فقط رکوردهای Android DownloadManager را نشان می‌دهد؛ فایل‌های Save As و Blob ممکن است در آن ثبت نشده باشند."
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(muted)
            setPadding(dp(16), dp(10), dp(16), dp(12))
        }
        root.addView(footer, LinearLayout.LayoutParams(-1, -2))

        setContentView(root)
        refreshDownloads()
    }

    private fun selectFilter(filter: DownloadFilter) {
        selectedFilter = filter
        tabViews.forEach { (item, view) ->
            val active = item == filter
            view.setTextColor(if (active) Color.WHITE else navy)
            view.setTypeface(null, if (active) Typeface.BOLD else Typeface.NORMAL)
            view.background = if (active) roundedDrawable(navy, navy, 10)
            else roundedDrawable(Color.TRANSPARENT, Color.TRANSPARENT, 10)
        }
        refreshDownloads()
    }

    override fun onResume() {
        super.onResume()
        if (::downloadsContent.isInitialized) refreshDownloads()
    }

    private fun refreshDownloads() {
        if (!::downloadsContent.isInitialized) return
        val entries = try {
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            val query = DownloadManager.Query()
            when (selectedFilter) {
                DownloadFilter.ALL -> Unit
                DownloadFilter.ACTIVE -> query.setFilterByStatus(
                    DownloadManager.STATUS_PENDING or DownloadManager.STATUS_RUNNING or DownloadManager.STATUS_PAUSED
                )
                DownloadFilter.COMPLETED -> query.setFilterByStatus(DownloadManager.STATUS_SUCCESSFUL)
                DownloadFilter.FAILED -> query.setFilterByStatus(DownloadManager.STATUS_FAILED)
            }
            val result = mutableListOf<DownloadEntry>()
            manager.query(query)?.use { cursor ->
                val idCol = cursor.getColumnIndex(DownloadManager.COLUMN_ID)
                val titleCol = cursor.getColumnIndex(DownloadManager.COLUMN_TITLE)
                val descCol = cursor.getColumnIndex(DownloadManager.COLUMN_DESCRIPTION)
                val statusCol = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                val doneCol = cursor.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                val totalCol = cursor.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                val dateCol = cursor.getColumnIndex(DownloadManager.COLUMN_LAST_MODIFIED_TIMESTAMP)
                val reasonCol = cursor.getColumnIndex(DownloadManager.COLUMN_REASON)
                val mimeCol = cursor.getColumnIndex(DownloadManager.COLUMN_MEDIA_TYPE)
                while (cursor.moveToNext()) {
                    result.add(
                        DownloadEntry(
                            id = if (idCol >= 0) cursor.getLong(idCol) else -1L,
                            title = if (titleCol >= 0) cursor.getString(titleCol).orEmpty() else "فایل بدون نام",
                            description = if (descCol >= 0) cursor.getString(descCol).orEmpty() else "",
                            status = if (statusCol >= 0) cursor.getInt(statusCol) else DownloadManager.STATUS_FAILED,
                            downloaded = if (doneCol >= 0) cursor.getLong(doneCol) else 0L,
                            total = if (totalCol >= 0) cursor.getLong(totalCol) else -1L,
                            modified = if (dateCol >= 0) cursor.getLong(dateCol) else 0L,
                            reason = if (reasonCol >= 0) cursor.getInt(reasonCol) else 0,
                            mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else "*/*"
                        )
                    )
                }
            }
            result.sortedByDescending { it.modified }
        } catch (e: Exception) {
            renderDownloadError(e.message ?: "خطای دسترسی")
            return
        }

        countLabel.text = "${selectedFilter.title}  •  ${entries.size} items"
        downloadsContent.removeAllViews()
        if (entries.isEmpty()) {
            emptyTitle.text = when (selectedFilter) {
                DownloadFilter.ALL -> "هنوز دانلودی ثبت نشده است"
                DownloadFilter.ACTIVE -> "دانلود فعالی وجود ندارد"
                DownloadFilter.COMPLETED -> "دانلود تکمیل‌شده‌ای وجود ندارد"
                DownloadFilter.FAILED -> "دانلود ناموفقی وجود ندارد"
            }
            emptyMessage.text = "برای نوسازی فهرست، Refresh را بزنید."
            downloadsContent.addView(emptyCard, LinearLayout.LayoutParams(-1, -2))
            return
        }

        entries.forEach { entry ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = roundedDrawable(Color.WHITE, border, 12)
                isClickable = entry.status == DownloadManager.STATUS_SUCCESSFUL
                isFocusable = isClickable
                if (isClickable) setOnClickListener { openDownloadedFile(entry) }
            }
            val title = TextView(this).apply {
                text = entry.title.ifBlank { "فایل بدون نام" }
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setTextColor(navy)
            }
            val status = TextView(this).apply {
                text = statusText(entry)
                textSize = 12f
                setTextColor(muted)
                setPadding(0, dp(5), 0, 0)
            }
            val size = TextView(this).apply {
                text = "${formatBytes(entry.downloaded)} / ${if (entry.total > 0) formatBytes(entry.total) else "نامشخص"}"
                textSize = 11f
                setTextColor(muted)
                setPadding(0, dp(3), 0, 0)
            }
            card.addView(title, LinearLayout.LayoutParams(-1, -2))
            card.addView(status, LinearLayout.LayoutParams(-1, -2))
            card.addView(size, LinearLayout.LayoutParams(-1, -2))
            if (entry.status == DownloadManager.STATUS_RUNNING && entry.total > 0) {
                val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                    max = 100
                    progress = ((entry.downloaded * 100L) / entry.total).toInt().coerceIn(0, 100)
                }
                card.addView(bar, LinearLayout.LayoutParams(-1, dp(6)).apply { topMargin = dp(8) })
            }
            downloadsContent.addView(card, LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(8)
            })
        }
    }

    private fun renderDownloadError(message: String) {
        countLabel.text = "${selectedFilter.title}  •  unavailable"
        downloadsContent.removeAllViews()
        emptyTitle.text = "فهرست دانلود در دسترس نیست"
        emptyMessage.text = message
        downloadsContent.addView(emptyCard, LinearLayout.LayoutParams(-1, -2))
    }

    private fun statusText(entry: DownloadEntry): String = when (entry.status) {
        DownloadManager.STATUS_PENDING -> "در انتظار شروع"
        DownloadManager.STATUS_RUNNING -> "در حال دانلود"
        DownloadManager.STATUS_PAUSED -> "مکث شده"
        DownloadManager.STATUS_SUCCESSFUL -> "تکمیل‌شده • برای بازکردن لمس کنید"
        DownloadManager.STATUS_FAILED -> "ناموفق • کد خطا ${entry.reason}"
        else -> "وضعیت نامشخص"
    }

    private fun formatBytes(value: Long): String {
        if (value < 0L) return "نامشخص"
        if (value < 1024L) return "$value B"
        if (value < 1024L * 1024L) return String.format(Locale.US, "%.1f KB", value / 1024.0)
        return String.format(Locale.US, "%.1f MB", value / (1024.0 * 1024.0))
    }

    private fun openDownloadedFile(entry: DownloadEntry) {
        try {
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            val uri = manager.getUriForDownloadedFile(entry.id)
                ?: throw IllegalStateException("نشانی فایل دانلودشده در دسترس نیست")
            val mime = manager.getMimeTypeForDownloadedFile(entry.id) ?: entry.mime.ifBlank { "*/*" }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "بازکردن فایل ممکن نشد: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    private fun openSystemDownloads() {
        try {
            startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
        } catch (_: Exception) {
            Toast.makeText(this, "System download manager is not available.", Toast.LENGTH_LONG).show()
        }
    }

    private fun roundedDrawable(fill: Int, stroke: Int, radius: Int): GradientDrawable {
        return GradientDrawable().apply {
            setColor(fill)
            cornerRadius = dp(radius).toFloat()
            if (stroke != Color.TRANSPARENT) setStroke(dp(1), stroke)
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
