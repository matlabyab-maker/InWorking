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
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

/**
 * Downloader landing page.
 *
 * This first stage is intentionally UI-only: it does not fabricate download
 * records or alter Direct, Blob, or Save As download processing.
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
    private var selectedFilter = DownloadFilter.ALL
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
            textSize = 14f
            isAllCaps = false
            setTextColor(navy)
            background = roundedDrawable(Color.WHITE, border, 12)
            setOnClickListener { openSystemDownloads() }
        }
        val systemWrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(8))
            addView(systemButton, LinearLayout.LayoutParams(-1, dp(48)))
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
        content.addView(emptyCard, LinearLayout.LayoutParams(-1, -2))
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val footer = TextView(this).apply {
            text = "Browser download history will be connected in a later update."
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(muted)
            setPadding(dp(16), dp(10), dp(16), dp(12))
        }
        root.addView(footer, LinearLayout.LayoutParams(-1, -2))

        setContentView(root)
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
        emptyTitle.text = when (filter) {
            DownloadFilter.ALL -> "Your downloads will appear here"
            DownloadFilter.ACTIVE -> "No active downloads"
            DownloadFilter.COMPLETED -> "No completed downloads"
            DownloadFilter.FAILED -> "No failed downloads"
        }
        emptyMessage.text = filter.emptyMessage
        countLabel.text = "${filter.title}  •  0 items"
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
