package com.inworking.browser

import android.app.Activity
import android.app.AlertDialog
import android.app.DownloadManager
import android.print.PrintAttributes
import android.print.PrintManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.content.ContentValues
import android.os.Build
import android.provider.MediaStore
import android.util.Base64
import android.graphics.Color
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.net.TrafficStats
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.Environment
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.*
import android.widget.*
import java.net.HttpURLConnection
import java.net.URL
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import java.util.concurrent.Executors
import com.google.android.gms.auth.api.phone.SmsRetriever
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.gms.common.api.Status
import com.google.android.gms.common.api.Scope
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import android.provider.DocumentsContract
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.browser.customtabs.CustomTabsIntent
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class MainActivity : Activity() {
    private data class Tab(val web: WebView, var title: String = "تب جدید")
    private val tabs = mutableListOf<Tab>()
    private val newsTranslationCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private var active = 0
    private lateinit var address: EditText
    private lateinit var host: FrameLayout
    private lateinit var progress: ProgressBar
    private lateinit var progressTrack: FrameLayout
    private lateinit var progressPlane: TextView
    private lateinit var tabTitle: TextView
    private lateinit var tabsStrip: LinearLayout
    private lateinit var tabsScroll: HorizontalScrollView
    private lateinit var goButton: Button
    private lateinit var downloadsButton: Button
    private lateinit var pageScrollButton: Button
    private var pageScrollUpNext = true
    private var immersiveNavigationEnabled = false
    private lateinit var tabsButton: Button
    private lateinit var controlStatusInfo: TextView
    private lateinit var batteryStatusInfo: TextView
    private var batteryPercentForIcon: Int = 0
    private var numberTextPopup: android.widget.PopupWindow? = null
    private var numberTextTypedWord: String = ""
    private val numberTextScrollViews = mutableListOf<android.widget.ScrollView>()
    private val numberTextCandidateViews = mutableListOf<Pair<String, TextView>>()
    private val numberTextItems = (listOf(
        "در فایل app/build.gradle باید تنظیمات Java و Kotlin هر دو روی نسخه 17 قرار بگیرند (در صورت لزوم)",
        "پروژه این ساختار را بیار برای دانلود", "ادامه این پروژه اگر ممکنه لطفاً 🦾🌹",
        "حالا بیا این کار را انجام بده :", "اینکه لینکش خراب است !",
        "از روش ** برای فایل .yml در پوشه workflows استفاده کن", "موارد تازه برای پیگیری در این پروژه :",
        "پروژه را دوباره بررسی کامل کن", "تاریخچه گفتگوی این پروژه",
        "حالا می خواهم یک پروژه برایم کدنویسی کنی", "خطاهای این ورژن :", "متن کامل بده",
        "پاسخ Cloudflare :", "کار بعدی را شروع کنید", "ابزارت درست شد ؟", "لطفاً درستش کن",
        "غیرفعال است !", "بیار دانلود", "اصلاحش کن", "انجام بده", "آفرین به شما",
        "Cloudflare", "InWorking", "Worker", "GitHubb", "نوار", "دکمه های", "دکمه",
        "کلیدهای", "کلید", "چطور", "چجور", "چکار کنم ؟", "همه را", "همه", "تا اینجا",
        "اینجا", "برای", "که", "چه", "و", "به", "تو", "متن متنهای", "رنگی", "ردیف",
        "ردیفهای", "دسترسی", "پیدا", "پنهان", "موارد", "فارسی", "انگلیسی", "تاریخچه",
        "تاریخ", "امروز", "فردا", "ساعت", "دقیقاً", "دفعه", "چرا ؟", "در", "من",
        "گفتگوی", "گفتگو", "توان", "اینکه لینکش خراب است !", "غیرفعال است !", "ویژه",
        "بررسی", "کن", "بکن", "بفرمایید", "نتیجه", "ویرایشگر", "ویرایش", "درهمی",
        "همچنین", "همچنان", "مقدار برابر", "برابر", "مقدار", "پر از", "آنجا", "تمرین",
        "تنظیمات", "تنظیم", "پایین", "بالایی", "جور باشند", "ناجورند", "باشد", "بله", "نه",
        "اینها", "آنها را", "آنها", "نشانک", "پیام", "چت", "اولی", "اول", "دوم", "دومی",
        "باهم", "دوتا", "تکی", "همراه", "بسازش", "پروژه", "ترتیب", "تذکر :", "ادامه بده",
        "بزرگترین", "کوچکترین", "انتقال", "شرایط", "چیدمان", "کمتر", "بیشتر", "مرحله", "لیست",
        "سلام", "عزیزم", "خوبی", "ممنون", "خواهش می‌کنم",
        "[قطعی]", "انتخاب", "شماره", "خوب", "بد", "قرار", "همراه", "شبیه", "متفاوت",
        "متنوع", "تفاوت", "چجوری ؟", "کمک", "کدخواهی", "از",
        "قرار بده", "بساز", "بعضی", "عکس", "اندازه", "بررسی کن", "مورد", "جدول",
        "مناسب", "تمیز", "مرتب", "بالا", "پایین", "وارد", "کمتر", "بیشتر", "ساخت",
        "مرحله", "لیست", "تنظیمات", "تنظیم", "ردیفهای", "همین جوری خوب است",
        "اینجوری نباشد", "اینجوری", "فقط", "مراحل", "رد می کنم", "اطراف", "سمت",
        "پوشه", "نمودار", "کلیدها", "درون", "کن", "رنگ", "فایلهای", "فایل", "؟",
        "فضا", "متوسط", "دارد", "نمی شود", "تنها", "عادی", "کادر", "قرار", "شبیه"
    )).distinct().sortedByDescending { it.length }
    private val backStatusHandler = Handler(Looper.getMainLooper())
    private val backStatusTask = object : Runnable {
        override fun run() {
            updateBackStatusInfo()
            backStatusHandler.postDelayed(this, 1_000L)
        }
    }
    private var lastFocusedEditText: EditText? = null
    private val hourlyLightShowHandler = Handler(Looper.getMainLooper())
    private var lastHourlyLightShowKey: String? = null
    private val hourlyClockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            // Re-check against the device's current local clock after clock/time-zone changes.
            checkLocalHourlyLightShow()
            scheduleNextHourlyLightShow()
        }
    }
    private val hourlyLightShowTask = object : Runnable {
        override fun run() {
            checkLocalHourlyLightShow()
            scheduleNextHourlyLightShow()
        }
    }
    private lateinit var projectReportText: TextView
    private val projectReportHistory = ArrayDeque<String>()
    private var projectReportHistoryLoaded = false
    private var projectReportIndex = 0
    private val projectReportHandler = Handler(Looper.getMainLooper())
    private var transientReportView: TextView? = null
    private var transientReportHideTask: Runnable? = null
    private val projectReportCycleTask = object : Runnable {
        override fun run() {
            if (::projectReportText.isInitialized && projectReportHistory.isNotEmpty()) {
                val items = projectReportHistory.toList()
                if (projectReportIndex >= items.size) projectReportIndex = 0
                projectReportText.text = "گزارش: ${items[projectReportIndex]}"
                projectReportIndex = (projectReportIndex + 1) % items.size
            }
            projectReportHandler.postDelayed(this, 4500L)
        }
    }
    private lateinit var buildStatusBadge: TextView
    private lateinit var homeRootView: LinearLayout
    private lateinit var homeTopRow: LinearLayout
    private lateinit var homeProjectReportRow: LinearLayout
    private lateinit var homeTabsRow: LinearLayout
    private lateinit var homeBottomRow: LinearLayout
    private var imeVisibleForLayout = false
    private lateinit var homeControlStrip: LinearLayout
    private lateinit var homeLearningBar: LinearLayout
    private lateinit var homeMediaBar: LinearLayout
    private lateinit var homeNewsFrame: FrameLayout
    private val homeNewsRows = mutableListOf<LinearLayout>()
    private val homeNewsSeparators = mutableListOf<View>()
    private val homeOriginalChildParams = java.util.WeakHashMap<View, Pair<Int, Float>>()
    private val compactRowOriginalHeights = java.util.WeakHashMap<View, Int>()
    private var compactRowsEnabled = false
    private lateinit var compactRowsButton: Button
    private val githubHandler = Handler(Looper.getMainLooper())
    private val internetMeterHandler = Handler(Looper.getMainLooper())
    private var internetMeterText: TextView? = null
    private var internetMeterWindowStart = 0L
    private var internetMeterWindowBytes = 0L
    private var internetMeterWindowMode = false
    private val internetMeterTask = object : Runnable {
        override fun run() {
            updateInternetMeter()
            internetMeterHandler.postDelayed(this, 5000L)
        }
    }
    private val githubExecutor = Executors.newSingleThreadExecutor()
    private val aiExecutor = Executors.newSingleThreadExecutor()
    private val sctExecutor = Executors.newSingleThreadExecutor()
    private val sctHandler = Handler(Looper.getMainLooper())
    @Volatile private var sctRunning = false
    @Volatile private var sctSessionId = 0
    private var sctButton: Button? = null
    @Volatile private var aiRequestRunning = false
    @Volatile private var aiAccessTokenForSession: String? = null
    @Volatile private var githubRequestRunning = false
    @Volatile private var githubTokenForSession: String? = null
    private var latestBuildSummary = "هنوز نتیجه‌ای دریافت نشده است"
    private var latestBuildUrl: String? = null
    private var latestBuildState = "unknown"
    private val githubPollTask = object : Runnable {
        override fun run() {
            refreshGitHubBuildStatus()
            githubHandler.postDelayed(this, githubPollIntervalMs())
        }
    }
    private var tabsLongPressHandled = false
    private var appInBackground = false
    private lateinit var newsTopText: TextView
    private lateinit var newsMiddleText: TextView
    private lateinit var newsBottomText: TextView
    private lateinit var newsEastAsiaText: TextView
    private lateinit var newsPlayButton: Button
    private lateinit var newsNextButton: Button
    private lateinit var newsPreviousButton: Button
    private var activeNewsRowIndex = 0
    private lateinit var learningTickerText: TextView
    private lateinit var mediaTickerText: TextView
    private lateinit var learningPlayButton: Button
    private var newsRunning = true
    private var learningRunning = true
    private var learningIndex = 0
    private val learningItems = mutableListOf<String>()
    private var latestTickerSearchText = ""
    @Volatile private var tvRecording = false
    @Volatile private var tvRecordConnection: HttpURLConnection? = null
    private var tvRecordThread: Thread? = null
    private var tvRecordUri: Uri? = null
    private var tvRecordMime: String = "application/octet-stream"
    private var tvMediaPlayer: android.media.MediaPlayer? = null
    private var tvVideoView: VideoView? = null
    private var tvStatusView: TextView? = null
    private var tvCurrentUrl: String = ""
    private val newsHandler = Handler(Looper.getMainLooper())
    private val newsExecutor = Executors.newSingleThreadExecutor()
    private val newsRefreshTask = object : Runnable {
        override fun run() {
            refreshNews()
            newsHandler.postDelayed(this, newsRefreshIntervalMs())
        }
    }
    private val learningCycleTask = object : Runnable {
        override fun run() {
            if (::learningTickerText.isInitialized && learningRunning && learningItems.isNotEmpty()) showLearningItem(1)
            newsHandler.postDelayed(this, 12000L)
        }
    }
    private val documentExportRequest = 705
    private val dateFormat = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
    private val downloadHandler = Handler(Looper.getMainLooper())
    private val activeDownloadIds = linkedSetOf<Long>()
    private var activeBlobDownloads = 0
    private var activeSaveAsDownloads = 0
    private var downloadCompletionUntil = 0L
    private var downloadIndicatorFrame = false
    private var downloadPollRunning = false
    private var fileCallback: ValueCallback<Array<Uri>>? = null
    private var pendingWebPermission: PermissionRequest? = null
    private val webMediaPermissionRequest = 706
    private val smsConsentRequest = 707
    private var pendingOtpHost: String? = null
    private var smsReceiverRegistered = false
    private val fileRequest = 701
    private val cloudflareIndexOpenRequest = 710
    private val cloudflareIndexSaveRequest = 711
    private val textEditorOpenRequest = 712
    private val textEditorSaveRequest = 713
    private val senderFilesRequest = 714
    private val senderFolderRequest = 715
    private val senderAuthorizationRequest = 716
    private val fileCreatorSaveRequest = 717
    private var pendingFileCreatorContent: String? = null
    private var pendingFileCreatorName: String = "created_file.txt"
    private val senderExecutor = Executors.newSingleThreadExecutor()
    private val senderPendingUris = mutableListOf<Uri>()
    private var senderPendingTree: Uri? = null
    @Volatile private var senderAccessToken: String? = null
    @Volatile private var senderUploadDone = 0
    @Volatile private var senderUploadFailed = 0
    private var pendingTextEditorContent: String? = null
    private var pendingTextEditorName: String = "document.txt"
    private var pendingCloudflareIndexScript = ""
    private var pendingCloudflareIndexSource: String? = null
    private val visionImageRequest = 708
    private val fileAnalysisRequest = 709
    private var selectedVisionImage: Uri? = null
    private var selectedAnalysisFile: Uri? = null
    private var cloudflareAttachmentStatus: TextView? = null
    private val prefs by lazy { getSharedPreferences("inworking", MODE_PRIVATE) }
    private val downloadExecutor = Executors.newSingleThreadExecutor()
    private data class PendingDownload(val url: String, val fileName: String, val mime: String, val userAgent: String, val cookies: String?, val referer: String?)
    private var pendingSaveAs: PendingDownload? = null
    private val saveAsRequest = 702
    private data class PendingPageSave(val web: WebView, val format: String, val fileName: String, val clipboardText: String? = null)
    private var pendingPageSave: PendingPageSave? = null
    private val pageSaveRequest = 703
    private val blobSaveAsRequest = 704
    private var pendingBlobFile: File? = null
    private val desktopUserAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep the Android status bar hidden for the entire app lifetime.
        // The system navigation bar (Back/Home/Recents) remains visible.
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        aiAccessTokenForSession = loadAiTokenSecurely()
        seedDefaultFavorites()
        window.statusBarColor = Color.rgb(255, 224, 190)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.WHITE) }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(Color.rgb(255, 218, 155)) }
        address = EditText(this).apply {
            setSingleLine(true); textSize = 14f; setTextColor(Color.BLACK); setHintTextColor(Color.LTGRAY)
            includeFontPadding = false
            minHeight = 0; minimumHeight = 0
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(5), 0, dp(3), 0)
            hint = "example"; setText("https://chatgpt.com/"); imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_GO
            // A flat drawable avoids the default EditText background's vertical inset.
            background = android.graphics.drawable.ColorDrawable(Color.WHITE)
            setOnEditorActionListener { _, action, _ -> if (action == android.view.inputmethod.EditorInfo.IME_ACTION_GO) { navigate(); true } else false }
        }
        val addressBarHeightDp = 20
        top.addView(address, weight(1.22f, addressBarHeightDp))
        top.setPadding(0, 0, 0, 0)
        top.addView(button("GO", 12f, Color.rgb(255,224,75)) { navigate() }.apply { setPadding(0, 0, 0, 0) }, weight(.40f,addressBarHeightDp))
        downloadsButton = button("Downloads", 9f, Color.rgb(255,247,208)) { downloads() }
        downloadsButton.setPadding(0, 0, 0, 0)
        top.addView(downloadsButton, weight(.48f,addressBarHeightDp))
        // Dedicated general-purpose page scrolling controls are placed in the fixed control strip below.
        top.addView(button("Favorites", 10f, Color.rgb(255,205,145)) { showFavorites() }.apply { setPadding(0, 0, 0, 0) }, weight(.43f,addressBarHeightDp))
        top.addView(button("History", 10f, Color.rgb(255,205,145)) { showHistory() }.apply { setPadding(0, 0, 0, 0) }, weight(.43f,addressBarHeightDp))
        homeTopRow = top
        root.addView(top, LinearLayout.LayoutParams(-1, dp(addressBarHeightDp)))

        // Project report ticker: fixed directly beneath the address bar.
        val projectReportRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.rgb(238, 244, 248))
            setPadding(dp(2), 0, dp(2), 0)
        }
        projectReportText = TextView(this).apply {
            text = "گزارش پروژه: آماده دریافت دستور"
            textSize = 12f
            includeFontPadding = false
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(Color.rgb(35, 65, 82))
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.MARQUEE
            marqueeRepeatLimit = -1
            isSelected = true
            setPadding(0, 0, 0, 0)
        }
        projectReportText.setOnClickListener { showProjectReportHistory() }
        projectReportText.contentDescription = "گزارش فعالیت‌ها؛ برای مشاهده تاریخچه لمس کنید"
        projectReportRow.addView(projectReportText, LinearLayout.LayoutParams(0, -1, 1f))
        buildStatusBadge = TextView(this).apply {
            text = "● Build"
            textSize = 11f
            gravity = Gravity.CENTER
            setTextColor(Color.GRAY)
            setPadding(dp(4), 0, dp(4), 0)
            setBackgroundColor(Color.rgb(225, 232, 237))
            setOnClickListener { showLatestBuildDetails() }
            setOnLongClickListener { configureGitHubBuild(); true }
        }
        projectReportRow.addView(buildStatusBadge, LinearLayout.LayoutParams(dp(76), -1))
        homeProjectReportRow = projectReportRow
        // A temporary report row occupies its own layout space, so it never overlays other controls.
        projectReportRow.visibility = View.GONE
        projectReportRow.alpha = 0.55f
        // The former top report row is retained only as an internal history/status holder;
        // it is intentionally not attached to the visible home layout.

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            // No full-width outer band: the visible frame is provided only by the buttons.
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(0, 0, 0, 0)
        }
        tabsButton = button("Tabs",20f,Color.rgb(255,132,0)) { openBlankTab() }
        tabsButton.setOnLongClickListener { showTabs(); true }
        row.addView(tabsButton, weight(.72f,50))
        tabsScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = true
            isFillViewport = false
            setBackgroundColor(Color.rgb(255,238,218))
        }
        tabsStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        tabsScroll.addView(tabsStrip, android.widget.FrameLayout.LayoutParams(-2, -1))
        row.addView(tabsScroll, LinearLayout.LayoutParams(0,dp(38),3f))
        val backButtonFrame = FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(255, 132, 0))
            isClickable = true
            isFocusable = true
            contentDescription = "Back؛ ساعت و درصد شارژ باتری"
            setOnClickListener { back() }
            foreground = if (Build.VERSION.SDK_INT >= 23) {
                getDrawable(android.R.drawable.list_selector_background)
            } else null
        }
        val backLabel = TextView(this).apply {
            text = "BACK"
            textSize = 14f
            includeFontPadding = false
            gravity = Gravity.CENTER
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(Color.WHITE)
        }
        backButtonFrame.addView(backLabel, FrameLayout.LayoutParams(-1, -1, Gravity.CENTER))
        row.addView(backButtonFrame, weight(.66f,43))
        row.addView(View(this).apply { setBackgroundColor(Color.rgb(190,125,75)) }, LinearLayout.LayoutParams(dp(1), dp(30)))
        row.addView(button("FORWARD",12f,Color.rgb(255,132,0)) { forward() }, weight(.66f,38))
        homeTabsRow = row
        root.addView(row, LinearLayout.LayoutParams(-1,dp(38)))

        // Page-loading indicator with a passenger-airplane marker at the live progress edge.
        progressTrack = FrameLayout(this)
        progress = ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(55,153,207))
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(225,240,246))
            visibility = View.GONE
        }
        progressPlane = TextView(this).apply {
            text = "✈"
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(30,105,155))
            includeFontPadding = false
            visibility = View.GONE
            elevation = dp(3).toFloat()
        }
        progressTrack.addView(progress, FrameLayout.LayoutParams(-1, dp(2), Gravity.CENTER_VERTICAL))
        progressTrack.addView(progressPlane, FrameLayout.LayoutParams(dp(14), dp(14), Gravity.CENTER_VERTICAL or Gravity.LEFT))
        root.addView(progressTrack, LinearLayout.LayoutParams(-1, dp(10)))
        // The report is text-only: no bar, border, fill, or extra layout height.
        // It floats briefly over the page content without changing toolbar geometry.
        host = FrameLayout(this).apply { setBackgroundColor(Color.WHITE) }
        transientReportView = TextView(this).apply {
            textSize = 12f
            includeFontPadding = false
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(184, 134, 11))
            setBackgroundColor(Color.TRANSPARENT)
            setPadding(dp(8), dp(3), dp(8), dp(3))
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.END
            visibility = View.GONE
            elevation = dp(6).toFloat()
            setShadowLayer(dp(2).toFloat(), 0f, dp(1).toFloat(), Color.WHITE)
        }
        host.addView(transientReportView, FrameLayout.LayoutParams(-1, dp(28), Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        root.addView(host, LinearLayout.LayoutParams(-1,0,1f))

        val bottom = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setBackgroundColor(Color.rgb(255,238,185)) }
        val items = listOf<Pair<String, () -> Unit>>(
            "Favorites" to { showFavorites() }, "History" to { showHistory() },
            "Files" to { pageFile() }
        )
        // Setup is the leftmost button in the bottom toolbar.
        bottom.addView(button("Setup", 26f, Color.rgb(255,183,115)) { setup() },
            LinearLayout.LayoutParams(0, dp(60), 0.72f))
        items.forEachIndexed { i, item ->
            // Favorites and History are now in the upper toolbar; keep their actions there only.
            if (item.first != "Favorites" && item.first != "History") {
                bottom.addView(
                    button(item.first, if(i==0||i==1) 20f else 28f, if(i%2==0) Color.rgb(255,247,208) else Color.rgb(255,239,180), item.second),
                    LinearLayout.LayoutParams(0, dp(60), 0.78f)
                )
            }
            if (i == 1) {
                // Go remains a navigation button and never displays download status.
                goButton = button("Go", 28f, Color.rgb(255,224,75)) { navigate() }
                bottom.addView(goButton, LinearLayout.LayoutParams(0, dp(60), 0.82f))
            }
        }
        bottom.addView(View(this).apply { setBackgroundColor(Color.rgb(190,160,105)) }, LinearLayout.LayoutParams(dp(1), dp(60)))
        bottom.addView(
            button("Save Page", 20f, Color.rgb(255,183,115)) { savePage() },
            LinearLayout.LayoutParams(0, dp(60), 0.82f)
        )
        bottom.addView(
            button("Cloudflare", 24f, Color.rgb(255,196,125)) { showCloudflareHub() },
            LinearLayout.LayoutParams(0, dp(60), 1.00f)
        )
        bottom.addView(
            button("Cloudflare Answer", 20f, Color.rgb(255,224,170)) { showAiAssistant() },
            LinearLayout.LayoutParams(0, dp(60), 1.18f)
        )
        bottom.addView(
            button("Send",48f,Color.rgb(255,247,208)) { pageSend() },
            LinearLayout.LayoutParams(dp(110),dp(60))
        )
        homeControlStrip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(255, 244, 205))
        }
        homeControlStrip.addView(
            button("Text Size", 22f, Color.rgb(255,247,208)) { textSize() },
            LinearLayout.LayoutParams(0, -1, 1f)
        )
        homeControlStrip.addView(
            button("Full Screen", 20f, Color.rgb(255,239,180)) { fullscreen() },
            LinearLayout.LayoutParams(0, -1, 0.95f)
        )
        val chatGptButton = button("ChatGPT", 18f, Color.rgb(255,205,145)) {
            address.setText("https://chatgpt.com/")
            navigate()
        }
        chatGptButton.contentDescription = "پیوند صفحه ChatGPT؛ لمس کوتاه برای WebView و لمس طولانی برای Custom Tabs"
        chatGptButton.setOnLongClickListener {
            openChatGPTInCustomTab()
            true
        }
        homeControlStrip.addView(chatGptButton, LinearLayout.LayoutParams(0, -1, 1.05f))
        controlStatusInfo = TextView(this).apply {
            text = "--:--:--"
            textSize = 12f
            includeFontPadding = false
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            isSingleLine = true
            setPadding(dp(1), 0, dp(1), 0)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(75, 91, 105)); cornerRadius = dp(4).toFloat()
                setStroke(dp(1), Color.rgb(205, 218, 225))
            }
            contentDescription = "ساعت دستگاه"
        }
        batteryStatusInfo = TextView(this).apply {
            text = "--%"
            val pencilBattery = object : android.graphics.drawable.Drawable() {
                private val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                override fun draw(canvas: android.graphics.Canvas) {
                    val b = bounds
                    val w = b.width().toFloat()
                    val h = b.height().toFloat()
                    // Vertical battery: terminals at the top, charge fills upward from the bottom.
                    val body = android.graphics.RectF(b.left + w * .22f, b.top + h * .12f, b.right - w * .22f, b.bottom.toFloat())
                    paint.style = android.graphics.Paint.Style.STROKE
                    paint.strokeWidth = dp(1).toFloat()
                    paint.color = Color.WHITE
                    canvas.drawRoundRect(body, w * .18f, w * .18f, paint)
                    paint.style = android.graphics.Paint.Style.FILL
                    canvas.drawRect(body.centerX() - w * .13f, b.top.toFloat(), body.centerX() + w * .13f, body.top + dp(2), paint)
                    val fillHeight = (body.height() - dp(3)) * (batteryPercentForIcon / 100f)
                    canvas.drawRoundRect(android.graphics.RectF(body.left + dp(1), body.bottom - dp(1) - fillHeight, body.right - dp(1), body.bottom - dp(1)), w * .10f, w * .10f, paint)
                }
                override fun setAlpha(alpha: Int) { paint.alpha = alpha }
                override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) { paint.colorFilter = colorFilter }
                override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
            }.apply { setBounds(0, 0, dp(12), dp(16)) }
            setCompoundDrawables(null, null, pencilBattery, null)
            compoundDrawablePadding = dp(1)
            textSize = 13f
            includeFontPadding = false
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            isSingleLine = true
            setPadding(dp(1), 0, dp(1), 0)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(75, 91, 105)); cornerRadius = dp(4).toFloat()
                setStroke(dp(1), Color.rgb(205, 218, 225))
            }
            contentDescription = "درصد شارژ باتری"
        }
        homeControlStrip.addView(controlStatusInfo, LinearLayout.LayoutParams(0, -1, 1.20f).apply { setMargins(dp(3), 0, dp(3), 0) })
        homeControlStrip.addView(batteryStatusInfo, LinearLayout.LayoutParams(0, -1, 0.62f).apply { setMargins(dp(2), 0, dp(2), 0) })
        // In RTL layout the first child is the rightmost: keep the clock/battery group at the right edge.
        homeControlStrip.removeView(controlStatusInfo)
        homeControlStrip.removeView(batteryStatusInfo)
        // Status fields are re-positioned after Hide is added below, on the right side in RTL.
        homeControlStrip.addView(
            View(this).apply { setBackgroundColor(Color.rgb(190,160,105)) },
            LinearLayout.LayoutParams(dp(1), -1)
        )
        compactRowsButton = button("Compact Rows", 20f, Color.rgb(225,239,220)) {
            showHomeCompactSettings()
        }
        compactRowsButton.text = "Compact Row"
        compactRowsButton.textSize = 18f
        compactRowsButton.isSingleLine = true
        compactRowsButton.ellipsize = android.text.TextUtils.TruncateAt.END
        homeControlStrip.addView(compactRowsButton, LinearLayout.LayoutParams(0, -1, 0.9f))
        homeControlStrip.addView(
            button("Fine Compact", 18f, Color.rgb(225,239,220)) { showFineCompactSettings() }.apply {
                isSingleLine = true
                ellipsize = android.text.TextUtils.TruncateAt.END
                contentDescription = "Fine Compact: adjust selected row heights from 0 to 100"
            },
            LinearLayout.LayoutParams(0, -1, 1.1f)
        )
        homeControlStrip.addView(
            View(this).apply { setBackgroundColor(Color.rgb(190,160,105)) },
            LinearLayout.LayoutParams(dp(1), -1)
        )
        homeControlStrip.addView(
            button("Hide", 20f, Color.rgb(255,239,180)) { showHomeHideSettings() },
            LinearLayout.LayoutParams(0, -1, 0.95f)
        )
        homeControlStrip.addView(
            button("↑", 34f, Color.rgb(255,247,208)) { scroll(true) }.apply {
                contentDescription = "Scroll page up"
            },
            LinearLayout.LayoutParams(0, -1, 0.55f)
        )
        homeControlStrip.addView(
            button("↓", 34f, Color.rgb(255,247,208)) { scroll(false) }.apply {
                contentDescription = "Scroll page down"
            },
            LinearLayout.LayoutParams(0, -1, 1.70f)
        )
        // RTL order: clock and battery are at the right of Hide.
        homeControlStrip.addView(controlStatusInfo, 0)
        homeControlStrip.addView(batteryStatusInfo, 1)
        // Compact control row: enlarged labels are auto-fitted to each button width.
        for (i in 0 until homeControlStrip.childCount) {
            val child = homeControlStrip.getChildAt(i)
            if (child is Button) {
                child.setPadding(dp(2), 0, dp(2), 0)
                child.isSingleLine = true
                child.includeFontPadding = false
                child.minHeight = 0
                child.minimumHeight = 0
            }
        }
        root.addView(homeControlStrip, LinearLayout.LayoutParams(-1, dp(35)))

        homeBottomRow = bottom
        // Main bottom toolbar height exactly matches the Send button height.
        root.addView(bottom, LinearLayout.LayoutParams(-1, dp(60)))
        // Orange learning / economy ticker sits directly above three equal news rows.
        val learningBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.rgb(255, 242, 220))
            setPadding(dp(2), dp(1), dp(2), dp(1))
        }
        val previousLearning = button("Previous", 9f, Color.rgb(255, 222, 170)) { showLearningItem(-1) }
        val nextLearning = button("Next", 9f, Color.rgb(255, 222, 170)) { showLearningItem(1) }
        val searchLearning = button("جست‌وجو", 9f, Color.rgb(255, 232, 198)) { searchAllTickers() }
        learningTickerText = TextView(this).apply {
            text = "آموزش رانندگی • زبان‌ها • تقویم • قیمت‌های بازار"
            textSize = 11f
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(Color.rgb(205, 92, 0))
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.MARQUEE
            marqueeRepeatLimit = -1
            isSelected = true
            setPadding(dp(4), 0, dp(4), 0)
        }
        learningTickerText.setOnClickListener { showLearningDetails() }
        learningPlayButton = button("توقف", 9f, Color.rgb(255, 222, 170)) {
            learningRunning = !learningRunning
            learningTickerText.isSelected = learningRunning
            learningPlayButton.text = if (learningRunning) "توقف" else "پخش"
        }
        learningBar.addView(previousLearning, LinearLayout.LayoutParams(dp(58), -1))
        learningBar.addView(learningTickerText, LinearLayout.LayoutParams(0, -1, 1f))
        learningBar.addView(searchLearning, LinearLayout.LayoutParams(dp(58), -1))
        learningBar.addView(learningPlayButton, LinearLayout.LayoutParams(dp(48), -1))
        learningBar.addView(nextLearning, LinearLayout.LayoutParams(dp(48), -1))
        // Dedicated Persian-language broadcaster headline ticker below the economic ticker.
        val mediaBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.rgb(235, 239, 247))
            setPadding(dp(2), dp(1), dp(2), dp(1))
        }
        mediaBar.addView(TextView(this).apply {
            text = "شبکه‌ها"
            textSize = 10f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(30, 55, 90))
            setBackgroundColor(Color.rgb(216, 226, 242))
        }, LinearLayout.LayoutParams(dp(58), -1))
        mediaTickerText = TextView(this).apply {
            text = "افغانستان اینترنشنال • ایران اینترنشنال • بی‌بی‌سی فارسی • صدای آمریکا"
            textSize = 11f
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(Color.rgb(32, 55, 90))
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.MARQUEE
            marqueeRepeatLimit = -1
            isSelected = true
            setPadding(dp(4), 0, dp(4), 0)
        }
        mediaBar.addView(mediaTickerText, LinearLayout.LayoutParams(0, -1, 1f))
        // Keep broadcaster subtitles and the existing learning/economy ticker as
        // two independent full-width horizontal rows. A previous shared 27dp
        // container height clipped the second row on upgraded installations.
        homeMediaBar = mediaBar
        homeLearningBar = learningBar
        // Requested order: economic/learning first, then broadcaster, then blue news rows.
        root.addView(learningBar, LinearLayout.LayoutParams(-1, dp(14)))
        root.addView(mediaBar, LinearLayout.LayoutParams(-1, dp(14)))

        val newsPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(205,225,243))
            setPadding(dp(2), dp(1), dp(2), dp(1))
        }
        fun makeNewsRow(label: String): Pair<LinearLayout, TextView> {
            val line = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            line.addView(TextView(this).apply {
                text = label; textSize = 14f; gravity = Gravity.CENTER
                setTextColor(Color.rgb(28,76,105)); setBackgroundColor(Color.rgb(225,238,248))
            }, LinearLayout.LayoutParams(dp(58), -1))
            val ticker = TextView(this).apply {
                text = "در حال دریافت اطلاعات..."; textSize = 13f; gravity = Gravity.CENTER_VERTICAL
                setTextColor(Color.rgb(20,52,76)); isSingleLine = true; ellipsize = android.text.TextUtils.TruncateAt.MARQUEE
                marqueeRepeatLimit = -1; isSelected = true; setPadding(dp(1), 0, dp(1), 0)
            }
            line.addView(ticker, LinearLayout.LayoutParams(0, -1, 1f))
            return Pair(line, ticker)
        }
        val topNewsRow = makeNewsRow("هواشناسی • زلزله • بازار")
        val middleNewsRow = makeNewsRow("سیاست • جهان • آسیا")
        val bottomNewsRow = makeNewsRow("سلامت • علم • فرهنگ")
        val eastAsiaNewsRow = makeNewsRow("شرق آسیا • چین • ژاپن")
        newsTopText = topNewsRow.second
        newsMiddleText = middleNewsRow.second
        newsBottomText = bottomNewsRow.second
        newsEastAsiaText = eastAsiaNewsRow.second
        homeNewsRows.clear()
        homeNewsSeparators.clear()
        listOf(topNewsRow, middleNewsRow, bottomNewsRow, eastAsiaNewsRow).forEachIndexed { index, pair ->
            homeNewsRows.add(pair.first)
            newsPanel.addView(pair.first, LinearLayout.LayoutParams(-1, dp(14)))
            if (index < 3) {
                val separator = View(this).apply { setBackgroundColor(Color.rgb(170,195,215)) }
                homeNewsSeparators.add(separator)
                newsPanel.addView(separator, LinearLayout.LayoutParams(-1, dp(1)))
            }
        }
        newsPlayButton = button("توقف", 9f, Color.rgb(255,224,150)) { toggleNewsTicker() }
        newsNextButton = button("Next", 9f, Color.rgb(210,230,245)) { moveNewsFocus(1) }
        newsPreviousButton = button("Previous", 8f, Color.rgb(210,230,245)) { moveNewsFocus(-1) }
        val newsControls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.rgb(205,225,243))
        }
        newsControls.addView(newsNextButton, LinearLayout.LayoutParams(-1, 0, 1f))
        newsControls.addView(newsPreviousButton, LinearLayout.LayoutParams(-1, 0, 1f))
        newsControls.addView(newsPlayButton, LinearLayout.LayoutParams(-1, 0, 1f))
        val newsFrame = FrameLayout(this)
        homeNewsFrame = newsFrame
        newsFrame.addView(newsPanel, FrameLayout.LayoutParams(-1, -1))
        newsFrame.addView(newsControls, FrameLayout.LayoutParams(dp(66), -1, Gravity.RIGHT or Gravity.CENTER_VERTICAL))
        newsPanel.setPadding(dp(1), 0, dp(68), 0)
        root.addView(newsFrame, LinearLayout.LayoutParams(-1, dp(61)))
        homeRootView = root
        if (!prefs.getBoolean("home_media_learning_independent_rows_v2", false)) {
            prefs.edit()
                .putInt("home_media_height", 14)
                .putInt("home_learning_height", 14)
                .putBoolean("home_media_learning_independent_rows_v2", true)
                .apply()
        }
        // Add defaults only for the new fourth bar; preserve all existing user sizing choices.
        if (!prefs.getBoolean("news_east_asia_bar_v1_applied", false)) {
            prefs.edit()
                .putInt("home_news3_height", 14).putInt("home_news3_font", 13).putInt("home_news3_width", 100).putBoolean("home_news3_fill", true)
                .putBoolean("news_east_asia_bar_v1_applied", true)
                .apply()
        }
        // v5.23 sizing migration: enforce the newly requested default heights once,
        // including devices that already stored older 20dp/30dp values.
        if (!prefs.getBoolean("home_compact_tickers_v523_applied", false)) {
            val sizing = prefs.edit().putInt("home_learning_height", 14).putInt("home_media_height", 14)
            for (index in 0..3) sizing.putInt("home_news${index}_height", 14)
            sizing.putBoolean("home_compact_tickers_v523_applied", true).apply()
        }
        if (!prefs.getBoolean("home_text_screen_controls_250_v524_applied", false)) {
            prefs.edit()
                .putInt("home_bottom_height", 120)
                .putInt("home_news3_height", 14)
                .putBoolean("home_text_screen_controls_250_v524_applied", true)
                .apply()
        }
        if (!prefs.getBoolean("home_bottom_70dp_sendrow_v528_applied", false)) {
            prefs.edit()
                .putInt("home_bottom_height", 70)
                .putBoolean("home_bottom_70dp_sendrow_v528_applied", true)
                .apply()
        }
        if (!prefs.getBoolean("home_blue_news_rows_14dp_v586_applied", false)) {
            prefs.edit()
                .putInt("home_news0_height", 14)
                .putInt("home_news1_height", 14)
                .putInt("home_news2_height", 14)
                .putInt("home_news3_height", 14)
                .putInt("home_news0_font", 13)
                .putInt("home_news1_font", 13)
                .putInt("home_news2_font", 13)
                .putInt("home_news3_font", 13)
                .putBoolean("home_blue_news_rows_14dp_v586_applied", true)
                .apply()
        }
        if (!prefs.getBoolean("home_bottom_row_match_buttons_v549_applied", false)) {
            prefs.edit()
                .putInt("home_bottom_height", 64)
                .putBoolean("home_bottom_row_match_buttons_v549_applied", true)
                .apply()
        }
        if (!prefs.getBoolean("home_bottom_row_60dp_v552_applied", false)) {
            prefs.edit()
                .putInt("home_bottom_height", 60)
                .putBoolean("home_bottom_row_60dp_v552_applied", true)
                .apply()
        }
        // v5.54: both independent headline tickers are fixed to the requested 14dp,
        // including devices that previously persisted the old 27dp height.
        if (!prefs.getBoolean("home_two_news_tickers_14dp_v554_applied", false)) {
            prefs.edit()
                .putInt("home_media_height", 14)
                .putInt("home_learning_height", 14)
                .putBoolean("home_two_news_tickers_14dp_v554_applied", true)
                .apply()
        }
        if (!prefs.getBoolean("home_layout_compact_20261219_applied", false)) {
            prefs.edit()
                .putInt("home_top_height", 33)
                .putInt("home_report_height", 14)
                .putInt("home_news0_height", 14).putInt("home_news0_font", 13)
                .putInt("home_news1_height", 14).putInt("home_news1_font", 13)
                .putInt("home_news2_height", 14).putInt("home_news2_font", 13)
                .putInt("home_news3_height", 14).putInt("home_news3_font", 13)
                .putBoolean("home_layout_compact_20261219_applied", true)
                .apply()
        }
        // v5.87: force the complete upper row (address + GO + Downloads + Favorites + History)
        // to exactly 20dp, overriding any previously saved 33dp sizing preference.
        if (!prefs.getBoolean("home_top_row_20dp_v587_applied", false)) {
            prefs.edit()
                .putInt("home_top_height", 20)
                .putBoolean("home_top_row_20dp_v587_applied", true)
                .apply()
        }
        if (!prefs.getBoolean("home_tabs_height_v564_applied", false)) {
            prefs.edit().putInt("home_tabs_height", 38)
                .putBoolean("home_tabs_height_v564_applied", true).apply()
        }
        applyAllHomeSizing()
        applySavedHomeVisibility()
        applyCompactRows()
        setContentView(root)
        // Keyboard-aware layout: fullscreen windows on some Android versions do
        // not reliably resize for IME. Explicitly resize the WebView host so the
        // app's Send toolbar is always positioned immediately above the keyboard.
        root.viewTreeObserver.addOnGlobalLayoutListener {
            val visibleFrame = android.graphics.Rect()
            root.getWindowVisibleDisplayFrame(visibleFrame)
            val screenHeight = root.rootView.height
            val keyboardHeight = (screenHeight - visibleFrame.bottom).coerceAtLeast(0)
            val keyboardNowVisible = keyboardHeight > dp(140)

            val keyboardJustOpened = keyboardNowVisible && !imeVisibleForLayout
            if (keyboardNowVisible != imeVisibleForLayout) {
                imeVisibleForLayout = keyboardNowVisible
                // Keep Text Size / Compact Row / Fine Compact controls visible while typing.
                // Only the learning and news ticker rows are hidden to free vertical space.
                if (::homeControlStrip.isInitialized) {
                    homeControlStrip.visibility = View.VISIBLE
                }
                if (::homeLearningBar.isInitialized) {
                    homeLearningBar.visibility = if (keyboardNowVisible) View.GONE else View.VISIBLE
                }
                if (::homeMediaBar.isInitialized) {
                    homeMediaBar.visibility = if (keyboardNowVisible) View.GONE else View.VISIBLE
                }
                if (::homeNewsFrame.isInitialized) {
                    homeNewsFrame.visibility = if (keyboardNowVisible) View.GONE else View.VISIBLE
                }
            }

            if (keyboardNowVisible && ::host.isInitialized) {
                val rootLocation = IntArray(2)
                root.getLocationOnScreen(rootLocation)
                val availableHeight = (visibleFrame.bottom - rootLocation[1]).coerceAtLeast(0)
                // All visible fixed-height rows except the WebView host, including
                // the 70dp toolbar containing Send, must fit above the IME.
                var fixedHeight = 0
                for (index in 0 until root.childCount) {
                    val child = root.getChildAt(index)
                    if (child !== host && child.visibility != View.GONE) {
                        fixedHeight += child.measuredHeight
                    }
                }
                val hostHeight = (availableHeight - fixedHeight).coerceAtLeast(dp(80))
                val params = host.layoutParams as LinearLayout.LayoutParams
                if (params.height != hostHeight || params.weight != 0f) {
                    params.height = hostHeight
                    params.weight = 0f
                    host.layoutParams = params
                }
                if (keyboardJustOpened) {
                    current()?.evaluateJavascript(
                        """(()=>{const a=document.activeElement;if(a&&(/^(TEXTAREA|INPUT)$/.test(a.tagName)||a.isContentEditable)){a.scrollIntoView({block:'nearest',inline:'nearest'});}})()""",
                        null
                    )
                }
            } else if (!keyboardNowVisible && ::host.isInitialized) {
                val params = host.layoutParams as LinearLayout.LayoutParams
                if (params.height != 0 || params.weight != 1f) {
                    params.height = 0
                    params.weight = 1f
                    host.layoutParams = params
                }
            }
        }
        window.decorView.viewTreeObserver.addOnGlobalFocusChangeListener { oldFocus, newFocus ->
            if (oldFocus is EditText) lastFocusedEditText = oldFocus
            if (newFocus is EditText) lastFocusedEditText = newFocus
        }
        scheduleNextHourlyLightShow()
        registerHourlyClockReceiver()
        resetInternetMeterWindow()
        internetMeterHandler.post(internetMeterTask)
        registerSmsConsentReceiver()
        val incomingWebUrl = extractIncomingWebUrl(intent)
        newTab(incomingWebUrl ?: "https://chatgpt.com/")
        seedLearningItems()
        showLearningItem(0)
        newsHandler.post(newsRefreshTask)
        newsHandler.postDelayed(learningCycleTask, 12000L)
        updateProjectReport("مرورگر آماده است؛ گزارش اجرای GitHub در انتظار دریافت")
        githubHandler.post(githubPollTask)
    }

    private fun extractIncomingWebUrl(sourceIntent: Intent?): String? {
        val uri = sourceIntent?.data ?: return null
        val scheme = uri.scheme?.lowercase(java.util.Locale.ROOT)
        if (scheme != "http" && scheme != "https") return null
        return uri.toString().takeIf { it.isNotBlank() && it.length <= 8192 }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val incomingUrl = extractIncomingWebUrl(intent) ?: return
        if (!::host.isInitialized) return
        runOnUiThread {
            newTab(incomingUrl)
            updateProjectReport("پیوند دریافتی از برنامه دیگر باز شد")
        }
    }

    private fun updatePageLoadingProgress(value: Int) {
        if (!::progress.isInitialized || !::progressTrack.isInitialized || !::progressPlane.isInitialized) return
        val p = value.coerceIn(0, 100)
        progress.progress = p
        progress.visibility = if (p in 1..99) View.VISIBLE else if (p == 100) View.GONE else progress.visibility
        progressPlane.visibility = if (p in 1..99) View.VISIBLE else View.GONE
        progressTrack.post {
            val available = (progressTrack.width - dp(8)).coerceAtLeast(0)
            progressPlane.translationX = available * (p / 100f)
            progressPlane.translationY = 0f
        }
    }

    private fun newTab(url: String) {
        val web = WebView(this)
        web.settings.textZoom = prefs.getInt("text_size_percent", 100).coerceIn(10, 100)
        web.settings.javaScriptEnabled = true
        web.settings.domStorageEnabled = true
        web.settings.loadsImagesAutomatically = true; web.settings.builtInZoomControls = true; web.settings.displayZoomControls = false
        web.settings.databaseEnabled = true
        web.settings.javaScriptCanOpenWindowsAutomatically = true
        web.settings.setSupportMultipleWindows(false)
        web.settings.mediaPlaybackRequiresUserGesture = false
        web.settings.cacheMode = WebSettings.LOAD_DEFAULT
        web.settings.loadsImagesAutomatically = !lowPowerImagesDisabled() && !internetSavingEnabled()
        web.settings.blockNetworkImage = lowPowerImagesDisabled() || internetSavingEnabled()
        web.settings.cacheMode = if (internetSavingEnabled()) WebSettings.LOAD_CACHE_ELSE_NETWORK else WebSettings.LOAD_DEFAULT
        web.settings.mediaPlaybackRequiresUserGesture = internetSavingEnabled()
        web.settings.setSupportZoom(true)
        web.settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        applyDesktopRendering(web, url)
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)
        web.addJavascriptInterface(BlobDownloadBridge(), "InWorkingDownloadBridge")
        web.addJavascriptInterface(OtpConsentBridge(web), "InWorkingOtpBridge")
        web.addJavascriptInterface(NumberTextBridge(), "InWorkingNumberTextBridge")
        web.setOnScrollChangeListener { _, _, _, _, _ ->
            if (isActive(web)) updateScrollButtonState(web)
        }
        web.webViewClient = object : WebViewClient() {
            override fun onPageStarted(v: WebView?, u: String?, icon: android.graphics.Bitmap?) { if (isActive(web)) { updateProjectReport("در حال بارگذاری صفحه"); progress.visibility=View.VISIBLE; updatePageLoadingProgress(0);  u?.takeIf { it != "about:blank" }?.let { address.setText(it) } } }
            override fun onReceivedError(v: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                super.onReceivedError(v, request, error)
                if (request?.isForMainFrame == true && isActive(web)) {
                    updateProjectReport("خطای بارگذاری مرورگر: ${error?.description ?: "ارتباط شبکه ناموفق"}")
                }
            }
            override fun onReceivedHttpError(v: WebView?, request: WebResourceRequest?, response: WebResourceResponse?) {
                super.onReceivedHttpError(v, request, response)
                if (request?.isForMainFrame == true && isActive(web)) {
                    updateProjectReport("خطای HTTP صفحه: کد ${response?.statusCode ?: "نامشخص"}")
                }
            }
            override fun onPageFinished(v: WebView?, u: String?) {
                installBlobDownloadSupport(web)
                installScrollSupport(web)
                installOtpDetection(web)
                installNumberTextInputTracking(web)
                applyWebFont(web)
                if (isActive(web)) { updateProjectReport("بارگذاری صفحه کامل شد"); updatePageLoadingProgress(100); progress.postDelayed({ if(progress.progress==100) progress.visibility=View.GONE; progressPlane.visibility=View.GONE },250); u?.takeIf { it != "about:blank" }?.let { address.setText(it); prefs.edit().putString("last",it).apply(); recordHistory(it) }; updateTitle() }
            }
            override fun shouldInterceptRequest(v: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                val uri = request?.url
                if (uri?.host == "inworking-assets.local" && uri.path?.startsWith("/") == true) {
                    val fontName = uri.lastPathSegment ?: return null
                    val allowedFonts = setOf("Persian.ttf", "Thai.ttf", "Hindi.ttf", "Chinese.ttf", "French.ttf", "American.ttf", "Korean.ttf")
                    if (fontName in allowedFonts) {
                        return try {
                            val headers = mapOf("Access-Control-Allow-Origin" to "*", "Cache-Control" to "public, max-age=31536000")
                            WebResourceResponse("font/ttf", "binary", 200, "OK", headers, assets.open(fontName))
                        } catch (_: Exception) { null }
                    }
                }
                return super.shouldInterceptRequest(v, request)
            }
            override fun shouldOverrideUrlLoading(v: WebView?, r: WebResourceRequest?): Boolean {
                val uri = r?.url ?: return false

                // HTTP/HTTPS navigation must remain under WebView control.
                // Do not guess that a main-frame GET/redirect is a file download:
                // OAuth callbacks and ordinary page navigation are also main-frame GET requests.
                // Real downloads are handled by setDownloadListener when WebView identifies
                // an attachment response, while blob/data downloads keep their existing path.
                if (uri.scheme.equals("http", ignoreCase = true) ||
                    uri.scheme.equals("https", ignoreCase = true)) {
                    return false
                }

                // Keep the existing explicit handling for non-web schemes (tel/mailto/intent/etc.).
                return handleExternalUri(uri)
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(v: WebView?, p: Int) { if(isActive(web)) { updatePageLoadingProgress(p) } }
            override fun onReceivedTitle(v: WebView?, title: String?) { tabs.firstOrNull{it.web===web}?.title=title ?: "تب جدید"; if(isActive(web)) updateTitle() }
            override fun onShowFileChooser(v: WebView?, cb: ValueCallback<Array<Uri>>?, params: FileChooserParams?): Boolean {
                fileCallback?.onReceiveValue(null)
                fileCallback = cb
                if (cb == null) return false
                return try {
                    // Use Android's document picker directly rather than a site-created
                    // chooser intent, which varies across WebView and Android versions.
                    val accepted = params?.acceptTypes.orEmpty()
                        .flatMap { it.split(",") }
                        .map { it.trim().lowercase(java.util.Locale.ROOT) }
                        .filter { it.isNotBlank() }
                        .mapNotNull { item ->
                            when {
                                item.contains("/") -> item
                                item.startsWith(".") -> android.webkit.MimeTypeMap.getSingleton()
                                    .getMimeTypeFromExtension(item.removePrefix("."))
                                else -> null
                            }
                        }.distinct()
                    val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = if (accepted.size == 1) accepted[0] else "*/*"
                        if (accepted.size > 1) putExtra(Intent.EXTRA_MIME_TYPES, accepted.toTypedArray())
                        putExtra(Intent.EXTRA_ALLOW_MULTIPLE, params?.mode == FileChooserParams.MODE_OPEN_MULTIPLE)
                        putExtra(Intent.EXTRA_TITLE, "Select file to upload")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    startActivityForResult(pick, fileRequest)
                    true
                } catch (e: Exception) {
                    fileCallback?.onReceiveValue(null)
                    fileCallback = null
                    toast("باز کردن حافظه دستگاه برای انتخاب فایل ناموفق بود: ${e.message ?: "خطای Android"}")
                    true
                }
            }
            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request == null) return
                runOnUiThread {
                    val requested = request.resources ?: emptyArray()
                    val androidPermissions = mutableListOf<String>()
                    if (requested.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE)) androidPermissions.add(android.Manifest.permission.CAMERA)
                    if (requested.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE)) androidPermissions.add(android.Manifest.permission.RECORD_AUDIO)
                    if (androidPermissions.isEmpty()) { request.deny(); return@runOnUiThread }
                    val missing = androidPermissions.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
                    if (missing.isEmpty()) request.grant(requested)
                    else {
                        pendingWebPermission = request
                        requestPermissions(missing.toTypedArray(), webMediaPermissionRequest)
                    }
                }
            }
            override fun onPermissionRequestCanceled(request: PermissionRequest?) {
                if (pendingWebPermission === request) pendingWebPermission = null
            }
        }
        web.setDownloadListener { u, agent, disposition, mime, _ ->
            if (isAuthenticationUrl(u)) {
                // Authentication responses are not user downloads. Keep the sign-in page active.
                updateProjectReport("Google / account authentication: download dialog suppressed")
            } else if (u.startsWith("blob:") || u.startsWith("data:")) {
                web.evaluateJavascript("window.SBBDownloadFromUrl && window.SBBDownloadFromUrl(${org.json.JSONObject.quote(u)}, ${org.json.JSONObject.quote(URLUtil.guessFileName(u, disposition, mime))}, ${org.json.JSONObject.quote(mime ?: "application/octet-stream")})", null)
            } else showDownloadDialog(u, agent, disposition, mime, web)
        }
        tabs.add(Tab(web)); active=tabs.lastIndex
        host.addView(web,FrameLayout.LayoutParams(-1,-1))
        if (lowPowerEnabled() && prefs.getBoolean("low_power_pause_tabs", true)) tabs.forEachIndexed { index, tab -> if (index != active) tab.web.onPause() }
        if (url == "about:blank") {
            address.setText("")
            address.hint = "example"
        } else {
            address.setText(url)
        }
        web.loadUrl(url)
        updateTitle()
        refreshTabsStrip()
    }
    private fun mobileChromeUserAgent(): String {
        val base = WebSettings.getDefaultUserAgent(this)
        return if (base.contains("Chrome/", true)) base else base + " Chrome/131.0.0.0 Mobile Safari/537.36"
    }

    private fun userAgentForUrl(url: String): String {
        val hostName = Uri.parse(url).host?.lowercase().orEmpty()
        return if (hostName == "whatsapp.com" || hostName.endsWith(".whatsapp.com")) desktopUserAgent
        else if (prefs.getBoolean("desktop_mode", false)) desktopUserAgent else mobileChromeUserAgent()
    }

    /**
     * Applies the complete desktop-site rendering mode, not just a desktop User-Agent.
     * Wide viewport is required so responsive websites choose their desktop layout.
     */
    private fun applyDesktopRendering(web: WebView, url: String) {
        val settings = web.settings
        val hostName = Uri.parse(url).host?.lowercase().orEmpty()
        val isDesktopMode = prefs.getBoolean("desktop_mode", false) ||
            hostName == "whatsapp.com" || hostName.endsWith(".whatsapp.com")

        if (isDesktopMode) {
            // Windows Chrome identity and desktop-width page rendering.
            settings.userAgentString = desktopUserAgent
            settings.useWideViewPort = true
            settings.loadWithOverviewMode = true
            settings.layoutAlgorithm = WebSettings.LayoutAlgorithm.NORMAL
        } else {
            // Restore the browser's normal Android mobile identity and layout.
            settings.userAgentString = mobileChromeUserAgent()
            settings.useWideViewPort = false
            settings.loadWithOverviewMode = false
        }

        // Keep pinch zoom available in both modes; hide Android's floating controls.
        // This preserves InWorking's existing touch-zoom behavior on mobile.
        settings.setSupportZoom(true)
        settings.builtInZoomControls = true
        settings.displayZoomControls = false

        // JavaScript/DOM storage are enabled by the WebView initialization code.
        // File/content access remain governed by the existing safer WebView policy.
        settings.textZoom = prefs.getInt("text_size_percent", 100).coerceIn(10, 100)
    }

    private fun handleExternalUri(uri: Uri): Boolean {
        val scheme = uri.scheme?.lowercase() ?: return true
        val intent = when (scheme) {
            "tel" -> Intent(Intent.ACTION_DIAL, uri)
            "sms", "smsto", "mms", "mmsto" -> Intent(Intent.ACTION_SENDTO, uri)
            "mailto" -> Intent(Intent.ACTION_SENDTO, uri)
            "intent" -> try { Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME) } catch (_: Exception) { null }
            else -> Intent(Intent.ACTION_VIEW, uri)
        } ?: return true
        return try {
            startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            val fallback = try { Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME).getStringExtra("browser_fallback_url") } catch (_: Exception) { null }
            if (!fallback.isNullOrBlank() && (fallback.startsWith("https://") || fallback.startsWith("http://"))) {
                current()?.loadUrl(fallback)
            } else toast("برنامه‌ای برای این پیوند در دستگاه پیدا نشد")
            true
        } catch (_: Exception) {
            toast("بازکردن پیوند خارجی ممکن نشد")
            true
        }
    }

    private fun openBlankTab() {
        newTab("about:blank")
        toast("تب خالی جدید باز شد")
    }

    private inner class OtpConsentBridge(private val sourceWeb: WebView) {
        @JavascriptInterface
        fun requestSmsConsent() {
            runOnUiThread {
                val pageUri = Uri.parse(sourceWeb.url ?: "")
                val hostName = pageUri.host ?: return@runOnUiThread
                if (pageUri.scheme != "https") return@runOnUiThread
                if (pendingOtpHost == hostName) return@runOnUiThread
                pendingOtpHost = hostName
                try {
                    SmsRetriever.getClient(this@MainActivity).startSmsUserConsent(null)
                        .addOnFailureListener {
                            pendingOtpHost = null
                            runOnUiThread { toast("دریافت خودکار کد در این دستگاه در دسترس نیست؛ کد را دستی وارد کنید") }
                        }
                } catch (_: Exception) {
                    toast("سرویس دریافت کد پیامکی در دستگاه فعال نیست")
                }
            }
        }
    }

    private fun installOtpDetection(web: WebView) {
        val script = """(function(){
            if(window.__inworkingOtpWatcher)return;window.__inworkingOtpWatcher=true;
            if(location.protocol!=='https:')return;
            document.addEventListener('focusin',function(e){
                var x=e.target;if(!x||!(/^(INPUT|TEXTAREA)$/i.test(x.tagName)))return;
                var hint=((x.autocomplete||'')+' '+(x.name||'')+' '+(x.id||'')+' '+(x.placeholder||'')+' '+(x.getAttribute('aria-label')||'')).toLowerCase();
                if(x.autocomplete==='one-time-code'||/(otp|code|verify|verification|رمز|کد|تایید|تأیید)/i.test(hint)){
                    try{window.InWorkingOtpBridge.requestSmsConsent()}catch(_){}
                }
            },true);
        })();"""
        web.evaluateJavascript(script, null)
    }

    private fun registerSmsConsentReceiver() {
        if (smsReceiverRegistered) return
        val filter = IntentFilter(SmsRetriever.SMS_RETRIEVED_ACTION)
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                registerReceiver(smsConsentReceiver, filter, SmsRetriever.SEND_PERMISSION, null, Context.RECEIVER_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(smsConsentReceiver, filter, SmsRetriever.SEND_PERMISSION, null)
            }
            smsReceiverRegistered = true
        } catch (_: Exception) {
            smsReceiverRegistered = false
        }
    }

    private val smsConsentReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != SmsRetriever.SMS_RETRIEVED_ACTION) return
            @Suppress("DEPRECATION")
            val status = intent.getParcelableExtra<Status>(SmsRetriever.EXTRA_STATUS)
            if (status?.statusCode == CommonStatusCodes.SUCCESS) {
                @Suppress("DEPRECATION")
                val consentIntent = intent.getParcelableExtra<Intent>(SmsRetriever.EXTRA_CONSENT_INTENT)
                if (consentIntent != null) {
                    try { startActivityForResult(consentIntent, smsConsentRequest) }
                    catch (_: Exception) { pendingOtpHost = null; toast("پنجره تأیید پیامک باز نشد") }
                }
            } else {
                pendingOtpHost = null
            }
        }
    }

    private fun acceptSmsCode(message: String?) {
        val hostName = pendingOtpHost
        pendingOtpHost = null
        if (message.isNullOrBlank() || hostName.isNullOrBlank()) return
        val currentWeb = current() ?: return
        if (Uri.parse(currentWeb.url ?: "").host != hostName) return
        val normalized = message
            .replace('۰','0').replace('۱','1').replace('۲','2').replace('۳','3').replace('۴','4')
            .replace('۵','5').replace('۶','6').replace('۷','7').replace('۸','8').replace('۹','9')
            .replace('٠','0').replace('١','1').replace('٢','2').replace('٣','3').replace('٤','4')
            .replace('٥','5').replace('٦','6').replace('٧','7').replace('٨','8').replace('٩','9')
        val code = Regex("(?<!\\\\d)\\\\d{4,8}(?!\\\\d)").findAll(normalized).lastOrNull()?.value ?: return
        val js = """(function(){var code=${org.json.JSONObject.quote(code)};var a=document.activeElement;
            var fields=[...document.querySelectorAll('input:not([type=hidden]),input[autocomplete="one-time-code"]')].filter(x=>x.offsetParent!==null);
            if(a&&a.tagName==='INPUT'&&a.maxLength===1&&fields.length>1){var group=fields.filter(x=>x.maxLength===1);if(group.length>=code.length){group.slice(0,code.length).forEach((x,i)=>{var setter=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set;setter.call(x,code[i]);x.dispatchEvent(new Event('input',{bubbles:true}));x.dispatchEvent(new Event('change',{bubbles:true}))});return}}
            var target=(a&&/^(INPUT|TEXTAREA)$/.test(a.tagName))?a:fields.find(x=>x.autocomplete==='one-time-code'||/(otp|code|verify|رمز|کد)/i.test((x.name||'')+' '+(x.id||'')+' '+(x.placeholder||'')));
            if(target){var setter=Object.getOwnPropertyDescriptor(HTMLInputElement.prototype,'value').set;setter.call(target,code);target.dispatchEvent(new Event('input',{bubbles:true}));target.dispatchEvent(new Event('change',{bubbles:true}))}
        })()"""
        currentWeb.evaluateJavascript(js, null)
        toast("کد پیامکی در کادر ورود قرار گرفت")
    }

    private fun installBlobDownloadSupport(web: WebView) {
        val script = """(function(){if(window.__inworkingDlInstalled)return;window.__inworkingDlInstalled=true;
            var queue=[],busy=false;
            function runNext(){if(busy||!queue.length)return;busy=true;var task=queue.shift();
              fetch(task.url).then(function(r){if(!r.ok)throw new Error('HTTP '+r.status);return r.blob();}).then(function(blob){
                var b=window.InWorkingDownloadBridge;if(!b)throw new Error('Download bridge unavailable');
                b.beginDownload(task.name||'download',task.mime||blob.type||'application/octet-stream');var size=49152,off=0;
                function next(){if(off>=blob.size){b.finishDownload();busy=false;runNext();return;}var reader=new FileReader(),part=blob.slice(off,Math.min(off+size,blob.size));
                  reader.onload=function(){try{var bytes=new Uint8Array(reader.result),str='';for(var i=0;i<bytes.length;i++)str+=String.fromCharCode(bytes[i]);b.appendDownloadChunk(btoa(str));off+=bytes.length;next();}catch(e){b.failDownload(String(e));busy=false;runNext();}};
                  reader.onerror=function(){b.failDownload('FileReader error');busy=false;runNext();};reader.readAsArrayBuffer(part);}
                next();
              }).catch(function(e){try{window.InWorkingDownloadBridge.failDownload(String(e));}catch(_){}busy=false;runNext();});
            }
            window.SBBDownloadFromUrl=function(url,name,mime){queue.push({url:url,name:name,mime:mime});runNext();};
            document.addEventListener('click',function(ev){var a=ev.target;while(a&&a.tagName!=='A')a=a.parentElement;if(!a)return;var href=a.href||'',dl=a.getAttribute('download');if((href.indexOf('blob:')===0||href.indexOf('data:')===0)&&(dl!==null||href.indexOf('blob:')===0)){ev.preventDefault();ev.stopImmediatePropagation();window.SBBDownloadFromUrl(href,dl||'download',a.type||'application/octet-stream');}},true);
        })();"""
        web.evaluateJavascript(script, null)
    }

    inner class BlobDownloadBridge {
        private var output: FileOutputStream? = null
        private var tempFile: File? = null
        private var fileName: String = "download"
        private var mimeType: String = "application/octet-stream"
        private var indicatorStarted = false

        @Synchronized @JavascriptInterface
        fun beginDownload(name: String?, mime: String?) {
            try {
                output?.close()
                fileName = addDownloadTimestamp(cleanDownloadName(name ?: "download").ifBlank { "download" })
                mimeType = mime?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
                tempFile = File(cacheDir, "inworking_blob_${System.currentTimeMillis()}.part")
                output = FileOutputStream(tempFile!!, false)
                if (!indicatorStarted) { indicatorStarted = true; beginBlobDownloadIndicator() }
            } catch (e: Exception) { failDownload(e.message ?: "Cannot create temporary file") }
        }

        @Synchronized @JavascriptInterface
        fun appendDownloadChunk(base64: String?) {
            try {
                val bytes = Base64.decode(base64 ?: return, Base64.DEFAULT)
                output?.write(bytes) ?: throw IllegalStateException("Download was not initialized")
            } catch (e: Exception) { failDownload(e.message ?: "Cannot write download chunk") }
        }

        @Synchronized @JavascriptInterface
        fun finishDownload() {
            try {
                output?.flush(); output?.close(); output = null
                val file = tempFile ?: throw IllegalStateException("No downloaded file")
                val completedName = fileName
                val completedMime = mimeType
                tempFile = null
                if (indicatorStarted) { indicatorStarted = false; finishBlobDownloadIndicator(true) }
                runOnUiThread { publishBlobDownload(file, completedName, completedMime) }
            } catch (e: Exception) { failDownload(e.message ?: "Download could not finish") }
        }

        @Synchronized @JavascriptInterface
        fun failDownload(reason: String?) {
            try { output?.close() } catch (_: Exception) {}
            output = null
            tempFile?.delete(); tempFile = null
            if (indicatorStarted) { indicatorStarted = false; finishBlobDownloadIndicator(false) }
            runOnUiThread { toast("دانلود فایل صفحه ناموفق بود: ${reason ?: "خطا"}") }
        }
    }

    private fun publishBlobDownload(file: File, name: String, mime: String) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("ساخت فایل در پوشه Downloads ناموفق بود")
                contentResolver.openOutputStream(uri)?.use { out -> file.inputStream().use { it.copyTo(out) } }
                    ?: throw IllegalStateException("مسیر ذخیره باز نشد")
                values.clear(); values.put(MediaStore.Downloads.IS_PENDING, 0)
                contentResolver.update(uri, values, null, null)
                file.delete(); toast("دانلود کامل شد: $name")
            } else {
                pendingBlobFile = file
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = mime; putExtra(Intent.EXTRA_TITLE, name)
                }
                startActivityForResult(intent, blobSaveAsRequest)
            }
        } catch (e: Exception) { file.delete(); toast("ذخیره فایل ناموفق بود: ${e.message ?: "خطا"}") }
    }

    private fun copyBlobToUri(file: File, uri: Uri) {
        try {
            contentResolver.openOutputStream(uri, "w")?.use { out -> file.inputStream().use { it.copyTo(out) } }
                ?: throw IllegalStateException("مسیر ذخیره باز نشد")
            toast("دانلود کامل شد")
        } catch (e: Exception) { toast("ذخیره فایل ناموفق بود: ${e.message}") }
        finally { file.delete() }
    }

    private fun isActive(web:WebView)=tabs.getOrNull(active)?.web===web
    private fun lowPowerEnabled() = prefs.getBoolean("low_power", false)
    private fun lowPowerImagesDisabled() = lowPowerEnabled() && prefs.getBoolean("low_power_no_images", false)
    private fun internetSavingEnabled() = prefs.getBoolean("decrease_internet", false)
    private fun githubPollIntervalMs() = if (internetSavingEnabled()) 5 * 60 * 1000L else 60_000L
    private fun newsRefreshIntervalMs() = if (internetSavingEnabled()) 2 * 60 * 60 * 1000L else 30 * 60 * 1000L
    private fun applyLowPowerSettings() {
        tabs.forEachIndexed { index, tab ->
            tab.web.settings.loadsImagesAutomatically = !lowPowerImagesDisabled() && !internetSavingEnabled()
            tab.web.settings.blockNetworkImage = lowPowerImagesDisabled() || internetSavingEnabled()
            tab.web.settings.cacheMode = if (internetSavingEnabled()) WebSettings.LOAD_CACHE_ELSE_NETWORK else WebSettings.LOAD_DEFAULT
            tab.web.settings.mediaPlaybackRequiresUserGesture = internetSavingEnabled()
            if (appInBackground) tab.web.onPause()
            else if (index == active) tab.web.onResume()
            else if (lowPowerEnabled() && prefs.getBoolean("low_power_pause_tabs", true)) tab.web.onPause()
            else tab.web.onResume()
        }
    }
    private fun toggleLowPower() {
        prefs.edit().putBoolean("low_power", !lowPowerEnabled()).apply()
        applyLowPowerSettings()
        toast(if (lowPowerEnabled()) "حالت کم‌مصرف روشن شد" else "حالت عادی روشن شد")
    }
    private fun lowPowerSetup() {
        val checks = arrayOf("فعال‌سازی حالت کم‌مصرف", "جلوگیری از بارگذاری خودکار تصاویر در حالت کم‌مصرف", "مکث تب‌های غیرفعال")
        val values = booleanArrayOf(lowPowerEnabled(), prefs.getBoolean("low_power_no_images", false), prefs.getBoolean("low_power_pause_tabs", true))
        AlertDialog.Builder(this).setTitle("Low Power Mode")
            .setMultiChoiceItems(checks, values) { _, which, checked -> values[which] = checked }
            .setPositiveButton("ذخیره") { _, _ ->
                prefs.edit().putBoolean("low_power", values[0]).putBoolean("low_power_no_images", values[1]).putBoolean("low_power_pause_tabs", values[2]).apply()
                applyLowPowerSettings()
                toast("تنظیمات کم‌مصرف ذخیره شد")
            }.setNegativeButton("لغو", null).show()
    }
    private fun decreaseInternetSetup() {
        val meter = TextView(this).apply {
            text = internetMeterReport()
            textSize = 12f
            setTextColor(Color.rgb(25, 75, 55))
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setBackgroundColor(Color.rgb(232, 245, 236))
        }
        internetMeterText = meter
        val check = CheckBox(this).apply {
            text = "Decrease Internet"
            textSize = 17f
            isChecked = internetSavingEnabled()
            setPadding(dp(8), dp(12), dp(8), dp(12))
        }
        val note = TextView(this).apply {
            text = "با فعال‌سازی، تصاویر خودکار بارگیری نمی‌شوند، صفحات تا حد امکان از حافظهٔ نهان استفاده می‌کنند، پخش خودکار رسانه محدود می‌شود و فاصلهٔ بررسی خودکار اخبار و GitHub بیشتر می‌شود. برای دیدن تصاویر یا تازه‌ترین نسخهٔ صفحه، این گزینه را موقتاً خاموش کنید. پخش زنده و ضبط تلویزیون/رادیو همچنان به‌اندازهٔ جریان دریافتی اینترنت مصرف می‌کند."
            textSize = 13f
            setTextColor(Color.DKGRAY)
            setPadding(dp(8), dp(4), dp(8), dp(8))
        }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(4), dp(12), dp(4)); addView(check); addView(note); addView(meter, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(6) }) }
        AlertDialog.Builder(this).setTitle("Decrease Internet")
            .setView(box)
            .setPositiveButton("ذخیره") { _, _ ->
                prefs.edit().putBoolean("decrease_internet", check.isChecked).apply()
                resetInternetMeterWindow()
                applyLowPowerSettings()
                githubHandler.removeCallbacks(githubPollTask)
                newsHandler.removeCallbacks(newsRefreshTask)
                githubHandler.postDelayed(githubPollTask, githubPollIntervalMs())
                newsHandler.postDelayed(newsRefreshTask, newsRefreshIntervalMs())
                toast(if (internetSavingEnabled()) "کاهش مصرف اینترنت فعال شد" else "کاهش مصرف اینترنت غیرفعال شد")
                updateProjectReport(if (internetSavingEnabled()) "Decrease Internet: فعال؛ بارگذاری تصاویر و بررسی‌های خودکار محدود شد" else "Decrease Internet: غیرفعال؛ تنظیمات عادی بازگشت")
            }.setNegativeButton("لغو", null).show().setOnDismissListener { internetMeterText = null }
    }

    private fun uidNetworkBytes(): Long {
        val rx = TrafficStats.getUidRxBytes(android.os.Process.myUid())
        val tx = TrafficStats.getUidTxBytes(android.os.Process.myUid())
        if (rx < 0L || tx < 0L) return -1L
        return rx + tx
    }

    private fun resetInternetMeterWindow() {
        internetMeterWindowStart = SystemClock.elapsedRealtime()
        internetMeterWindowBytes = uidNetworkBytes().coerceAtLeast(0L)
        internetMeterWindowMode = internetSavingEnabled()
    }

    private fun formatDataSize(bytes: Long): String {
        val value = bytes.coerceAtLeast(0L).toDouble()
        return when {
            value >= 1024.0 * 1024.0 -> String.format(java.util.Locale.US, "%.2f MB", value / (1024.0 * 1024.0))
            value >= 1024.0 -> String.format(java.util.Locale.US, "%.1f KB", value / 1024.0)
            else -> "${value.toLong()} B"
        }
    }

    private fun internetMeterReport(): String {
        val baseline = prefs.getLong("internet_normal_bytes_per_minute", 0L)
        val current = uidNetworkBytes()
        if (current < 0L) return "آمار ترافیک شبکه در این دستگاه در دسترس نیست."
        val elapsed = (SystemClock.elapsedRealtime() - internetMeterWindowStart).coerceAtLeast(1L)
        val used = (current - internetMeterWindowBytes).coerceAtLeast(0L)
        val expected = if (baseline > 0L) baseline * elapsed / 60_000L else 0L
        val saving = if (internetMeterWindowMode && baseline > 0L) (expected - used).coerceAtLeast(0L) else 0L
        val prefix = if (internetMeterWindowMode) "حالت کاهش اینترنت روشن" else "برای ساخت خط مبنا، حالت عادی روشن است"
        val estimate = when {
            !internetMeterWindowMode -> "صرفه‌جویی تخمینی: پس از ثبت مصرف عادی قابل محاسبه است."
            baseline <= 0L -> "صرفه‌جویی تخمینی: در حال جمع‌آوری خط مبنا؛ ابتدا یک دقیقه مصرف عادی لازم است."
            else -> "کاهش تخمینی نسبت به مصرف عادی: ${formatDataSize(saving)} در دقیقه جاری (مقایسه با میانگین مصرف عادی)."
        }
        return "$prefix\nمصرف واقعی در دقیقه جاری: ${formatDataSize(used)}\n$estimate"
    }

    private fun updateInternetMeter() {
        val current = uidNetworkBytes()
        if (current >= 0L) {
            val now = SystemClock.elapsedRealtime()
            val mode = internetSavingEnabled()
            if (mode != internetMeterWindowMode) resetInternetMeterWindow()
            val elapsed = now - internetMeterWindowStart
            if (elapsed >= 60_000L) {
                val used = (current - internetMeterWindowBytes).coerceAtLeast(0L)
                if (!internetMeterWindowMode && used > 0L) {
                    val old = prefs.getLong("internet_normal_bytes_per_minute", 0L)
                    val average = if (old <= 0L) used else (old * 4L + used) / 5L
                    prefs.edit().putLong("internet_normal_bytes_per_minute", average).apply()
                }
                resetInternetMeterWindow()
            }
        }
        internetMeterText?.let { if (it.isShown) it.text = internetMeterReport() }
    }

    private fun toggleNewsTicker() {
        newsRunning = !newsRunning
        listOf(newsTopText, newsMiddleText, newsBottomText, newsEastAsiaText).forEach { it.isSelected = newsRunning }
        if (::mediaTickerText.isInitialized) mediaTickerText.isSelected = newsRunning
        newsPlayButton.text = if (newsRunning) "توقف" else "پخش"
        toast(if (newsRunning) "نمایش نوارهای خبری اجرا شد" else "نمایش نوارهای خبری متوقف شد")
    }

    private fun moveNewsFocus(direction: Int) {
        if (homeNewsRows.size != 4) return
        activeNewsRowIndex = (activeNewsRowIndex + direction + 4) % 4
        homeNewsRows.forEachIndexed { index, row ->
            val label = row.getChildAt(0) as? TextView ?: return@forEachIndexed
            label.setBackgroundColor(if (index == activeNewsRowIndex) Color.rgb(255, 224, 150) else Color.rgb(225, 238, 248))
            label.setTextColor(if (index == activeNewsRowIndex) Color.rgb(90, 55, 10) else Color.rgb(28, 76, 105))
        }
        val names = listOf("هواشناسی، زلزله و بازار", "سیاست و اخبار جهان", "سلامت، علم و فرهنگ", "چین، ژاپن و شرق آسیا")
        toast("نوار انتخاب‌شده: ${names[activeNewsRowIndex]}")
    }

    private fun showLearningItem(step: Int) {
        if (learningItems.isEmpty()) seedLearningItems()
        learningIndex = (learningIndex + step + learningItems.size) % learningItems.size
        learningTickerText.text = learningItems[learningIndex]
        learningTickerText.isSelected = learningRunning
    }

    private fun seedLearningItems() {
        if (learningItems.isNotEmpty()) return
        learningItems.addAll(listOf(
            "تقویم امروز: تاریخ روز و مناسبت‌های تأییدشده",
            "رانندگی: تابلوهای هشداردهنده؛ برای دیدن نمونه‌ها روی نوار آموزش بزنید.",
            "رانندگی: تابلوهای انتظامی و اخباری؛ نمونه‌ها و مفهوم هر علامت در کارت آموزشی.",
            "رانندگی: حق تقدم در تقاطع، میدان، گذرگاه عابر و راه باریک.",
            "رانندگی: فاصله طولی، سرعت مطمئنه، ترمز ایمن و رانندگی در باران و مه.",
            "ژاپنی: سلام こんにちは • متشکرم ありがとう • لطفاً ください",
            "ژاپنی: صبح بخیر おはようございます • شب بخیر おやすみなさい • ببخشید すみません",
            "فرانسوی: سلام Bonjour • متشکرم Merci • لطفاً S’il vous plaît",
            "فرانسوی: خداحافظ Au revoir • بله Oui • نه Non",
            "آلمانی: سلام Hallo • صبح بخیر Guten Morgen • متشکرم Danke",
            "آلمانی: لطفاً Bitte • خداحافظ Auf Wiedersehen • بله Ja",
            "کره‌ای: سلام 안녕하세요 • متشکرم 감사합니다 • بله 네",
            "کره‌ای: نه 아니요 • ببخشید 죄송합니다 • لطفاً 주세요",
            "انگلیسی: سلام Hello • متشکرم Thank you • لطفاً Please",
            "انگلیسی: صبح بخیر Good morning • خداحافظ Goodbye • ببخشید Excuse me",
            "بازار ایران: تیترهای اقتصادی خبر هستند و به‌جای قیمت قطعی یا مظنه لحظه‌ای نمایش داده نمی‌شوند."
        ))
        val cal = java.util.Calendar.getInstance()
        val fmt = java.text.SimpleDateFormat("EEEE yyyy/MM/dd", java.util.Locale("fa"))
        learningItems.add(0, "تقویم امروز: ${fmt.format(cal.time)}")
    }

    private fun showLearningDetails() {
        val currentLesson = learningItems.getOrNull(learningIndex).orEmpty()
        val driving = currentLesson.startsWith("رانندگی")
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        fun card(title: String, body: String, color: Int, large: Boolean = false) {
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(9), dp(12), dp(9))
                setBackgroundColor(color)
            }
            box.addView(TextView(this).apply {
                text = title
                textSize = if (large) 25f else 16f
                gravity = Gravity.CENTER
                setTextColor(Color.BLACK)
            })
            box.addView(TextView(this).apply {
                text = body
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(Color.rgb(35, 35, 35))
                setPadding(0, dp(5), 0, 0)
            })
            content.addView(box, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        }
        if (driving) {
            card("⚠", "تابلوی هشدار: خطر یا وضعیت غیرعادی در مسیر؛ سرعت را کم کنید و آماده واکنش باشید.", Color.rgb(255, 236, 190), true)
            card("⛔", "ورود ممنوع: ورود وسایل نقلیه از این مسیر مجاز نیست.", Color.rgb(255, 215, 215), true)
            card("🛑", "ایست: توقف کامل، بررسی مسیر و سپس حرکت در صورت ایمن بودن.", Color.rgb(255, 225, 225), true)
            card("🔵", "تابلوی دستوری: انجام دستور درج‌شده مانند حرکت اجباری در جهت مشخص.", Color.rgb(215, 235, 255), true)
            card("🚸", "عبور دانش‌آموزان: احتمال عبور کودکان؛ با سرعت کم و احتیاط حرکت کنید.", Color.rgb(255, 245, 190), true)
            card("حق تقدم", "در میدان، معمولاً وسیله‌ای که داخل میدان در حال حرکت است اولویت دارد؛ همیشه تابلوها، چراغ‌ها و مقررات محل را ملاک قرار دهید.", Color.rgb(225, 242, 225))
        } else {
            fun wordPair(language: String, word: String, meaning: String, color: Int) {
                card("$language  •  $word", meaning, color)
            }
            val pairColors = listOf(
                Color.rgb(232, 222, 255), Color.rgb(220, 238, 255), Color.rgb(255, 232, 210),
                Color.rgb(225, 245, 225), Color.rgb(255, 242, 195), Color.rgb(255, 220, 230)
            )
            val languages = listOf(
                Triple("ژاپنی • 日本語", listOf("こんにちは" to "سلام", "ありがとう" to "متشکرم", "すみません" to "ببخشید", "水" to "آب", "友達" to "دوست"), 0),
                Triple("فرانسوی • Français", listOf("Bonjour" to "سلام", "Merci" to "متشکرم", "S’il vous plaît" to "لطفاً", "Eau" to "آب", "Ami" to "دوست"), 1),
                Triple("آلمانی • Deutsch", listOf("Hallo" to "سلام", "Danke" to "متشکرم", "Bitte" to "لطفاً / خواهش می‌کنم", "Wasser" to "آب", "Freund" to "دوست"), 2),
                Triple("کره‌ای • 한국어", listOf("안녕하세요" to "سلام", "감사합니다" to "متشکرم", "주세요" to "لطفاً بدهید", "물" to "آب", "친구" to "دوست"), 3),
                Triple("انگلیسی • English", listOf("Hello" to "سلام", "Thank you" to "متشکرم", "Please" to "لطفاً", "Water" to "آب", "Friend" to "دوست"), 4)
            )
            languages.forEach { language ->
                content.addView(TextView(this).apply {
                    text = language.first
                    textSize = 17f
                    setTextColor(Color.rgb(25, 55, 85))
                    gravity = Gravity.CENTER
                    setPadding(0, dp(10), 0, dp(5))
                })
                language.second.forEachIndexed { index, pair ->
                    val color = pairColors[(language.third + index) % pairColors.size]
                    wordPair(language.first, pair.first, pair.second, color)
                }
            }
        }
        AlertDialog.Builder(this)
            .setTitle(if (driving) "آموزش علائم و مقررات رانندگی" else "آموزش واژگان زبان‌ها")
            .setView(ScrollView(this).apply { addView(content) })
            .setPositiveButton("بستن", null)
            .show()
    }

    private fun searchAllTickers() {
        val input = EditText(this).apply {
            hint = "عبارت مورد جست‌وجو در همه نوارها"
            setSingleLine(true)
            setText(latestTickerSearchText)
        }
        AlertDialog.Builder(this)
            .setTitle("جست‌وجو در همه نوارهای خبری")
            .setView(input)
            .setPositiveButton("جست‌وجو") { _, _ ->
                val query = input.text.toString().trim()
                latestTickerSearchText = query
                if (query.isBlank()) { toast("عبارت جست‌وجو را وارد کنید"); return@setPositiveButton }
                val all = listOf(newsTopText.text, newsMiddleText.text, newsBottomText.text, newsEastAsiaText.text, mediaTickerText.text, learningTickerText.text)
                    .joinToString(" • ")
                val pos = all.indexOf(query, ignoreCase = true)
                if (pos >= 0) {
                    AlertDialog.Builder(this).setTitle("نتیجه جست‌وجو")
                        .setMessage(all.substring((pos - 90).coerceAtLeast(0), (pos + query.length + 180).coerceAtMost(all.length)))
                        .setPositiveButton("بستن", null).show()
                } else toast("عبارت در محتوای فعلی نوارها پیدا نشد")
            }
            .setNegativeButton("انصراف", null)
            .show()
    }

    private fun refreshNews() {
        if (!::newsTopText.isInitialized) return
        newsExecutor.execute {
            val weather = buildWeatherSummary()
            val quake = buildEarthquakeSummary()
            val feeds = listOf(
                "https://www.irna.ir/rss",
                "https://www.isna.ir/rss",
                "https://www.mehrnews.com/rss",
                "https://www.khabaronline.ir/rss",
                "https://www.hamshahrionline.ir/rss",
                "https://www.entekhab.ir/fa/rss/allnews",
                "https://www.ana.ir/fa/rss/allnews",
                "https://www.khabarfoori.com/fa/rss/allnews",
                "https://www.yjc.ir/fa/rss/allnews",
                "https://www.shahrekhabar.com/rss.jsp?type=1",
                "https://www.shahrekhabar.com/rss.jsp?type=2",
                "https://www.shahrekhabar.com/rss.jsp?type=3",
                "https://www.shahrekhabar.com/rss.jsp?type=4",
                "https://news.google.com/rss/search?q=site%3Afarsnews.ir+OR+site%3Afarsnews.com&hl=fa&gl=IR&ceid=IR:fa",
                "https://news.google.com/rss/search?q=%22%D8%B2%DB%8C%D8%B1%D9%86%D9%88%DB%8C%D8%B3+%D8%B4%D8%A8%DA%A9%D9%87+%D8%AE%D8%A8%D8%B1%22+OR+%22%D8%B4%D8%A8%DA%A9%D9%87+%D8%AE%D8%A8%D8%B1%22&hl=fa&gl=IR&ceid=IR:fa",
                "https://www.tasnimnews.ir/fa/rss/feed/0/0/8/1/TopStories",
                "https://news.google.com/rss/search?q=site%3Ashahrekhabar.com+OR+site%3Ashahrekhabar.ir&hl=fa&gl=IR&ceid=IR:fa",
                "https://news.google.com/rss/search?q=site%3Abbc.com+OR+site%3Abbc.co.uk+world+news&hl=fa&gl=IR&ceid=IR:fa",
                "https://news.google.com/rss/search?q=site%3Aeuronews.com+news&hl=fa&gl=IR&ceid=IR:fa",
                "https://news.google.com/rss/search?q=site%3Adw.com+news&hl=fa&gl=IR&ceid=IR:fa",
                "https://news.google.com/rss/search?q=site%3Afrance24.com+news&hl=fa&gl=IR&ceid=IR:fa",
                "https://news.google.com/rss/search?q=site%3Aapnews.com+world+news&hl=fa&gl=IR&ceid=IR:fa",
                "https://news.google.com/rss/search?q=%DA%86%DB%8C%D9%86+OR+%DA%98%D8%A7%D9%BE%D9%86+OR+%D9%88%DB%8C%D8%AA%D9%86%D8%A7%D9%85&hl=fa&gl=IR&ceid=IR:fa",
                "https://news.google.com/rss/search?q=%D8%B3%D9%87%D8%A7%D9%85+%D8%B9%D8%AF%D8%A7%D9%84%D8%AA&hl=fa&gl=IR&ceid=IR:fa",
                "https://news.google.com/rss/search?q=%D8%A7%D8%AE%D8%A8%D8%A7%D8%B1+%D8%B3%D9%84%D8%A7%D9%85%D8%AA+OR+%D9%BE%D8%B2%D8%B4%DA%A9%DB%8C&hl=fa&gl=IR&ceid=IR:fa",
                "https://news.google.com/rss/search?q=%D8%B9%D9%84%D9%85+OR+%D9%81%D9%86%D8%A7%D9%88%D8%B1%DB%8C+OR+%D9%81%D8%B1%D9%87%D9%86%DA%AF+OR+%D9%87%D9%86%D8%B1&hl=fa&gl=IR&ceid=IR:fa",
                "https://news.google.com/rss/search?q=%D9%82%DB%8C%D9%85%D8%AA+%D8%B7%D9%84%D8%A7+OR+%D8%B3%DA%A9%D9%87+OR+%D8%AF%D9%84%D8%A7%D8%B1+OR+%DB%8C%D9%88%D8%B1%D9%88+OR+%D9%85%D8%B3%DA%A9%D9%86+OR+%D9%82%DB%8C%D9%85%D8%AA+%D8%A8%D8%B1%D9%86%D8%AC+OR+%DA%AF%D9%88%D8%B4%D8%AA&hl=fa&gl=IR&ceid=IR:fa"
            )
            val eastAsiaQuery = "China OR Japan OR South Korea OR North Korea OR Taiwan OR Hong Kong OR Mongolia OR Vietnam OR Thailand OR Singapore OR Indonesia OR Philippines OR Malaysia OR Myanmar OR Cambodia OR Laos"
            val eastAsiaQueryEncoded = java.net.URLEncoder.encode(eastAsiaQuery, "UTF-8")
            val eastAsiaFeeds = listOf(
                "https://news.google.com/rss/search?q=$eastAsiaQueryEncoded&hl=fa&gl=IR&ceid=IR:fa",
                "https://news.google.com/rss/search?q=%DA%86%DB%8C%D9%86+OR+%D8%AA%D8%A7%DB%8C%D9%88%D8%A7%D9%86+OR+%D9%87%D9%86%DA%AF+%DA%A9%D9%86%DA%AF&hl=fa&gl=IR&ceid=IR:fa",
                "https://news.google.com/rss/search?q=%DA%98%D8%A7%D9%BE%D9%86+OR+%DA%A9%D8%B1%D9%87+%D8%AC%D9%86%D9%88%D8%A8%DB%8C+OR+%DA%A9%D8%B1%D9%87+%D8%B4%D9%85%D8%A7%D9%84%DB%8C&hl=fa&gl=IR&ceid=IR:fa",
                "https://news.google.com/rss/search?q=%D9%88%DB%8C%D8%AA%D9%86%D8%A7%D9%85+OR+%D8%AA%D8%A7%DB%8C%D9%84%D9%86%D8%AF+OR+%D9%85%D8%A7%D9%84%D8%B2%DB%8C+OR+%D8%A7%D9%86%D8%AF%D9%88%D9%86%D8%B2%DB%8C&hl=fa&gl=IR&ceid=IR:fa"
            )
            val broadcasterFeeds = listOf(
                "افغانستان اینترنشنال" to "https://news.google.com/rss/search?q=site%3Aafintl.com+OR+site%3Aafintl.com%2Ffa&hl=fa&gl=IR&ceid=IR:fa",
                "ایران اینترنشنال" to "https://news.google.com/rss/search?q=site%3Airanintl.com&hl=fa&gl=IR&ceid=IR:fa",
                "بی‌بی‌سی فارسی" to "https://news.google.com/rss/search?q=site%3Abbc.com%2Fpersian+OR+site%3Abbc.co.uk%2Fpersian&hl=fa&gl=IR&ceid=IR:fa",
                "صدای آمریکا" to "https://news.google.com/rss/search?q=site%3Avoanews.com%2Fpersian&hl=fa&gl=IR&ceid=IR:fa"
            )
            val broadcasterHeadlines = mutableListOf<String>()
            broadcasterFeeds.forEach { (station, feed) ->
                try { readRssTitles(feed).take(5).forEach { title -> broadcasterHeadlines.add("$station: $title") } }
                catch (_: Exception) {}
            }
            val headlines = mutableListOf<String>()
            feeds.forEach { feed -> try { headlines.addAll(readRssTitles(feed)) } catch (_: Exception) {} }
            val eastAsiaHeadlines = mutableListOf<String>()
            eastAsiaFeeds.forEach { feed -> try { eastAsiaHeadlines.addAll(readRssTitles(feed)) } catch (_: Exception) {} }
            // RSS feeds may return English or other languages even when the Google News
            // locale is Persian. Translate in parallel on this background executor; keep
            // already-Persian text and the broadcaster/source labels unchanged.
            val translatedHeadlines = translateNewsHeadlines(headlines.distinct().take(100))
            val translatedEastAsiaHeadlines = translateNewsHeadlines(eastAsiaHeadlines.distinct().take(100))
            val broadcasterEntries = broadcasterHeadlines.distinct().map { line ->
                val separator = line.indexOf(": ")
                if (separator > 0) line.substring(0, separator + 2) to line.substring(separator + 2)
                else "" to line
            }
            val translatedBroadcasterTitles = translateNewsHeadlines(broadcasterEntries.map { it.second })
            val translatedBroadcasterHeadlines = broadcasterEntries.mapIndexed { index, entry ->
                entry.first + translatedBroadcasterTitles[index]
            }
            val distinct = translatedHeadlines
            val eastAsiaTerms = listOf("چین", "ژاپن", "کره", "تایوان", "هنگ کنگ", "مغولستان", "ویتنام", "تایلند", "سنگاپور", "اندونزی", "فیلیپین", "مالزی", "میانمار", "کامبوج", "لائوس", "China", "Japan", "Korea", "Taiwan", "Hong Kong", "Mongolia", "Vietnam", "Thailand", "Singapore", "Indonesia", "Philippines", "Malaysia", "Myanmar", "Cambodia", "Laos")
            val eastAsia = (translatedEastAsiaHeadlines + distinct.filter { title -> eastAsiaTerms.any { title.contains(it, true) } }).distinct().take(18)
            val justiceTerms = listOf("سهام عدالت", "سود سهام", "جاماندگان سهام", "واریز سود")
            val justice = distinct.filter { title -> justiceTerms.any { title.contains(it, true) } }.take(3)
            val worldTerms = listOf("چین", "ژاپن", "ویتنام", "هانوی", "فرانسه", "پاریس", "توکیو", "پکن", "اروپا", "آمریکا", "کانادا", "جهان", "بین الملل", "بین‌الملل")
            val world = distinct.filter { title -> worldTerms.any { title.contains(it, true) } }.take(8)
            val healthScienceCulture = distinct.filter { title ->
                listOf("سلامت","پزشکی","درمان","علم","فناوری","دانش","فرهنگ","هنر","کتاب","سینما").any { title.contains(it, true) }
            }.take(10)
            val market = distinct.filter { title ->
                listOf("قیمت","طلا","سکه","دلار","یورو","ارز","مسکن","اجاره","برنج","گوشت","مرغ","روغن").any { title.contains(it, true) }
            }.take(8)
            val political = distinct.filter { title -> !world.contains(title) && !healthScienceCulture.contains(title) }.take(8)
            val topLine = listOf(weather, quake, if (market.isNotEmpty()) "بازار و قیمت‌ها (تیتر خبر؛ نه مظنه قطعی): ${market.joinToString(" | ")}" else "قیمت‌های بازار: داده معتبر در دسترس نیست", if (justice.isNotEmpty()) "سهام عدالت: ${justice.joinToString(" | ")}" else "").filter { it.isNotBlank() }.joinToString("     •     ")
            val middleLine = (political + world).distinct().take(12).joinToString("     •     ").ifBlank { "خبرهای سیاسی و بین‌المللی در حال دریافت است" }
            val bottomLine = healthScienceCulture.joinToString("     •     ").ifBlank { "اخبار سلامت، علمی و فرهنگی در حال دریافت است" }
            runOnUiThread {
                if (!isFinishing && ::newsTopText.isInitialized) {
                    val justiceLabel = "سهام عدالت"
                    val styledTop = android.text.SpannableString(topLine)
                    var justiceStart = topLine.indexOf(justiceLabel)
                    while (justiceStart >= 0) {
                        styledTop.setSpan(android.text.style.ForegroundColorSpan(Color.rgb(255, 132, 0)), justiceStart, justiceStart + justiceLabel.length, android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                        justiceStart = topLine.indexOf(justiceLabel, justiceStart + justiceLabel.length)
                    }
                    newsTopText.text = styledTop
                    newsMiddleText.text = middleLine
                    newsBottomText.text = bottomLine
                    newsEastAsiaText.text = eastAsia.joinToString("     •     ").ifBlank { "اخبار چین، ژاپن و سایر کشورهای شرق آسیا در حال دریافت است" }
                    mediaTickerText.text = translatedBroadcasterHeadlines.joinToString("     •     ")
                        .ifBlank { "افغانستان اینترنشنال • ایران اینترنشنال • بی‌بی‌سی فارسی • صدای آمریکا — دریافت تیترها در انتظار اتصال" }
                    mediaTickerText.isSelected = newsRunning
                    listOf(newsTopText, newsMiddleText, newsBottomText, newsEastAsiaText).forEach { it.isSelected = newsRunning }
                    seedLearningItems()
                    if (learningItems.isNotEmpty() && learningIndex == 0) learningTickerText.text = learningItems[0]
                    learningItems.removeAll { it.startsWith("خبرهای اقتصادی بازار:") }
                    if (market.isNotEmpty()) learningItems.add("خبرهای اقتصادی بازار: ${market.joinToString(" | ")} — این تیترها جایگزین قیمت لحظه‌ای معتبر نیستند.")
                }
            }
        }
    }

    private fun translateNewsHeadlines(titles: List<String>): List<String> {
        val unique = titles.distinct()
        val pool = Executors.newFixedThreadPool(8)
        return try {
            val futures = unique.map { title ->
                pool.submit<String> {
                    if (title.any { it in '\u0600'..'\u06FF' }) title
                    else newsTranslationCache[title] ?: run {
                        try {
                            val endpoint = "https://translate.googleapis.com/translate_a/single?client=gtx&sl=auto&tl=fa&dt=t&q=" +
                                java.net.URLEncoder.encode(title, "UTF-8")
                            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                                connectTimeout = 3500
                                readTimeout = 4500
                                setRequestProperty("User-Agent", "Mozilla/5.0 InWorking Android Browser")
                            }
                            val translated = try {
                                val json = org.json.JSONArray(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
                                val segments = json.optJSONArray(0) ?: org.json.JSONArray()
                                buildString {
                                    for (i in 0 until segments.length()) {
                                        val segment = segments.optJSONArray(i)
                                        if (segment != null) append(segment.optString(0))
                                    }
                                }.trim().ifBlank { title }
                            } finally { connection.disconnect() }
                            newsTranslationCache[title] = translated
                            translated
                        } catch (_: Exception) { title }
                    }
                }
            }
            futures.mapIndexed { index, future ->
                try { future.get(7, java.util.concurrent.TimeUnit.SECONDS) }
                catch (_: Exception) { unique[index] }
            }
        } finally { pool.shutdownNow() }
    }

    private fun fetchText(urlText: String): String {
        val connection = (URL(urlText).openConnection() as HttpURLConnection).apply {
            connectTimeout = 7000; readTimeout = 7000
            setRequestProperty("User-Agent", "InWorking Android Browser/5.0")
            setRequestProperty("Accept", "application/rss+xml, application/xml, application/json, */*")
        }
        return try { connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() } } finally { connection.disconnect() }
    }

    private fun readRssTitles(feedUrl: String): List<String> {
        val xml = fetchText(feedUrl)
        val parser = android.util.Xml.newPullParser()
        parser.setInput(xml.reader())
        val result = mutableListOf<String>()
        var event = parser.eventType
        var insideItem = false
        while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT && result.size < 35) {
            when (event) {
                org.xmlpull.v1.XmlPullParser.START_TAG -> {
                    if (parser.name.equals("item", true) || parser.name.equals("entry", true)) insideItem = true
                    else if (insideItem && parser.name.equals("title", true)) {
                        val title = parser.nextText().replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
                        if (title.length > 8) result.add(title)
                    }
                }
                org.xmlpull.v1.XmlPullParser.END_TAG -> if (parser.name.equals("item", true) || parser.name.equals("entry", true)) insideItem = false
            }
            event = parser.next()
        }
        return result
    }

    private fun buildWeatherSummary(): String {
        val places = listOf(
            Triple("ایران/تهران", 35.6892, 51.3890),
            Triple("اروپا/پاریس", 48.8566, 2.3522),
            Triple("آمریکا/نیویورک", 40.7128, -74.0060)
        )
        return places.mapNotNull { place ->
            try {
                val url = "https://api.open-meteo.com/v1/forecast?latitude=${place.second}&longitude=${place.third}&current=temperature_2m,relative_humidity_2m&timezone=auto"
                val json = org.json.JSONObject(fetchText(url)).getJSONObject("current")
                "${place.first}: ${json.getDouble("temperature_2m").toInt()}°، رطوبت ${json.getInt("relative_humidity_2m")}٪"
            } catch (_: Exception) { null }
        }.joinToString(" | ").ifBlank { "هواشناسی: دریافت اطلاعات ممکن نشد" }
    }

    private fun buildEarthquakeSummary(): String {
        val summaries = mutableListOf<String>()
        try {
            // Iranian Seismological Center, University of Tehran.
            val html = fetchText("https://irsc.ut.ac.ir/currentearthq.php?lang=fa")
            val rows = Regex("(?is)<tr\\b[^>]*>(.*?)</tr>").findAll(html).map { it.groupValues[1] }.toList()
            val cells = rows.drop(1).firstNotNullOfOrNull { row ->
                val values = Regex("(?is)<t[dh]\\b[^>]*>(.*?)</t[dh]>").findAll(row).map { match ->
                    android.text.Html.fromHtml(match.groupValues[1].replace(Regex("(?is)<br\\s*/?>"), " ")).toString().replace(Regex("\\s+"), " ").trim()
                }.filter { it.isNotBlank() }.toList()
                if (values.size >= 3) values else null
            }
            if (cells != null) summaries.add("ایران: ${cells.joinToString(" • ")} (مرکز لرزه‌نگاری کشوری)")
        } catch (_: Exception) { }
        try {
            // Independent global source: USGS earthquakes during the past 24 hours.
            val json = org.json.JSONObject(fetchText("https://earthquake.usgs.gov/earthquakes/feed/v1.0/summary/all_day.geojson"))
            val features = json.optJSONArray("features")
            val items = mutableListOf<String>()
            for (i in 0 until minOf(features?.length() ?: 0, 5)) {
                val props = features?.optJSONObject(i)?.optJSONObject("properties") ?: continue
                val magnitude = props.optDouble("mag", Double.NaN)
                val place = props.optString("place", "").trim()
                if (place.isNotBlank() && !magnitude.isNaN()) items.add("بزرگی ${"%.1f".format(java.util.Locale.US, magnitude)}، $place")
            }
            if (items.isNotEmpty()) summaries.add("جهانی (USGS، ۲۴ ساعت اخیر): ${items.joinToString(" | ")}")
        } catch (_: Exception) { }
        return summaries.joinToString("     •     ").ifBlank { "اخبار زلزله: دریافت داده از منابع دانشگاه تهران و USGS در حال حاضر ممکن نشد" }
    }

    private fun current()=tabs.getOrNull(active)?.web
    private fun updateTitle() {
        tabs.getOrNull(active)?.let {
            if (it.web.url != "about:blank") address.setText(it.web.url ?: "")
            else address.setText("")
        }
        refreshTabsStrip()
    }
    private fun refreshTabsStrip() {
        if (!::tabsStrip.isInitialized) return
        tabsStrip.removeAllViews()
        tabs.forEachIndexed { index, tab ->
            val label = tab.title.takeIf { it.isNotBlank() && it != "تب جدید" }?.take(18) ?: "Tab ${index + 1}"
            val tabButton = button(label, 12f,
                if (index == active) Color.rgb(255, 183, 90) else Color.rgb(255, 224, 190)
            ) {
                active = index
                tabs.forEachIndexed { n, item ->
                    item.web.visibility = if (n == active) View.VISIBLE else View.GONE
                    if (n == active && !appInBackground) item.web.onResume()
                    else if (n != active && lowPowerEnabled() && prefs.getBoolean("low_power_pause_tabs", true)) item.web.onPause()
                }
                updateTitle()
                tabsScroll.post { tabsScroll.smoothScrollTo(tabButtonLeft(index), 0) }
            }
            tabButton.maxLines = 1
            tabButton.setPadding(dp(10), 0, dp(10), 0)
            tabButton.setOnLongClickListener {
                if (tabs.size > 1) {
                    if (index == active) closeCurrentTab()
                    else {
                        active = index
                        closeCurrentTab()
                    }
                } else toast("حداقل یک تب باید باز بماند")
                true
            }
            tabsStrip.addView(tabButton, LinearLayout.LayoutParams(dp(116), dp(42)).apply {
                setMargins(dp(2), dp(3), dp(2), dp(3))
            })
        }
    }
    private fun tabButtonLeft(index: Int): Int {
        if (!::tabsStrip.isInitialized || index !in 0 until tabsStrip.childCount) return 0
        return tabsStrip.getChildAt(index).left
    }
    private fun navigate(){ var u=address.text.toString().trim(); if(u.isEmpty())return; if(!u.contains("://")) u=if(u.contains(".")&&!u.contains(" "))"https://$u" else "https://www.google.com/search?q="+Uri.encode(u); current()?.let { it.settings.userAgentString = userAgentForUrl(u); it.loadUrl(u) }; address.clearFocus() }
    private inner class NumberTextBridge {
        @android.webkit.JavascriptInterface
        fun onText(value: String?) {
            runOnUiThread {
                val raw = value.orEmpty().trim()
                numberTextTypedWord = raw.split(Regex("[\\s\\p{Punct}]+")).lastOrNull().orEmpty().take(40)
                refreshNumberTextHighlights()
            }
        }
    }

    private fun installNumberTextInputTracking(web: WebView) {
        val script = """(function(){
          if(window.__iwNumberTextTracking) return; window.__iwNumberTextTracking=true;
          function report(e){try{
            var t=e && e.target; var value='';
            if(t && (t.tagName==='INPUT'||t.tagName==='TEXTAREA')) value=t.value||'';
            else if(t && t.isContentEditable) value=t.innerText||t.textContent||'';
            else { var a=document.activeElement; if(a) value=(a.value||a.innerText||a.textContent||''); }
            if(window.InWorkingNumberTextBridge) window.InWorkingNumberTextBridge.onText(String(value).split(/\s+/).pop()||'');
          }catch(_){}}
          document.addEventListener('input',report,true); document.addEventListener('keyup',report,true);
          document.addEventListener('focusin',report,true);
        })();"""
        web.evaluateJavascript(script, null)
    }

    private fun showNumberTextPanel(anchor: View) {
        numberTextPopup?.dismiss()
        numberTextCandidateViews.clear(); numberTextScrollViews.clear()
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(dp(4), dp(4), dp(4), dp(4))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.rgb(255, 250, 224)); setStroke(dp(2), Color.rgb(190, 150, 70))
            }
        }
        val sorted = numberTextItems.filter { it.trim().any { ch -> ch.isWhitespace() } }.sortedByDescending { it.length }.take(17)
        val columns = listOf(sorted.filterIndexed { i, _ -> i % 2 == 0 }, sorted.filterIndexed { i, _ -> i % 2 == 1 })
        columns.forEachIndexed { columnIndex, values ->
            val scroll = android.widget.ScrollView(this).apply {
                isFillViewport = true; isVerticalScrollBarEnabled = true
                setBackgroundColor(if (columnIndex == 0) Color.rgb(255, 255, 245) else Color.rgb(255, 248, 224))
            }
            val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(2), dp(2), dp(2), dp(2)) }
            values.forEach { value ->
                val item = TextView(this).apply {
                    text = value; gravity = Gravity.CENTER; textDirection = View.TEXT_DIRECTION_RTL
                    textSize = 13f; includeFontPadding = false; setTextColor(Color.rgb(16,43,101))
                    setPadding(dp(5), dp(7), dp(5), dp(7)); minHeight = dp(40)
                    background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(Color.WHITE); setStroke(dp(1), Color.rgb(220,205,160)); cornerRadius = dp(5).toFloat()
                    }
                    setOnClickListener { insertNumberText(value); numberTextPopup?.dismiss(); numberTextPopup = null }
                }
                list.addView(item, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(2), dp(2), dp(2), dp(2)) })
                numberTextCandidateViews.add(value to item)
            }
            scroll.addView(list, android.view.ViewGroup.LayoutParams(-1, -2))
            panel.addView(scroll, LinearLayout.LayoutParams(0, -1, 1f).apply { setMargins(dp(2), 0, dp(2), 0) })
            numberTextScrollViews.add(scroll)
        }
        val height = (host.height.takeIf { it > dp(180) } ?: (resources.displayMetrics.heightPixels * 0.62f).toInt()).coerceAtMost(resources.displayMetrics.heightPixels - dp(100))
        val popup = android.widget.PopupWindow(panel, resources.displayMetrics.widthPixels - dp(8), height, false).apply {
            elevation = dp(12).toFloat(); isFocusable = false; isTouchable = true; isOutsideTouchable = true
            setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
            setOnDismissListener { if (numberTextPopup === this) numberTextPopup = null }
        }
        numberTextPopup = popup
        val loc = IntArray(2); host.getLocationOnScreen(loc)
        popup.showAtLocation(homeRootView, Gravity.TOP or Gravity.CENTER_HORIZONTAL, 0, loc[1])
        refreshNumberTextHighlights()
    }

    private fun refreshNumberTextHighlights() {
        if (numberTextCandidateViews.isEmpty()) return
        val query = numberTextTypedWord.trim().lowercase(Locale.ROOT)
        var firstMatch: Pair<String, TextView>? = null
        numberTextCandidateViews.forEach { (value, view) ->
            val match = query.length >= 1 && value.lowercase(Locale.ROOT).startsWith(query)
            view.setTextColor(if (match) Color.rgb(235, 105, 0) else Color.rgb(16, 43, 101))
            (view.background as? android.graphics.drawable.GradientDrawable)?.setColor(
                if (match) Color.rgb(255, 238, 80) else Color.WHITE
            )
            if (match && firstMatch == null) firstMatch = value to view
        }
        firstMatch?.second?.post {
            val matchedView = firstMatch?.second ?: return@post
            val scroll = numberTextScrollViews.firstOrNull { candidate ->
                var parent: android.view.ViewParent? = matchedView.parent
                while (parent != null) { if (parent === candidate) return@firstOrNull true; parent = parent.parent }
                false
            }
            scroll?.smoothScrollTo(0, (matchedView.top - scroll.height / 2 + matchedView.height / 2).coerceAtLeast(0))
        }
    }

    private fun insertNumberText(value: String) {
        val web = current() ?: return
        val encoded = org.json.JSONObject.quote(value)
        val script = """(function(){var e=document.activeElement;if(!e)return false;
          if(e.isContentEditable){document.execCommand('insertText',false,$encoded);return true;}
          if(e.tagName==='INPUT'||e.tagName==='TEXTAREA'){
            var s=(typeof e.selectionStart==='number')?e.selectionStart:e.value.length;
            var end=(typeof e.selectionEnd==='number')?e.selectionEnd:s;
            var v=e.value||''; var before=v.slice(0,s); var start=before.search(/[^\s]*$/); if(start<0)start=s;
            e.setRangeText($encoded,start,end,'end'); e.dispatchEvent(new Event('input',{bubbles:true})); return true;
          } return false;})()"""
        web.evaluateJavascript(script, null)
    }

    private fun updateBackStatusInfo() {
        if (!::controlStatusInfo.isInitialized) return
        val clock = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        val batteryIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
        val percent = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else -1
        controlStatusInfo.text = clock
        batteryPercentForIcon = percent.coerceIn(0, 100)
        if (::batteryStatusInfo.isInitialized) {
            batteryStatusInfo.text = if (percent >= 0) "$percent%" else "--%"
            batteryStatusInfo.compoundDrawables?.getOrNull(2)?.invalidateSelf()
        }
        controlStatusInfo.contentDescription = "ساعت $clock"
        if (::batteryStatusInfo.isInitialized) batteryStatusInfo.contentDescription = "شارژ باتری ${if (percent >= 0) "$percent درصد" else "نامشخص"}"
    }
    private fun back(){ current()?.let{if(it.canGoBack())it.goBack()} }
    private fun forward(){ current()?.let{if(it.canGoForward())it.goForward()} }
    private fun installScrollSupport(web: WebView) {
        val script = """(function(){
          if(window.__iwScrollInstalled) return;
          window.__iwScrollInstalled=true;
          function scrollables(){
            return Array.from(document.querySelectorAll('body,html,*')).filter(function(e){
              if(!e || !e.getBoundingClientRect) return false;
              var st=getComputedStyle(e), oy=st.overflowY;
              return e.scrollHeight>e.clientHeight+8 && /(auto|scroll|overlay)/.test(oy) && e.clientHeight>40;
            });
          }
          function remember(e){
            var n=e;
            while(n && n!==document.body){
              if(n.scrollHeight>n.clientHeight+8 && /(auto|scroll|overlay)/.test(getComputedStyle(n).overflowY)){window.__iwLastScrollable=n;return;}
              n=n.parentElement;
            }
          }
          document.addEventListener('touchstart',function(e){remember(e.target);},{passive:true,capture:true});
          document.addEventListener('wheel',function(e){remember(e.target);},{passive:true,capture:true});
          window.__iwScroll=function(dir){
            var list=scrollables(), target=window.__iwLastScrollable;
            if(!target || !document.contains(target)) target=null;
            var candidates=list.filter(function(e){return e!==document.body && e!==document.documentElement;});
            if(dir==='down'){
              var possible=candidates.filter(function(e){return e.scrollTop+e.clientHeight<e.scrollHeight-5;});
              if(target && possible.indexOf(target)>=0){} else target=possible.sort(function(a,b){return (b.scrollHeight-b.clientHeight)-(a.scrollHeight-a.clientHeight);})[0]||null;
              if(target){target.scrollBy({top:Math.max(240,target.clientHeight*.78),behavior:'smooth'});window.__iwLastScrollable=target;}
              else window.scrollBy({top:Math.max(300,window.innerHeight*.8),behavior:'smooth'});
            }else{
              var possibleUp=candidates.filter(function(e){return e.scrollTop>5;});
              if(target && possibleUp.indexOf(target)>=0){} else target=possibleUp.sort(function(a,b){return b.scrollTop-a.scrollTop;})[0]||null;
              if(target){target.scrollBy({top:-Math.max(240,target.clientHeight*.78),behavior:'smooth'});window.__iwLastScrollable=target;}
              else window.scrollTo({top:0,behavior:'smooth'});
            }
            setTimeout(window.__iwScrollState,350);
          };
          window.__iwScrollState=function(){
            var list=scrollables(), up=window.scrollY>5, down=(document.documentElement.scrollHeight-window.innerHeight)>window.scrollY+5;
            list.forEach(function(e){if(e!==document.body&&e!==document.documentElement){if(e.scrollTop>5)up=true;if(e.scrollTop+e.clientHeight<e.scrollHeight-5)down=true;}});
            return JSON.stringify({up:up,down:down});
          };
        })();""".trimIndent()
        web.evaluateJavascript(script) { if (isActive(web)) updateScrollButtonState(web) }
    }

    private fun updateScrollButtonState(web: WebView) {
        if (!::pageScrollButton.isInitialized || !isActive(web)) return
        web.evaluateJavascript("window.__iwScrollState ? window.__iwScrollState() : JSON.stringify({up:window.scrollY>5,down:(document.documentElement.scrollHeight-window.innerHeight)>window.scrollY+5})") { result ->
            if (!isActive(web) || !::pageScrollButton.isInitialized) return@evaluateJavascript
            try {
                val state = org.json.JSONObject(result?.trim('"')?.let { it.replace("\\\"", "\"") } ?: "{}")
                val canUp = state.optBoolean("up", false)
                val canDown = state.optBoolean("down", false)
                if (pageScrollUpNext && !canUp && canDown) pageScrollUpNext = false
                else if (!pageScrollUpNext && !canDown && canUp) pageScrollUpNext = true
                pageScrollButton.text = if (pageScrollUpNext) "Page ↑" else "Page ↓"
                pageScrollButton.isEnabled = canUp || canDown
                pageScrollButton.alpha = if (canUp || canDown) 1f else 0.55f
            } catch (_: Exception) {
                pageScrollButton.isEnabled = true
                pageScrollButton.alpha = 1f
            }
        }
    }

    private fun scroll(up:Boolean){
        val web = current() ?: return
        val direction = if (up) "up" else "down"
        web.evaluateJavascript("if(window.__iwScroll){window.__iwScroll('$direction')}else{window.scrollBy({top:${if (up) "-" else ""}Math.max(300,window.innerHeight*.8),behavior:'smooth'})}") {
            updateScrollButtonState(web)
        }
    }
    private fun pageSend(){ current()?.evaluateJavascript("""(()=>{let b=[...document.querySelectorAll('button')].find(x=>!x.disabled&&(/send/i.test(x.getAttribute('aria-label')||'')||/send/i.test(x.getAttribute('data-testid')||'')));if(b)b.click()})()""",null) }

    private fun pageFile() {
        val web = current() ?: return
        val script = """(function(){
          const isImageOnly = e => {
            const accept = (e.getAttribute('accept') || '').toLowerCase().replace(/\s/g,'');
            if (e.hasAttribute('capture')) return true;
            const types = accept.split(',').filter(Boolean);
            return types.length > 0 && types.every(t =>
              t.startsWith('image/') ||
              ['.jpg','.jpeg','.png','.gif','.webp','.heic','.bmp','.avif'].includes(t)
            );
          };
          const inputs = () => Array.from(document.querySelectorAll('input[type="file"]'))
            .filter(e => !e.disabled && !isImageOnly(e));
          const openInput = () => {
            const all = inputs();
            if (!all.length) return false;
            // Prefer a document-capable input; otherwise use a generic non-image input.
            const preferred = all.find(e => {
              const a = (e.getAttribute('accept') || '').toLowerCase();
              return a && !a.includes('image/') && !a.includes('*/*');
            });
            const target = preferred || all.find(e => {
              const a = (e.getAttribute('accept') || '').toLowerCase();
              return !a || a.includes('*/*') || !a.includes('image/');
            });
            if (!target) return false;
            target.click();
            return true;
          };

          // Directly invoke the site's real file input. Do not click menu
          // entries or anchors named "Files": some are navigation links.
          if (openInput()) return true;

          // If the site creates its input only after opening the attachment
          // popover, click only a genuine button (never an anchor/link).
          const buttons = Array.from(document.querySelectorAll('button'))
            .filter(b => !b.disabled && b.getClientRects().length);
          const opener = buttons.find(b => {
            const t = [
              b.innerText, b.getAttribute('aria-label'), b.getAttribute('title'),
              b.getAttribute('data-testid')
            ].join(' ').toLowerCase();
            return /^(files?|browse files?)$/.test((b.innerText || '').trim().toLowerCase()) || /attach|attachment|add files|composer-plus-btn|پیوست|افزودن/.test(t);
          });
          if (!opener) return false;
          opener.click();

          let attempt = 0;
          const poll = () => {
            if (openInput()) return;
            attempt++;
            if (attempt < 20) setTimeout(poll, 200);
          };
          setTimeout(poll, 100);
          return true;
        })()""".trimIndent()
        web.evaluateJavascript(script) { result ->
            if (result == "false") {
                toast("ورودی انتخاب فایل سایت پیدا نشد؛ هیچ لینکی باز نشد.")
                updateProjectReport("Files: ورودی واقعی انتخاب فایل پیدا نشد")
            } else {
                toast("در حال باز کردن مخزن انتخاب فایل…")
                updateProjectReport("Files: مخزن انتخاب فایل سایت باز شد")
            }
        }
    }

    private fun isAuthenticationUrl(rawUrl: String): Boolean {
        val uri = try { Uri.parse(rawUrl) } catch (_: Exception) { return false }
        val hostName = uri.host?.lowercase(java.util.Locale.ROOT).orEmpty().trimEnd('.')
        val path = (uri.path ?: "").lowercase(java.util.Locale.ROOT)
        val query = (uri.encodedQuery ?: "").lowercase(java.util.Locale.ROOT)

        // Dedicated Google account and OAuth hosts are authentication traffic on every path,
        // including newer /v3/signin/challenge/* password and verification endpoints.
        val dedicatedGoogleAuthHost = hostName == "accounts.google.com" ||
            hostName == "myaccount.google.com" ||
            hostName == "signin.google.com" ||
            hostName == "oauth2.googleapis.com" ||
            hostName == "securetoken.googleapis.com" ||
            hostName == "identitytoolkit.googleapis.com" ||
            hostName == "consent.google.com" ||
            hostName == "accounts.youtube.com" ||
            hostName == "oauth.googleusercontent.com"
        if (dedicatedGoogleAuthHost) return true

        val googleAuthPath = path.contains("/signin") || path.contains("/sign-in") ||
            path.contains("/servicelogin") || path.contains("/service-login") ||
            path.contains("/challenge/") || path.endsWith("/challenge") ||
            path.contains("/oauth") || path.contains("/authorize") ||
            path.contains("/consent") || path.contains("/account/chooser") ||
            path.contains("/accounts/") || path.contains("/identity/") ||
            path.contains("/verification") || path.contains("/password")
        val isGoogleDomain = hostName == "google.com" || hostName.endsWith(".google.com")
        if (isGoogleDomain && (googleAuthPath || query.contains("servicelogin") ||
                query.contains("flowname=") || query.contains("flowentry=") ||
                query.contains("oauth") || query.contains("client_id=") ||
                query.contains("redirect_uri="))) return true

        // Keep other known OAuth/login journeys out of the download handler as well.
        val authHosts = hostName == "auth.openai.com" ||
            hostName == "login.openai.com" ||
            hostName == "chatgpt.com" || hostName.endsWith(".chatgpt.com") ||
            hostName == "openai.com" || hostName.endsWith(".openai.com")
        if (!authHosts) return false
        return path.contains("/auth/") || path.contains("/oauth") ||
            path.contains("/signin") || path.contains("/sign-in") ||
            path.contains("/login") || path.contains("/authorize") ||
            path.contains("/callback") || path.contains("login_with") ||
            path.contains("/accounts/") || path.contains("/identity/") ||
            query.contains("oauth") || query.contains("callback") ||
            query.contains("response_type") || query.contains("code_challenge") ||
            query.contains("client_id=") || query.contains("redirect_uri=")
    }

    private fun openChatGPTInCustomTab() {
        try {
            val customTab = CustomTabsIntent.Builder()
                .setShowTitle(true)
                .setUrlBarHidingEnabled(false)
                .build()
            customTab.launchUrl(this, Uri.parse("https://chatgpt.com/"))
            updateProjectReport("ChatGPT در Custom Tabs باز شد؛ نشست مستقل از WebView")
        } catch (e: Exception) {
            toast("بازکردن ChatGPT در Custom Tabs ممکن نشد: ${e.message ?: "مرورگر سازگار در دسترس نیست"}")
        }
    }

    private fun showAuthenticationRecoveryDialog(web: WebView) {
        AlertDialog.Builder(this)
            .setTitle("ادامه ورود به حساب")
            .setMessage("این پاسخ مربوط به فرایند ورود یا تأیید هویت است، نه دانلود معمولی. می‌توانید ورود و ادامه استفاده از ChatGPT را در یک Custom Tab مستقل انجام دهید. اطلاعات ورود، کوکی یا Token به WebView منتقل نمی‌شود.")
            .setNegativeButton("بازگشت به صفحه ورود") { _, _ ->
                if (web.canGoBack()) web.goBack()
                else web.loadUrl("https://accounts.google.com/")
            }
            .setPositiveButton("بازکردن ChatGPT در Custom Tab") { _, _ ->
                openChatGPTInCustomTab()
            }
            .setNeutralButton("بستن", null)
            .show()
    }

    private fun showDownloadDialog(url: String, userAgent: String?, disposition: String?, mimeType: String?, web: WebView) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            toast("این نوع پیوند دانلود مستقیم پشتیبانی نمی‌شود")
            return
        }
        val mime = mimeType?.takeIf { it.isNotBlank() } ?: "application/octet-stream"
        val guessed = suggestDownloadFileName(url, disposition, mime)
        val urlInput = EditText(this).apply {
            setSingleLine(true)
            setText(url)
            hint = "پیوند دانلود؛ قابل ویرایش"
            textSize = 12f
        }
        val nameInput = EditText(this).apply {
            setSingleLine(true)
            setText(guessed)
            setSelection(text.length)
            hint = "نام فایل همراه پسوند"
        }
        val details = TextView(this).apply {
            text = "پیوند را در صورت نیاز ویرایش کنید؛ سپس Download یا Save As را انتخاب کنید.\nنوع محتوا: $mime"
            textSize = 12f
            setTextColor(Color.DKGRAY)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(details)
            addView(urlInput, LinearLayout.LayoutParams(-1, dp(52)))
            addView(nameInput, LinearLayout.LayoutParams(-1, dp(52)))
        }
        val dialog = AlertDialog.Builder(this).setTitle("Download / ویرایش نام فایل")
            .setView(content)
            .setNegativeButton("لغو", null)
            .setNeutralButton("Save As", null)
            .setPositiveButton("Download", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val chosen = addDownloadTimestamp(cleanDownloadName(nameInput.text.toString()))
                if (chosen.isBlank()) { nameInput.error = "نام فایل را وارد کن"; return@setOnClickListener }
                val editedUrl = normalizeDownloadUrl(urlInput.text.toString())
                if (editedUrl == null) { urlInput.error = "پیوند معتبر http یا https وارد کنید"; return@setOnClickListener }
                val item = PendingDownload(editedUrl, chosen, mime, userAgent ?: web.settings.userAgentString,
                    CookieManager.getInstance().getCookie(editedUrl), web.url)
                startDownloadManager(item)
                dialog.dismiss()
            }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                val chosen = addDownloadTimestamp(cleanDownloadName(nameInput.text.toString()))
                if (chosen.isBlank()) { nameInput.error = "نام فایل را وارد کن"; return@setOnClickListener }
                val editedUrl = normalizeDownloadUrl(urlInput.text.toString())
                if (editedUrl == null) { urlInput.error = "پیوند معتبر http یا https وارد کنید"; return@setOnClickListener }
                pendingSaveAs = PendingDownload(editedUrl, chosen, mime, userAgent ?: web.settings.userAgentString,
                    CookieManager.getInstance().getCookie(editedUrl), web.url)
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = mime
                    putExtra(Intent.EXTRA_TITLE, chosen)
                }
                try { startActivityForResult(intent, saveAsRequest); dialog.dismiss() }
                catch (_: Exception) { pendingSaveAs = null; toast("پنجره Save As در دسترس نیست") }
            }
        }
        dialog.show()
    }


    /** نام فایل را با اولویت نام واقعی اعلام‌شده توسط سرور تعیین می‌کند. */
    private fun suggestDownloadFileName(url: String, disposition: String?, mime: String?): String {
        fun decodeName(value: String): String {
            val unquoted = value.trim().removeSurrounding("\"").removeSurrounding("'")
            return runCatching { Uri.decode(unquoted) }.getOrDefault(unquoted)
        }

        // RFC 5987: filename*=UTF-8''original%20name.ext
        val extended = disposition?.let {
            Regex("(?i)filename\\*\\s*=\\s*(?:UTF-8'')?([^;]+)").find(it)?.groupValues?.getOrNull(1)
        }?.let(::decodeName)?.takeIf { it.isNotBlank() }
        val regular = disposition?.let {
            Regex("(?i)filename\\s*=\\s*(\"[^\"]*\"|[^;]+)").find(it)?.groupValues?.getOrNull(1)
        }?.let(::decodeName)?.takeIf { it.isNotBlank() }

        val pathName = runCatching {
            Uri.parse(url).lastPathSegment?.let(::decodeName)?.takeIf { it.isNotBlank() }
        }.getOrNull()
        val serverName = extended ?: regular
        val candidate = serverName ?: pathName ?: "download"
        val cleanCandidate = cleanDownloadName(candidate).ifBlank { "download" }
        val mimeValue = mime?.substringBefore(';')?.trim()?.lowercase(java.util.Locale.ROOT)
        val mimeExtension = mimeValue?.takeIf { it.isNotBlank() && it != "application/octet-stream" && it != "binary/octet-stream" }
            ?.let { value ->
                val knownTextExtensions = mapOf(
                    "application/javascript" to "js",
                    "text/javascript" to "js",
                    "application/x-javascript" to "js",
                    "text/ecmascript" to "js",
                    "application/ecmascript" to "js",
                    "application/json" to "json",
                    "text/json" to "json",
                    "text/html" to "html",
                    "application/xhtml+xml" to "html",
                    "text/css" to "css",
                    "application/xml" to "xml",
                    "text/xml" to "xml",
                    "message/rfc822" to "mhtml",
                    "application/x-mimearchive" to "mhtml"
                )
                knownTextExtensions[value]
                    ?: android.webkit.MimeTypeMap.getSingleton().getExtensionFromMimeType(value)
            }
        val currentExtension = cleanCandidate.substringAfterLast('.', "").lowercase(java.util.Locale.ROOT)
        val genericExtension = currentExtension in setOf("bin", "dat", "download")
        if (mimeExtension != null && (currentExtension.isBlank() || genericExtension)) {
            val base = if (currentExtension.isBlank()) cleanCandidate else cleanCandidate.substringBeforeLast('.')
            return "$base.$mimeExtension"
        }
        // اگر سرور نام اصلی را نداده، پسوند URL بر حدس عمومی URLUtil مقدم است.
        if (serverName == null && pathName == null) {
            val guessed = URLUtil.guessFileName(url, disposition, mime)
            if (guessed.isNotBlank() && !guessed.endsWith(".bin", true)) return cleanDownloadName(guessed)
        }
        return cleanCandidate
    }

    private fun normalizeDownloadUrl(raw: String): String? {
        val value = raw.trim()
        if (value.isBlank()) return null
        val normalized = if (value.contains("://")) value else "https://$value"
        val uri = runCatching { Uri.parse(normalized) }.getOrNull() ?: return null
        return normalized.takeIf { uri.scheme == "http" || uri.scheme == "https" }
    }

    private fun cleanDownloadName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[\\\\/:*?\\\"<>|]"), "_").trim('.')
        return cleaned.take(180)
    }

    /** Adds the device-local date/time once, immediately before the extension. */
    private fun addDownloadTimestamp(rawName: String): String {
        val safeName = cleanDownloadName(rawName).ifBlank { "download" }
        val dot = safeName.lastIndexOf('.')
        val hasExtension = dot > 0 && dot < safeName.lastIndex
        val base = if (hasExtension) safeName.substring(0, dot) else safeName
        val extension = if (hasExtension) safeName.substring(dot) else ""
        // Avoid duplicating the suffix if a filename passes through this helper twice.
        val timestampSuffix = Regex("_\\d{4}-\\d{2}-\\d{2}_\\d{2}-\\d{2}-\\d{2}$")
        if (timestampSuffix.containsMatchIn(base)) return safeName
        val timestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
        return cleanDownloadName("${base}_${timestamp}${extension}")
    }

    private fun startDownloadManager(item: PendingDownload) {
        try {
            val request = DownloadManager.Request(Uri.parse(item.url))
                .setMimeType(item.mime)
                .addRequestHeader("User-Agent", item.userAgent)
                .setTitle(item.fileName)
                .setDescription(item.url)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, item.fileName)
            item.cookies?.takeIf { it.isNotBlank() }?.let { request.addRequestHeader("Cookie", it) }
            item.referer?.takeIf { it.isNotBlank() }?.let { request.addRequestHeader("Referer", it) }
            val id = (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
            activeDownloadIds.add(id)
            refreshDownloadIndicator()
            scheduleDownloadPolling()
            toast("دانلود آغاز شد: ${item.fileName}")
        } catch (e: Exception) { toast("شروع دانلود ناموفق بود: ${e.message ?: "خطا"}") }
    }

    private fun beginBlobDownloadIndicator() {
        runOnUiThread { activeBlobDownloads++; refreshDownloadIndicator() }
    }

    private fun finishBlobDownloadIndicator(success: Boolean) {
        runOnUiThread {
            activeBlobDownloads = (activeBlobDownloads - 1).coerceAtLeast(0)
            if (success) showDownloadCompletion()
            refreshDownloadIndicator()
        }
    }

    private fun showDownloadCompletion() {
        downloadCompletionUntil = System.currentTimeMillis() + 3000L
        refreshDownloadIndicator()
    }

    private fun refreshDownloadIndicator() {
        if (!::downloadsButton.isInitialized) return
        val downloading = activeDownloadIds.isNotEmpty() || activeBlobDownloads > 0 || activeSaveAsDownloads > 0
        val completed = !downloading && System.currentTimeMillis() < downloadCompletionUntil
        downloadsButton.text = if (completed) "Downloads ✓" else "Downloads"
        downloadsButton.alpha = if (downloading || completed) { if (downloadIndicatorFrame) 1f else 0.72f } else 1f
        downloadsButton.setTextColor(if (completed) Color.rgb(0, 150, 65) else Color.rgb(20, 52, 76))
        if (downloading || completed) {
            downloadIndicatorFrame = !downloadIndicatorFrame
            downloadHandler.removeCallbacks(downloadIndicatorTicker)
            downloadHandler.postDelayed(downloadIndicatorTicker, 300L)
        } else {
            downloadHandler.removeCallbacks(downloadIndicatorTicker)
        }
    }

    private val downloadIndicatorTicker = object : Runnable {
        override fun run() {
            refreshDownloadIndicator()
        }
    }

    private fun scheduleDownloadPolling() {
        if (downloadPollRunning) return
        downloadPollRunning = true
        downloadHandler.postDelayed(downloadPoller, 500L)
    }

    private val downloadPoller = object : Runnable {
        override fun run() {
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            val iterator = activeDownloadIds.iterator()
            var changed = false
            while (iterator.hasNext()) {
                val id = iterator.next()
                var finished = false
                var successful = false
                try {
                    manager.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
                        if (cursor == null || !cursor.moveToFirst()) {
                            finished = true
                        } else {
                            val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                            if (status == DownloadManager.STATUS_SUCCESSFUL) { finished = true; successful = true }
                            else if (status == DownloadManager.STATUS_FAILED) finished = true
                        }
                    }
                } catch (_: Exception) { finished = true }
                if (finished) {
                    iterator.remove()
                    changed = true
                    if (successful) showDownloadCompletion()
                }
            }
            if (changed) refreshDownloadIndicator()
            if (activeDownloadIds.isNotEmpty()) downloadHandler.postDelayed(this, 500L)
            else { downloadPollRunning = false; refreshDownloadIndicator() }
        }
    }

    private fun saveAsToUri(item: PendingDownload, destination: Uri) {
        activeSaveAsDownloads++
        refreshDownloadIndicator()
        toast("در حال دریافت فایل...")
        downloadExecutor.execute {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL(item.url).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 20000
                    readTimeout = 30000
                    setRequestProperty("User-Agent", item.userAgent)
                    item.cookies?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Cookie", it) }
                    item.referer?.takeIf { it.isNotBlank() }?.let { setRequestProperty("Referer", it) }
                }
                val code = connection.responseCode
                if (code !in 200..299) throw Exception("HTTP $code")
                val input = BufferedInputStream(connection.inputStream)
                val output = contentResolver.openOutputStream(destination, "w") ?: throw Exception("مسیر ذخیره باز نشد")
                input.use { source -> BufferedOutputStream(output).use { target -> source.copyTo(target) } }
                runOnUiThread {
                    activeSaveAsDownloads = (activeSaveAsDownloads - 1).coerceAtLeast(0)
                    showDownloadCompletion()
                    refreshDownloadIndicator()
                    toast("ذخیره شد: ${item.fileName}")
                }
            } catch (e: Exception) {
                runOnUiThread {
                    activeSaveAsDownloads = (activeSaveAsDownloads - 1).coerceAtLeast(0)
                    refreshDownloadIndicator()
                    toast("ذخیره ناموفق بود: ${e.message ?: "خطای شبکه"}")
                }
            } finally { connection?.disconnect() }
        }
    }

    private fun showTabs() {
        val labels = tabs.mapIndexed { i, t -> "${i + 1}. ${t.title.take(24)}" }.toTypedArray()
        AlertDialog.Builder(this).setTitle("مدیریت تب‌ها")
            .setItems(labels) { _, index ->
                active = index
                tabs.forEachIndexed { n, tab ->
                    tab.web.visibility = if (n == index) View.VISIBLE else View.GONE
                    if (n == index && !appInBackground) tab.web.onResume()
                    else if (lowPowerEnabled() && prefs.getBoolean("low_power_pause_tabs", true)) tab.web.onPause()
                }
                progress.visibility = View.GONE
                updateTitle()
            }
            .setPositiveButton("تب خالی جدید") { _, _ -> openBlankTab() }
            .setNeutralButton("بستن تب فعال") { _, _ -> closeTab() }
            .setNegativeButton("بستن", null).show()
    }
    private fun closeTab() = closeCurrentTab()
    private fun closeCurrentTab() {
        if (tabs.size <= 1) {
            current()?.loadUrl("https://chatgpt.com/")
            return
        }
        val old = tabs.removeAt(active)
        host.removeView(old.web)
        old.web.destroy()
        active = (active - 1).coerceAtLeast(0)
        tabs.forEachIndexed { i, tab ->
            tab.web.visibility = if (i == active) View.VISIBLE else View.GONE
            if (i == active && !appInBackground) tab.web.onResume()
            else if (lowPowerEnabled() && prefs.getBoolean("low_power_pause_tabs", true)) tab.web.onPause()
        }
        updateTitle()
    }
    private fun savePage(){
        val w=current()?:return
        val formats=arrayOf(
            "Lightweight HTML (.html)",
            "Plain text (.txt)",
            "PDF document (.pdf)",
            "Full page image (.jpg)",
            "Excel table from copied text (.xlsx)"
        )
        val extensions=arrayOf("html","txt","pdf","jpg","xlsx")
        val mimes=arrayOf(
            "text/html",
            "text/plain",
            "application/pdf",
            "image/jpeg",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        )
        val title=(w.title?:"InWorking_Page").replace(Regex("[\\/:*?\"<>|]"),"_").take(70).ifBlank{"InWorking_Page"}
        val pageTimestamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.US).format(Date())
        val timestampedBase = "${title}_$pageTimestamp"

        AlertDialog.Builder(this).setTitle("Save Page — انتخاب فرمت")
            .setItems(formats){_,which->
                val fileName="$timestampedBase.${extensions[which]}"
                if(extensions[which]=="pdf"){
                    try {
                        val printCss = "(function(){var id='inworking-savepage-print-spacing';var old=document.getElementById(id);if(old)old.remove();var st=document.createElement('style');st.id=id;st.textContent='@page{margin:0!important;}html,body{margin:0!important;padding:0!important;}';(document.head||document.documentElement).appendChild(st);return true;})()"
                        w.evaluateJavascript(printCss) {
                            try {
                                val pm=getSystemService(PRINT_SERVICE) as PrintManager
                                pm.print(fileName.removeSuffix(".pdf"),w.createPrintDocumentAdapter(fileName),PrintAttributes.Builder().setMediaSize(PrintAttributes.MediaSize.ISO_A4).setResolution(PrintAttributes.Resolution("sbb", "InWorking PDF", 300, 300)).setMinMargins(PrintAttributes.Margins.NO_MARGINS).build())
                            } catch(e:Exception) { toast("PDF در دسترس نیست: ${e.message}") }
                        }
                    } catch(e:Exception){toast("PDF در دسترس نیست: ${e.message}")}
                } else {
                    val copiedText = if (extensions[which] == "xlsx") {
                        try {
                            val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                            val clip = clipboard.primaryClip
                            if (clip == null || clip.itemCount == 0) {
                                toast("ابتدا متن موردنظر را کپی کنید؛ سپس Excel را انتخاب کنید")
                                return@setItems
                            }
                            (0 until clip.itemCount).mapNotNull { index ->
                                clip.getItemAt(index).coerceToText(this)?.toString()
                            }.filter { it.isNotEmpty() }.joinToString("\\n")
                        } catch (e: Exception) {
                            toast("خواندن متن کپی‌شده ممکن نشد: ${e.message}")
                            return@setItems
                        }
                    } else null
                    if (extensions[which] == "xlsx" && copiedText.isNullOrBlank()) {
                        toast("متن کپی‌شده‌ای برای ساخت جدول وجود ندارد")
                        return@setItems
                    }
                    pendingPageSave=PendingPageSave(w,extensions[which],fileName,copiedText)
                    val intent=Intent(Intent.ACTION_CREATE_DOCUMENT).apply{addCategory(Intent.CATEGORY_OPENABLE);type=mimes[which];putExtra(Intent.EXTRA_TITLE,fileName)}
                    try{startActivityForResult(intent,pageSaveRequest)}catch(e:Exception){pendingPageSave=null;toast("پنجره Save As باز نشد")}
                }
            }.setNegativeButton("لغو",null).show()
    }
    private fun writePageToUri(item:PendingPageSave,uri:Uri){
        if (item.format == "jpg") { saveFullPageJpeg(item.web, uri); return }
        if (item.format == "xlsx") {
            try {
                writeCopiedTextAsExcel(item.clipboardText.orEmpty(), uri)
            } catch (e: Exception) {
                toast("ساخت فایل Excel ناموفق بود: ${e.message}")
            }
            return
        }
        val script = if(item.format=="txt") {
            """(function(){var t=document.body ? document.body.innerText : document.documentElement.innerText;return (t||'').replace(/^\s+|\s+$/g,'')})()"""
        } else {
            // Keep semantic HTML, links, tables, embedded style blocks and inline styles.
            // Remove heavy media, executable scripts and external resource dependencies.
            """
            (function(){
                var source=document.documentElement;
                if(!source) return JSON.stringify({title:document.title||'InWorking Page',url:location.href||'',html:'<html><body></body></html>'});
                var copy=source.cloneNode(true);
                var remove='script,noscript,iframe,frame,frameset,img,picture,video,audio,source,track,object,embed,applet,canvas';
                copy.querySelectorAll(remove).forEach(function(n){n.remove();});
                copy.querySelectorAll('link').forEach(function(n){
                    var rel=(n.getAttribute('rel')||'').toLowerCase();
                    if(rel.indexOf('stylesheet')>=0 || rel.indexOf('preload')>=0 ||
                       rel.indexOf('prefetch')>=0 || rel.indexOf('preconnect')>=0 ||
                       rel.indexOf('dns-prefetch')>=0 || rel.indexOf('modulepreload')>=0) n.remove();
                });
                copy.querySelectorAll('*').forEach(function(el){
                    Array.from(el.attributes||[]).forEach(function(a){
                        var k=a.name.toLowerCase(), v=(a.value||'').trim().toLowerCase();
                        if(k.indexOf('on')===0 || k==='src' || k==='srcset' ||
                           k==='poster' || k==='background' || k==='data-src' ||
                           k==='data-srcset' || k==='integrity' || k==='crossorigin') {
                            el.removeAttribute(a.name);
                        }
                        if((k==='href' || k==='action' || k==='formaction') && v.indexOf('javascript:')===0){
                            el.removeAttribute(a.name);
                        }
                    });
                });
                var head=copy.querySelector('head');
                if(head){
                    var charset=head.querySelector('meta[charset]');
                    if(!charset){charset=document.createElement('meta');charset.setAttribute('charset','UTF-8');head.insertBefore(charset,head.firstChild);}
                    var title=head.querySelector('title');
                    if(!title){title=document.createElement('title');head.appendChild(title);}
                    title.textContent=document.title||'InWorking Page';
                    var base=head.querySelector('base');
                    if(!base){base=document.createElement('base');head.insertBefore(base,head.firstChild);}
                    base.setAttribute('href',location.href||'');
                    var spacing=head.querySelector('#inworking-saved-page-spacing');
                    if(!spacing){spacing=document.createElement('style');spacing.id='inworking-saved-page-spacing';head.appendChild(spacing);}
                    spacing.textContent='html,body{margin:0!important;padding:0!important;}';
                }
                var html='<!doctype html>\\n'+copy.outerHTML;
                return JSON.stringify({title:document.title||'InWorking Page',url:location.href||'',html:html});
            })()
            """.trimIndent()
        }
        item.web.evaluateJavascript(script) { encoded ->
            try {
                val callbackValue = encoded?.let {
                    org.json.JSONTokener(it).nextValue()?.toString().orEmpty()
                }.orEmpty()
                val output = if(item.format=="txt") callbackValue else {
                    val payload = org.json.JSONObject(callbackValue)
                    payload.optString("html", "")
                }
                if(output.isBlank()) throw IllegalStateException("محتوای صفحه خالی است")
                contentResolver.openOutputStream(uri)?.bufferedWriter(Charsets.UTF_8)?.use {
                    it.write(output)
                } ?: throw IllegalStateException("فایل مقصد باز نشد")
                val sizeKb=(output.toByteArray(Charsets.UTF_8).size+1023)/1024
                toast(if(item.format=="txt") "متن صفحه ذخیره شد" else "HTML سبک ذخیره شد (${sizeKb} KB)")
            } catch(e:Exception) {
                toast("ذخیره ناموفق بود: ${e.message}")
            }
        }
    }
    private fun writeCopiedTextAsExcel(copiedText: String, uri: Uri) {
        val rows = copiedText.replace("\r\n", "\n").replace('\r', '\n')
            .split('\n')
            .filter { it.isNotBlank() }
            .map { line -> line.split('\t').map { it.trimEnd() } }
        if (rows.isEmpty()) throw IllegalStateException("متن کپی‌شده خالی است")

        fun xml(value: String): String = buildString {
            value.forEach { ch ->
                when (ch) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    '\'' -> append("&apos;")
                    else -> if (ch == '\t' || ch == '\n' || ch == '\r' || ch.code >= 0x20) append(ch)
                }
            }
        }
        fun columnName(index: Int): String {
            var n = index + 1
            val result = StringBuilder()
            while (n > 0) {
                val rem = (n - 1) % 26
                result.insert(0, ('A'.code + rem).toChar())
                n = (n - 1) / 26
            }
            return result.toString()
        }

        val sheet = StringBuilder()
        sheet.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sheet.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetViews><sheetView workbookViewId="0"/></sheetViews><sheetFormatPr defaultRowHeight="18"/><sheetData>""")
        rows.forEachIndexed { rowIndex, cells ->
            sheet.append("""<row r="${rowIndex + 1}">""")
            cells.forEachIndexed { colIndex, value ->
                val ref = columnName(colIndex) + (rowIndex + 1)
                sheet.append("""<c r="$ref" t="inlineStr"><is><t xml:space="preserve">${xml(value)}</t></is></c>""")
            }
            sheet.append("</row>")
        }
        sheet.append("</sheetData></worksheet>")

        val entries = linkedMapOf(
            "[Content_Types].xml" to """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types"><Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/><Default Extension="xml" ContentType="application/xml"/><Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/><Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/></Types>""",
            "_rels/.rels" to """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/></Relationships>""",
            "xl/workbook.xml" to """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><bookViews><workbookView/></bookViews><sheets><sheet name="Copied Text" sheetId="1" r:id="rId1"/></sheets></workbook>""",
            "xl/_rels/workbook.xml.rels" to """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/></Relationships>""",
            "xl/worksheets/sheet1.xml" to sheet.toString()
        )

        val output = contentResolver.openOutputStream(uri)
            ?: throw IllegalStateException("فایل مقصد باز نشد")
        output.use { raw ->
            ZipOutputStream(BufferedOutputStream(raw)).use { zip ->
                entries.forEach { (name, content) ->
                    zip.putNextEntry(ZipEntry(name))
                    zip.write(content.toByteArray(Charsets.UTF_8))
                    zip.closeEntry()
                }
            }
        }
        val cellCount = rows.sumOf { it.size }
        toast("فایل Excel ذخیره شد: ${rows.size} ردیف و $cellCount خانه")
    }

    private fun saveFullPageJpeg(web: WebView, uri: Uri) {
        web.evaluateJavascript("Math.max(document.documentElement ? document.documentElement.scrollHeight : 0, document.body ? document.body.scrollHeight : 0)") { value ->
            try {
                val cssHeight = value?.trim()?.toDoubleOrNull()?.toInt() ?: 0
                val width = web.width
                if (cssHeight <= 0 || width <= 0) throw IllegalStateException("ابعاد صفحه قابل‌خواندن نیست")
                val fullHeight = (cssHeight * web.scale).toInt().coerceAtLeast(web.height)
                val reduction = minOf(1f, 16000f / fullHeight.toFloat(), 12000f / width.toFloat())
                val bitmapWidth = (width * reduction).toInt().coerceAtLeast(1)
                val bitmapHeight = (fullHeight * reduction).toInt().coerceAtLeast(1)
                val oldParams = web.layoutParams
                val oldScrollY = web.scrollY
                val bitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
                try {
                    web.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(fullHeight, View.MeasureSpec.EXACTLY))
                    web.layout(0, 0, width, fullHeight)
                    val canvas = android.graphics.Canvas(bitmap)
                    canvas.scale(reduction, reduction)
                    web.draw(canvas)
                    contentResolver.openOutputStream(uri)?.use { stream ->
                        if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 88, stream)) throw IllegalStateException("تبدیل تصویر JPG ناموفق بود")
                    } ?: throw IllegalStateException("فایل مقصد باز نشد")
                    toast(if (reduction < 1f) "تصویر تمام‌صفحه JPG ذخیره شد (با کاهش اندازه برای پایداری)" else "تصویر تمام‌صفحه JPG ذخیره شد")
                } finally {
                    bitmap.recycle(); web.layoutParams = oldParams; web.requestLayout(); web.post { web.scrollTo(0, oldScrollY) }
                }
            } catch (e: Exception) { toast("ذخیره JPG ناموفق بود: ${e.message}") }
        }
    }

    private fun downloads(){ startActivity(Intent(this, DownloadActivity::class.java)) }
    private fun copy(){ val cm=getSystemService(CLIPBOARD_SERVICE) as ClipboardManager;cm.setPrimaryClip(ClipData.newPlainText("URL",current()?.url?:address.text.toString()));toast("نشانی کپی شد") }
    private fun paste() {
        val cm = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        if (!cm.hasPrimaryClip()) {
            toast("متنی برای جای‌گذاری در حافظه موقت نیست")
            return
        }
        val pasted = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
        // current() already returns the active WebView.
        val web: WebView? = current()
        if (web != null) {
            val jsValue = org.json.JSONObject.quote(pasted)
            val script = """
                (function(){
                    var e=document.activeElement;
                    if(!e) return false;
                    var tag=(e.tagName||'').toLowerCase();
                    var editable=(tag==='textarea') ||
                        (tag==='input' && !['button','submit','checkbox','radio','file','reset','image'].includes((e.type||'').toLowerCase())) ||
                        e.isContentEditable;
                    if(!editable) return false;
                    if(e.isContentEditable){ e.focus(); document.execCommand('insertText',false,$jsValue); }
                    else {
                        var start=(typeof e.selectionStart==='number')?e.selectionStart:e.value.length;
                        var end=(typeof e.selectionEnd==='number')?e.selectionEnd:e.value.length;
                        e.setRangeText($jsValue,start,end,'end');
                    }
                    e.dispatchEvent(new Event('input',{bubbles:true}));
                    e.dispatchEvent(new Event('change',{bubbles:true}));
                    return true;
                })();
            """.trimIndent()
            web.evaluateJavascript(script) { result: String? ->
                if (result != "true") pasteIntoNativeField(pasted)
            }
            return
        }
        pasteIntoNativeField(pasted)
    }

    private fun pasteIntoNativeField(pasted: String) {
        val target = lastFocusedEditText?.takeIf { it.isShown && it.isEnabled } ?: address
        val oldText = target.text.toString()
        val start = (target.selectionStart.takeIf { it >= 0 } ?: oldText.length).coerceIn(0, oldText.length)
        val end = (target.selectionEnd.takeIf { it >= 0 } ?: start).coerceIn(start, oldText.length)
        target.setText(oldText.substring(0, start) + pasted + oldText.substring(end))
        target.setSelection((start + pasted.length).coerceIn(0, target.text.length))
        target.requestFocus()
        (getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager)
            .showSoftInput(target, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
    }
    private fun textSize() {
        val initial = prefs.getInt("text_size_percent", 100).coerceIn(10, 100)
        val valueLabel = TextView(this).apply {
            text = "اندازه متن: $initial٪"
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(12), dp(12), dp(8))
        }
        val slider = SeekBar(this).apply {
            max = 90
            progress = initial - 10
            contentDescription = "اندازه متن از ۱۰ تا ۱۰۰"
        }
        slider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val preview = (progress + 10).coerceIn(10, 100)
                valueLabel.text = "پیش‌نمایش اندازه متن: $preview٪"
                if (fromUser) tabs.forEach { tab -> tab.web.settings.textZoom = preview }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
            addView(valueLabel, LinearLayout.LayoutParams(-1, -2))
            addView(slider, LinearLayout.LayoutParams(-1, -2))
        }
        AlertDialog.Builder(this)
            .setTitle("Text Size")
            .setView(panel)
            .setNegativeButton("لغو") { _, _ ->
                tabs.forEach { tab -> tab.web.settings.textZoom = initial }
            }
            .setOnCancelListener {
                tabs.forEach { tab -> tab.web.settings.textZoom = initial }
            }
            .setPositiveButton("اعمال") { _, _ ->
                val selected = (slider.progress + 10).coerceIn(10, 100)
                prefs.edit().putInt("text_size_percent", selected).apply()
                tabs.forEach { tab -> tab.web.settings.textZoom = selected }
                current()?.settings?.textZoom = selected
            }
            .show()
    }
    private fun applyPersistentSystemBars() {
        // Never show the status bar. Only the optional Full Screen button may
        // hide the bottom navigation bar temporarily.
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        window.decorView.systemUiVisibility = if (immersiveNavigationEnabled) {
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
        } else {
            View.SYSTEM_UI_FLAG_VISIBLE
        }
    }

    private fun fullscreen() {
        immersiveNavigationEnabled = !immersiveNavigationEnabled
        applyPersistentSystemBars()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyPersistentSystemBars()
    }

    // Compact Row has its own target list. The Send toolbar is included here,
    // while it remains excluded from Hide so it can always restore hidden rows.
    private fun compactRowKeys(): Set<String> = prefs.getStringSet("home_compact_rows", emptySet())?.toSet() ?: emptySet()

    private fun compactBaseHeight(key: String, view: View): Int {
        val defaults = mapOf(
            "top" to 50, "report" to 20, "tabs" to 45, "progress" to 8,
            "media" to 27, "learning" to 27, "news0" to 14, "news1" to 14, "news2" to 14, "news3" to 14,
            "bottom" to 70
        )
        val fallback = defaults[key] ?: ((view.layoutParams?.height ?: dp(40)) / resources.displayMetrics.density).toInt()
        return dp(prefs.getInt("home_${key}_height", fallback).coerceAtLeast(1))
    }

    private fun applyCompactRows() {
        val selected = compactRowKeys()
        val amount = prefs.getInt("home_fine_compact_percent", 100).coerceIn(0, 100)
        homeVisibilityTargets(includeSend = true).forEach { target ->
            val lp = target.view.layoutParams ?: return@forEach
            val base = compactBaseHeight(target.key, target.view)
            val compact = target.key in selected
            // 0 = normal height; 100 = half-height (maximum compact setting).
            lp.height = if (compact) (base * (100 - amount / 2) / 100).coerceAtLeast(dp(7)) else base
            target.view.layoutParams = lp
            if (target.key.startsWith("news")) {
                val index = target.key.removePrefix("news").toIntOrNull() ?: -1
                val ticker = if (index in 0..3) homeNewsRows.getOrNull(index)?.getChildAt(0) as? TextView else null
                ticker?.let {
                    val normalSize = prefs.getInt("home_${target.key}_font", 14).coerceIn(8, 24)
                    it.textSize = if (compact) (normalSize * (100 - amount / 2) / 100f).coerceAtLeast(8f) else normalSize.toFloat()
                    it.includeFontPadding = !compact || amount == 0
                }
            }
        }
        updateNewsPanelHeight()
        homeRootView.requestLayout()
    }

    private fun showFineCompactSettings() {
        val selected = compactRowKeys()
        if (selected.isEmpty()) {
            toast("ابتدا ردیف‌های موردنظر را در Compact انتخاب کنید")
            showHomeCompactSettings()
            return
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(12), dp(22), dp(4))
        }
        val valueLabel = TextView(this).apply {
            gravity = Gravity.CENTER
            textSize = 16f
            setTextColor(Color.rgb(30, 55, 75))
        }
        val slider = SeekBar(this).apply { max = 100; progress = prefs.getInt("home_fine_compact_percent", 100).coerceIn(0, 100) }
        fun updateValue(value: Int) {
            valueLabel.text = "Fine Compact: $value / 100"
            prefs.edit().putInt("home_fine_compact_percent", value).apply()
            applyCompactRows()
        }
        updateValue(slider.progress)
        slider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) { updateValue(progress) }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
        box.addView(valueLabel, LinearLayout.LayoutParams(-1, dp(32)))
        box.addView(slider, LinearLayout.LayoutParams(-1, dp(48)))
        AlertDialog.Builder(this).setTitle("Fine Compact | تنظیم دقیق ارتفاع")
            .setView(box).setPositiveButton("بستن", null)
            .setNeutralButton("عادی (۰)") { _, _ -> slider.progress = 0 }
            .show()
    }

    private fun showHomeCompactSettings() {
        val targets = homeVisibilityTargets(includeSend = true)
        val labels = targets.map { it.title }.toTypedArray()
        val selected = compactRowKeys().toMutableSet()
        val checked = BooleanArray(targets.size) { targets[it].key in selected }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Compact Row | انتخاب ردیف‌های فشرده")
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                val key = targets[which].key
                if (isChecked) selected.add(key) else selected.remove(key)
                prefs.edit().putStringSet("home_compact_rows", selected.toSet()).apply()
                applyCompactRows()
            }
            .setPositiveButton("انتخاب همه", null)
            .setNegativeButton("عدم انتخاب همه", null)
            .setNeutralButton("بستن", null)
            .create()
        dialog.setOnShowListener {
            fun updateSelection(selectAll: Boolean) {
                selected.clear()
                if (selectAll) targets.forEach { selected.add(it.key) }
                prefs.edit().putStringSet("home_compact_rows", selected.toSet()).apply()
                targets.indices.forEach { index -> dialog.listView.setItemChecked(index, selectAll) }
                applyCompactRows()
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { updateSelection(true) }
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener { updateSelection(false) }
        }
        dialog.show()
    }

    private fun recordHistory(url: String) {
        if (url.isBlank() || url == "about:blank") return
        val list = readRecords("history")
        val now = System.currentTimeMillis()
        val title = tabs.firstOrNull { it.web === current() }?.title.orEmpty()
        val item = org.json.JSONObject().put("url", url).put("title", title).put("time", now)
        val updated = mutableListOf<org.json.JSONObject>()
        updated.add(item)
        list.filter { it.optString("url") != url }.take(149).forEach { updated.add(it) }
        writeRecords("history", updated)
    }

    private fun readRecords(key: String): MutableList<org.json.JSONObject> {
        val raw = prefs.getString(key, "") ?: ""
        val result = mutableListOf<org.json.JSONObject>()
        if (raw.isBlank()) return result
        try {
            val arr = org.json.JSONArray(raw)
            for (i in 0 until arr.length()) result.add(arr.getJSONObject(i))
        } catch (_: Exception) {
            // Migrate the earlier newline-separated URL format.
            raw.split("\\n").filter { it.isNotBlank() }.forEach { url ->
                result.add(org.json.JSONObject().put("url", url).put("title", Uri.parse(url).host ?: url).put("time", 0L))
            }
        }
        return result
    }

    private fun writeRecords(key: String, records: List<org.json.JSONObject>) {
        val array = org.json.JSONArray()
        records.forEach { array.put(it) }
        prefs.edit().putString(key, array.toString()).apply()
    }

    private fun seedDefaultFavorites() {
        val defaults = listOf(
            "ChatGPT" to "https://chatgpt.com/",
            "GitHub" to "https://github.com/",
            "Internet Archive" to "https://archive.org/",
            "Cloudflare" to "https://www.cloudflare.com/"
        )
        val items = readRecords("favorites")
        val existing = items.map { it.optString("url").trimEnd('/') }.toMutableSet()
        var changed = false
        defaults.forEach { (title, url) ->
            if (existing.add(url.trimEnd('/'))) {
                items.add(org.json.JSONObject().put("url", url).put("title", title).put("time", 0L))
                changed = true
            }
        }
        if (changed) writeRecords("favorites", items.take(300))
    }

    private fun addFavorite() {
        val url = current()?.url?.takeIf { it.isNotBlank() && it != "about:blank" } ?: return
        val items = readRecords("favorites")
        if (items.none { it.optString("url") == url }) {
            items.add(0, org.json.JSONObject().put("url", url).put("title", current()?.title ?: Uri.parse(url).host))
            writeRecords("favorites", items.take(300))
            toast("نشانک ذخیره شد")
        } else toast("این صفحه قبلاً ذخیره شده است")
    }

    private fun showFavorites() {
        val items = readRecords("favorites")
        if (items.isEmpty()) {
            AlertDialog.Builder(this).setTitle("نشانک‌ها").setMessage("هنوز نشانی ذخیره نشده است.")
                .setPositiveButton("افزودن صفحه فعلی") { _, _ -> addFavorite() }
                .setNegativeButton("بستن", null).show()
            return
        }
        val labels = items.map { it.optString("title").ifBlank { Uri.parse(it.optString("url")).host ?: it.optString("url") } }.toTypedArray()
        AlertDialog.Builder(this).setTitle("نشانک‌ها")
            .setItems(labels) { _, index -> address.setText(items[index].optString("url")); navigate() }
            .setPositiveButton("افزودن صفحه فعلی") { _, _ -> addFavorite() }
            .setNeutralButton("حذف نشانک‌ها") { _, _ ->
                AlertDialog.Builder(this).setMessage("همه نشانک‌ها حذف شوند؟")
                    .setPositiveButton("حذف") { _, _ -> prefs.edit().remove("favorites").apply(); toast("نشانک‌ها حذف شدند") }
                    .setNegativeButton("لغو", null).show()
            }.setNegativeButton("بستن", null).show()
    }

    private fun showHistory() {
        val items = readRecords("history")
        if (items.isEmpty()) {
            AlertDialog.Builder(this).setTitle("History").setMessage("تاریخچه خالی است.")
                .setPositiveButton("باشه", null).show()
            return
        }
        val labels = items.map { item ->
            val url = item.optString("url")
            val hostName = Uri.parse(url).host ?: url
            val stamp = item.optLong("time", 0L)
            val date = if (stamp > 0L) dateFormat.format(java.util.Date(stamp)) else "تاریخ نامشخص"
            val kind = if (url.startsWith("https://")) "HTTPS" else if (url.startsWith("http://")) "HTTP" else "محلی"
            "$date  •  $kind\n$hostName"
        }.toTypedArray()
        AlertDialog.Builder(this).setTitle("History • ${items.size}")
            .setItems(labels) { _, index -> address.setText(items[index].optString("url")); navigate() }
            .setNeutralButton("پاک‌کردن تاریخچه") { _, _ ->
                AlertDialog.Builder(this).setMessage("تاریخچه پاک شود؟")
                    .setPositiveButton("پاک‌کردن") { _, _ -> prefs.edit().remove("history").apply(); toast("تاریخچه پاک شد") }
                    .setNegativeButton("لغو", null).show()
            }.setNegativeButton("بستن", null).show()
    }

    private fun exportFavorites() {
        val items = readRecords("favorites")
        if (items.isEmpty()) { toast("نشانکی برای خروجی وجود ندارد"); return }
        val array = org.json.JSONArray()
        items.forEach { array.put(it) }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
            putExtra(Intent.EXTRA_TITLE, "InWorking_Bookmarks.json")
        }
        try {
            pendingExportJson = array.toString(2)
            startActivityForResult(intent, documentExportRequest)
        } catch (_: Exception) {
            pendingExportJson = null
            toast("ساخت فایل خروجی ممکن نشد")
        }
    }
    private var pendingExportJson: String? = null

    private fun chooseFont() {
        val fonts = arrayOf("خودکار؛ تشخیص زبان صفحه", "پیش‌فرض دستگاه", "فارسی", "تایلندی", "هندی", "چینی", "فرانسوی", "آمریکایی", "کره‌ای")
        val files = arrayOf("", "__device__", "Persian.ttf", "Thai.ttf", "Hindi.ttf", "Chinese.ttf", "French.ttf", "American.ttf", "Korean.ttf")
        AlertDialog.Builder(this).setTitle("فونت صفحه‌ها").setItems(fonts) { _, index ->
            prefs.edit().putString("web_font", files[index]).apply()
            applyWebFont(current())
            toast(if (index == 1) "فونت پیش‌فرض دستگاه فعال شد" else if (index == 0) "انتخاب خودکار فونت فعال شد" else "فونت ${fonts[index]} فعال شد")
        }.show()
    }

    private fun applyWebFont(web: WebView?) {
        // A manually selected font wins. If the user leaves the setting on the
        // device default, select the bundled local font from the page language
        // or the scripts actually present in its text.
        val selectedFile = prefs.getString("web_font", "") ?: ""
        if (selectedFile == "__device__") {
            web?.evaluateJavascript("document.getElementById('inworking-user-font')?.remove()", null)
            return
        }
        val js = """(function(){
            const selected = ${org.json.JSONObject.quote(selectedFile)};
            const lang = (document.documentElement.lang || navigator.language || '').toLowerCase();
            const sample = ((document.body && document.body.innerText) || '').slice(0, 16000);
            let file = selected;
            if (!file) {
                if (/^(fa|ar|ur)(-|$)/.test(lang) || /[\u0600-\u06ff\ufb50-\ufeff]/.test(sample)) file = 'Persian.ttf';
                else if (/^th(-|$)/.test(lang) || /[\u0e00-\u0e7f]/.test(sample)) file = 'Thai.ttf';
                else if (/^(hi|mr|ne)(-|$)/.test(lang) || /[\u0900-\u097f\ua8e0-\ua8ff]/.test(sample)) file = 'Hindi.ttf';
                else if (/^zh(-|$)/.test(lang) || /[\u3400-\u4dbf\u4e00-\u9fff\uf900-\ufaff]/.test(sample)) file = 'Chinese.ttf';
                else if (/^ko(-|$)/.test(lang) || /[\uac00-\ud7af\u1100-\u11ff]/.test(sample)) file = 'Korean.ttf';
                else if (/^fr(-|$)/.test(lang)) file = 'French.ttf';
                else if (/^(en|en-|$)/.test(lang) || /[\u0000-\u024f]/.test(sample)) file = 'American.ttf';
            }
            const old = document.getElementById('inworking-user-font');
            if (!file) { if (old) old.remove(); return; }
            const allowed = ['Persian.ttf','Thai.ttf','Hindi.ttf','Chinese.ttf','French.ttf','American.ttf','Korean.ttf'];
            if (!allowed.includes(file)) return;
            let style = old;
            if (!style) { style = document.createElement('style'); style.id = 'inworking-user-font'; (document.head || document.documentElement).appendChild(style); }
            style.textContent = "@font-face{font-family:'InWorkingUserFont';src:url('https://inworking-assets.local/" + file + "') format('truetype');font-display:swap} body{font-family:'InWorkingUserFont',sans-serif !important}";
        })()""".trimIndent()
        web?.evaluateJavascript(js, null)
    }


    private fun updateProjectReport(message: String) {
        val cleanMessage = message.replace('\n', ' ').trim()
        if (cleanMessage.isBlank()) return
        runOnUiThread {
            if (!::projectReportText.isInitialized) return@runOnUiThread
            if (!projectReportHistoryLoaded) {
                prefs.getString("project_report_history", "").orEmpty()
                    .split('\n').filter { it.isNotBlank() }.takeLast(80)
                    .forEach { projectReportHistory.addLast(it) }
                projectReportHistoryLoaded = true
            }
            // Preserve chronological activity history and show the latest event immediately.
            if (projectReportHistory.lastOrNull() != cleanMessage) {
                projectReportHistory.addLast(cleanMessage)
                while (projectReportHistory.size > 80) projectReportHistory.removeFirst()
                prefs.edit().putString("project_report_history", projectReportHistory.joinToString("\n")).apply()
            }
            projectReportIndex = 0
            projectReportText.text = "گزارش: $cleanMessage"
            projectReportText.isSelected = true

            // Show only the report text over the page for four seconds; no report bar is created.
            transientReportView?.let { strip ->
                strip.text = cleanMessage
                strip.visibility = View.VISIBLE
                transientReportHideTask?.let { projectReportHandler.removeCallbacks(it) }
                val hideTask = Runnable { strip.visibility = View.GONE; strip.text = "" }
                transientReportHideTask = hideTask
                projectReportHandler.postDelayed(hideTask, 3_000L)
            }
        }
    }

    private fun showProjectReportHistory() {
        if (projectReportHistory.isEmpty()) {
            toast("هنوز گزارشی ثبت نشده است")
            return
        }
        val report = projectReportHistory.toList().asReversed().joinToString("\n\n")
        AlertDialog.Builder(this)
            .setTitle("گزارش کارها، نتایج و ارتباطات")
            .setMessage(report)
            .setPositiveButton("بستن", null)
            .setNeutralButton("پاک‌کردن تاریخچه") { _, _ ->
                projectReportHistory.clear()
                prefs.edit().remove("project_report_history").apply()
                projectReportIndex = 0
                projectReportText.text = "گزارش: تاریخچه پاک شد"
            }
            .show()
    }

    private fun setBuildIndicator(state: String, label: String) {
        latestBuildState = state
        if (!::buildStatusBadge.isInitialized) return
        val color = when (state) {
            "success" -> Color.rgb(35, 145, 75)
            "failure", "timed_out", "action_required" -> Color.rgb(205, 55, 55)
            "in_progress", "queued", "requested", "waiting", "pending" -> Color.rgb(205, 145, 20)
            else -> Color.GRAY
        }
        buildStatusBadge.setTextColor(color)
        buildStatusBadge.text = "● $label"
        buildStatusBadge.contentDescription = "وضعیت آخرین Build: $label"
    }

    private fun configureGitHubBuild() {
        val owner = EditText(this).apply {
            hint = "GitHub owner (نام کاربری یا سازمان)"
            setSingleLine(true)
            setText(prefs.getString("github_owner", ""))
        }
        val repo = EditText(this).apply {
            hint = "Repository name"
            setSingleLine(true)
            setText(prefs.getString("github_repo", ""))
        }
        val token = EditText(this).apply {
            hint = "توکن GitHub (برای مخزن خصوصی؛ برای عمومی اختیاری)"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), 0)
            addView(owner)
            addView(repo)
            addView(token)
        }
        AlertDialog.Builder(this)
            .setTitle("اتصال گزارش Build به GitHub")
            .setMessage("نام مالک و مخزن را وارد کنید. برای مخزن عمومی توکن لازم نیست؛ برای مخزن خصوصی توکن با دسترسی خواندن Actions لازم است. برای امنیت، توکن فقط تا زمان بسته‌شدن برنامه در حافظه نگهداری می‌شود.")
            .setView(box)
            .setPositiveButton("ذخیره و بررسی") { _, _ ->
                val o = owner.text.toString().trim()
                val r = repo.text.toString().trim()
                val t = token.text.toString().trim()
                if (o.isBlank() || r.isBlank()) {
                    toast("نام مالک و مخزن الزامی است")
                } else {
                    prefs.edit().putString("github_owner", o).putString("github_repo", r).apply()
                    githubTokenForSession = t.ifBlank { null }
                    updateProjectReport("تنظیمات GitHub ذخیره شد؛ در حال دریافت نتیجه واقعی Actions")
                    refreshGitHubBuildStatus()
                }
            }
            .setNeutralButton("پاک‌کردن اتصال") { _, _ ->
                prefs.edit().remove("github_owner").remove("github_repo").apply()
                githubTokenForSession = null
                latestBuildUrl = null
                latestBuildSummary = "اتصال GitHub تنظیم نشده است"
                setBuildIndicator("unknown", "تنظیم‌نشده")
                updateProjectReport("اتصال GitHub پاک شد")
            }
            .setNegativeButton("انصراف", null)
            .show()
    }

    private fun refreshGitHubBuildStatus() {
        val owner = prefs.getString("github_owner", "").orEmpty().trim()
        val repo = prefs.getString("github_repo", "").orEmpty().trim()
        if (owner.isBlank() || repo.isBlank() || githubRequestRunning) {
            if (owner.isBlank() || repo.isBlank()) setBuildIndicator("unknown", "تنظیم‌نشده")
            return
        }
        githubRequestRunning = true
        githubExecutor.execute {
            var connection: HttpURLConnection? = null
            try {
                val api = URL("https://api.github.com/repos/${Uri.encode(owner)}/${Uri.encode(repo)}/actions/runs?per_page=1")
                connection = (api.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 12000
                    readTimeout = 12000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                    setRequestProperty("User-Agent", "InWorking-Android")
                    githubTokenForSession?.takeIf { it.isNotBlank() }
                        ?.let { setRequestProperty("Authorization", "Bearer $it") }
                }
                val code = connection.responseCode
                val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    val message = try { org.json.JSONObject(body).optString("message", "HTTP $code") } catch (_: Exception) { "HTTP $code" }
                    runOnUiThread {
                        latestBuildSummary = "دریافت نتیجه ناموفق: $message (HTTP $code)"
                        setBuildIndicator("unknown", "خطای API")
                        updateProjectReport("دریافت نتیجه GitHub ناموفق بود: $message")
                    }
                } else {
                    val runs = org.json.JSONObject(body).optJSONArray("workflow_runs")
                    if (runs == null || runs.length() == 0) {
                        runOnUiThread {
                            latestBuildSummary = "هنوز هیچ اجرای GitHub Actions برای این مخزن ثبت نشده است"
                            latestBuildUrl = null
                            setBuildIndicator("unknown", "بدون اجرا")
                            updateProjectReport("هنوز اجرای GitHub Actions پیدا نشد")
                        }
                    } else {
                        val run = runs.getJSONObject(0)
                        val status = run.optString("status", "unknown")
                        val conclusion = run.optString("conclusion", "")
                        val state = if (status == "completed" && conclusion.isNotBlank() && conclusion != "null") conclusion else status
                        val number = run.optInt("run_number", 0)
                        val branch = run.optString("head_branch", "—")
                        val sha = run.optString("head_sha", "").take(7)
                        val url = run.optString("html_url", "")
                        val created = run.optString("created_at", "")
                        val workflow = run.optString("name", "GitHub Actions")
                        val summary = "$workflow | اجرا #$number | شاخه $branch | Commit $sha | وضعیت $state | $created"
                        runOnUiThread {
                            latestBuildSummary = summary
                            latestBuildUrl = url.takeIf { it.startsWith("https://github.com/") }
                            val label = when (state) {
                                "success" -> "موفق"
                                "failure", "timed_out", "action_required" -> "ناموفق"
                                "in_progress" -> "درحال اجرا"
                                "queued", "requested", "waiting", "pending" -> "در صف"
                                "cancelled" -> "لغوشده"
                                "skipped" -> "ردشده"
                                else -> state
                            }
                            setBuildIndicator(state, label)
                            updateProjectReport("آخرین Build واقعی GitHub: $label؛ اجرا #$number؛ شاخه $branch")
                        }
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    latestBuildSummary = "خطا در ارتباط با GitHub: ${e.message ?: "اتصال برقرار نشد"}"
                    setBuildIndicator("unknown", "بدون اتصال")
                    updateProjectReport("ارتباط با GitHub برقرار نشد")
                }
            } finally {
                connection?.disconnect()
                githubRequestRunning = false
            }
        }
    }

    private fun showLatestBuildDetails() {
        val builder = AlertDialog.Builder(this).setTitle("نتیجه واقعی GitHub Actions")
            .setMessage(latestBuildSummary)
            .setPositiveButton("به‌روزرسانی") { _, _ -> refreshGitHubBuildStatus() }
            .setNegativeButton("بستن", null)
        val url = latestBuildUrl
        if (!url.isNullOrBlank()) {
            builder.setNeutralButton("مشاهده در GitHub") { _, _ ->
                try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                catch (_: Exception) { toast("بازکردن GitHub ممکن نشد") }
            }
        } else {
            builder.setNeutralButton("تنظیم مخزن") { _, _ -> configureGitHubBuild() }
        }
        builder.show()
    }


    private fun openCloudflarePage(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: Exception) { toast("بازکردن صفحه Cloudflare ممکن نشد") }
    }

    private val aiTokenKeyAlias = "InWorkingAiAccessTokenKey"
    @Volatile private var aiTokenStorageStatus: String = "وضعیت توکن هنوز بررسی نشده است"


    /**
     * Stores APP_ACCESS_TOKEN encrypted with an Android Keystore AES-GCM key.
     * The raw token is never written to SharedPreferences.
     */
    private fun saveAiTokenSecurely(token: String): Boolean {
        return try {
            val keyStore = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val secretKey: SecretKey = if (keyStore.containsAlias(aiTokenKeyAlias)) {
                (keyStore.getKey(aiTokenKeyAlias, null) as SecretKey)
            } else {
                val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                generator.init(
                    KeyGenParameterSpec.Builder(
                        aiTokenKeyAlias,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setRandomizedEncryptionRequired(true)
                        .build()
                )
                generator.generateKey()
            }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
            prefs.edit()
                .putString("ai_token_iv", android.util.Base64.encodeToString(cipher.iv, android.util.Base64.NO_WRAP))
                .putString("ai_token_ciphertext", android.util.Base64.encodeToString(encrypted, android.util.Base64.NO_WRAP))
                .apply()
            aiAccessTokenForSession = token
            aiTokenStorageStatus = "توکن با موفقیت و به‌صورت رمزگذاری‌شده ذخیره شد."
            true
        } catch (e: Exception) {
            aiTokenStorageStatus = "ذخیره امن توکن ناموفق بود: ${e.javaClass.simpleName}"
            false
        }
    }

    /**
     * Loads the encrypted APP_ACCESS_TOKEN without deleting damaged data.
     * A missing Keystore key or failed authentication is surfaced to the UI
     * so the user can enter the same token again.
     */
    private fun loadAiTokenSecurely(): String? {
        val ivText = prefs.getString("ai_token_iv", null)
        val encryptedText = prefs.getString("ai_token_ciphertext", null)
        if (ivText.isNullOrBlank() && encryptedText.isNullOrBlank()) {
            aiTokenStorageStatus = "هیچ APP_ACCESS_TOKEN ذخیره‌شده‌ای پیدا نشد. اگر برنامه تازه نصب شده، توکن را دوباره وارد کنید."
            return null
        }
        if (ivText.isNullOrBlank() || encryptedText.isNullOrBlank()) {
            aiTokenStorageStatus = "اطلاعات رمزگذاری توکن ناقص است؛ APP_ACCESS_TOKEN را دوباره وارد و ذخیره کنید."
            return null
        }
        return try {
            val keyStore = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val secretKey = keyStore.getKey(aiTokenKeyAlias, null) as? SecretKey
            if (secretKey == null) {
                aiTokenStorageStatus = "کلید امن قبلی در Android Keystore پیدا نشد. توکن قبلی قابل بازیابی نیست؛ همان APP_ACCESS_TOKEN را دوباره وارد کنید. داده رمزگذاری‌شده پاک نشده است."
                return null
            }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val iv = android.util.Base64.decode(ivText, android.util.Base64.NO_WRAP)
            val encrypted = android.util.Base64.decode(encryptedText, android.util.Base64.NO_WRAP)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
            val restored = cipher.doFinal(encrypted).toString(Charsets.UTF_8).takeIf { it.isNotBlank() }
            if (restored == null) {
                aiTokenStorageStatus = "توکن ذخیره‌شده خالی یا نامعتبر است؛ آن را دوباره وارد کنید."
            } else {
                aiTokenStorageStatus = "APP_ACCESS_TOKEN از حافظه امن بازیابی شد."
            }
            restored
        } catch (e: Exception) {
            aiTokenStorageStatus = "بازیابی توکن از حافظه امن ناموفق بود (${e.javaClass.simpleName}). همان توکن را دوباره وارد و ذخیره کنید."
            null
        }
    }

    private fun clearAiTokenSecurely() {
        prefs.edit().remove("ai_token_iv").remove("ai_token_ciphertext").apply()
        aiAccessTokenForSession = null
        try {
            val keyStore = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (keyStore.containsAlias(aiTokenKeyAlias)) keyStore.deleteEntry(aiTokenKeyAlias)
        } catch (_: Exception) { }
    }

    /** Expand Cloudflare-related dialogs to the largest usable app-window area. */
    private fun expandCloudflareDialog(dialog: AlertDialog, expandWindow: Boolean = true) {
        fun outline(view: View) {
            when (view) {
                is EditText -> {
                    view.background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(Color.WHITE); setStroke(dp(1), Color.rgb(105, 125, 145)); cornerRadius = dp(5).toFloat()
                    }
                    view.setPadding(dp(8), view.paddingTop.coerceAtLeast(dp(5)), dp(8), view.paddingBottom.coerceAtLeast(dp(5)))
                }
                is Button -> {
                    view.background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(Color.rgb(248, 250, 252)); setStroke(dp(1), Color.rgb(90, 115, 140)); cornerRadius = dp(5).toFloat()
                    }
                }
                is TextView -> if (view.isClickable || view.isFocusable) {
                    view.background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(Color.rgb(248, 250, 252)); setStroke(dp(1), Color.rgb(105, 125, 145)); cornerRadius = dp(5).toFloat()
                    }
                }
                is ViewGroup -> for (i in 0 until view.childCount) outline(view.getChildAt(i))
            }
        }
        if (expandWindow) {
            dialog.window?.let { window ->
                window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            }
        }
        dialog.window?.decorView?.let { outline(it) }
    }

    private fun configureAiBridge() {
        val endpoint = EditText(this).apply {
            hint = "https://inworking-bridge.matlabyab.workers.dev"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            setText(prefs.getString("ai_worker_url", "https://inworking-bridge.matlabyab.workers.dev"))
        }
        val accessToken = EditText(this).apply {
            hint = "APP_ACCESS_TOKEN"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setText(aiAccessTokenForSession.orEmpty())
        }
        val tokenStatusView = TextView(this).apply {
            text = aiTokenStorageStatus
            textSize = 12f
            setTextColor(if (aiAccessTokenForSession.isNullOrBlank()) Color.rgb(150, 65, 20) else Color.rgb(35, 110, 65))
            setPadding(0, dp(4), 0, dp(7))
        }
        val actionRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        actionRow.addView(button("Worker Secrets", 13f, Color.rgb(255, 229, 130)) {
            openCloudflarePage("https://dash.cloudflare.com/?to=/:account/workers-and-pages")
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        actionRow.addView(button("Workers", 13f, Color.rgb(255, 205, 145)) {
            openCloudflarePage("https://dash.cloudflare.com/")
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        actionRow.addView(button("Show/Hide Token", 11f, Color.rgb(220, 235, 245)) {
            val showing = accessToken.transformationMethod !is android.text.method.PasswordTransformationMethod
            accessToken.transformationMethod = if (showing) android.text.method.PasswordTransformationMethod.getInstance()
                else android.text.method.HideReturnsTransformationMethod.getInstance()
            accessToken.setSelection(accessToken.text.length)
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        val requestTitle = TextView(this).apply {
            text = "Your Request (درخواست شما)"
            textSize = 16f
            setTextColor(Color.rgb(20, 52, 76))
            setPadding(0, dp(14), 0, dp(5))
        }
        val conversationalRequest = EditText(this).apply {
            hint = "درخواستتان را محاوره‌ای بنویسید؛ مثلاً: لطفاً این خطا را بررسی کن و راه‌حل بده..."
            minLines = 8
            maxLines = Int.MAX_VALUE
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(10), dp(9), dp(10), dp(9))
            isVerticalScrollBarEnabled = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
        }
        val sendRequestButton = button("Send Request", 14f, Color.rgb(255, 229, 130)) {
            val message = conversationalRequest.text.toString().trim()
            if (message.isBlank()) {
                conversationalRequest.error = "درخواستتان را بنویسید"
            } else {
                val requestUrl = endpoint.text.toString().trim().trimEnd('/')
                val requestToken = accessToken.text.toString().trim()
                val requestUri = runCatching { Uri.parse(requestUrl) }.getOrNull()
                if (requestUri == null || requestUri.scheme != "https" || requestUri.host.isNullOrBlank()) {
                    endpoint.error = "نشانی معتبر HTTPS برای Worker وارد کنید"
                } else if (requestToken.isBlank() && aiAccessTokenForSession.isNullOrBlank()) {
                    accessToken.error = "APP_ACCESS_TOKEN را وارد کنید"
                } else {
                    prefs.edit().putString("ai_worker_url", requestUrl).apply()
                    if (requestToken.isNotBlank() && !saveAiTokenSecurely(requestToken)) {
                        toast("ذخیره امن توکن ممکن نشد؛ تنظیمات دستگاه را بررسی کنید")
                        return@button
                    }
                    val confirmDialog = AlertDialog.Builder(this)
                        .setTitle("ارسال درخواست به Cloudflare")
                        .setMessage("درخواست محاوره‌ای شما از طریق Worker به مدل هوش مصنوعی Cloudflare ارسال شود؟")
                        .setPositiveButton("ارسال") { _, _ -> sendAiRequest(message) }
                        .setNegativeButton("انصراف", null)
                        .create()
                    confirmDialog.show()
                    expandCloudflareDialog(confirmDialog)
                }
            }
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), 0)
            addView(endpoint)
            addView(accessToken)
            addView(tokenStatusView)
            addView(actionRow)
            val indexActions = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                setPadding(0, dp(5), 0, dp(5))
                addView(button("Download index.js", 12f, Color.rgb(210, 238, 220)) {
                    showCloudflareIndexManagerForAction(downloadOnly = true)
                }, LinearLayout.LayoutParams(0, dp(46), 1f))
                addView(button("Upload & Replace index.js", 12f, Color.rgb(255, 224, 190)) {
                    showCloudflareIndexManagerForAction(downloadOnly = false)
                }, LinearLayout.LayoutParams(0, dp(46), 1f))
            }
            addView(indexActions)
            addView(requestTitle)
            // Let the request editor consume all remaining dialog height.
            addView(conversationalRequest, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(sendRequestButton, LinearLayout.LayoutParams(-1, dp(44)))
            addView(TextView(this@MainActivity).apply {
                text = "APP_ACCESS_TOKEN پس از ذخیره با Android Keystore رمزگذاری می‌شود. اگر برنامه حذف و دوباره نصب شود یا کلید امن دستگاه از بین برود، ممکن است توکن قبلی قابل بازیابی نباشد؛ در این حالت همان توکن را دوباره وارد کنید. حذف و نصب مجدد برنامه اطلاعات محلی را پاک می‌کند. برای مدیریت حساب، CLOUDFLARE_ACCOUNT_ID و Secret با نام CLOUDFLARE_API_TOKEN را فقط در تنظیمات Worker ثبت کنید؛ کلید مدیریتی را در این برنامه وارد نکنید."
                textSize = 12f
                setTextColor(Color.DKGRAY)
                setPadding(0, dp(8), 0, 0)
            })
        }
        val connectionDialog = AlertDialog.Builder(this)
            .setTitle("اتصال و درخواست Cloudflare")
            .setMessage("Workers AI رایگان؛ ارسال متن محاوره‌ای از کادر Your Request به Worker متصل‌شده.")
            .setView(box)
            .setPositiveButton("ذخیره و آزمایش") { _, _ ->
                val rawUrl = endpoint.text.toString().trim().trimEnd('/')
                val token = accessToken.text.toString().trim()
                val uri = runCatching { Uri.parse(rawUrl) }.getOrNull()
                if (uri == null || uri.scheme != "https" || uri.host.isNullOrBlank()) {
                    toast("نشانی معتبر HTTPS برای Worker وارد کنید")
                } else if (token.isBlank()) {
                    toast("APP_ACCESS_TOKEN الزامی است")
                } else {
                    prefs.edit().putString("ai_worker_url", rawUrl).apply()
                    if (!saveAiTokenSecurely(token)) {
                        toast("ذخیره امن توکن ممکن نشد؛ اتصال آزمایش نشد")
                    } else {
                        testAiBridge()
                    }
                }
            }
            .setNeutralButton("پاک‌کردن اتصال") { _, _ ->
                prefs.edit().remove("ai_worker_url").apply()
                clearAiTokenSecurely()
                updateProjectReport("اتصال دستیار هوشمند و توکن ذخیره‌شده پاک شد")
                toast("اتصال هوشمند پاک شد")
            }
            .setNegativeButton("انصراف", null)
            .create()
        connectionDialog.show()
        expandCloudflareDialog(connectionDialog)
        box.layoutParams = box.layoutParams.apply {
            width = android.view.ViewGroup.LayoutParams.MATCH_PARENT
            height = android.view.ViewGroup.LayoutParams.MATCH_PARENT
        }
        connectionDialog.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
        )
    }

    /** Runs a one-minute authenticated Cloudflare health/keep-alive check.
     * Cloudflare Workers are stateless: this verifies reachability repeatedly,
     * but does not hold a permanent server process or socket open.
     */
    private fun toggleSctConnection() {
        if (sctRunning) {
            sctRunning = false
            sctSessionId++
            sctButton?.apply { text = "Sct"; setBackgroundColor(Color.rgb(255, 239, 180)) }
            updateProjectReport("آزمون یک‌دقیقه‌ای ارتباط Cloudflare متوقف شد")
            toast("Sct متوقف شد")
            return
        }
        val base = prefs.getString("ai_worker_url", "").orEmpty().trimEnd('/')
        val token = aiAccessTokenForSession
        if (base.isBlank() || token.isNullOrBlank()) {
            AlertDialog.Builder(this)
                .setTitle("تنظیم اتصال Cloudflare")
                .setMessage("ابتدا در Setup نشانی Worker و APP_ACCESS_TOKEN را ثبت و اتصال را آزمایش کنید. سپس Sct را بزنید.")
                .setPositiveButton("بازکردن Setup") { _, _ -> setup() }
                .setNegativeButton("بستن", null).show()
            return
        }
        sctRunning = true
        sctSessionId++
        val thisSession = sctSessionId
        sctButton?.apply { text = "Sct…"; setBackgroundColor(Color.rgb(190, 235, 190)) }
        updateProjectReport("Sct: آغاز بررسی و گرم‌نگه‌داشتن ارتباط Cloudflare برای ۶۰ ثانیه")
        toast("بررسی یک‌دقیقه‌ای Cloudflare آغاز شد")
        sctExecutor.execute {
            val startedAt = android.os.SystemClock.elapsedRealtime()
            var successCount = 0
            var failureCount = 0
            var lastError = ""
            while (sctRunning && sctSessionId == thisSession && android.os.SystemClock.elapsedRealtime() - startedAt < 60_000L) {
                var connection: HttpURLConnection? = null
                try {
                    connection = (URL("$base/health").openConnection() as HttpURLConnection).apply {
                        requestMethod = "GET"
                        connectTimeout = 7000
                        readTimeout = 7000
                        setRequestProperty("Authorization", "Bearer $token")
                        setRequestProperty("Accept", "application/json")
                        setRequestProperty("Cache-Control", "no-cache")
                    }
                    val code = connection.responseCode
                    val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                        ?.bufferedReader()?.use { it.readText() }.orEmpty()
                    val healthy = code in 200..299 &&
                        runCatching { org.json.JSONObject(body).optBoolean("ok", false) }.getOrDefault(false)
                    if (healthy) successCount++ else {
                        failureCount++
                        lastError = "HTTP $code"
                    }
                } catch (e: Exception) {
                    failureCount++
                    lastError = e.message ?: "خطای شبکه"
                } finally {
                    connection?.disconnect()
                }
                val elapsed = android.os.SystemClock.elapsedRealtime() - startedAt
                runOnUiThread {
                    if (sctRunning && sctSessionId == thisSession) updateProjectReport("Sct: ${elapsed / 1000}/۶۰ ثانیه؛ پاسخ موفق $successCount؛ ناموفق $failureCount")
                }
                val remaining = 60_000L - (android.os.SystemClock.elapsedRealtime() - startedAt)
                if (remaining > 0 && sctRunning && sctSessionId == thisSession) try { Thread.sleep(minOf(10_000L, remaining)) } catch (_: InterruptedException) { break }
            }
            val wasRunning = sctRunning && sctSessionId == thisSession
            if (wasRunning) sctRunning = false
            runOnUiThread {
                if (sctSessionId != thisSession) return@runOnUiThread
                sctButton?.apply { text = if (wasRunning && successCount > 0) "Sct ✓" else "Sct"; setBackgroundColor(if (wasRunning && successCount > 0) Color.rgb(185, 235, 190) else Color.rgb(255, 239, 180)) }
                if (wasRunning && successCount > 0) {
                    updateProjectReport("بررسی Sct پایان یافت: $successCount پاسخ سالم؛ دستیار برای درخواست‌های بعدی آماده است. Worker اتصال دائمی نگه نمی‌دارد.")
                    toast("Cloudflare پاسخ‌گو است؛ ارتباط آزمایش شد")
                } else {
                    updateProjectReport("Sct: $successCount پاسخ موفق و $failureCount خطا${if (lastError.isNotBlank()) "؛ $lastError" else ""}. اتصال را بررسی کنید.")
                    toast("ارتباط کامل تأیید نشد؛ Setup و اینترنت را بررسی کنید")
                }
            }
        }
    }

    private fun testAiBridge() {
        val base = prefs.getString("ai_worker_url", "").orEmpty().trimEnd('/')
        val token = aiAccessTokenForSession
        if (base.isBlank() || token.isNullOrBlank()) {
            toast("ابتدا پل هوشمند را تنظیم کنید")
            return
        }
        if (aiRequestRunning) return
        aiRequestRunning = true
        updateProjectReport("در حال آزمایش پل هوشمند Cloudflare")
        aiExecutor.execute {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL("$base/health").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 12000
                    readTimeout = 12000
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Accept", "application/json")
                }
                val code = connection.responseCode
                val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                val json = runCatching { org.json.JSONObject(body) }.getOrNull()
                val ok = code in 200..299 && json?.optBoolean("ok", false) == true
                var protocolVersion = ""
                if (ok) {
                    var protocolConnection: HttpURLConnection? = null
                    try {
                        protocolConnection = (URL("$base/v1/protocol").openConnection() as HttpURLConnection).apply {
                            requestMethod = "GET"
                            connectTimeout = 8000
                            readTimeout = 8000
                            setRequestProperty("Authorization", "Bearer $token")
                            setRequestProperty("Accept", "application/json")
                        }
                        val protocolCode = protocolConnection.responseCode
                        val protocolBody = (if (protocolCode in 200..299) protocolConnection.inputStream else protocolConnection.errorStream)
                            ?.bufferedReader()?.use { it.readText() }.orEmpty()
                        if (protocolCode in 200..299) protocolVersion = runCatching {
                            org.json.JSONObject(protocolBody).optString("version", "")
                        }.getOrDefault("")
                    } catch (_: Exception) { } finally { protocolConnection?.disconnect() }
                }
                runOnUiThread {
                    if (ok) {
                        if (protocolVersion == "1.0") {
                            updateProjectReport("اتصال موفق؛ InWorking Protocol 1.0 فعال است")
                            toast("اتصال Cloudflare و Protocol 1.0 موفق بود")
                        } else {
                            updateProjectReport("اتصال Cloudflare موفق است؛ نسخه Worker هنوز Protocol 1.0 را اعلام نمی‌کند")
                            toast("اتصال موفق؛ برای امکانات جدید Worker باید به‌روزرسانی شود")
                        }
                    } else {
                        val serverError = json?.optString("error", "").orEmpty()
                        val detail = when {
                            code == 401 ->
                                "احراز هویت ناموفق است (HTTP 401). Worker انتخاب‌شده پاسخ عمومی Unauthorized می‌دهد؛ بنابراین از این پاسخ به‌تنهایی نمی‌توان فهمید Secret با نام دقیق APP_ACCESS_TOKEN در Worker ثبت/Deploy نشده یا مقدار واردشده در برنامه با آن متفاوت است. مقدار Secret را در همان Worker بررسی کنید و دو مقدار را بدون فاصله اضافی، با رعایت حروف بزرگ و کوچک، یکسان وارد کنید."
                            code == 404 ->
                                "آدرس Worker یا مسیر /health اشتباه است (HTTP 404)"
                            code == 403 ->
                                "دسترسی درخواست توسط Cloudflare رد شده است (HTTP 403)"
                            else -> "آزمایش ناموفق؛ HTTP $code${if (serverError.isNotBlank()) "؛ $serverError" else ""}"
                        }
                        updateProjectReport(detail)
                        toast(detail)
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    updateProjectReport("خطا در اتصال به پل هوشمند: ${e.message ?: "شبکه در دسترس نیست"}")
                    toast("ارتباط با Worker برقرار نشد")
                }
            } finally {
                connection?.disconnect()
                aiRequestRunning = false
            }
        }
    }

    private fun showAiAssistant() {
        val base = prefs.getString("ai_worker_url", "").orEmpty()
        if (base.isBlank() || aiAccessTokenForSession.isNullOrBlank()) {
            AlertDialog.Builder(this)
                .setTitle("دستیار هوشمند هنوز متصل نیست")
                .setMessage("ابتدا نشانی Worker و APP_ACCESS_TOKEN را تنظیم کنید.")
                .setPositiveButton("تنظیم اتصال") { _, _ -> configureAiBridge() }
                .setNegativeButton("بستن", null)
                .show()
            return
        }
        val command = EditText(this).apply {
            hint = "درخواست خود را بنویسید؛ مثلاً این تصویر را به چیدمان Android تبدیل کن"
            minLines = 12
            maxLines = Int.MAX_VALUE
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(10), dp(8), dp(10), dp(8))
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE or
                android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            isVerticalScrollBarEnabled = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
        }
        val attachmentStatus = TextView(this).apply {
            text = buildString {
                append(if (selectedVisionImage == null) "تصویر: انتخاب نشده" else "تصویر: آماده ارسال")
                append("\n")
                append(if (selectedAnalysisFile == null) "فایل: انتخاب نشده" else "فایل: آماده ارسال")
            }
            textSize = 12f
            setTextColor(Color.DKGRAY)
            setPadding(0, dp(7), 0, dp(7))
        }
        cloudflareAttachmentStatus = attachmentStatus
        val chooseImage = button("انتخاب عکس", 12f, Color.rgb(225, 239, 255)) {
            val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "image/*"
            }
            try { startActivityForResult(pick, visionImageRequest) }
            catch (_: Exception) { toast("انتخاب‌گر تصویر در دسترس نیست") }
        }
        val chooseFile = button("انتخاب فایل یا آرشیو", 12f, Color.rgb(235, 231, 255)) {
            val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "*/*"
            }
            try { startActivityForResult(pick, fileAnalysisRequest) }
            catch (_: Exception) { toast("انتخاب‌گر فایل در دسترس نیست") }
        }
        val attachmentRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(chooseImage, LinearLayout.LayoutParams(0, dp(42), 1f))
            addView(chooseFile, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginStart = dp(6) })
        }
        // Cloudflare Answer provides shortcuts to Worker administration without
        // exposing or changing the app's connection URL / APP_ACCESS_TOKEN.
        val workerToolsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(button("Worker Secrets", 11f, Color.rgb(255, 229, 130)) {
                openCloudflarePage("https://dash.cloudflare.com/?to=/:account/workers-and-pages")
            }, LinearLayout.LayoutParams(0, dp(40), 1f))
            addView(button("Workers", 11f, Color.rgb(255, 205, 145)) {
                openCloudflarePage("https://dash.cloudflare.com/")
            }, LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginStart = dp(6) })
            addView(button("پاک‌کردن متن", 11f, Color.rgb(235, 235, 235)) {
                command.text?.clear()
                toast("متن درخواست پاک شد")
            }, LinearLayout.LayoutParams(0, dp(40), 1f).apply { marginStart = dp(6) })
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), 0)
            addView(TextView(this@MainActivity).apply {
                text = "درخواست خود را بنویسید؛ تصویر یا فایل را در صورت نیاز پیوست کنید."
                textSize = 12f
                setTextColor(Color.DKGRAY)
                setPadding(0, dp(2), 0, dp(6))
            }, LinearLayout.LayoutParams(-1, -2))
            addView(command, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(workerToolsRow)
            addView(attachmentRow, LinearLayout.LayoutParams(-1, dp(42)).apply { topMargin = dp(6) })
            addView(attachmentStatus)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Cloudflare Answer | متن، تصویر و فایل")
            .setView(box)
            .setPositiveButton("Send Request / ارسال برای بررسی", null)
            .setNegativeButton("بستن", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val text = command.text.toString().trim()
                val image = selectedVisionImage
                val file = selectedAnalysisFile
                if (text.isBlank() && image == null && file == null) {
                    toast("متن درخواست، تصویر یا فایل را انتخاب کنید")
                    return@setOnClickListener
                }
                if (aiRequestRunning) {
                    toast("درخواست قبلی هنوز در حال بررسی است")
                    return@setOnClickListener
                }
                dialog.dismiss()
                when {
                    file != null -> sendFileAnalysisRequest(text.ifBlank { "این فایل را بررسی کن. نوع فایل، ساختار، محتوای قابل استخراج، خطاها و نکات مهم را توضیح بده." }, file)
                    image != null -> sendVisionRequest(text.ifBlank { "این تصویر را تحلیل کن و چیدمان و اجزای آن را برای ساخت برنامه توضیح بده." }, image)
                    else -> sendAiRequest(text)
                }
            }
        }
        dialog.show()
        expandCloudflareDialog(dialog)
        dialog.window?.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
        )
        box.layoutParams = box.layoutParams.apply {
            height = android.view.ViewGroup.LayoutParams.MATCH_PARENT
            width = android.view.ViewGroup.LayoutParams.MATCH_PARENT
        }
    }

    private fun sendFileAnalysisRequest(userPrompt: String, fileUri: Uri) {
        val base = prefs.getString("ai_worker_url", "").orEmpty().trimEnd('/')
        val token = aiAccessTokenForSession ?: return
        aiRequestRunning = true
        updateProjectReport("در حال آماده‌سازی فایل برای تحلیل Cloudflare")
        val progressDialog = AlertDialog.Builder(this)
            .setTitle("تحلیل فایل با Cloudflare")
            .setMessage("در حال خواندن فایل و ارسال امن درخواست احراز هویت‌شده...")
            .setCancelable(false).create()
        progressDialog.show()
        aiExecutor.execute {
            var connection: HttpURLConnection? = null
            var answer = ""
            var error = ""
            try {
                val displayName = contentResolver.query(fileUri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                } ?: "selected-file"
                val mime = contentResolver.getType(fileUri) ?: "application/octet-stream"
                val bytes = contentResolver.openInputStream(fileUri)?.use { input ->
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > 3_500_000) throw IllegalArgumentException("حجم فایل بیش از ۳٫۵ مگابایت است. فعلاً فایل کوچک‌تری انتخاب کنید.")
                        out.write(buffer, 0, count)
                    }
                    out.toByteArray()
                } ?: throw IllegalStateException("خواندن فایل انتخاب‌شده ممکن نشد")
                if (bytes.isEmpty()) throw IllegalArgumentException("فایل خالی است")
                val encoded = Base64.encodeToString(bytes, Base64.NO_WRAP)
                val payload = org.json.JSONObject()
                    .put("fileName", displayName)
                    .put("mimeType", mime)
                    .put("contentBase64", encoded)
                    .put("prompt", userPrompt)
                connection = (URL("$base/v1/files/analyze").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 25000
                    readTimeout = 120000
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "application/json")
                }
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                val result = org.json.JSONObject(body)
                if (code == 404 && result.optString("error").contains("Not found", ignoreCase = true)) {
                    error = "مسیر تحلیل فایل در Worker مستقرشده پیدا نشد (HTTP 404). فایل cloudflare/index.js نسخه فعلی پروژه را در Cloudflare جایگزین و Deploy کنید؛ سپس دوباره تلاش کنید."
                } else if (code !in 200..299 || !result.optBoolean("ok", false)) {
                    error = result.optString("error", "پاسخ ناموفق از Worker (HTTP $code)")
                }
                else answer = result.optString("answer", "پاسخ تحلیل فایل دریافت نشد")
            } catch (e: Exception) { error = e.message ?: "خطای تحلیل فایل" }
            finally { connection?.disconnect(); aiRequestRunning = false }
            runOnUiThread {
                progressDialog.dismiss()
                selectedAnalysisFile = null
                cloudflareAttachmentStatus?.text = "تصویر: انتخاب نشده\nفایل: انتخاب نشده"
                if (error.isNotBlank()) {
                    updateProjectReport("تحلیل فایل ناموفق بود: $error")
                    AlertDialog.Builder(this).setTitle("خطا در تحلیل فایل").setMessage(error)
                        .setPositiveButton("باشه", null).show()
                } else {
                    updateProjectReport("پاسخ تحلیل فایل از Cloudflare دریافت شد")
                    showCloudflareAnswerResult("نتیجه تحلیل فایل", answer, "InWorking File Analysis")
                }
            }
        }
    }

    private fun sendVisionRequest(userPrompt: String, imageUri: Uri) {
        val base = prefs.getString("ai_worker_url", "").orEmpty().trimEnd('/')
        val token = aiAccessTokenForSession ?: return
        aiRequestRunning = true
        updateProjectReport("در حال آماده‌سازی و تحلیل تصویر با Cloudflare Vision AI")
        val progressDialog = AlertDialog.Builder(this)
            .setTitle("تحلیل تصویر")
            .setMessage("در حال فشرده‌سازی تصویر و ارسال به مدل تصویری Cloudflare...")
            .setCancelable(false)
            .create()
        progressDialog.show()
        aiExecutor.execute {
            var connection: HttpURLConnection? = null
            var answer = ""
            var error = ""
            try {
                val source = contentResolver.openInputStream(imageUri)
                    ?: throw IllegalStateException("خواندن تصویر انتخاب‌شده ممکن نشد")
                val original = source.use { BitmapFactory.decodeStream(it) }
                    ?: throw IllegalArgumentException("فرمت تصویر پشتیبانی نمی‌شود")
                val maxSide = 1280
                val scale = minOf(1f, maxSide.toFloat() / maxOf(original.width, original.height))
                val resized = if (scale < 1f) Bitmap.createScaledBitmap(
                    original, (original.width * scale).toInt().coerceAtLeast(1),
                    (original.height * scale).toInt().coerceAtLeast(1), true
                ) else original
                val output = ByteArrayOutputStream()
                resized.compress(Bitmap.CompressFormat.JPEG, 82, output)
                if (resized !== original) resized.recycle()
                original.recycle()
                val encoded = Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
                val payload = org.json.JSONObject()
                    .put("prompt", userPrompt)
                    .put("image", "data:image/jpeg;base64,$encoded")
                connection = (URL("$base/v1/vision").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 25000
                    readTimeout = 120000
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "application/json")
                }
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                val result = org.json.JSONObject(body)
                if (code !in 200..299 || !result.optBoolean("ok", false)) {
                    error = result.optString("error", "پاسخ ناموفق از Worker (HTTP $code)")
                } else answer = result.optString("answer", "پاسخ تصویری دریافت نشد")
            } catch (e: Exception) {
                error = e.message ?: "خطای تحلیل تصویر"
            } finally {
                connection?.disconnect()
                aiRequestRunning = false
            }
            runOnUiThread {
                progressDialog.dismiss()
                selectedVisionImage = null
                if (error.isNotBlank()) {
                    updateProjectReport("تحلیل تصویر ناموفق بود: $error")
                    AlertDialog.Builder(this).setTitle("خطا در تحلیل تصویر")
                        .setMessage(error).setPositiveButton("باشه", null).show()
                } else {
                    updateProjectReport("تحلیل تصویر با Cloudflare دریافت شد")
                    showCloudflareAnswerResult("نتیجه تحلیل تصویر", answer, "InWorking Vision")
                }
            }
        }
    }

    private fun showCloudflareAnswerResult(title: String, answer: String, clipLabel: String) {
        val answerText = TextView(this).apply {
            text = answer
            textSize = 15f
            setTextColor(Color.rgb(35, 45, 55))
            setTextIsSelectable(true)
            gravity = Gravity.TOP or Gravity.START
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(answerText)
        }
        val resultDialog = AlertDialog.Builder(this)
            .setTitle(title)
            .setView(scroll)
            .setPositiveButton("کپی پاسخ") { _, _ ->
                val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText(clipLabel, answer))
                toast("پاسخ کپی شد")
            }
            .setNegativeButton("بستن", null)
            .create()
        resultDialog.show()
        expandCloudflareDialog(resultDialog)
    }

    private fun performCloudflareRequest(path: String, method: String = "GET", payload: org.json.JSONObject? = null,
                                         callback: (Int, org.json.JSONObject) -> Unit) {
        val base = prefs.getString("ai_worker_url", "").orEmpty().trimEnd('/')
        val token = aiAccessTokenForSession
        if (base.isBlank() || token.isNullOrBlank()) {
            toast("ابتدا اتصال Cloudflare را تنظیم کنید")
            return
        }
        aiExecutor.execute {
            var connection: HttpURLConnection? = null
            var code = 0
            val result = try {
                connection = (URL(base + path).openConnection() as HttpURLConnection).apply {
                    requestMethod = method
                    connectTimeout = 15000
                    readTimeout = 30000
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Accept", "application/json")
                    if (payload != null) {
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    }
                }
                if (payload != null) connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                code = connection.responseCode
                val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                org.json.JSONObject(body)
            } catch (e: Exception) {
                org.json.JSONObject().put("error", e.message ?: "خطای ارتباطی")
            } finally { connection?.disconnect() }
            runOnUiThread { callback(code, result) }
        }
    }

    private fun showTvRadio() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), dp(8), dp(10), dp(6)) }
        val input = EditText(this).apply {
            hint = "نام شبکه یا نشانی مستقیم پخش (URL)"
            setSingleLine(true)
            textSize = 15f
            setTextColor(Color.BLACK)
            setHintTextColor(Color.GRAY)
        }
        root.addView(input, LinearLayout.LayoutParams(-1, dp(52)))
        val openRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val openButton = button("Open", 14f, Color.rgb(255, 224, 100)) { openTvRadio(input.text.toString(), root) }
        openRow.addView(openButton, LinearLayout.LayoutParams(0, dp(46), 1f))
        val stopButton = button("Stop", 14f, Color.rgb(255, 190, 160)) { stopTvPlayback() }
        openRow.addView(stopButton, LinearLayout.LayoutParams(0, dp(46), 1f))
        root.addView(openRow)
        val video = VideoView(this).apply { setBackgroundColor(Color.BLACK); visibility = View.GONE }
        tvVideoView = video
        root.addView(video, LinearLayout.LayoutParams(-1, dp(205)))
        val status = TextView(this).apply {
            text = if (internetSavingEnabled()) "Decrease Internet فعال است؛ جستجو و بارگذاری تصاویر محدود می‌شود. پخش زنده همچنان متناسب با کیفیت جریان، اینترنت مصرف می‌کند." else "نام شبکه را جستجو کنید یا نشانی مستقیم پخش را وارد کنید."
            textSize = 13f; setTextColor(Color.DKGRAY); setPadding(dp(4), dp(8), dp(4), dp(8))
        }
        tvStatusView = status
        root.addView(status)
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        controls.addView(button("⏪ -15s", 12f, Color.rgb(225, 235, 245)) { seekTv(-15000) }, LinearLayout.LayoutParams(0, dp(44), 1f))
        controls.addView(button("Play / Pause", 12f, Color.rgb(255, 224, 100)) { toggleTvPlayback() }, LinearLayout.LayoutParams(0, dp(44), 1f))
        controls.addView(button("+15s ⏩", 12f, Color.rgb(225, 235, 245)) { seekTv(15000) }, LinearLayout.LayoutParams(0, dp(44), 1f))
        root.addView(controls)
        val recordRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        recordRow.addView(button("● Record", 12f, Color.rgb(255, 170, 170)) { startTvRecording() }, LinearLayout.LayoutParams(0, dp(48), 1f))
        recordRow.addView(button("Play Recording", 11f, Color.rgb(190, 220, 245)) { playTvRecording() }, LinearLayout.LayoutParams(0, dp(48), 1f))
        recordRow.addView(button("■ Save / Stop", 12f, Color.rgb(190, 230, 190)) { stopTvRecording() }, LinearLayout.LayoutParams(0, dp(48), 1f))
        root.addView(recordRow)
        val search = WebView(this).apply {
            visibility = View.GONE
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = !internetSavingEnabled() && !lowPowerImagesDisabled()
            settings.blockNetworkImage = internetSavingEnabled() || lowPowerImagesDisabled()
            settings.cacheMode = if (internetSavingEnabled()) WebSettings.LOAD_CACHE_ELSE_NETWORK else WebSettings.LOAD_DEFAULT
            webViewClient = WebViewClient()
        }
        root.addView(search, LinearLayout.LayoutParams(-1, dp(280)))
        root.tag = search
        val dialog = AlertDialog.Builder(this).setTitle("Tv_Rd | TV & Radio")
            .setView(ScrollView(this).apply { addView(root) })
            .setNegativeButton("Close", null).create()
        dialog.setOnDismissListener {
            stopTvRecording()
            stopTvPlayback()
            try { search.destroy() } catch (_: Exception) {}
            tvStatusView = null
            tvVideoView = null
        }
        dialog.show()
    }

    private fun openTvRadio(value: String, container: LinearLayout) {
        val text = value.trim()
        if (text.isBlank()) { toast("نام شبکه یا نشانی پخش را وارد کنید"); return }
        val search = container.tag as? WebView
        val candidate = if (text.startsWith("http://", true) || text.startsWith("https://", true)) text else ""
        if (candidate.isBlank()) {
            stopTvPlayback()
            val q = Uri.encode("$text پخش زنده تلویزیون رادیو")
            search?.visibility = View.VISIBLE
            search?.loadUrl("https://www.google.com/search?q=$q")
            tvStatusView?.text = "نتایج جستجو نمایش داده شد؛ نشانی مستقیم پخش را از منبع رسمی وارد کنید. جستجو به‌تنهایی شبکه را پخش نمی‌کند."
            updateProjectReport("Tv_Rd: جستجوی نام شبکه انجام شد")
            return
        }
        tvCurrentUrl = candidate
        stopTvPlayback()
        val video = tvVideoView ?: return
        val lower = candidate.lowercase()
        if (lower.contains(".mp4") || lower.contains(".m3u8") || lower.contains(".webm") || lower.contains(".mpd")) {
            video.visibility = View.VISIBLE
            try {
                video.setVideoURI(Uri.parse(candidate))
                video.setMediaController(MediaController(this).also { it.setAnchorView(video) })
                video.setOnPreparedListener { it.start(); tvStatusView?.text = "در حال پخش ویدئو" }
                video.setOnErrorListener { _, what, extra -> tvStatusView?.text = "پخش ویدئو ناموفق بود ($what/$extra)"; true }
                tvStatusView?.text = "در حال اتصال به تلویزیون…"
            } catch (e: Exception) { tvStatusView?.text = "خطای پخش: ${e.message}" }
        } else {
            video.visibility = View.GONE
            try {
                val player = android.media.MediaPlayer()
                tvMediaPlayer = player
                player.setOnPreparedListener { it.start(); tvStatusView?.text = "رادیو در حال پخش است" }
                player.setOnCompletionListener { tvStatusView?.text = "پخش پایان یافت" }
                player.setOnErrorListener { _, what, extra -> tvStatusView?.text = "خطای پخش رادیو ($what/$extra)"; true }
                player.setDataSource(candidate)
                player.prepareAsync()
                tvStatusView?.text = "در حال اتصال به رادیو…"
            } catch (e: Exception) { tvStatusView?.text = "خطای پخش: ${e.message}" }
        }
        updateProjectReport("Tv_Rd: درخواست پخش رسانه ارسال شد")
    }

    private fun toggleTvPlayback() {
        val video = tvVideoView
        if (video?.visibility == View.VISIBLE) {
            if (video.isPlaying) video.pause() else video.start()
            return
        }
        val player = tvMediaPlayer ?: return
        if (player.isPlaying) player.pause() else try { player.start() } catch (_: Exception) {}
    }

    private fun stopTvPlayback() {
        try { tvVideoView?.stopPlayback() } catch (_: Exception) {}
        try { tvMediaPlayer?.stop(); tvMediaPlayer?.release() } catch (_: Exception) {}
        tvMediaPlayer = null
    }

    private fun seekTv(deltaMs: Int) {
        try {
            val video = tvVideoView
            if (video?.visibility == View.VISIBLE) {
                val duration = video.duration
                if (duration > 0) video.seekTo((video.currentPosition + deltaMs).coerceIn(0, duration))
                else toast("این پخش زنده امکان عقب/جلو رفتن ندارد")
                return
            }
            val player = tvMediaPlayer ?: run { toast("ابتدا یک رسانه پخش کنید"); return }
            if (player.duration > 0) player.seekTo((player.currentPosition + deltaMs).coerceIn(0, player.duration))
            else toast("این جریان زنده قابلیت عقب/جلو رفتن ندارد؛ فقط پخش‌های دارای زمان‌بندی یا فایل ضبط‌شده قابل جابه‌جایی‌اند")
        } catch (_: Exception) { toast("این منبع از جابه‌جایی زمانی پشتیبانی نمی‌کند") }
    }

    private fun startTvRecording() {
        val source = tvCurrentUrl
        if (source.isBlank()) { toast("ابتدا نشانی مستقیم پخش را باز کنید"); return }
        if (source.contains(".m3u8", true) || source.contains(".mpd", true)) {
            toast("ضبط مستقیم HLS/DASH در این نسخه پشتیبانی نمی‌شود؛ یک جریان مستقیم MP3/AAC/MP4 وارد کنید")
            return
        }
        if (tvRecording) { toast("ضبط از قبل فعال است"); return }
        tvRecording = true
        tvRecordThread = Thread {
            var connection: HttpURLConnection? = null
            var uri: Uri? = null
            try {
                val url = URL(source)
                val activeConnection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 15000; readTimeout = 0
                    setRequestProperty("User-Agent", "InWorking Android")
                }
                connection = activeConnection
                tvRecordConnection = activeConnection
                activeConnection.connect()
                val mime = activeConnection.contentType?.substringBefore(';')?.trim().orEmpty()
                val ext = when {
                    mime.contains("mpeg") || source.contains(".mp3", true) -> "mp3"
                    mime.contains("aac") || source.contains(".aac", true) -> "aac"
                    mime.contains("mp4") || source.contains(".mp4", true) -> "mp4"
                    mime.contains("ogg") -> "ogg"
                    else -> "stream"
                }
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) throw IllegalStateException("ذخیره مستقیم در Downloads در این نسخه به Android 10 یا بالاتر نیاز دارد")
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "InWorking_Record_${System.currentTimeMillis()}.$ext")
                    put(MediaStore.MediaColumns.MIME_TYPE, mime.ifBlank { "application/octet-stream" })
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/InWorking")
                        put(MediaStore.MediaColumns.IS_PENDING, 1)
                    }
                }
                val outputUri = contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: throw IllegalStateException("ساخت فایل در پوشه Downloads ناموفق بود")
                uri = outputUri
                tvRecordUri = outputUri
                tvRecordMime = mime
                val out = contentResolver.openOutputStream(outputUri, "w") ?: throw IllegalStateException("باز کردن فایل ضبط ناموفق بود")
                out.use { output ->
                    val inputStream = activeConnection.inputStream
                    val buffer = ByteArray(32 * 1024)
                    while (tvRecording) {
                        val count = inputStream.read(buffer)
                        if (count < 0) break
                        if (count > 0) output.write(buffer, 0, count)
                    }
                    output.flush()
                    inputStream.close()
                }
                runOnUiThread { tvStatusView?.text = "ضبط در Downloads/InWorking ذخیره شد" }
            } catch (e: Exception) {
                if (tvRecording) runOnUiThread { tvStatusView?.text = "خطای ضبط: ${e.message}" }
            } finally {
                try { connection?.disconnect() } catch (_: Exception) {}
                tvRecordConnection = null
                tvRecording = false
                if (uri != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    try { contentResolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null) } catch (_: Exception) {}
                }
                runOnUiThread { if (tvRecordUri != null) tvStatusView?.text = "فایل ضبط‌شده در پوشه Downloads/InWorking قرار گرفت" }
            }
        }.apply { name = "InWorking-TV-Recorder"; start() }
        tvStatusView?.text = "ضبط آغاز شد؛ برای پایان و ذخیره، Save / Stop را بزنید."
        updateProjectReport("Tv_Rd: ضبط جریان رسانه آغاز شد")
    }

    private fun playTvRecording() {
        val uri = tvRecordUri
        if (uri == null) { toast("هنوز فایل ضبط‌شده‌ای در این نشست وجود ندارد"); return }
        stopTvPlayback()
        if (tvRecordMime.startsWith("video/")) {
            val video = tvVideoView ?: return
            video.visibility = View.VISIBLE
            video.setVideoURI(uri)
            video.setMediaController(MediaController(this).also { it.setAnchorView(video) })
            video.setOnPreparedListener { it.start(); tvStatusView?.text = "در حال پخش فایل ضبط‌شده؛ عقب/جلو با دکمه‌های ۱۵ ثانیه‌ای" }
            video.setOnErrorListener { _, what, extra -> tvStatusView?.text = "پخش فایل ضبط‌شده ناموفق بود ($what/$extra)"; true }
        } else {
            tvVideoView?.visibility = View.GONE
            try {
                val player = android.media.MediaPlayer()
                tvMediaPlayer = player
                player.setOnPreparedListener { it.start(); tvStatusView?.text = "در حال پخش فایل ضبط‌شده؛ عقب/جلو با دکمه‌های ۱۵ ثانیه‌ای" }
                player.setOnErrorListener { _, what, extra -> tvStatusView?.text = "پخش فایل ضبط‌شده ناموفق بود ($what/$extra)"; true }
                player.setDataSource(this, uri)
                player.prepareAsync()
            } catch (e: Exception) { tvStatusView?.text = "خطای بازکردن فایل ضبط‌شده: ${e.message}" }
        }
    }

    private fun stopTvRecording() {
        if (!tvRecording) return
        tvRecording = false
        try { tvRecordConnection?.disconnect() } catch (_: Exception) {}
        tvStatusView?.text = "در حال نهایی‌کردن فایل ضبط‌شده…"
    }

    /** All Cloudflare-related entry points are grouped under this single hub. */
    private fun showSeparatedOptions(title: String, options: Array<String>, onSelected: (Int) -> Unit) {
        val rows = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val dialog = AlertDialog.Builder(this).setTitle(title).setView(ScrollView(this).apply {
            addView(rows)
            isFillViewport = true
        }).setNegativeButton("بستن", null).create()
        options.forEachIndexed { index, label ->
            val row = TextView(this).apply {
                text = label
                textSize = 15f
                setTextColor(Color.rgb(35, 45, 55))
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(18), dp(13), dp(18), dp(13))
                minHeight = dp(48)
                isClickable = true
                isFocusable = true
                setBackgroundResource(android.R.drawable.list_selector_background)
                setOnClickListener { dialog.dismiss(); onSelected(index) }
            }
            rows.addView(row, LinearLayout.LayoutParams(-1, -2))
            if (index != options.lastIndex) {
                rows.addView(View(this).apply { setBackgroundColor(Color.rgb(215, 215, 215)) }, LinearLayout.LayoutParams(-1, dp(1)))
            }
        }
        dialog.show()
        expandCloudflareDialog(dialog, expandWindow = false)
    }

    private fun showCloudflareHub() {
        val sections = arrayOf(
            "Settings | تنظیمات Cloudflare",
            "Features | امکانات و دکمه‌های Cloudflare",
            "ChizYab | مرورگر وب",
            "MyCloudBox | صندوق ابری شخصی"
        )
        showSeparatedOptions("Cloudflare", sections) { which ->
            when (which) {
                0 -> showCloudflareSettings()
                1 -> showCloudflareFeatures()
                2 -> showChizYabBrowser()
                3 -> showMyCloudBox()
            }
        }
    }

    /** MyCloudBox uses a dedicated origin and browser Custom Tab; no AI/management token is reused. */
    private fun showMyCloudBox() {
        val saved = prefs.getString("mycloudbox_url", "").orEmpty()
        if (saved.isBlank()) {
            configureMyCloudBox()
            return
        }
        showSeparatedOptions("MyCloudBox", arrayOf("باز کردن صندوق شخصی", "تنظیم نشانی صندوق")) { which ->
            if (which == 0) openMyCloudBox(saved) else configureMyCloudBox()
        }
    }

    private fun configureMyCloudBox() {
        val field = EditText(this).apply {
            hint = "https://mycloudbox.example.workers.dev"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            setText(prefs.getString("mycloudbox_url", ""))
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(10), dp(18), dp(8))
            addView(TextView(this@MainActivity).apply {
                text = "نشانی HTTPS ورکر مستقل MyCloudBox را وارد کنید. کلید خصوصی صندوق تنها در صفحه خود صندوق وارد می‌شود؛ توکن Cloudflare فعلی را استفاده نکنید."
            })
            addView(field, LinearLayout.LayoutParams(-1, -2))
        }
        val dialog = AlertDialog.Builder(this).setTitle("MyCloudBox | اتصال")
            .setView(panel).setPositiveButton("ذخیره", null)
            .setNegativeButton("لغو", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val value = field.text.toString().trim()
                val uri = try { java.net.URI(value) } catch (_: Exception) { null }
                if (uri == null || !uri.scheme.equals("https", true) || uri.host.isNullOrBlank() ||
                    uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null ||
                    (uri.rawPath != "" && uri.rawPath != "/")) {
                    field.error = "نشانی HTTPS اصلی صندوق را بدون مسیر، پارامتر یا کلید وارد کنید"
                } else {
                    val origin = value.trimEnd('/')
                    prefs.edit().putString("mycloudbox_url", origin).apply()
                    dialog.dismiss()
                    openMyCloudBox(origin)
                }
            }
        }
        dialog.show()
    }

    private fun openMyCloudBox(origin: String) {
        try {
            CustomTabsIntent.Builder().setShowTitle(true).build().launchUrl(this, Uri.parse(origin))
        } catch (_: Exception) {
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(origin))) }
            catch (_: Exception) { toast("باز کردن MyCloudBox ممکن نشد") }
        }
    }

    /** A separate lightweight web browser opened from Cloudflare > ChizYab. */
    private fun showChizYabBrowser() {
        val addressField = EditText(this).apply {
            hint = "نشانی سایت یا عبارت جست‌وجو"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
            setText("https://www.google.com/")
        }
        val browser = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.setSupportZoom(true)
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
        }
        fun go() {
            val raw = addressField.text.toString().trim()
            if (raw.isBlank()) return
            val target = if (raw.startsWith("http://") || raw.startsWith("https://")) raw
                else if (raw.contains(".") && !raw.contains(" ")) "https://$raw"
                else "https://www.google.com/search?q=${Uri.encode(raw)}"
            browser.loadUrl(target)
        }
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        controls.addView(button("Back", 12f, Color.rgb(255,224,170)) { if (browser.canGoBack()) browser.goBack() }, LinearLayout.LayoutParams(0, dp(42), 0.8f))
        controls.addView(button("Forward", 11f, Color.rgb(255,224,170)) { if (browser.canGoForward()) browser.goForward() }, LinearLayout.LayoutParams(0, dp(42), 0.9f))
        controls.addView(button("Go", 13f, Color.rgb(255,224,100)) { go() }, LinearLayout.LayoutParams(0, dp(42), 0.7f))
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            addView(addressField, LinearLayout.LayoutParams(-1, dp(46)))
            addView(controls, LinearLayout.LayoutParams(-1, dp(44)))
            addView(browser, LinearLayout.LayoutParams(-1, dp(440)))
        }
        addressField.setOnEditorActionListener { _, action, _ ->
            if (action == android.view.inputmethod.EditorInfo.IME_ACTION_GO) { go(); true } else false
        }
        browser.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                if (!url.isNullOrBlank()) addressField.setText(url)
            }
        }
        AlertDialog.Builder(this).setTitle("ChizYab | مرورگر وب")
            .setView(content).setNegativeButton("بستن", null).show()
        go()
    }

    private fun showCloudflareSettings() {
        val options = arrayOf(
            "Worker Connection | تنظیم اتصال و درخواست",
            "Worker & Secrets Management | مدیریت Worker و Secretها",
            "Download index.js from Cloudflare",
            "Upload & Replace index.js on Cloudflare",
            "Sct | بررسی یک‌دقیقه‌ای اتصال"
        )
        showSeparatedOptions("Cloudflare | Settings", options) { which ->
            when (which) {
                0 -> configureAiBridge()
                1 -> showCloudflareManager()
                2 -> selectCloudflareWorkerForIndexAction(download = true)
                3 -> selectCloudflareWorkerForIndexAction(download = false)
                4 -> toggleSctConnection()
            }
        }
    }

    /** Select the exact Worker before downloading or replacing its index.js. */
    private fun selectCloudflareWorkerForIndexAction(download: Boolean) {
        performCloudflareRequest("/v1/cloudflare/workers") { code, result ->
            if (code !in 200..299 || !result.optBoolean("ok")) {
                showIndexResult(false, "فهرست Workerها دریافت نشد: ${result.optString("error", "HTTP $code")}")
                return@performCloudflareRequest
            }
            val workers = result.optJSONArray("workers") ?: org.json.JSONArray()
            val names = (0 until workers.length()).mapNotNull { i ->
                workers.optJSONObject(i)?.optString("id")?.takeIf { it.isNotBlank() }
            }
            if (names.isEmpty()) {
                showIndexResult(false, "هیچ Workerای در حساب پیدا نشد.")
                return@performCloudflareRequest
            }
            AlertDialog.Builder(this)
                .setTitle(if (download) "Download index.js | انتخاب Worker" else "Replace index.js | انتخاب Worker")
                .setItems(names.toTypedArray()) { _, which ->
                    val script = names[which]
                    if (download) downloadLatestCloudflareIndex(script)
                    else chooseCloudflareIndexFile(script)
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }

    private fun showCloudflareFeatures() {
        val options = arrayOf(
            "Last News | آخرین اخبار",
            "Tv_Rd | تلویزیون و رادیو",
            "Build It | ساخت ابزار",
            "AI Assistant & Image Analysis | دستیار و تحلیل تصویر",
            "Last Index / Replace Index / Index Editor | دریافت، جایگزینی و ویرایش کد Worker",
            "Text Editor | ویرایشگر فایل‌های متنی",
            "Sender | ارسال چندتایی به Google Drive",
            "File Creator | ساخت فایل از روی مشخصات"
        )
        showSeparatedOptions("Cloudflare | Features", options) { which ->
            when (which) {
                0 -> showLastNews()
                1 -> showTvRadio()
                2 -> showBuildIt()
                3 -> showAiAssistant()
                4 -> showCloudflareIndexManager()
                5 -> showTextEditorLauncher()
                6 -> showSenderHub()
                7 -> showFileCreator()
            }
        }
    }

    /** Creates text-based files from a user specification using the configured Cloudflare Worker AI. */
    private fun showFileCreator() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
        }
        fun field(hintText: String, single: Boolean = true) = EditText(this).apply {
            hint = hintText
            textSize = 14f
            setTextColor(Color.BLACK)
            setHintTextColor(Color.GRAY)
            if (single) setSingleLine(true) else minLines = 4
        }
        val fileName = field("نام فایل (مثلاً my_file)")
        val formats = arrayOf("TXT", "MD", "JSON", "HTML", "CSS", "JS", "XML", "CSV", "Kotlin", "Java", "Python", "YAML", "SQL", "SVG", "RTF")
        val format = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, formats)
        }
        val purpose = field("مشخصات، محتوا و کار فایل را دقیق توضیح دهید...", false)
        val output = TextView(this).apply {
            text = "خروجی ساخته‌شده در این قسمت نمایش داده می‌شود."
            textSize = 12f
            setTextColor(Color.DKGRAY)
            setTextIsSelectable(true)
            setPadding(dp(8), dp(10), dp(8), dp(10))
            setBackgroundColor(Color.rgb(245, 247, 250))
        }
        val status = TextView(this).apply { text = "ساخت فایل با Workers AI انجام می‌شود و به سهمیه رایگان Cloudflare وابسته است."; textSize = 11f; setTextColor(Color.GRAY) }
        root.addView(TextView(this).apply { text = "File name"; textSize = 12f })
        root.addView(fileName, LinearLayout.LayoutParams(-1, dp(48)))
        root.addView(TextView(this).apply { text = "File format"; textSize = 12f })
        root.addView(format, LinearLayout.LayoutParams(-1, dp(48)))
        root.addView(TextView(this).apply { text = "File purpose and specifications"; textSize = 12f })
        root.addView(purpose, LinearLayout.LayoutParams(-1, dp(112)))
        root.addView(status)
        root.addView(TextView(this).apply { text = "Generated file content / لینک دریافت"; textSize = 12f; setPadding(0, dp(8), 0, dp(4)) })
        val outputScroll = ScrollView(this).apply { addView(output) }
        root.addView(outputScroll, LinearLayout.LayoutParams(-1, dp(145)))
        val downloadLink = TextView(this).apply {
            text = "⬇ Download / ذخیره فایل در دستگاه"
            textSize = 14f
            setTextColor(Color.rgb(20, 95, 170))
            setPadding(dp(6), dp(8), dp(6), dp(8))
            visibility = View.GONE
            paint.isUnderlineText = true
        }
        root.addView(downloadLink)

        fun launchFileSave() {
            val content = pendingFileCreatorContent
            if (content.isNullOrBlank()) {
                toast("ابتدا فایل را با Create File بسازید")
                return
            }
            val ext = pendingFileCreatorName.substringAfterLast('.', "txt").lowercase(java.util.Locale.ROOT)
            val mime = when (ext) {
                "html", "htm" -> "text/html"; "json" -> "application/json"; "xml" -> "application/xml"
                "csv" -> "text/csv"; "css" -> "text/css"; "js" -> "text/javascript"; "svg" -> "image/svg+xml"
                "md" -> "text/markdown"; "yaml", "yml" -> "text/yaml"; "rtf" -> "application/rtf"
                else -> "text/plain"
            }
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = mime
                putExtra(Intent.EXTRA_TITLE, pendingFileCreatorName)
            }
            try { startActivityForResult(intent, fileCreatorSaveRequest) }
            catch (e: Exception) { toast("بازکردن محل ذخیره ممکن نشد: ${e.message}") }
        }
        downloadLink.setOnClickListener { launchFileSave() }

        val dialog = AlertDialog.Builder(this).setTitle("Cloudflare | File Creator")
            .setView(ScrollView(this).apply { addView(root) })
            .setNegativeButton("بستن", null).create()
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; setPadding(dp(12), dp(4), dp(12), dp(8)) }
        lateinit var generate: Button
        generate = button("Create File", 13f, Color.rgb(255, 220, 120)) {
            val rawName = fileName.text.toString().trim()
            val description = purpose.text.toString().trim()
            if (rawName.isBlank() || description.isBlank()) {
                toast("نام فایل و مشخصات آن را وارد کنید")
                return@button
            }
            if (prefs.getString("ai_worker_url", "").isNullOrBlank() || aiAccessTokenForSession.isNullOrBlank()) {
                status.text = "ابتدا اتصال Cloudflare را از بخش Settings برقرار کنید."
                toast("ابتدا اتصال Cloudflare را تنظیم کنید")
                return@button
            }
            val ext = formats[format.selectedItemPosition].lowercase(java.util.Locale.ROOT)
            val safeBase = rawName.substringAfterLast('/').substringBeforeLast('.', rawName).replace(Regex("[^A-Za-z0-9_.-]"), "_").ifBlank { "created_file" }
            val finalName = if (rawName.substringAfterLast('.', "").equals(ext, true)) rawName else "$safeBase.$ext"
            status.text = "در حال ساخت فایل با Cloudflare Workers AI..."
            generate.isEnabled = false
            val prompt = "Create the complete contents of a file. Return ONLY the file contents, without Markdown fences, explanations, or commentary. File name: $finalName. Required format: $ext. Purpose and exact specifications: $description. Ensure the result is valid for the requested format. Do not claim to create binary data; if this format requires a binary container, return a clear text-based alternative only when valid."
            val payload = org.json.JSONObject().put("message", prompt)
            performCloudflareRequest("/v1/assistant", "POST", payload) { code, result ->
                generate.isEnabled = true
                val content = if (code in 200..299 && result.optBoolean("ok", false)) result.optString("answer", "") else ""
                if (content.isBlank()) {
                    status.text = "ساخت فایل انجام نشد: ${result.optString("error", "خطای ارتباط یا سهمیه رایگان")}" 
                    output.text = status.text
                } else {
                    val cleaned = content.trim().removePrefix("```$ext").removePrefix("```").removeSuffix("```").trimEnd()
                    pendingFileCreatorContent = cleaned
                    pendingFileCreatorName = finalName
                    output.text = cleaned
                    downloadLink.text = "⬇ Download $finalName | ذخیره در حافظه دستگاه"
                    downloadLink.visibility = View.VISIBLE
                    status.text = "فایل آماده است: $finalName — لینک ذخیره در همین کادر فعال شد."
                    updateProjectReport("File Creator: محتوای فایل $finalName ساخته شد؛ آماده ذخیره در دستگاه")
                }
            }
        }
        val save = button("Save to Device", 13f, Color.rgb(185, 225, 190)) { launchFileSave() }
        actions.addView(generate, LinearLayout.LayoutParams(0, dp(46), 1f))
        actions.addView(save, LinearLayout.LayoutParams(0, dp(46), 1f))
        root.addView(actions)
        dialog.show()
    }

    /** A local, SAF-based editor for text files. It never requests broad storage access. */
    private fun showTextEditorLauncher() {
        AlertDialog.Builder(this).setTitle("Text Editor")
            .setItems(arrayOf("Open Text File | بازکردن فایل", "New Text File | ساخت فایل جدید")) { _, which ->
                if (which == 0) {
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                    }
                    try { startActivityForResult(intent, textEditorOpenRequest) }
                    catch (e: Exception) { toast("بازکردن انتخاب‌گر فایل ممکن نشد: ${e.message}") }
                } else showGeneralTextEditor("document.txt", "")
            }.setNegativeButton("بستن", null).show()
    }

    private fun showGeneralTextEditor(fileName: String, source: String) {
        val extension = fileName.substringAfterLast('.', "txt").lowercase(java.util.Locale.ROOT)
        val mode = when (extension) {
            "json" -> "JSON"
            "xml" -> "XML"
            "html", "htm" -> "HTML"
            "css" -> "CSS"
            "js", "mjs", "cjs" -> "JavaScript"
            "kt", "kts" -> "Kotlin"
            "java" -> "Java"
            "py" -> "Python"
            "md", "markdown" -> "Markdown"
            "yml", "yaml" -> "YAML"
            "sh", "bat" -> "Shell / Batch"
            "gradle" -> "Gradle"
            "txt", "log", "csv", "ini", "properties", "toml" -> extension.uppercase(java.util.Locale.ROOT)
            else -> "متن عمومی (${extension.uppercase(java.util.Locale.ROOT)})"
        }
        val editor = EditText(this).apply {
            setText(source)
            textSize = 13f
            typeface = android.graphics.Typeface.MONOSPACE
            gravity = Gravity.TOP or Gravity.START
            minLines = 18
            setHorizontallyScrolling(true)
            isVerticalScrollBarEnabled = true
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setTextColor(Color.rgb(35, 45, 55))
            setBackgroundColor(Color.rgb(248, 249, 250))
        }
        val info = TextView(this).apply {
            text = "File: $fileName   |   Editor mode: $mode\nUTF-8 text editing · Local device storage"
            textSize = 11f
            setTextColor(Color.DKGRAY)
            setPadding(dp(6), dp(6), dp(6), dp(8))
        }
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(editor) }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(4))
            addView(info)
            addView(scroll, LinearLayout.LayoutParams(-1, dp(390)))
        }
        val dialog = AlertDialog.Builder(this).setTitle("Text Editor | $mode")
            .setView(panel).setNeutralButton("Open", null)
            .setNegativeButton("Save", null).setPositiveButton("Close", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                pendingTextEditorContent = null
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
                }
                try { startActivityForResult(intent, textEditorOpenRequest); dialog.dismiss() }
                catch (e: Exception) { info.text = "خطا در بازکردن فایل: ${e.message}" }
            }
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener {
                val content = editor.text.toString()
                if (content.length > 10_000_000) {
                    info.text = "فایل بیش از ۱۰ مگابایت متن دارد؛ ذخیره متوقف شد."
                    return@setOnClickListener
                }
                pendingTextEditorContent = content
                pendingTextEditorName = fileName.ifBlank { "document.txt" }
                val mime = when (extension) {
                    "json" -> "application/json"
                    "xml" -> "application/xml"
                    "html", "htm" -> "text/html"
                    "js", "mjs", "cjs" -> "text/javascript"
                    "css" -> "text/css"
                    else -> "text/plain"
                }
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE); type = mime
                    putExtra(Intent.EXTRA_TITLE, pendingTextEditorName)
                }
                try { startActivityForResult(intent, textEditorSaveRequest) }
                catch (e: Exception) { pendingTextEditorContent = null; info.text = "انتخاب محل ذخیره ممکن نشد: ${e.message}" }
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { dialog.dismiss() }
        }
        dialog.show()
    }

    private fun readTextDocument(uri: Uri) {
        try {
            val name = queryDisplayName(uri) ?: "document.txt"
            val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("فایل قابل خواندن نیست")
            if (bytes.size > 10_000_000) throw IllegalArgumentException("فایل بیش از ۱۰ مگابایت است")
            if (bytes.any { it == 0.toByte() }) throw IllegalArgumentException("این فایل باینری است؛ Text Editor فقط فایل‌های متنی را باز می‌کند")
            val content = String(bytes, Charsets.UTF_8)
            showGeneralTextEditor(name, content)
            updateProjectReport("فایل متنی $name برای ویرایش باز شد")
        } catch (e: Exception) { toast("بازکردن فایل متنی ناموفق بود: ${e.message}") }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return try {
            contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) { null }
    }


    // Google Drive Sender: Android system picker + Google consent + Drive REST API.
    private fun showSenderHub() {
        AlertDialog.Builder(this).setTitle("Sender | Google Drive")
            .setMessage("فایل‌ها یا یک پوشه را از حافظه دستگاه انتخاب کنید. سپس صفحه رسمی Google برای اجازه دسترسی به Drive نمایش داده می‌شود.")
            .setItems(arrayOf("Select multiple files | انتخاب چند فایل", "Select folder | انتخاب پوشه")) { _, which ->
                if (which == 0) {
                    val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
                        putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    }
                    try { startActivityForResult(intent, senderFilesRequest) }
                    catch (e: Exception) { toast("انتخاب فایل ممکن نشد: ${e.message}") }
                } else {
                    try { startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), senderFolderRequest) }
                    catch (e: Exception) { toast("انتخاب پوشه ممکن نشد: ${e.message}") }
                }
            }.setNegativeButton("Close", null).show()
    }

    private fun requestSenderAuthorization() {
        val request = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope("https://www.googleapis.com/auth/drive.file")))
            .build()
        Identity.getAuthorizationClient(this).authorize(request)
            .addOnSuccessListener { result ->
                if (result.hasResolution()) {
                    try { startIntentSenderForResult(result.pendingIntent!!.intentSender, senderAuthorizationRequest, null, 0, 0, 0) }
                    catch (e: Exception) { toast("نمایش صفحه اجازه Google ممکن نشد: ${e.message}") }
                } else {
                    senderAccessToken = result.accessToken
                    startSenderUpload()
                }
            }
            .addOnFailureListener { e -> toast("دریافت اجازه Google ناموفق بود: ${e.message}") }
    }

    private fun startSenderUpload() {
        val token = senderAccessToken ?: run { toast("اجازه Google دریافت نشده است"); return }
        val tree = senderPendingTree
        val uris = senderPendingUris.toList()
        senderPendingTree = null
        senderPendingUris.clear()
        senderUploadDone = 0; senderUploadFailed = 0
        val progress = ProgressBar(this).apply { isIndeterminate = true }
        val status = TextView(this).apply { text = "در حال آماده‌سازی ارسال…"; setPadding(dp(8), dp(8), dp(8), dp(8)) }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; addView(progress); addView(status) }
        val dlg = AlertDialog.Builder(this).setTitle("Sender | Upload").setView(box).setCancelable(false).setNegativeButton("بستن", null).create()
        dlg.show()
        senderExecutor.execute {
            try {
                if (tree != null) {
                    val rootName = queryDisplayName(tree) ?: "Uploaded folder"
                    val driveFolder = createDriveFolder(token, rootName, "root")
                    uploadTreeContents(tree, driveFolder, token) { done, total, name ->
                        runOnUiThread { status.text = "ارسال: $done\n$name" }
                    }
                } else {
                    val pool = Executors.newFixedThreadPool(3)
                    val tasks = ArrayList<java.util.concurrent.Future<*>>()
                    for (uri in uris) {
                        tasks.add(pool.submit(Runnable {
                            try {
                                val name = queryDisplayName(uri) ?: "upload_${System.currentTimeMillis()}"
                                uploadDriveFile(token, uri, name, queryMimeType(uri), "root")
                                synchronized(this) { senderUploadDone++ }
                                runOnUiThread { status.text = "ارسال: $senderUploadDone / ${uris.size}\n$name" }
                            } catch (e: Exception) {
                                synchronized(this) { senderUploadFailed++ }
                                runOnUiThread { status.text = "خطا: ${e.message}\nموفق: $senderUploadDone از ${uris.size}" }
                            }
                        }))
                    }
                    for (task in tasks) task.get()
                    pool.shutdown()
                }
                runOnUiThread {
                    progress.visibility = View.GONE
                    status.text = "ارسال به پایان رسید. موفق: $senderUploadDone  | ناموفق: $senderUploadFailed"
                    dlg.setCancelable(true); updateProjectReport("Sender: عملیات ارسال به Google Drive پایان یافت")
                }
            } catch (e: Exception) {
                runOnUiThread { progress.visibility = View.GONE; status.text = "ارسال ناموفق: ${e.message}"; dlg.setCancelable(true) }
            }
        }
    }

    private fun queryMimeType(uri: Uri): String = contentResolver.getType(uri) ?: "application/octet-stream"

    private fun createDriveFolder(token: String, name: String, parentId: String): String {
        val metadata = org.json.JSONObject().put("name", name).put("mimeType", "application/vnd.google-apps.folder")
            .put("parents", org.json.JSONArray().put(parentId))
        val conn = URL("https://www.googleapis.com/drive/v3/files?fields=id,name").openConnection() as HttpURLConnection
        conn.requestMethod = "POST"; conn.setRequestProperty("Authorization", "Bearer $token")
        conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8"); conn.doOutput = true
        conn.outputStream.use { it.write(metadata.toString().toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        val body = (if (code in 200..299) conn.inputStream else conn.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        conn.disconnect()
        if (code !in 200..299) throw IllegalStateException("Google Drive folder API $code: $body")
        return org.json.JSONObject(body).getString("id")
    }

    private fun uploadDriveFile(token: String, uri: Uri, name: String, mime: String, parentId: String) {
        val size = contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
        val metadata = org.json.JSONObject().put("name", name).put("mimeType", mime).put("parents", org.json.JSONArray().put(parentId))
        val init = URL("https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable&fields=id,name").openConnection() as HttpURLConnection
        init.requestMethod = "POST"; init.setRequestProperty("Authorization", "Bearer $token")
        init.setRequestProperty("Content-Type", "application/json; charset=UTF-8"); init.setRequestProperty("X-Upload-Content-Type", mime)
        if (size >= 0) init.setRequestProperty("X-Upload-Content-Length", size.toString())
        init.doOutput = true; init.outputStream.use { it.write(metadata.toString().toByteArray(Charsets.UTF_8)) }
        val code = init.responseCode; val session = init.getHeaderField("Location")
        val error = if (code !in 200..299) init.errorStream?.bufferedReader()?.use { it.readText() } else null
        init.disconnect()
        if (code !in 200..299 || session.isNullOrBlank()) throw IllegalStateException("شروع آپلود ناموفق ($code): $error")
        val upload = URL(session).openConnection() as HttpURLConnection
        upload.requestMethod = "PUT"; upload.setRequestProperty("Authorization", "Bearer $token")
        upload.setRequestProperty("Content-Type", mime); upload.connectTimeout = 30000; upload.readTimeout = 180000; upload.doOutput = true
        if (size >= 0) upload.setFixedLengthStreamingMode(size)
        else upload.setChunkedStreamingMode(256 * 1024)
        contentResolver.openInputStream(uri)?.use { input ->
            upload.outputStream.use { output ->
                val buffer = ByteArray(256 * 1024)
                while (true) { val n = input.read(buffer); if (n < 0) break; output.write(buffer, 0, n) }
                output.flush()
            }
        } ?: throw IllegalStateException("خواندن فایل ممکن نیست: $name")
        val resultCode = upload.responseCode
        val body = (if (resultCode in 200..299) upload.inputStream else upload.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
        upload.disconnect()
        if (resultCode !in 200..299) throw IllegalStateException("آپلود $name ناموفق ($resultCode): $body")
    }

    private fun uploadTreeContents(treeUri: Uri, driveParentId: String, token: String, report: (Int, Int, String) -> Unit) {
        val items = mutableListOf<Triple<Uri, String, String>>()
        itemParentIds.clear()
        val rootId = DocumentsContract.getTreeDocumentId(treeUri)
        collectTreeFiles(treeUri, rootId, driveParentId, token, items)
        val pool = Executors.newFixedThreadPool(3)
        val tasks = ArrayList<java.util.concurrent.Future<*>>()
        for (item in items) {
            tasks.add(pool.submit(Runnable {
                try {
                    uploadDriveFile(token, item.first, item.second, item.third, itemParentIds[item.first] ?: driveParentId)
                    synchronized(this) { senderUploadDone++ }
                    report(senderUploadDone, items.size, item.second)
                } catch (e: Exception) {
                    synchronized(this) { senderUploadFailed++ }
                    report(senderUploadDone, items.size, "خطا در ${item.second}: ${e.message}")
                }
            }))
        }
        for (task in tasks) task.get()
        pool.shutdown()
    }

    private val itemParentIds = java.util.concurrent.ConcurrentHashMap<Uri, String>()

    private fun collectTreeFiles(treeUri: Uri, documentId: String, driveParentId: String, token: String,
                                 output: MutableList<Triple<Uri, String, String>>) {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, documentId)
        val projection = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE)
        val cursor = contentResolver.query(childrenUri, projection, null, null, null) ?: return
        cursor.use {
            while (it.moveToNext()) {
                val childId = it.getString(0)
                val name = it.getString(1) ?: "item"
                val mime = it.getString(2) ?: "application/octet-stream"
                if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    val folderId = createDriveFolder(token, name, driveParentId)
                    collectTreeFiles(treeUri, childId, folderId, token, output)
                } else {
                    val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                    itemParentIds[childUri] = driveParentId
                    output.add(Triple(childUri, name, mime))
                }
            }
        }
    }

    /**
     * Quick actions exposed directly in Cloudflare Connection settings.
     * The user chooses the target Worker, then performs only the requested action.
     */
    private fun showCloudflareIndexManagerForAction(downloadOnly: Boolean) {
        performCloudflareRequest("/v1/cloudflare/workers") { code, result ->
            if (code !in 200..299 || !result.optBoolean("ok")) {
                showIndexResult(false, "فهرست Workerها دریافت نشد: ${result.optString("error", "HTTP $code")}")
                return@performCloudflareRequest
            }
            val workers = result.optJSONArray("workers") ?: org.json.JSONArray()
            if (workers.length() == 0) {
                showIndexResult(false, "هیچ Workerای در حساب Cloudflare پیدا نشد.")
                return@performCloudflareRequest
            }
            val names = Array(workers.length()) { i -> workers.optJSONObject(i)?.optString("id", "") ?: "" }
            val title = if (downloadOnly) "انتخاب سایت برای دانلود index.js" else "انتخاب سایت برای جایگزینی index.js"
            AlertDialog.Builder(this).setTitle(title)
                .setItems(names) { _, which ->
                    val script = names[which]
                    if (downloadOnly) {
                        downloadLatestCloudflareIndex(script)
                    } else {
                        chooseCloudflareIndexFile(script)
                    }
                }
                .setNegativeButton("بستن", null).show()
        }
    }

    private fun showCloudflareIndexManager() {
        performCloudflareRequest("/v1/cloudflare/workers") { code, result ->
            if (code !in 200..299 || !result.optBoolean("ok")) {
                showIndexResult(false, "فهرست Workerها دریافت نشد: ${result.optString("error", "HTTP $code")}")
                return@performCloudflareRequest
            }
            val workers = result.optJSONArray("workers") ?: org.json.JSONArray()
            if (workers.length() == 0) {
                showIndexResult(false, "هیچ Workerای در حساب پیدا نشد.")
                return@performCloudflareRequest
            }
            val names = Array(workers.length()) { i -> workers.optJSONObject(i)?.optString("id", "") ?: "" }
            AlertDialog.Builder(this).setTitle("انتخاب Worker برای Index")
                .setItems(names) { _, which -> showCloudflareIndexActions(names[which]) }
                .setNegativeButton("بستن", null).show()
        }
    }

    private fun showCloudflareIndexActions(script: String) {
        AlertDialog.Builder(this).setTitle("$script | Index")
            .setItems(arrayOf(
                "Last Index | دانلود آخرین کد کامل",
                "Replace Index | انتخاب فایل و Deploy خودکار",
                "Index Editor | ویرایش، کپی، Save و Deploy"
            )) { _, which ->
                when (which) {
                    0 -> downloadLatestCloudflareIndex(script)
                    1 -> chooseCloudflareIndexFile(script)
                    2 -> loadCloudflareIndexEditor(script)
                }
            }.setNegativeButton("بازگشت", null).show()
    }

    private fun downloadLatestCloudflareIndex(script: String) {
        updateProjectReport("در حال دریافت آخرین Index از Cloudflare برای $script")
        performCloudflareRequest("/v1/cloudflare/index?script=${Uri.encode(script)}") { code, result ->
            if (code !in 200..299 || !result.optBoolean("ok")) {
                showIndexResult(false, "دانلود Index ناموفق بود: ${result.optString("error", "HTTP $code")}")
                return@performCloudflareRequest
            }
            val source = result.optString("source", "")
            if (source.isBlank()) {
                showIndexResult(false, "Cloudflare فایل خالی برگرداند؛ چیزی ذخیره نشد.")
                return@performCloudflareRequest
            }
            pendingCloudflareIndexScript = script
            pendingCloudflareIndexSource = source
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "text/javascript"
                putExtra(Intent.EXTRA_TITLE, "${script}-index.js")
            }
            try { startActivityForResult(intent, cloudflareIndexSaveRequest) }
            catch (e: Exception) { pendingCloudflareIndexSource = null; showIndexResult(false, "بازکردن محل ذخیره ناموفق بود: ${e.message}") }
        }
    }

    /** Fetch the current complete Worker source and open the built-in editor. */
    private fun loadCloudflareIndexEditor(script: String) {
        updateProjectReport("در حال دریافت Index برای ویرایش: $script")
        performCloudflareRequest("/v1/cloudflare/index?script=${Uri.encode(script)}") { code, result ->
            if (code !in 200..299 || !result.optBoolean("ok")) {
                showIndexResult(false, "بازکردن Index Editor ناموفق بود: ${result.optString("error", "HTTP $code")}")
                updateProjectReport("شکست بازکردن Index Editor برای $script")
                return@performCloudflareRequest
            }
            val remoteSource = result.optString("source", "")
            if (remoteSource.isBlank()) {
                showIndexResult(false, "Cloudflare کد خالی برگرداند؛ ویرایشگر باز نشد.")
                return@performCloudflareRequest
            }
            val savedDraft = prefs.getString("cloudflare_index_draft_$script", null)
            showCloudflareIndexEditor(script, savedDraft ?: remoteSource, remoteSource)
        }
    }

    private fun showCloudflareIndexEditor(script: String, initialSource: String, remoteSource: String) {
        val editor = EditText(this).apply {
            setText(initialSource)
            textSize = 12f
            typeface = android.graphics.Typeface.MONOSPACE
            gravity = Gravity.TOP or Gravity.START
            minLines = 16
            maxLines = 30
            setHorizontallyScrolling(true)
            isVerticalScrollBarEnabled = true
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setBackgroundColor(Color.rgb(248, 248, 248))
        }
        val status = TextView(this).apply {
            text = if (initialSource == remoteSource) "نسخه دریافت‌شده از Cloudflare" else "پیش‌نویس ذخیره‌شده محلی؛ هنوز Deploy نشده است"
            textSize = 12f
            setTextColor(Color.DKGRAY)
            setPadding(dp(4), dp(6), dp(4), dp(6))
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(8), dp(4), dp(8), dp(4))
            addView(status)
            addView(editor, LinearLayout.LayoutParams(-1, dp(360)))
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Index Editor | $script")
            .setView(content)
            .setNeutralButton("Copy", null)
            .setNegativeButton("Save", null)
            .setPositiveButton("Deploy", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("$script index.js", editor.text.toString()))
                status.text = "متن کامل در حافظه موقت کپی شد."
            }
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener {
                val source = editor.text.toString()
                if (source.isBlank() || source.length > 5_000_000) {
                    status.text = "ذخیره نشد: متن خالی است یا بیش از ۵ مگابایت است."
                    return@setOnClickListener
                }
                prefs.edit().putString("cloudflare_index_draft_$script", source).apply()
                status.text = "Save موفق: پیش‌نویس روی دستگاه ذخیره شد. برای انتشار، Deploy را بزنید."
                updateProjectReport("پیش‌نویس Index برای $script ذخیره شد؛ هنوز Deploy نشده است")
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val source = editor.text.toString()
                if (source.isBlank() || source.length > 5_000_000) {
                    status.text = "Deploy انجام نشد: متن خالی است یا بیش از ۵ مگابایت است."
                    return@setOnClickListener
                }
                AlertDialog.Builder(this)
                    .setTitle("تأیید Deploy")
                    .setMessage("نسخه ویرایش‌شده برای Worker «$script» ارسال و منتشر شود؟ تنظیمات و Bindingهای Worker حفظ می‌شوند.")
                    .setNegativeButton("انصراف", null)
                    .setPositiveButton("Deploy") { _, _ ->
                        prefs.edit().putString("cloudflare_index_draft_$script", source).apply()
                        status.text = "در حال ارسال و Deploy…"
                        updateProjectReport("در حال Deploy نسخه ویرایش‌شده Index برای $script")
                        val payload = org.json.JSONObject().put("script", script).put("filename", "index.js").put("source", source)
                        performCloudflareRequest("/v1/cloudflare/index", "POST", payload) { deployCode, deployResult ->
                            if (deployCode in 200..299 && deployResult.optBoolean("ok")) {
                                status.text = "Deploy موفق شد؛ نسخه جدید روی Cloudflare منتشر شد."
                                prefs.edit().remove("cloudflare_index_draft_$script").apply()
                                showIndexResult(true, "Index ویرایش‌شده با موفقیت Save و Deploy شد.\nWorker: $script")
                                updateProjectReport("موفقیت: Index ویرایش‌شده $script منتشر شد")
                                dialog.dismiss()
                            } else {
                                val reason = deployResult.optString("error", "Cloudflare HTTP $deployCode")
                                status.text = "Deploy ناموفق: $reason"
                                showIndexResult(false, "Deploy ناموفق بود.\nدلیل: $reason\nکد HTTP: $deployCode\nپیش‌نویس روی دستگاه حفظ شد.")
                                updateProjectReport("شکست Deploy ویرایش Index برای $script: $reason")
                            }
                        }
                    }.show()
            }
        }
        dialog.show()
    }

    private fun chooseCloudflareIndexFile(script: String) {
        pendingCloudflareIndexScript = script
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/javascript", "application/javascript", "text/plain", "application/octet-stream"))
        }
        try { startActivityForResult(intent, cloudflareIndexOpenRequest) }
        catch (e: Exception) { showIndexResult(false, "بازکردن انتخاب‌گر فایل ممکن نشد: ${e.message}") }
    }

    private fun deploySelectedCloudflareIndex(uri: Uri) {
        val script = pendingCloudflareIndexScript
        updateProjectReport("در حال خواندن فایل انتخاب‌شده برای $script")
        aiExecutor.execute {
            val source = try { contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: throw Exception("خواندن فایل ممکن نشد") }
            catch (e: Exception) { runOnUiThread { showIndexResult(false, "خواندن فایل شکست خورد: ${e.message}") }; return@execute }
            if (source.isBlank() || source.length > 5_000_000) {
                runOnUiThread { showIndexResult(false, "فایل خالی است یا از حد مجاز ۵ مگابایت بزرگ‌تر است.") }
                return@execute
            }
            val payload = org.json.JSONObject().put("script", script).put("filename", "index.js").put("source", source)
            runOnUiThread {
                AlertDialog.Builder(this).setTitle("تأیید Deploy")
                    .setMessage("فایل انتخاب‌شده برای Worker «$script» ارسال و منتشر شود؟ تنظیمات و Bindingهای Worker حفظ می‌شوند.")
                    .setPositiveButton("Deploy") { _, _ ->
                        updateProjectReport("در حال ارسال Index و انتشار نسخه جدید $script")
                        performCloudflareRequest("/v1/cloudflare/index", "POST", payload) { code, result ->
                            if (code in 200..299 && result.optBoolean("ok")) {
                                showIndexResult(true, "Index با موفقیت جایگزین و نسخه جدید Worker منتشر شد.\nWorker: $script")
                                updateProjectReport("موفقیت: Index مربوط به $script جایگزین و Deploy شد")
                            } else {
                                val reason = result.optString("error", "Cloudflare HTTP $code")
                                showIndexResult(false, "جایگزینی یا Deploy ناموفق بود.\nدلیل: $reason\nکد HTTP: $code")
                                updateProjectReport("شکست Deploy برای $script: $reason")
                            }
                        }
                    }.setNegativeButton("انصراف", null).show()
            }
        }
    }

    private fun showIndexResult(success: Boolean, message: String) {
        val dot = TextView(this).apply {
            text = "●"
            textSize = 25f
            setTextColor(if (success) Color.rgb(0, 170, 70) else Color.RED)
            startAnimation(android.view.animation.AlphaAnimation(0.2f, 1f).apply { duration = 650; repeatMode = android.view.animation.Animation.REVERSE; repeatCount = android.view.animation.Animation.INFINITE })
        }
        val detail = TextView(this).apply { text = message; textSize = 14f; setTextColor(Color.DKGRAY); setPadding(dp(12), dp(8), dp(12), dp(8)) }
        val box = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(dp(12), dp(8), dp(12), dp(8)); addView(dot); addView(detail, LinearLayout.LayoutParams(0, -2, 1f)) }
        AlertDialog.Builder(this).setTitle(if (success) "گزارش موفقیت" else "گزارش شکست")
            .setView(box).setPositiveButton("باشه", null).show()
    }

    /** Build a small, self-contained HTML tool with Workers AI and run it inside InWorking. */
    private fun showBuildIt() {
        val request = EditText(this).apply {
            hint = "مثلاً: یک ماشین‌حساب ساده با جمع، تفریق، ضرب و تقسیم بساز"
            minLines = 3
            maxLines = 5
            gravity = Gravity.TOP or Gravity.START
            textSize = 16f
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val help = TextView(this).apply {
            text = "نام ابزار یا توضیح کار آن را بنویسید. ابزار ساخته‌شده در کادر قابل استفاده باز می‌شود. نمونه: ماشین‌حساب، مبدل واحد، تایمر، دفتر یادداشت."
            textSize = 13f
            setTextColor(Color.DKGRAY)
            setPadding(0, dp(8), 0, dp(8))
        }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
            addView(help)
            addView(request, LinearLayout.LayoutParams(-1, dp(116)))
        }
        AlertDialog.Builder(this).setTitle("Build It | ساخت ابزار")
            .setView(layout)
            .setPositiveButton("Build It", null)
            .setNegativeButton("بستن", null)
            .create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val userRequest = request.text.toString().trim()
                        if (userRequest.isBlank()) {
                            request.error = "نام ابزار یا درخواست ساخت را بنویسید"
                            return@setOnClickListener
                        }
                        dialog.dismiss()
                        generateAndShowTool(userRequest)
                    }
                }
            }.show()
    }

    private fun generateAndShowTool(userRequest: String) {
        val base = prefs.getString("ai_worker_url", "").orEmpty().trimEnd('/')
        val token = aiAccessTokenForSession
        if (base.isBlank() || token.isNullOrBlank()) {
            AlertDialog.Builder(this).setTitle("اتصال لازم است")
                .setMessage("ابتدا در Setup اتصال Cloudflare و APP_ACCESS_TOKEN را تنظیم و آزمایش کنید.")
                .setPositiveButton("تنظیم اتصال") { _, _ -> configureAiBridge() }
                .setNegativeButton("بستن", null).show()
            return
        }
        if (aiRequestRunning) {
            toast("درخواست هوش مصنوعی دیگری در حال اجراست؛ کمی صبر کنید")
            return
        }
        val progressDialog = AlertDialog.Builder(this).setTitle("Build It")
            .setMessage("در حال ساخت ابزار «$userRequest» با Workers AI رایگان…")
            .setCancelable(false).create()
        progressDialog.show()
        aiRequestRunning = true
        updateProjectReport("Build It: ساخت ابزار «$userRequest» آغاز شد")
        val prompt = """
            Create a complete, polished, usable mini-tool as ONE self-contained HTML document.
            User's requested tool: $userRequest
            Requirements:
            - Return ONLY raw HTML starting with <!doctype html> or <html>. No markdown fences, no explanation.
            - All CSS and JavaScript must be inline. Do not use external libraries, fonts, images, APIs, CDNs, or network calls.
            - Must work offline inside Android WebView, be responsive for a phone screen, and use Persian UI labels unless the requested tool clearly needs another language.
            - Implement the actual requested functionality, not a mockup. Include clear input labels, usable controls, validation, and helpful result messages.
            - Use accessible large touch targets, readable contrast, and a simple attractive layout.
            - Do not include dangerous, illegal, deceptive, financial-trading, credential-stealing, or device-control functionality.
            - Keep the code reasonably compact and ensure all tags and scripts are complete.
        """.trimIndent()
        aiExecutor.execute {
            var connection: HttpURLConnection? = null
            var html = ""
            var error = ""
            try {
                val payload = org.json.JSONObject().put("message", prompt)
                connection = (URL("$base/v1/assistant").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20000
                    readTimeout = 120000
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "application/json")
                }
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                val result = org.json.JSONObject(body)
                if (code !in 200..299 || !result.optBoolean("ok", false)) {
                    error = result.optString("error", "ساخت ابزار ناموفق بود (HTTP $code)")
                } else {
                    val answer = result.optString("answer", "")
                    val cleaned = answer.replace(Regex("^```(?:html)?\\s*", RegexOption.IGNORE_CASE), "")
                        .replace(Regex("\\s*```\\s*$"), "").trim()
                    val start = cleaned.indexOf("<html", ignoreCase = true).let { a ->
                        val d = cleaned.indexOf("<!doctype", ignoreCase = true)
                        if (d >= 0 && (a < 0 || d < a)) d else a
                    }
                    if (start < 0) error = "هوش مصنوعی کد HTML قابل اجرا برنگرداند. دوباره با توضیح ساده‌تر تلاش کنید."
                    else html = cleaned.substring(start)
                }
            } catch (e: Exception) {
                error = e.message ?: "خطای ارتباط با Cloudflare"
            } finally {
                connection?.disconnect()
                aiRequestRunning = false
            }
            runOnUiThread {
                progressDialog.dismiss()
                if (error.isNotBlank()) {
                    updateProjectReport("Build It ناموفق بود: $error")
                    AlertDialog.Builder(this).setTitle("ساخت ابزار ناموفق بود").setMessage(error)
                        .setPositiveButton("تلاش دوباره") { _, _ -> showBuildIt() }
                        .setNegativeButton("بستن", null).show()
                } else {
                    updateProjectReport("Build It: ابزار «$userRequest» ساخته شد و آماده استفاده است")
                    showGeneratedTool(userRequest, html)
                }
            }
        }
    }

    private fun showGeneratedTool(toolName: String, html: String) {
        val toolView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.setSupportZoom(true)
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean = true
                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                    val uri = request?.url ?: return null
                    return if (uri.host == "inworking.local" || uri.scheme == "data" || uri.scheme == "about") null
                    else WebResourceResponse("text/plain", "UTF-8", 403, "Blocked", emptyMap(), java.io.ByteArrayInputStream(ByteArray(0)))
                }
            }
            loadDataWithBaseURL("https://inworking.local/", html, "text/html", "UTF-8", null)
        }
        val height = (resources.displayMetrics.heightPixels * 0.68f).toInt().coerceAtLeast(dp(320))
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@MainActivity).apply {
                text = "ابزار ساخته‌شده: $toolName"
                textSize = 14f
                setTextColor(Color.rgb(20, 52, 76))
                setPadding(dp(10), dp(8), dp(10), dp(8))
            })
            addView(toolView, LinearLayout.LayoutParams(-1, height))
        }
        AlertDialog.Builder(this).setTitle("Build It | ابزار آماده استفاده")
            .setView(container)
            .setPositiveButton("بستن", null)
            .setNeutralButton("کپی کد HTML", null)
            .create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("$toolName.html", html))
                        toast("کد HTML ابزار کپی شد")
                    }
                }
            }.show()
    }

    private fun showLastNews() {
        val categories = arrayOf("سیاسی", "حوادث")
        val lists = arrayOf(mutableListOf<org.json.JSONObject>(), mutableListOf<org.json.JSONObject>())
        val rootContent = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val contents = Array(2) { LinearLayout(this).apply { orientation = LinearLayout.VERTICAL } }
        val statuses = Array(2) { index -> TextView(this).apply {
            text = "در حال آماده‌سازی ردیف ${categories[index]}…"
            textSize = 13f
            setPadding(dp(8), dp(5), dp(8), dp(5))
        } }
        for (i in 0..1) {
            val header = TextView(this).apply {
                text = "${categories[i]}"
                textSize = 18f
                setTypeface(null, android.graphics.Typeface.BOLD)
                setPadding(dp(10), dp(12), dp(10), dp(5))
                setBackgroundColor(Color.rgb(225, 235, 245))
            }
            rootContent.addView(header)
            rootContent.addView(statuses[i])
            rootContent.addView(contents[i])
        }
        val scroll = ScrollView(this).apply {
            addView(rootContent)
            isFillViewport = true
        }
        val dialog = AlertDialog.Builder(this).setTitle("Last News | Cloudflare")
            .setView(scroll)
            .setPositiveButton("به‌روزرسانی", null)
            .setNegativeButton("بستن", null).create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                loadLastNews(0, lists, contents, statuses, categories)
                loadLastNews(1, lists, contents, statuses, categories)
            }
        }
        dialog.show()
        loadLastNews(0, lists, contents, statuses, categories)
        loadLastNews(1, lists, contents, statuses, categories)
    }

    private fun loadLastNews(
        category: Int,
        lists: Array<MutableList<org.json.JSONObject>>,
        contents: Array<LinearLayout>,
        statuses: Array<TextView>,
        categories: Array<String>
    ) {
        statuses[category].text = "در حال دریافت خبرهای ${categories[category]} از Cloudflare Worker…"
        performCloudflareRequest("/v1/news?category=${if (category == 0) "politics" else "incidents"}") { code, result ->
            if (code !in 200..299 || !result.optBoolean("ok", false)) {
                statuses[category].text = "دریافت ناموفق بود: ${result.optString("error", "خطای ارتباط") }"
                updateProjectReport("Last News: دریافت دسته ${categories[category]} ناموفق بود")
                return@performCloudflareRequest
            }
            val array = result.optJSONArray("articles") ?: org.json.JSONArray()
            val parsed = mutableListOf<org.json.JSONObject>()
            for (i in 0 until array.length()) array.optJSONObject(i)?.let { parsed.add(it) }
            lists[category].clear(); lists[category].addAll(parsed)
            renderNewsCategory(lists, category, contents[category], statuses[category], categories)
            updateProjectReport("Last News: ${parsed.size} خبر در دسته ${categories[category]} دریافت شد")
        }
    }

    private fun renderNewsCategory(
        lists: Array<MutableList<org.json.JSONObject>>,
        category: Int,
        content: LinearLayout,
        status: TextView,
        categories: Array<String>
    ) {
        content.removeAllViews()
        val articles = lists[category]
        if (articles.isEmpty()) {
            val empty = TextView(this).apply {
                text = "برای این ردیف خبری دریافت نشد؛ اتصال یا منبع RSS را بررسی و به‌روزرسانی کنید."
                setPadding(dp(12), dp(12), dp(12), dp(12))
            }
            content.addView(empty)
            status.text = "${categories[category]} — بدون نتیجه"
            return
        }
        articles.forEachIndexed { index, article ->
            val title = article.optString("title", "بدون عنوان")
            val source = article.optString("source", "منبع نامشخص")
            val date = article.optString("published", "")
            val item = TextView(this).apply {
                text = "${index + 1}. $title\n$source${if (date.isNotBlank()) " • $date" else ""}\nبرای بازکردن خبر لمس کنید"
                textSize = 14f
                setPadding(dp(10), dp(11), dp(10), dp(11))
                setBackgroundColor(if (index % 2 == 0) Color.rgb(247, 249, 251) else Color.WHITE)
                setOnClickListener {
                    val link = article.optString("url", "")
                    if (link.startsWith("https://") || link.startsWith("http://")) {
                        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                        catch (_: Exception) { toast("بازکردن لینک خبر ممکن نشد") }
                    } else toast("لینک معتبر برای این خبر موجود نیست")
                }
            }
            content.addView(item)
            content.addView(View(this).apply { setBackgroundColor(Color.LTGRAY) }, LinearLayout.LayoutParams(-1, dp(1)))
        }
        status.text = "${categories[category]} — ${articles.size} خبر از Google News RSS"
    }

    private fun showCloudflareManager() {
        performCloudflareRequest("/v1/cloudflare/workers") { code, result ->
            if (code !in 200..299 || !result.optBoolean("ok", false)) {
                AlertDialog.Builder(this).setTitle("مدیریت Cloudflare")
                    .setMessage(result.optString("error", "دریافت فهرست Workerها ناموفق بود"))
                    .setPositiveButton("راهنما") { _, _ -> configureAiBridge() }
                    .setNegativeButton("بستن", null).show()
                return@performCloudflareRequest
            }
            val workers = result.optJSONArray("workers") ?: org.json.JSONArray()
            if (workers.length() == 0) {
                AlertDialog.Builder(this).setTitle("Workerهای حساب")
                    .setMessage("Workerای پیدا نشد. ابتدا با Creat Action یک Worker بسازید.")
                    .setPositiveButton("Creat Action") { _, _ ->
                        openCloudflarePage("https://dash.cloudflare.com/?to=/:account/workers-and-pages")
                    }.setNegativeButton("بستن", null).show()
                return@performCloudflareRequest
            }
            val names = Array(workers.length()) { i -> workers.optJSONObject(i)?.optString("id", "") ?: "" }
            AlertDialog.Builder(this).setTitle("انتخاب Worker برای مدیریت Secretها")
                .setItems(names) { _, which -> showWorkerSecrets(names[which]) }
                .setNegativeButton("بستن", null).show()
        }
    }

    private fun showWorkerSecrets(script: String) {
        performCloudflareRequest("/v1/cloudflare/secrets?script=${Uri.encode(script)}") { code, result ->
            if (code !in 200..299 || !result.optBoolean("ok", false)) {
                AlertDialog.Builder(this).setTitle(script).setMessage(result.optString("error", "دریافت Secretها ناموفق بود"))
                    .setPositiveButton("باشه", null).show()
                return@performCloudflareRequest
            }
            val array = result.optJSONArray("secrets") ?: org.json.JSONArray()
            val names = ArrayList<String>()
            for (i in 0 until array.length()) names.add(array.optJSONObject(i)?.optString("name", "") ?: "")
            val options = names.toMutableList().apply { add("＋ افزودن Secret جدید") }.toTypedArray()
            AlertDialog.Builder(this).setTitle("Secretهای $script")
                .setItems(options) { _, which ->
                    if (which == options.lastIndex) addWorkerSecret(script)
                    else showWorkerSecretActions(script, names[which])
                }
                .setNegativeButton("بستن", null).show()
        }
    }

    private fun showWorkerSecretActions(script: String, name: String) {
        AlertDialog.Builder(this).setTitle("API: $name")
            .setItems(arrayOf("ویرایش / جایگزینی API Token", "حذف API", "بازگشت")) { _, which ->
                when (which) {
                    0 -> editWorkerSecret(script, name)
                    1 -> confirmDeleteWorkerSecret(script, name)
                }
            }.setNegativeButton("بستن", null).show()
    }

    private fun addWorkerSecret(script: String) = editOrCreateWorkerSecret(script, null)

    private fun editWorkerSecret(script: String, existingName: String) = editOrCreateWorkerSecret(script, existingName)

    private fun editOrCreateWorkerSecret(script: String, existingName: String?) {
        val name = EditText(this).apply {
            hint = "API Name (مثلاً SERVICE_API_TOKEN)"
            setSingleLine(true)
            setText(existingName.orEmpty())
            isEnabled = existingName == null
        }
        val value = EditText(this).apply {
            hint = "API Token"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), 0)
            addView(TextView(this@MainActivity).apply { text = "API Name"; textSize = 12f; setTextColor(Color.DKGRAY) })
            addView(name)
            addView(TextView(this@MainActivity).apply { text = "API Token"; textSize = 12f; setTextColor(Color.DKGRAY); setPadding(0, dp(8), 0, 0) })
            addView(value)
        }
        val isEdit = existingName != null
        AlertDialog.Builder(this).setTitle(if (isEdit) "ویرایش API در $script" else "افزودن API به $script")
            .setView(box)
            .setMessage("مقدار Token فقط به Worker ارسال می‌شود؛ نمایش داده یا برای مدل هوش مصنوعی فرستاده نمی‌شود. اطلاعات اتصال اصلی محافظت شده‌اند.")
            .setPositiveButton(if (isEdit) "جایگزینی" else "افزودن") { _, _ ->
                val n = name.text.toString().trim()
                val v = value.text.toString()
                if (!n.matches(Regex("[A-Z][A-Z0-9_]{1,63}")) || v.isBlank()) {
                    toast("API Name معتبر و API Token را وارد کنید")
                    return@setPositiveButton
                }
                val payload = org.json.JSONObject().put("script", script).put("name", n)
                    .put("value", v).put("action", if (isEdit) "update" else "create")
                performCloudflareRequest("/v1/cloudflare/secrets", "POST", payload) { code, result ->
                    val ok = code in 200..299 && result.optBoolean("ok")
                    toast(if (ok) if (isEdit) "API Token با موفقیت جایگزین شد" else "API اضافه شد"
                        else result.optString("error", "عملیات API ناموفق بود"))
                    if (ok) showWorkerSecrets(script)
                }
            }.setNegativeButton("انصراف", null).show()
    }

    private fun confirmDeleteWorkerSecret(script: String, name: String) {
        AlertDialog.Builder(this).setTitle("حذف Secret")
            .setMessage("آیا Secret با نام $name از Worker $script حذف شود؟ مقدار آن قابل مشاهده نیست.")
            .setPositiveButton("حذف") { _, _ ->
                performCloudflareRequest("/v1/cloudflare/secrets?script=${Uri.encode(script)}&name=${Uri.encode(name)}", "DELETE") { code, result ->
                    toast(if (code in 200..299 && result.optBoolean("ok")) "Secret حذف شد" else result.optString("error", "حذف ناموفق بود"))
                    if (code in 200..299) showWorkerSecrets(script)
                }
            }.setNegativeButton("انصراف", null).show()
    }

    private fun sendAiRequest(userPrompt: String) {
        val base = prefs.getString("ai_worker_url", "").orEmpty().trimEnd('/')
        val token = aiAccessTokenForSession ?: return
        val owner = prefs.getString("github_owner", "").orEmpty()
        val repo = prefs.getString("github_repo", "").orEmpty()
        val page = current()?.url.orEmpty()
        val context = """
            اطلاعات محیط InWorking:
            مخزن GitHub تنظیم‌شده: ${if (owner.isBlank() || repo.isBlank()) "تنظیم نشده" else "$owner/$repo"}
            خلاصه آخرین وضعیت Build دریافت‌شده در برنامه: $latestBuildSummary
            صفحه فعال مرورگر: $page
            توجه: این اطلاعات فقط زمینه کمکی هستند؛ اگر گزارش کامل خطا لازم است از کاربر بخواه آن را ارسال کند.
            درخواست کاربر:
            $userPrompt
        """.trimIndent()
        aiRequestRunning = true
        updateProjectReport("درخواست برای تحلیل متنی Cloudflare Workers AI ارسال شد")
        val progressDialog = AlertDialog.Builder(this).setTitle("دستیار هوشمند")
            .setMessage("در حال تحلیل با مدل رایگان Cloudflare...")
            .setCancelable(false).create()
        progressDialog.show()
        aiExecutor.execute {
            var connection: HttpURLConnection? = null
            var answer = ""
            var error = ""
            try {
                val payload = org.json.JSONObject().put("message", context)
                connection = (URL("$base/v1/assistant").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20000
                    readTimeout = 90000
                    doOutput = true
                    setRequestProperty("Authorization", "Bearer $token")
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    setRequestProperty("Accept", "application/json")
                }
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                val result = org.json.JSONObject(body)
                if (code !in 200..299 || !result.optBoolean("ok", false)) error = result.optString("error", "پاسخ ناموفق از Worker (HTTP $code)")
                else answer = result.optString("answer", "پاسخ متنی دریافت نشد")
            } catch (e: Exception) { error = e.message ?: "خطای ارتباطی نامشخص" }
            finally { connection?.disconnect(); aiRequestRunning = false }
            runOnUiThread {
                progressDialog.dismiss()
                if (error.isNotBlank()) {
                    updateProjectReport("تحلیل متنی ناموفق بود: $error")
                    AlertDialog.Builder(this).setTitle("خطا در دستیار هوشمند").setMessage(error)
                        .setPositiveButton("تنظیم اتصال") { _, _ -> configureAiBridge() }
                        .setNegativeButton("بستن", null).show()
                } else {
                    updateProjectReport("پاسخ دستیار متنی Cloudflare دریافت شد")
                    AlertDialog.Builder(this).setTitle("گزارش دستیار هوشمند").setMessage(answer)
                        .setPositiveButton("کپی پاسخ") { _, _ ->
                            val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("InWorking AI", answer))
                            toast("پاسخ کپی شد")
                        }.setNegativeButton("بستن", null).show()
                }
            }
        }
    }

    private data class WebFileResult(val title: String, val url: String, val snippet: String)

    /** Internet file finder. Uses DuckDuckGo HTML search over HTTPS; results are links,
     * not proof that a remote file is safe or downloadable. */
    private fun showWebFileFinder() {
        val input = EditText(this).apply {
            hint = "مثلاً: راهنمای Kotlin یا نام فایل"
            setSingleLine(true)
            textSize = 16f
        }
        val formats = arrayOf("همه فرمت‌ها", "PDF", "DOC/DOCX", "XLS/XLSX", "PPT/PPTX", "ZIP/RAR", "TXT/CSV", "APK", "تصویر", "صوت", "ویدئو", "کد برنامه‌نویسی", "سایر فرمت‌ها (پسوند دلخواه)")
        val spinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, formats)
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
            addView(input, LinearLayout.LayoutParams(-1, dp(52)))
            addView(spinner, LinearLayout.LayoutParams(-1, dp(48)))
        }
        AlertDialog.Builder(this)
            .setTitle("Web Finder | جستجوی فایل در اینترنت")
            .setMessage("نام یا موضوع فایل را وارد کنید و در صورت تمایل نوع فایل را مشخص کنید.")
            .setView(box)
            .setPositiveButton("جستجو", null)
            .setNeutralButton("راهنما", null)
            .setNegativeButton("بستن", null)
            .create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val query = input.text.toString().trim()
                        if (query.isBlank()) { input.error = "عبارت جستجو را وارد کنید"; return@setOnClickListener }
                        val type = spinner.selectedItemPosition
                        dialog.dismiss()
                        if (type == 12) {
                            val extensionInput = EditText(this).apply { hint = "مثلاً epub یا 3mf"; setSingleLine(true) }
                            AlertDialog.Builder(this).setTitle("پسوند فایل دلخواه").setView(extensionInput)
                                .setPositiveButton("ادامه جستجو") { _, _ ->
                                    val ext = extensionInput.text.toString().trim().removePrefix(".").filter { it.isLetterOrDigit() || it == '_' || it == '-' }
                                    if (ext.isBlank()) toast("پسوند معتبر وارد کنید") else searchWebFiles(query, 12, ".$ext", ext)
                                }.setNegativeButton("لغو", null).show()
                        } else searchWebFiles(query, type, formats[type])
                    }
                    dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                        AlertDialog.Builder(this)
                            .setTitle("راهنمای Web Finder")
                            .setMessage("جستجو از طریق موتور جستجوی اینترنتی انجام می‌شود. لینک‌ها ممکن است تغییر کنند یا محدود باشند. پیش از دانلود، منبع و فایل را بررسی کنید. اگر نتیجه‌ای پیدا نشود، گزارش جستجو و لینک جستجوی جایگزین نمایش داده می‌شود.")
                            .setPositiveButton("متوجه شدم", null).show()
                    }
                }
                dialog.show()
            }
    }

    private fun searchWebFiles(query: String, type: Int, typeLabel: String, customExtension: String = "") {
        val extensions = when (type) {
            1 -> "pdf"
            2 -> "doc OR docx"
            3 -> "xls OR xlsx"
            4 -> "ppt OR pptx"
            5 -> "zip OR rar"
            6 -> "txt OR csv"
            7 -> "apk"
            8 -> "jpg OR jpeg OR png OR webp OR gif"
            9 -> "mp3 OR wav OR ogg OR m4a"
            10 -> "mp4 OR webm OR mkv OR avi"
            11 -> "kt OR java OR py OR js OR html OR css OR c OR cpp"
            12 -> customExtension
            else -> ""
        }
        val searchTerms = if (extensions.isBlank()) query else "$query ($extensions)"
        val encoded = Uri.encode(searchTerms)
        val ddgUrl = "https://html.duckduckgo.com/html/?q=$encoded"
        val googleUrl = "https://www.google.com/search?q=${Uri.encode(if (extensions.isBlank()) query else "$query filetype:${extensions.split(" OR ").first()}")}"
        updateProjectReport("Web Finder: جستجوی اینترنتی «$query»؛ نوع $typeLabel")
        val progressDialog = AlertDialog.Builder(this).setTitle("Web Finder")
            .setMessage("در حال جستجو در اینترنت…").setNegativeButton("لغو", null).create()
        progressDialog.show()
        val cancelled = java.util.concurrent.atomic.AtomicBoolean(false)
        progressDialog.setOnDismissListener { cancelled.set(true) }
        aiExecutor.execute {
            val results = mutableListOf<WebFileResult>()
            var failure = ""
            try {
                val connection = (URL(ddgUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 12000
                    readTimeout = 15000
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
                    setRequestProperty("Accept", "text/html,application/xhtml+xml")
                }
                try {
                    val code = connection.responseCode
                    if (code !in 200..299) throw java.io.IOException("موتور جستجو پاسخ HTTP $code داد")
                    val html = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val anchorRegex = Regex("(?is)<a[^>]*class=[\"'][^\"']*result__a[^\"']*[\"'][^>]*href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>")
                    val snippetRegex = Regex("(?is)<a[^>]*class=[\"'][^\"']*result__snippet[^\"']*[\"'][^>]*>(.*?)</a>|<div[^>]*class=[\"'][^\"']*result__snippet[^\"']*[\"'][^>]*>(.*?)</div>")
                    val snippets = snippetRegex.findAll(html).map { cleanSearchHtml(it.groupValues[1].ifBlank { it.groupValues[2] }) }.toList()
                    anchorRegex.findAll(html).take(15).forEachIndexed { index, match ->
                        var target = decodeSearchUrl(match.groupValues[1])
                        if (target.startsWith("//")) target = "https:$target"
                        if (target.startsWith("http://") || target.startsWith("https://")) {
                            val title = cleanSearchHtml(match.groupValues[2]).ifBlank { target }
                            results.add(WebFileResult(title, target, snippets.getOrNull(index).orEmpty()))
                        }
                    }
                    if (results.isEmpty()) failure = "موتور جستجو نتیجه قابل استخراجی برنگرداند؛ ممکن است دسترسی محدود یا قالب صفحه تغییر کرده باشد."
                } finally { connection.disconnect() }
            } catch (e: Exception) {
                failure = e.message ?: "خطای ناشناخته در جستجو"
            }
            runOnUiThread {
                if (cancelled.get() || isFinishing) return@runOnUiThread
                progressDialog.dismiss()
                showWebFileSearchReport(query, typeLabel, results, failure, googleUrl)
            }
        }
    }

    private fun cleanSearchHtml(value: String): String = android.text.Html.fromHtml(value).toString().replace(Regex("\\s+"), " ").trim()

    private fun decodeSearchUrl(raw: String): String {
        val decoded = raw.replace("&amp;", "&")
        return try {
            val uri = Uri.parse(decoded)
            val redirect = uri.getQueryParameter("uddg")
            redirect ?: decoded
        } catch (_: Exception) { decoded }
    }

    private fun showWebFileSearchReport(query: String, typeLabel: String, results: List<WebFileResult>, failure: String, fallbackUrl: String) {
        if (results.isEmpty()) {
            updateProjectReport("Web Finder: نتیجه مستقیمی پیدا نشد؛ گزارش جستجو آماده است")
            AlertDialog.Builder(this)
                .setTitle("گزارش جستجوی Web Finder")
                .setMessage("عبارت: $query\nنوع فایل: $typeLabel\nموتور بررسی‌شده: DuckDuckGo HTML\nنتیجه: لینک قابل‌استخراجی پیدا نشد.\nجزئیات: ${failure.ifBlank { "نتیجه‌ای بازگردانده نشد." }}\n\nاین به معنی نبودن فایل در کل اینترنت نیست. می‌توانید جستجو را با عبارت کوتاه‌تر یا موتور جایگزین ادامه دهید.")
                .setPositiveButton("جستجو در Google") { _, _ -> current()?.loadUrl(fallbackUrl) }
                .setNeutralButton("کپی گزارش") { _, _ ->
                    val report = "Web Finder\nQuery: $query\nType: $typeLabel\nEngine: DuckDuckGo HTML\nResult: No extractable links\nDetails: $failure\nFallback: $fallbackUrl"
                    (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Web Finder report", report))
                    toast("گزارش جستجو کپی شد")
                }.setNegativeButton("بستن", null).show()
            return
        }
        updateProjectReport("Web Finder: ${results.size} لینک برای «$query» پیدا شد")
        val labels = results.mapIndexed { i, r -> "${i + 1}. ${r.title}\n${r.url}" }.toTypedArray()
        AlertDialog.Builder(this).setTitle("نتایج Web Finder (${results.size})")
            .setItems(labels) { _, which ->
                val item = results[which]
                AlertDialog.Builder(this).setTitle(item.title)
                    .setMessage(item.url + if (item.snippet.isBlank()) "" else "\n\n${item.snippet}")
                    .setPositiveButton("بازکردن لینک") { _, _ -> current()?.loadUrl(item.url) }
                    .setNeutralButton("کپی لینک") { _, _ ->
                        (getSystemService(CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("File link", item.url))
                        toast("لینک کپی شد")
                    }.setNegativeButton("بازگشت", null).show()
            }
            .setNeutralButton("جستجو در Google") { _, _ -> current()?.loadUrl(fallbackUrl) }
            .setNegativeButton("بستن", null).show()
    }


    private data class GameSearchResult(val title: String, val url: String, val snippet: String)
    private var pendingGameHtml: String? = null
    private val gameHtmlExportRequest = 709

    /** Games hub: online discovery, a local human-vs-AI game, and a lightweight game prototype exporter. */
    private fun showGamesOnline() {
        val options = arrayOf("جستجوی بازی آنلاین", "بازی دونفره با InWorking", "ساخت بازی از روی مشخصات و خروجی HTML", "راهنمای خروجی APK")
        AlertDialog.Builder(this).setTitle("Games Online")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> showOnlineGameSearch()
                    1 -> startTicTacToe()
                    2 -> showGameCreator()
                    3 -> AlertDialog.Builder(this).setTitle("خروجی اندروید")
                        .setMessage("در این نسخه می‌توان نمونهٔ قابل‌بازی HTML ساخت و ذخیره کرد. تولید APK واقعی به پروژهٔ اندروید و فرایند کامپایل Gradle (محلی یا GitHub Actions) نیاز دارد؛ فایل HTML به‌تنهایی APK نیست. این مسیر در مرحلهٔ بعد به خروجی پروژهٔ اندروید و ساخت APK متصل می‌شود.")
                        .setPositiveButton("متوجه شدم", null).show()
                }
            }.setNegativeButton("بستن", null).show()
    }

    private fun showOnlineGameSearch() {
        val query = EditText(this).apply { hint = "نام بازی یا سبک؛ مثلاً شطرنج آنلاین"; textSize = 16f }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), dp(4)); addView(query, LinearLayout.LayoutParams(-1, dp(54))) }
        AlertDialog.Builder(this).setTitle("جستجوی بازی در اینترنت").setMessage("نام بازی یا سبک موردنظر را وارد کنید.")
            .setView(box).setPositiveButton("جستجو", null).setNegativeButton("لغو", null).create().also { dialog ->
                dialog.setOnShowListener { dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                    val q = query.text.toString().trim()
                    if (q.isBlank()) { query.error = "نام بازی را وارد کنید"; return@setOnClickListener }
                    dialog.dismiss(); searchOnlineGames(q)
                } }
                dialog.show()
            }
    }

    private fun searchOnlineGames(query: String) {
        val searchUrl = "https://html.duckduckgo.com/html/?q=${Uri.encode("$query online game play")}" 
        val fallback = "https://www.google.com/search?q=${Uri.encode("$query online game play")}" 
        val progressDialog = AlertDialog.Builder(this).setTitle("Games Online").setMessage("در حال جستجوی بازی‌ها…").setNegativeButton("لغو", null).create()
        progressDialog.show()
        val cancelled = java.util.concurrent.atomic.AtomicBoolean(false)
        progressDialog.setOnDismissListener { cancelled.set(true) }
        aiExecutor.execute {
            val found = mutableListOf<GameSearchResult>(); var problem = ""
            try {
                val c = (URL(searchUrl).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12000; readTimeout = 15000
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 10) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
                }
                try {
                    val code = c.responseCode
                    if (code !in 200..299) throw java.io.IOException("HTTP $code")
                    val html = c.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                    val links = Regex("(?is)<a[^>]*class=[\"'][^\"']*result__a[^\"']*[\"'][^>]*href=[\"']([^\"']+)[\"'][^>]*>(.*?)</a>")
                    val snippets = Regex("(?is)<(?:a|div)[^>]*class=[\"'][^\"']*result__snippet[^\"']*[\"'][^>]*>(.*?)</(?:a|div)>").findAll(html).map { cleanSearchHtml(it.groupValues[1]) }.toList()
                    links.findAll(html).take(15).forEachIndexed { i, m ->
                        val u = decodeSearchUrl(m.groupValues[1]); if (u.startsWith("https://") || u.startsWith("http://"))
                            found.add(GameSearchResult(cleanSearchHtml(m.groupValues[2]).ifBlank { u }, u, snippets.getOrNull(i).orEmpty()))
                    }
                    if (found.isEmpty()) problem = "نتیجه‌ای از صفحهٔ جستجو قابل استخراج نبود؛ ممکن است موتور جستجو دسترسی را محدود کرده باشد."
                } finally { c.disconnect() }
            } catch (e: Exception) { problem = e.message ?: "خطای جستجو" }
            runOnUiThread {
                if (cancelled.get() || isFinishing) return@runOnUiThread
                progressDialog.dismiss()
                if (found.isEmpty()) {
                    AlertDialog.Builder(this).setTitle("گزارش جستجوی بازی")
                        .setMessage("عبارت: $query\nمنبع بررسی‌شده: DuckDuckGo\nنتیجه: لینک قابل استخراج پیدا نشد.\nجزئیات: $problem\nجستجوی جایگزین:")
                        .setPositiveButton("بازکردن جستجوی جایگزین") { _, _ -> current()?.loadUrl(fallback) }.setNegativeButton("بستن", null).show()
                } else {
                    val labels = found.mapIndexed { i, r -> "${i + 1}. ${r.title}\n${r.snippet.take(130)}\n${r.url}" }.toTypedArray()
                    AlertDialog.Builder(this).setTitle("نتایج بازی (${found.size})").setItems(labels) { _, i -> current()?.loadUrl(found[i].url) }
                        .setNeutralButton("جستجوی وب کامل") { _, _ -> current()?.loadUrl(fallback) }.setNegativeButton("بستن", null).show()
                }
            }
        }
    }

    private fun startTicTacToe() {
        val board = Array(9) { "" }
        val cells = Array(9) { Button(this).apply { text = " "; textSize = 28f; isAllCaps = false } }
        val status = TextView(this).apply { text = "شما X هستید؛ نوبت شماست"; textSize = 17f; gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(8)) }
        val grid = GridLayout(this).apply { columnCount = 3; rowCount = 3 }
        cells.forEachIndexed { i, b ->
            b.setOnClickListener {
                if (board[i].isNotEmpty() || winner(board) != null) return@setOnClickListener
                board[i] = "X"; b.text = "X"
                var w = winner(board)
                if (w == null && board.any { it.isEmpty() }) {
                    val move = bestO(board); if (move >= 0) { board[move] = "O"; cells[move].text = "O" }
                    w = winner(board)
                }
                status.text = when (w) { "X" -> "آفرین! شما برنده شدید."; "O" -> "InWorking برنده شد!"; "draw" -> "مساوی شد!"; else -> "نوبت شماست؛ X" }
            }
            grid.addView(b, GridLayout.LayoutParams().apply { width = 0; height = dp(76); columnSpec = GridLayout.spec(i % 3, 1f); rowSpec = GridLayout.spec(i / 3, 1f); setMargins(dp(3), dp(3), dp(3), dp(3)) })
        }
        val layout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(8), dp(12), dp(8)); addView(status); addView(grid) }
        AlertDialog.Builder(this).setTitle("بازی دوز | شما در برابر InWorking").setView(layout)
            .setPositiveButton("شروع دوباره") { _, _ -> startTicTacToe() }.setNegativeButton("پایان", null).show()
    }

    private fun winner(b: Array<String>): String? {
        val lines = arrayOf(intArrayOf(0,1,2), intArrayOf(3,4,5), intArrayOf(6,7,8), intArrayOf(0,3,6), intArrayOf(1,4,7), intArrayOf(2,5,8), intArrayOf(0,4,8), intArrayOf(2,4,6))
        for (line in lines) if (b[line[0]].isNotEmpty() && b[line[0]] == b[line[1]] && b[line[1]] == b[line[2]]) return b[line[0]]
        return if (b.all { it.isNotEmpty() }) "draw" else null
    }

    private fun bestO(board: Array<String>): Int {
        var bestScore = Int.MIN_VALUE; var best = -1
        for (i in board.indices) if (board[i].isEmpty()) {
            board[i] = "O"; val score = minimax(board, false, 0); board[i] = ""
            if (score > bestScore) { bestScore = score; best = i }
        }
        return best
    }
    private fun minimax(b: Array<String>, maximizing: Boolean, depth: Int): Int {
        when (winner(b)) { "O" -> return 10 - depth; "X" -> return depth - 10; "draw" -> return 0 }
        var best = if (maximizing) Int.MIN_VALUE else Int.MAX_VALUE
        for (i in b.indices) if (b[i].isEmpty()) {
            b[i] = if (maximizing) "O" else "X"; val score = minimax(b, !maximizing, depth + 1); b[i] = ""
            best = if (maximizing) maxOf(best, score) else minOf(best, score)
        }
        return best
    }

    private fun showGameCreator() {
        val title = EditText(this).apply { hint = "نام بازی؛ مثلاً شکار ستاره‌ها"; textSize = 16f }
        val details = EditText(this).apply { hint = "قوانین، هدف، شخصیت‌ها، امتیازدهی و کنترل‌ها را شرح دهید"; minLines = 4; gravity = Gravity.TOP; textSize = 15f }
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), dp(4)); addView(title, LinearLayout.LayoutParams(-1, dp(52))); addView(details, LinearLayout.LayoutParams(-1, dp(130))) }
        AlertDialog.Builder(this).setTitle("ساخت بازی با InWorking").setMessage("مشخصات بازی را بنویسید. در این نسخه یک نمونهٔ HTML مستقل و قابل اجرا ساخته می‌شود.")
            .setView(box).setPositiveButton("ساخت نمونه", null).setNegativeButton("لغو", null).create().also { d ->
                d.setOnShowListener { d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                    val name = title.text.toString().trim(); val spec = details.text.toString().trim()
                    if (name.isBlank() || spec.isBlank()) { title.error = if (name.isBlank()) "نام بازی را وارد کنید" else null; details.error = if (spec.isBlank()) "مشخصات بازی را وارد کنید" else null; return@setOnClickListener }
                    d.dismiss()
                    val worker = prefs.getString("ai_worker_url", "").orEmpty().trim().trimEnd('/')
                    val token = aiAccessTokenForSession.orEmpty()
                    if (worker.startsWith("https://") && token.isNotBlank()) requestAiGameHtml(worker, token, name, spec)
                    else {
                        val html = buildGamePrototypeHtml(name, spec)
                        saveGameHtml(name, html)
                        AlertDialog.Builder(this).setTitle("نمونهٔ اولیه آماده شد")
                            .setMessage("اتصال معتبر Cloudflare در این نشست در دسترس نبود؛ یک نمونهٔ سادهٔ محلی ساخته شد. برای طراحی واقعی بازی توسط AI، ابتدا اتصال Cloudflare را در Setup آزمایش کنید. خروجی APK در این نسخه تولید نمی‌شود.")
                            .setPositiveButton("باشه", null).show()
                    }
                } }; d.show()
            }
    }

    private fun requestAiGameHtml(worker: String, token: String, name: String, spec: String) {
        val progressDialog = AlertDialog.Builder(this).setTitle("طراحی بازی با Cloudflare AI")
            .setMessage("در حال تبدیل مشخصات شما به یک بازی HTML قابل اجرا…").setCancelable(false).create()
        progressDialog.show()
        aiExecutor.execute {
            var html = ""; var error = ""; var connection: HttpURLConnection? = null
            try {
                val prompt = "Create a complete, self-contained, playable HTML5 game from this specification. Return ONLY the complete HTML document, no markdown fences or explanations. Must work offline in Android WebView, include responsive touch controls, clear rules, scoring, restart, and all CSS/JS inline. Game title: $name. User specification: $spec"
                val payload = org.json.JSONObject().put("message", prompt)
                connection = (URL("$worker/v1/assistant").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; connectTimeout = 20000; readTimeout = 90000; doOutput = true
                    setRequestProperty("Authorization", "Bearer $token"); setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                val code = connection.responseCode
                val body = (if (code in 200..299) connection.inputStream else connection.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val json = org.json.JSONObject(body)
                if (code !in 200..299 || !json.optBoolean("ok", false)) error = json.optString("error", "پاسخ ناموفق Worker؛ HTTP $code")
                else {
                    html = json.optString("answer", "").trim().replace(Regex("(?is)^```(?:html)?\\s*"), "").replace(Regex("```\\s*$"), "").trim()
                    if (!html.contains("<html", true) || !html.contains("</html>", true)) error = "پاسخ AI سند HTML کامل نبود."
                }
            } catch (e: Exception) { error = e.message ?: "خطای ارتباط با Cloudflare" } finally { connection?.disconnect() }
            runOnUiThread {
                progressDialog.dismiss()
                if (error.isNotBlank()) {
                    updateProjectReport("Games Online: تولید بازی با AI ناموفق بود: $error")
                    AlertDialog.Builder(this).setTitle("ساخت بازی ناموفق بود").setMessage(error)
                        .setPositiveButton("ساخت نمونهٔ ساده") { _, _ -> saveGameHtml(name, buildGamePrototypeHtml(name, spec)) }
                        .setNegativeButton("بستن", null).show()
                } else {
                    updateProjectReport("Games Online: بازی «$name» با Cloudflare AI تولید شد؛ منتظر ذخیره فایل")
                    saveGameHtml(name, html)
                }
            }
        }
    }

    private fun saveGameHtml(name: String, html: String) {
        pendingGameHtml = html
        val safeName = name.replace(Regex("[^A-Za-z0-9آ-ی_-]"), "_").ifBlank { "InWorking_Game" }
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "text/html"; putExtra(Intent.EXTRA_TITLE, "$safeName.html") }
        startActivityForResult(intent, gameHtmlExportRequest)
    }

    private fun buildGamePrototypeHtml(name: String, spec: String): String {
        val safeName = android.text.TextUtils.htmlEncode(name)
        val safeSpec = android.text.TextUtils.htmlEncode(spec).replace("\n", "<br>")
        return """<!doctype html><html lang="fa" dir="rtl"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>$safeName</title><style>body{font-family:sans-serif;background:#172033;color:white;text-align:center;padding:20px}main{max-width:620px;margin:auto;background:#26344f;padding:22px;border-radius:18px}button{padding:14px 24px;border:0;border-radius:12px;font-size:18px;background:#ffd166}#target{font-size:30px;margin:24px auto;padding:26px;display:inline-block;background:#287b65;border-radius:50%;cursor:pointer}small{color:#cbd5e1}</style><main><h1>$safeName</h1><p>$safeSpec</p><h2>بازی واکنش سریع</h2><p>روی هدف بزن و امتیاز بگیر!</p><div id="target" onclick="hit()">★</div><p>امتیاز: <b id="score">0</b></p><p id="time">زمان: 30</p><button onclick="start()">شروع بازی</button><small><p>نمونهٔ اولیهٔ تولیدشده توسط InWorking</p></small></main><script>let score=0,left=30,timer=null;function hit(){if(left<=0)return;score++;document.getElementById('score').textContent=score;let t=document.getElementById('target');t.style.transform='translate('+((Math.random()*100)-50)+'px,'+((Math.random()*50)-25)+'px)'}function start(){clearInterval(timer);score=0;left=30;document.getElementById('score').textContent=0;document.getElementById('time').textContent='زمان: '+left;timer=setInterval(()=>{left--;document.getElementById('time').textContent='زمان: '+left;if(left<=0)clearInterval(timer)},1000)}</script></html>"""
    }

    // The Send-containing bottom toolbar is deliberately excluded from this list.
    // Hide itself is in that toolbar, so the user can always restore hidden sections.
    private data class HomeVisibilityTarget(val key: String, val title: String, val view: View)

    private fun homeVisibilityTargets(includeSend: Boolean = false): List<HomeVisibilityTarget> {
        val targets = mutableListOf<HomeVisibilityTarget>()
        if (::homeTopRow.isInitialized) targets.add(HomeVisibilityTarget("top", "ردیف بالایی و نوار نشانی", homeTopRow))
        if (::homeTabsRow.isInitialized) targets.add(HomeVisibilityTarget("tabs", "ردیف تب‌ها و پیمایش", homeTabsRow))
        if (::progressTrack.isInitialized) targets.add(HomeVisibilityTarget("progress", "نوار پیشرفت بارگذاری صفحه", progressTrack))
        if (::homeMediaBar.isInitialized) targets.add(HomeVisibilityTarget("media", "زیرنویس شبکه‌ها: افغانستان اینترنشنال، ایران اینترنشنال، BBC فارسی و صدای آمریکا", homeMediaBar))
        if (::homeLearningBar.isInitialized) targets.add(HomeVisibilityTarget("learning", "اخبار قبلی آموزش و اقتصاد", homeLearningBar))
        if (homeNewsRows.size == 4) {
            targets.add(HomeVisibilityTarget("news0", "خبر آبی اول: هواشناسی، زلزله، بازار", homeNewsRows[0]))
            targets.add(HomeVisibilityTarget("news1", "خبر آبی دوم: سیاست، جهان، آسیا", homeNewsRows[1]))
            targets.add(HomeVisibilityTarget("news2", "خبر آبی سوم: سلامت، علم، فرهنگ", homeNewsRows[2]))
            targets.add(HomeVisibilityTarget("news3", "خبر آبی چهارم: چین، ژاپن و شرق آسیا", homeNewsRows[3]))
        }
        if (includeSend && ::homeBottomRow.isInitialized) {
            targets.add(HomeVisibilityTarget("bottom", "ردیف دکمه‌های Send و ابزارهای پایین", homeBottomRow))
        }
        return targets
    }

    private fun applySavedHomeVisibility() {
        homeVisibilityTargets().forEach { target ->
            val visible = prefs.getBoolean("home_visible_${target.key}", true)
            target.view.visibility = if (visible) View.VISIBLE else View.GONE
        }
        updateNewsPanelHeight()
    }

    private fun updateNewsPanelHeight() {
        if (!::homeNewsFrame.isInitialized || homeNewsRows.size != 4) return
        homeNewsSeparators.forEachIndexed { index, separator ->
            val beforeVisible = homeNewsRows[index].visibility == View.VISIBLE
            val afterVisible = homeNewsRows[index + 1].visibility == View.VISIBLE
            separator.visibility = if (beforeVisible && afterVisible) View.VISIBLE else View.GONE
        }
        val visibleRows = homeNewsRows.filter { it.visibility == View.VISIBLE }
        val visibleSeparators = homeNewsSeparators.count { it.visibility == View.VISIBLE }
        val rowsHeight = visibleRows.sumOf { row ->
            val px = row.layoutParams?.height ?: dp(14)
            if (px > 0) px else dp(14)
        }
        val heightPx = if (visibleRows.isEmpty()) 0 else rowsHeight + dp(visibleSeparators) + dp(2)
        homeNewsFrame.layoutParams?.let { lp ->
            lp.height = heightPx
            homeNewsFrame.layoutParams = lp
        }
    }

    private fun showHomeHideSettings() {
        val targets = homeVisibilityTargets()
        val labels = targets.map { it.title }.toTypedArray()
        val checked = BooleanArray(targets.size) { index ->
            targets[index].view.visibility == View.VISIBLE
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Hide | نمایش و مخفی‌سازی بخش‌ها")
            .setMultiChoiceItems(labels, checked) { _, which, isChecked ->
                val target = targets[which]
                target.view.visibility = if (isChecked) View.VISIBLE else View.GONE
                prefs.edit().putBoolean("home_visible_${target.key}", isChecked).apply()
                if (target.key.startsWith("news")) updateNewsPanelHeight()
            }
            .setPositiveButton("انتخاب همه", null)
            .setNegativeButton("عدم انتخاب همه", null)
            .setNeutralButton("بستن", null)
            .create()
        dialog.setOnShowListener {
            fun updateVisibility(showAll: Boolean) {
                val editor = prefs.edit()
                targets.forEachIndexed { index, target ->
                    target.view.visibility = if (showAll) View.VISIBLE else View.GONE
                    editor.putBoolean("home_visible_${target.key}", showAll)
                    dialog.listView.setItemChecked(index, showAll)
                }
                editor.apply()
                updateNewsPanelHeight()
            }
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener { updateVisibility(true) }
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener { updateVisibility(false) }
        }
        dialog.show()
    }

    private data class HomeSizingTarget(val key: String, val title: String, val view: View, val defaultHeight: Int, val defaultFont: Int)

    private fun homeSizingTargets(): List<HomeSizingTarget> {
        val targets = mutableListOf<HomeSizingTarget>()
        if (::homeTopRow.isInitialized) targets.add(HomeSizingTarget("top", "ردیف بالایی و نوار نشانی", homeTopRow, 20, 14))
        if (::homeTabsRow.isInitialized) targets.add(HomeSizingTarget("tabs", "ردیف تب‌ها و پیمایش", homeTabsRow, 45, 14))
        if (::homeBottomRow.isInitialized) targets.add(HomeSizingTarget("bottom", "ردیف دکمه‌های پایین", homeBottomRow, 64, 14))
        if (::homeMediaBar.isInitialized) targets.add(HomeSizingTarget("media", "ردیف زیرنویس شبکه‌های خبری", homeMediaBar, 14, 11))
        if (::homeLearningBar.isInitialized) targets.add(HomeSizingTarget("learning", "ردیف اخبار قبلی آموزش و اقتصاد", homeLearningBar, 14, 11))
        if (homeNewsRows.size == 4) {
            targets.add(HomeSizingTarget("news0", "نوار خبر آبی اول", homeNewsRows[0], 14, 13))
            targets.add(HomeSizingTarget("news1", "نوار خبر آبی دوم", homeNewsRows[1], 14, 13))
            targets.add(HomeSizingTarget("news2", "نوار خبر آبی سوم", homeNewsRows[2], 14, 13))
            targets.add(HomeSizingTarget("news3", "نوار خبر آبی چهارم: شرق آسیا", homeNewsRows[3], 14, 13))
        }
        if (::homeRootView.isInitialized) {
            val buttons = mutableListOf<Button>()
            fun collect(view: View) {
                if (view is Button) buttons.add(view)
                if (view is android.view.ViewGroup) for (i in 0 until view.childCount) collect(view.getChildAt(i))
            }
            collect(homeRootView)
            buttons.forEachIndexed { index, button ->
                val key = "button_$index"
                val title = "دکمه: ${button.text.toString().replace("\n", " ").take(28)}"
                val currentHeight = (button.layoutParams?.height ?: dp(48)).let { if (it > 0) (it / resources.displayMetrics.density).toInt() else 48 }
                val currentFont = button.textSize.let { (it / resources.displayMetrics.scaledDensity).toInt().coerceIn(7, 30) }
                targets.add(HomeSizingTarget(key, title, button, currentHeight.coerceIn(20, 140), currentFont))
            }
        }
        return targets
    }

    private fun applyAllHomeSizing() {
        homeSizingTargets().forEach { target ->
            val height = prefs.getInt("home_${target.key}_height", target.defaultHeight)
            val font = prefs.getInt("home_${target.key}_font", target.defaultFont)
            target.view.layoutParams?.let { lp ->
                lp.height = dp(height)
                if (target.key.startsWith("news")) lp.let { if (it is LinearLayout.LayoutParams) it.weight = 0f }
                target.view.layoutParams = lp
            }
            if (prefs.contains("home_${target.key}_font")) applyTextSizeRecursively(target.view, font.toFloat())
            if (target.key == "report" && ::buildStatusBadge.isInitialized) buildStatusBadge.textSize = 11f
            applyRowDistribution(target)
        }
        if (::homeNewsFrame.isInitialized) updateNewsPanelHeight()
    }

    private fun applyTextSizeRecursively(view: View, size: Float) {
        if (view is TextView) view.textSize = size
        if (view is android.view.ViewGroup) for (i in 0 until view.childCount) applyTextSizeRecursively(view.getChildAt(i), size)
    }

    private fun applyRowDistribution(target: HomeSizingTarget, fillOverride: Boolean? = null, widthOverride: Int? = null) {
        val fill = fillOverride ?: prefs.getBoolean("home_${target.key}_fill", true)
        val scale = (widthOverride ?: prefs.getInt("home_${target.key}_width", 100)).coerceIn(50, 150) / 100f
        if (target.view is Button) {
            val button = target.view
            val parent = button.parent as? LinearLayout ?: return
            parent.post {
                val lp = button.layoutParams as? LinearLayout.LayoutParams ?: return@post
                if (!homeOriginalChildParams.containsKey(button)) homeOriginalChildParams[button] = lp.width to lp.weight
                val original = homeOriginalChildParams[button] ?: (lp.width to lp.weight)
                if (fill) { lp.width = original.first; lp.weight = original.second }
                else {
                    val totalWeight = (0 until parent.childCount).sumOf { i ->
                        val child = parent.getChildAt(i)
                        val childLp = child.layoutParams as? LinearLayout.LayoutParams
                        childLp?.weight?.toDouble() ?: 0.0
                    }.toFloat().coerceAtLeast(1f)
                    val base = if (original.first > 0) original.first else (parent.width * original.second / totalWeight).toInt().coerceAtLeast(dp(40))
                    lp.width = (base * scale).toInt(); lp.weight = 0f
                }
                button.layoutParams = lp
            }
            return
        }
        val group = target.view as? LinearLayout ?: return
        group.post {
            var totalWeight = 0f
            for (i in 0 until group.childCount) {
                val child = group.getChildAt(i)
                val lp = child.layoutParams as? LinearLayout.LayoutParams ?: continue
                if (!homeOriginalChildParams.containsKey(child)) homeOriginalChildParams[child] = lp.width to lp.weight
                totalWeight += homeOriginalChildParams[child]?.second ?: 0f
            }
            val screenWidth = resources.displayMetrics.widthPixels
            for (i in 0 until group.childCount) {
                val child = group.getChildAt(i)
                val lp = child.layoutParams as? LinearLayout.LayoutParams ?: continue
                val original = homeOriginalChildParams[child] ?: (lp.width to lp.weight)
                if (fill) { lp.width = original.first; lp.weight = original.second }
                else {
                    val baseWidth = if (original.first > 0) original.first else if (totalWeight > 0f) (screenWidth * original.second / totalWeight).toInt() else child.measuredWidth
                    lp.width = (baseWidth * scale).toInt().coerceAtLeast(dp(1)); lp.weight = 0f
                }
                child.layoutParams = lp
            }
        }
    }

    private fun showHomeLayoutSettings() {
        val targets = homeSizingTargets()
        val labels = targets.map { it.title }.toTypedArray()
        AlertDialog.Builder(this).setTitle("تنظیم اندازه اجزای صفحه اصلی")
            .setItems(labels) { _, which -> editHomeSizingTarget(targets[which]) }
            .setNegativeButton("بستن", null).show()
    }

    private fun editHomeSizingTarget(target: HomeSizingTarget) {
        val savedHeight = prefs.getInt("home_${target.key}_height", target.defaultHeight)
        val savedFont = prefs.getInt("home_${target.key}_font", target.defaultFont)
        val savedWidth = prefs.getInt("home_${target.key}_width", 100)
        val savedFill = prefs.getBoolean("home_${target.key}_fill", true)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), dp(4)) }

        var previewHeight = savedHeight
        var previewFont = savedFont
        var previewWidth = savedWidth
        var previewFill = savedFill

        fun preview() {
            target.view.layoutParams?.let { lp ->
                lp.height = dp(previewHeight)
                target.view.layoutParams = lp
            }
            applyTextSizeRecursively(target.view, previewFont.toFloat())
            applyRowDistribution(target, previewFill, previewWidth)
            if (target.key == "report" && ::buildStatusBadge.isInitialized) buildStatusBadge.textSize = 11f
        }

        fun restorePreview() {
            target.view.layoutParams?.let { lp ->
                lp.height = dp(savedHeight)
                target.view.layoutParams = lp
            }
            applyTextSizeRecursively(target.view, savedFont.toFloat())
            applyRowDistribution(target, savedFill, savedWidth)
            if (target.key == "report" && ::buildStatusBadge.isInitialized) buildStatusBadge.textSize = 11f
        }

        fun addSlider(label: String, min: Int, max: Int, value: Int, onChange: (Int) -> Unit): SeekBar {
            val title = TextView(this).apply {
                text = "$label: $value"
                textSize = 14f
                setTextColor(Color.DKGRAY)
            }
            box.addView(title)
            val seek = SeekBar(this).apply { this.max = max - min; progress = (value - min).coerceIn(0, this.max) }
            seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    val selected = min + progress
                    title.text = "$label: $selected"
                    if (fromUser) onChange(selected)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
            box.addView(seek)
            return seek
        }

        val height = addSlider("ارتفاع ردیف (dp)", 20, 140, savedHeight) { previewHeight = it; preview() }
        val font = addSlider("اندازه فونت (sp)", 7, 30, savedFont) { previewFont = it; preview() }
        val width = addSlider("عرض اجزا (درصد)", 50, 150, savedWidth) { previewWidth = it; preview() }
        val fill = CheckBox(this).apply { text = "فضای خالی با اجزای همین ردیف پر شود"; isChecked = savedFill }
        val noFill = CheckBox(this).apply { text = "فضای خالی باقی بماند"; isChecked = !fill.isChecked }
        fill.setOnCheckedChangeListener { _, checked ->
            if (checked) noFill.isChecked = false else if (!noFill.isChecked) noFill.isChecked = true
            previewFill = checked
            preview()
        }
        noFill.setOnCheckedChangeListener { _, checked ->
            if (checked) fill.isChecked = false else if (!fill.isChecked) fill.isChecked = true
            previewFill = !checked
            preview()
        }
        box.addView(fill)
        box.addView(noFill)

        AlertDialog.Builder(this).setTitle(target.title)
            .setMessage("تغییر اندازه‌ها هم‌زمان به‌صورت زنده پیش‌نمایش می‌شوند؛ برای ذخیره «اعمال» را بزنید.")
            .setView(ScrollView(this).apply { addView(box) })
            .setPositiveButton("اعمال") { _, _ ->
                prefs.edit().putInt("home_${target.key}_height", 20 + height.progress)
                    .putInt("home_${target.key}_font", 7 + font.progress)
                    .putInt("home_${target.key}_width", 50 + width.progress)
                    .putBoolean("home_${target.key}_fill", fill.isChecked).apply()
                applyAllHomeSizing()
                toast("اندازه ${target.title} اعمال شد")
            }
            .setNegativeButton("لغو") { _, _ -> restorePreview() }
            .setOnCancelListener { restorePreview() }
            .show()
    }


    // GitHub Manager — Stage 1: secure account connection and repository discovery.
    private data class GitHubRepositoryItem(
        val name: String,
        val fullName: String,
        val defaultBranch: String,
        val isPrivate: Boolean
    )

    private data class GitHubContentItem(
        val name: String,
        val path: String,
        val type: String,
        val size: Long,
        val downloadUrl: String?
    )

    private val githubTokenKeyAlias = "InWorkingGitHubManagerTokenKey"

    private fun saveGitHubManagerToken(token: String): Boolean {
        return try {
            val keyStore = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val secretKey: SecretKey = if (keyStore.containsAlias(githubTokenKeyAlias)) {
                keyStore.getKey(githubTokenKeyAlias, null) as SecretKey
            } else {
                val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
                generator.init(
                    KeyGenParameterSpec.Builder(
                        githubTokenKeyAlias,
                        KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setRandomizedEncryptionRequired(true)
                        .build()
                )
                generator.generateKey()
            }
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val encrypted = cipher.doFinal(token.toByteArray(Charsets.UTF_8))
            prefs.edit()
                .putString("github_manager_token_iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
                .putString("github_manager_token_ciphertext", Base64.encodeToString(encrypted, Base64.NO_WRAP))
                .apply()
            githubTokenForSession = token
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun loadGitHubManagerToken(): String? {
        return try {
            val ivText = prefs.getString("github_manager_token_iv", null) ?: return null
            val encryptedText = prefs.getString("github_manager_token_ciphertext", null) ?: return null
            val keyStore = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val secretKey = keyStore.getKey(githubTokenKeyAlias, null) as? SecretKey ?: return null
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                secretKey,
                GCMParameterSpec(128, Base64.decode(ivText, Base64.NO_WRAP))
            )
            cipher.doFinal(Base64.decode(encryptedText, Base64.NO_WRAP))
                .toString(Charsets.UTF_8).takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun clearGitHubManagerToken() {
        prefs.edit().remove("github_manager_token_iv")
            .remove("github_manager_token_ciphertext").apply()
        githubTokenForSession = null
        try {
            val keyStore = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (keyStore.containsAlias(githubTokenKeyAlias)) keyStore.deleteEntry(githubTokenKeyAlias)
        } catch (_: Exception) { }
    }

    private fun showGitHubManager() {
        val options = arrayOf(
            "GitHub Account Settings",
            "Show / Refresh Repositories",
            "Latest GitHub Actions Build",
            "Close"
        )
        AlertDialog.Builder(this)
            .setTitle("GitHub Manager")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> configureGitHubManagerAccount()
                    1 -> loadGitHubRepositories()
                    2 -> showLatestBuildDetails()
                }
            }
            .setNegativeButton("بستن", null)
            .show()
    }

    private fun configureGitHubManagerAccount() {
        val username = EditText(this).apply {
            hint = "GitHub username (اختیاری)"
            setSingleLine(true)
            setText(prefs.getString("github_manager_username", ""))
        }
        val token = EditText(this).apply {
            hint = "Fine-grained Personal Access Token"
            setSingleLine(true)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), 0)
            addView(username)
            addView(token)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("GitHub Manager — Account")
            .setMessage(
                "برای نمایش مخزن‌های خصوصی و انجام عملیات مدیریتی، یک Fine-grained token بسازید. " +
                "برای مخزن‌های موردنظر، دسترسی Contents را روی Read and write قرار دهید؛ " +
                "برای تغییر فایل‌های workflow نیز مجوز Workflows لازم است. توکن در Android Keystore رمزگذاری می‌شود."
            )
            .setView(box)
            .setPositiveButton("Save & Connect", null)
            .setNeutralButton("Clear Token", null)
            .setNegativeButton("Cancel", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val name = username.text.toString().trim()
                val secret = token.text.toString().trim()
                if (secret.isBlank() && loadGitHubManagerToken() == null) {
                    toast("توکن GitHub را وارد کنید")
                    return@setOnClickListener
                }
                if (name.isNotBlank()) prefs.edit().putString("github_manager_username", name).apply()
                if (secret.isNotBlank() && !saveGitHubManagerToken(secret)) {
                    toast("ذخیره امن توکن ناموفق بود")
                    return@setOnClickListener
                }
                if (secret.isBlank()) githubTokenForSession = loadGitHubManagerToken()
                dialog.dismiss()
                updateProjectReport("اتصال GitHub Manager ذخیره شد")
                loadGitHubRepositories()
            }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
                clearGitHubManagerToken()
                prefs.edit().remove("github_manager_username").apply()
                dialog.dismiss()
                toast("توکن GitHub Manager پاک شد")
            }
        }
        dialog.show()
    }

    private fun loadGitHubRepositories() {
        val token = githubTokenForSession ?: loadGitHubManagerToken()
        if (token.isNullOrBlank()) {
            AlertDialog.Builder(this)
                .setTitle("GitHub Manager")
                .setMessage("ابتدا حساب GitHub و توکن دسترسی را در Account Settings ثبت کنید.")
                .setPositiveButton("Account Settings") { _, _ -> configureGitHubManagerAccount() }
                .setNegativeButton("بستن", null)
                .show()
            return
        }
        val progress = ProgressBar(this)
        val progressBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(18), dp(24), dp(18))
            addView(progress)
            addView(TextView(this@MainActivity).apply {
                text = "در حال دریافت فهرست مخزن‌های GitHub…"
                gravity = Gravity.CENTER
                setPadding(0, dp(12), 0, 0)
            })
        }
        val waitDialog = AlertDialog.Builder(this)
            .setTitle("GitHub Manager")
            .setView(progressBox)
            .setNegativeButton("لغو", null)
            .create()
        waitDialog.show()
        githubExecutor.execute {
            var connection: HttpURLConnection? = null
            try {
                val url = URL("https://api.github.com/user/repos?visibility=all&affiliation=owner,collaborator,organization_member&sort=updated&per_page=100")
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 20000
                    setRequestProperty("Accept", "application/vnd.github+json")
                    setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                    setRequestProperty("User-Agent", "InWorking-Android-GitHub-Manager")
                    setRequestProperty("Authorization", "Bearer $token")
                }
                val status = connection.responseCode
                val body = (if (status in 200..299) connection.inputStream else connection.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (status !in 200..299) {
                    val message = try { org.json.JSONObject(body).optString("message", "HTTP $status") }
                        catch (_: Exception) { "HTTP $status" }
                    runOnUiThread {
                        if (!isFinishing) waitDialog.dismiss()
                        AlertDialog.Builder(this)
                            .setTitle("GitHub API Error")
                            .setMessage("$message\nHTTP $status\n\nمجوز توکن و دسترسی مخزن را بررسی کنید.")
                            .setPositiveButton("Account Settings") { _, _ -> configureGitHubManagerAccount() }
                            .setNegativeButton("بستن", null)
                            .show()
                    }
                } else {
                    val array = org.json.JSONArray(body)
                    val repositories = (0 until array.length()).map { index ->
                        val item = array.getJSONObject(index)
                        GitHubRepositoryItem(
                            name = item.optString("name", ""),
                            fullName = item.optString("full_name", ""),
                            defaultBranch = item.optString("default_branch", "main"),
                            isPrivate = item.optBoolean("private", false)
                        )
                    }
                    runOnUiThread {
                        if (!isFinishing) waitDialog.dismiss()
                        if (repositories.isEmpty()) {
                            AlertDialog.Builder(this).setTitle("Repositories")
                                .setMessage("هیچ مخزنی برای این حساب پیدا نشد.")
                                .setPositiveButton("بستن", null).show()
                        } else {
                            val labels = repositories.map {
                                "${it.fullName}  •  ${if (it.isPrivate) "Private" else "Public"}  •  ${it.defaultBranch}"
                            }
                            AlertDialog.Builder(this)
                                .setTitle("Repositories (${repositories.size})")
                                .setItems(labels.toTypedArray()) { _, index ->
                                    val selected = repositories[index]
                                    openGitHubRepositoryContents(
                                        selected.fullName.substringBefore("/"),
                                        selected.name,
                                        selected.defaultBranch,
                                        ""
                                    )
                                }
                                .setPositiveButton("بستن", null)
                                .setNeutralButton("Refresh") { _, _ -> loadGitHubRepositories() }
                                .show()
                            updateProjectReport("${repositories.size} مخزن GitHub دریافت شد")
                        }
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (!isFinishing) waitDialog.dismiss()
                    AlertDialog.Builder(this)
                        .setTitle("اتصال GitHub ناموفق بود")
                        .setMessage(e.message ?: "خطای ناشناخته")
                        .setPositiveButton("باشه", null).show()
                }
            } finally {
                connection?.disconnect()
            }
        }
    }



    private fun githubApiGet(path: String, token: String): Pair<Int, String> {
        var connection: HttpURLConnection? = null
        return try {
            val url = URL("https://api.github.com$path")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 20000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                setRequestProperty("User-Agent", "InWorking-Android-GitHub-Manager")
                setRequestProperty("Authorization", "Bearer $token")
            }
            val code = connection.responseCode
            val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            code to body
        } finally {
            connection?.disconnect()
        }
    }

    private fun openGitHubRepositoryContents(
        owner: String,
        repository: String,
        branch: String,
        path: String
    ) {
        val token = githubTokenForSession ?: loadGitHubManagerToken()
        if (token.isNullOrBlank()) {
            toast("توکن GitHub در دسترس نیست")
            return
        }
        val encodedOwner = Uri.encode(owner)
        val encodedRepo = Uri.encode(repository)
        val encodedPath = path.split("/").filter { it.isNotBlank() }.joinToString("/") { Uri.encode(it) }
        val endpoint = "/repos/$encodedOwner/$encodedRepo/contents" +
            (if (encodedPath.isBlank()) "" else "/$encodedPath") +
            "?ref=${Uri.encode(branch)}"

        val progress = ProgressBar(this)
        val progressBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(24), dp(18), dp(24), dp(18))
            addView(progress)
            addView(TextView(this@MainActivity).apply {
                text = "در حال خواندن محتویات مخزن…"
                gravity = Gravity.CENTER
                setPadding(0, dp(12), 0, 0)
            })
        }
        val waitDialog = AlertDialog.Builder(this)
            .setTitle("GitHub Manager")
            .setView(progressBox)
            .setNegativeButton("لغو", null)
            .create()
        waitDialog.show()

        githubExecutor.execute {
            try {
                val (status, body) = githubApiGet(endpoint, token)
                if (status !in 200..299) {
                    val message = try { org.json.JSONObject(body).optString("message", "HTTP $status") }
                        catch (_: Exception) { "HTTP $status" }
                    runOnUiThread {
                        if (!isFinishing) waitDialog.dismiss()
                        AlertDialog.Builder(this)
                            .setTitle("خطای دریافت محتویات مخزن")
                            .setMessage("$message\nHTTP $status\nBranch: $branch\nPath: ${path.ifBlank { "/" }}")
                            .setPositiveButton("تلاش دوباره") { _, _ ->
                                openGitHubRepositoryContents(owner, repository, branch, path)
                            }
                            .setNegativeButton("بستن", null)
                            .show()
                    }
                    return@execute
                }

                val json = org.json.JSONArray(body)
                val items = (0 until json.length()).map { index ->
                    val obj = json.getJSONObject(index)
                    GitHubContentItem(
                        name = obj.optString("name", ""),
                        path = obj.optString("path", ""),
                        type = obj.optString("type", "file"),
                        size = obj.optLong("size", 0L),
                        downloadUrl = obj.optString("download_url", "").takeIf { it.startsWith("https://") }
                    )
                }.sortedWith(compareBy<GitHubContentItem> { if (it.type == "dir") 0 else 1 }.thenBy { it.name.lowercase() })

                runOnUiThread {
                    if (!isFinishing) waitDialog.dismiss()
                    showGitHubContentsDialog(owner, repository, branch, path, items)
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (!isFinishing) waitDialog.dismiss()
                    AlertDialog.Builder(this)
                        .setTitle("ارتباط با GitHub ناموفق بود")
                        .setMessage(e.message ?: "خطای ناشناخته")
                        .setPositiveButton("باشه", null)
                        .show()
                }
            }
        }
    }

    private fun showGitHubContentsDialog(
        owner: String,
        repository: String,
        branch: String,
        path: String,
        items: List<GitHubContentItem>
    ) {
        val currentPath = if (path.isBlank()) "/" else "/$path"
        val labels = items.map { item ->
            if (item.type == "dir") "📁  ${item.name}/"
            else "📄  ${item.name}   (${formatGitHubFileSize(item.size)})"
        }
        val builder = AlertDialog.Builder(this)
            .setTitle("$repository  •  $branch")
            .setMessage("مسیر: $currentPath\nتعداد موارد: ${items.size}")
            .setItems(labels.toTypedArray()) { _, index ->
                val selected = items[index]
                if (selected.type == "dir") {
                    openGitHubRepositoryContents(owner, repository, branch, selected.path)
                } else {
                    showGitHubFileDetails(owner, repository, branch, selected)
                }
            }
            .setPositiveButton("بستن", null)
            .setNeutralButton("Branches") { _, _ ->
                loadGitHubBranches(owner, repository, branch, path)
            }
        if (path.isNotBlank()) {
            builder.setNegativeButton("⬆ پوشه والد") { _, _ ->
                val parent = path.substringBeforeLast("/", "")
                openGitHubRepositoryContents(owner, repository, branch, parent)
            }
        }
        builder.show()
    }

    private fun formatGitHubFileSize(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        if (bytes < 1024 * 1024) return String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0)
        return String.format(java.util.Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }

    private fun showGitHubFileDetails(
        owner: String,
        repository: String,
        branch: String,
        item: GitHubContentItem
    ) {
        val details = "نام: ${item.name}\nمسیر: ${item.path}\nنوع: ${item.type}\nحجم: ${formatGitHubFileSize(item.size)}\nشاخه: $branch"
        val builder = AlertDialog.Builder(this)
            .setTitle("File Details")
            .setMessage(details)
            .setPositiveButton("بازگشت") { _, _ ->
                openGitHubRepositoryContents(owner, repository, branch, item.path.substringBeforeLast("/", ""))
            }
            .setNegativeButton("بستن", null)
        if (item.downloadUrl != null) {
            builder.setNeutralButton("Open / Download") { _, _ ->
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.downloadUrl)))
                } catch (_: Exception) { toast("بازکردن فایل ممکن نشد") }
            }
        }
        builder.show()
    }

    private fun loadGitHubBranches(owner: String, repository: String, currentBranch: String, path: String) {
        val token = githubTokenForSession ?: loadGitHubManagerToken()
        if (token.isNullOrBlank()) return
        val endpoint = "/repos/${Uri.encode(owner)}/${Uri.encode(repository)}/branches?per_page=100"
        val progress = ProgressBar(this)
        val wait = AlertDialog.Builder(this).setTitle("Branches").setView(progress)
            .setNegativeButton("لغو", null).create()
        wait.show()
        githubExecutor.execute {
            try {
                val (status, body) = githubApiGet(endpoint, token)
                if (status !in 200..299) {
                    val message = try { org.json.JSONObject(body).optString("message", "HTTP $status") }
                        catch (_: Exception) { "HTTP $status" }
                    runOnUiThread {
                        if (!isFinishing) wait.dismiss()
                        toast("دریافت Branchها ناموفق بود: $message")
                    }
                    return@execute
                }
                val array = org.json.JSONArray(body)
                val branches = (0 until array.length()).map { array.getJSONObject(it).optString("name") }
                runOnUiThread {
                    if (!isFinishing) wait.dismiss()
                    if (branches.isEmpty()) {
                        toast("Branchی پیدا نشد")
                    } else {
                        AlertDialog.Builder(this)
                            .setTitle("انتخاب Branch")
                            .setSingleChoiceItems(branches.toTypedArray(), branches.indexOf(currentBranch)) { dialog, which ->
                                val selected = branches[which]
                                dialog.dismiss()
                                openGitHubRepositoryContents(owner, repository, selected, path)
                            }
                            .setNegativeButton("انصراف", null)
                            .show()
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    if (!isFinishing) wait.dismiss()
                    toast("خطا در دریافت Branchها: ${e.message}")
                }
            }
        }
    }

    private fun setup() {
        val options = arrayOf("ذخیره صفحه فعلی در نشانک‌ها", "نمایش / مدیریت نشانک‌ها", "Export نشانک‌ها (JSON)",
            "انتخاب فونت صفحه‌ها", "بازنشانی اندازه متن", "تغییر حالت موبایل / دسکتاپ", "روشن / خاموش کردن Low Power", "تنظیمات Low Power", "اطلاعات InWorking",
            "GitHub Manager", "تنظیم GitHub و گزارش Build", "Web Finder | جستجوی اینترنتی فایل‌ها",
            "Games Online | بازی آنلاین، بازی با هوش مصنوعی و ساخت بازی", "Decrease Internet", "تنظیم اندازه اجزای صفحه اصلی")
        showSeparatedOptions("Setup", options) { i ->
            when (i) {
                0 -> addFavorite()
                1 -> showFavorites()
                2 -> exportFavorites()
                3 -> chooseFont()
                4 -> current()?.evaluateJavascript("document.body.style.zoom='1'", null)
                5 -> {
                    val desktop = !prefs.getBoolean("desktop_mode", false)
                    prefs.edit().putBoolean("desktop_mode", desktop).apply()
                    tabs.forEach { tab ->
                        applyDesktopRendering(tab.web, tab.web.url ?: "about:blank")
                        tab.web.reload()
                    }
                    toast(if (desktop) "حالت دسکتاپ فعال شد" else "حالت موبایل فعال شد")
                }
                6 -> toggleLowPower()
                7 -> lowPowerSetup()
                8 -> AlertDialog.Builder(this).setMessage("InWorking Android Browser").setPositiveButton("باشه", null).show()
                9 -> showGitHubManager()
                10 -> configureGitHubBuild()
                11 -> showWebFileFinder()
                12 -> showGamesOnline()
                13 -> decreaseInternetSetup()
                14 -> showHomeLayoutSettings()
            }
        }
    }
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
        super.onActivityResult(requestCode,resultCode,data)
        if (requestCode == senderFilesRequest) {
            if (resultCode == RESULT_OK && data != null) {
                senderPendingUris.clear()
                val clip = data.clipData
                if (clip != null) for (i in 0 until clip.itemCount) senderPendingUris.add(clip.getItemAt(i).uri)
                else data.data?.let { senderPendingUris.add(it) }
                senderPendingUris.forEach { uri -> try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {} }
                if (senderPendingUris.isEmpty()) toast("فایلی انتخاب نشد") else requestSenderAuthorization()
            } else toast("انتخاب فایل لغو شد")
            return
        }
        if (requestCode == senderFolderRequest) {
            if (resultCode == RESULT_OK && data?.data != null) {
                senderPendingTree = data.data
                try { contentResolver.takePersistableUriPermission(data.data!!, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                requestSenderAuthorization()
            } else toast("انتخاب پوشه لغو شد")
            return
        }
        if (requestCode == senderAuthorizationRequest) {
            if (resultCode == RESULT_OK && data != null) {
                try {
                    val result = Identity.getAuthorizationClient(this).getAuthorizationResultFromIntent(data)
                    senderAccessToken = result.accessToken
                    if (!senderAccessToken.isNullOrBlank()) startSenderUpload() else toast("Google اجازه دسترسی صادر نکرد")
                } catch (e: Exception) { toast("تأیید Google ناموفق بود: ${e.message}") }
            } else toast("اجازه دسترسی Google رد یا لغو شد")
            return
        }
        if (requestCode == textEditorOpenRequest) {
            if (resultCode == RESULT_OK && data?.data != null) readTextDocument(data.data!!)
            else toast("انتخاب فایل لغو شد")
            return
        }
        if (requestCode == fileCreatorSaveRequest) {
            val content = pendingFileCreatorContent
            if (resultCode == RESULT_OK && data?.data != null && content != null) {
                try {
                    contentResolver.openOutputStream(data.data!!, "wt")?.bufferedWriter(Charsets.UTF_8)?.use { it.write(content) }
                        ?: throw IllegalStateException("مسیر ذخیره قابل نوشتن نیست")
                    toast("فایل ${pendingFileCreatorName} ذخیره شد")
                    updateProjectReport("File Creator: فایل ${pendingFileCreatorName} در حافظه دستگاه ذخیره شد")
                } catch (e: Exception) { toast("ذخیره فایل ناموفق بود: ${e.message}") }
            } else toast("ذخیره فایل لغو شد")
            return
        }
        if (requestCode == textEditorSaveRequest) {
            val content = pendingTextEditorContent
            pendingTextEditorContent = null
            if (resultCode == RESULT_OK && data?.data != null && content != null) {
                try {
                    contentResolver.openOutputStream(data.data!!, "wt")?.bufferedWriter(Charsets.UTF_8)?.use { it.write(content) }
                        ?: throw IllegalStateException("مسیر ذخیره قابل نوشتن نیست")
                    toast("فایل با موفقیت ذخیره شد")
                    updateProjectReport("فایل متنی ${pendingTextEditorName} در حافظه دستگاه ذخیره شد")
                } catch (e: Exception) { toast("ذخیره فایل ناموفق بود: ${e.message}") }
            } else toast("ذخیره فایل لغو شد")
            return
        }
        if (requestCode == cloudflareIndexSaveRequest) {
            val source = pendingCloudflareIndexSource
            pendingCloudflareIndexSource = null
            if (resultCode == RESULT_OK && data?.data != null && source != null) {
                try {
                    contentResolver.openOutputStream(data.data!!)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(source) }
                    showIndexResult(true, "آخرین کد کامل Worker «$pendingCloudflareIndexScript» ذخیره شد.")
                    updateProjectReport("آخرین Index مربوط به $pendingCloudflareIndexScript دانلود و ذخیره شد")
                } catch (e: Exception) { showIndexResult(false, "ذخیره Index ناموفق بود: ${e.message}") }
            } else showIndexResult(false, "ذخیره فایل لغو شد.")
        }
        if (requestCode == cloudflareIndexOpenRequest) {
            if (resultCode == RESULT_OK && data?.data != null) deploySelectedCloudflareIndex(data.data!!)
            else showIndexResult(false, "انتخاب فایل لغو شد.")
        }
        if (requestCode == fileRequest) {
            val selected = if (resultCode == RESULT_OK && data != null) {
                val uris = mutableListOf<Uri>()
                data.clipData?.let { clip ->
                    for (i in 0 until clip.itemCount) uris.add(clip.getItemAt(i).uri)
                } ?: data.data?.let { uris.add(it) }
                uris.distinct().forEach { uri ->
                    try {
                        contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } catch (_: Exception) { /* Some providers grant temporary access only. */ }
                }
                uris.distinct().toTypedArray()
            } else null
            val callback = fileCallback
            fileCallback = null
            callback?.onReceiveValue(selected)
            if (selected.isNullOrEmpty()) {
                if (resultCode != RESULT_CANCELED || data != null) toast("فایلی انتخاب نشد")
            } else {
                toast("${selected.size} فایل برای ارسال انتخاب شد")
                updateProjectReport("${selected.size} فایل برای پیوست به صفحه فعال انتخاب شد")
            }
            return
        }
        if (requestCode == fileAnalysisRequest && resultCode == RESULT_OK && data?.data != null) {
            selectedAnalysisFile = data.data
            selectedVisionImage = null
            cloudflareAttachmentStatus?.text = "تصویر: انتخاب نشده\nفایل: آماده ارسال"
            try { contentResolver.takePersistableUriPermission(data.data!!, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            toast("فایل انتخاب شد؛ اکنون درخواست تحلیل را ارسال کنید")
            return
        }
        if (requestCode == visionImageRequest && resultCode == RESULT_OK && data?.data != null) {
            selectedVisionImage = data.data
            selectedAnalysisFile = null
            cloudflareAttachmentStatus?.text = "تصویر: آماده ارسال\nفایل: انتخاب نشده"
            try { contentResolver.takePersistableUriPermission(data.data!!, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            toast("تصویر انتخاب شد؛ اکنون دکمه ارسال را بزنید")
        }
        if(requestCode==saveAsRequest){
            val item = pendingSaveAs; pendingSaveAs = null
            if(resultCode==RESULT_OK && data?.data!=null && item!=null) saveAsToUri(item,data.data!!)
            else if(item!=null) toast("ذخیره لغو شد")
        }
        if(requestCode==pageSaveRequest){
            val item=pendingPageSave; pendingPageSave=null
            if(resultCode==RESULT_OK && data?.data!=null && item!=null) writePageToUri(item,data.data!!)
            else if(item!=null) toast("ذخیره صفحه لغو شد")
        }
        if (requestCode == smsConsentRequest) {
            if (resultCode == RESULT_OK) acceptSmsCode(data?.getStringExtra(SmsRetriever.EXTRA_SMS_MESSAGE))
            else { pendingOtpHost = null; toast("تأیید دریافت پیامک لغو شد") }
        }
        if(requestCode==blobSaveAsRequest){
            val file=pendingBlobFile; pendingBlobFile=null
            if(resultCode==RESULT_OK && data?.data!=null && file!=null) copyBlobToUri(file,data.data!!)
            else { file?.delete(); if(file!=null) toast("ذخیره دانلود لغو شد") }
        }
        if (requestCode == gameHtmlExportRequest) {
            val html = pendingGameHtml; pendingGameHtml = null
            if (resultCode == RESULT_OK && data?.data != null && html != null) {
                try { contentResolver.openOutputStream(data.data!!)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(html) }; toast("نمونهٔ بازی ذخیره شد") }
                catch (e: Exception) { toast("ذخیرهٔ بازی ناموفق بود: ${e.message}") }
            } else toast("ذخیرهٔ بازی لغو شد")
        }
        if(requestCode==documentExportRequest) {
            val json = pendingExportJson
            pendingExportJson = null
            if(resultCode == RESULT_OK && data?.data != null && json != null) {
                try {
                    contentResolver.openOutputStream(data.data!!)?.bufferedWriter(Charsets.UTF_8)?.use { it.write(json) }
                    toast("فایل نشانک‌ها ذخیره شد")
                } catch (e: Exception) { toast("ذخیره خروجی ناموفق بود: ${e.message}") }
            }
        }
    }
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == webMediaPermissionRequest) {
            val request = pendingWebPermission
            pendingWebPermission = null
            if (request != null) {
                val allGranted = grantResults.isNotEmpty() && grantResults.all { it == PackageManager.PERMISSION_GRANTED }
                if (allGranted) request.grant(request.resources) else request.deny()
            }
        }
    }

    override fun onPause() {
        appInBackground = true
        backStatusHandler.removeCallbacks(backStatusTask)
        tabs.forEach { it.web.onPause() }
        super.onPause()
    }
    override fun onResume() {
        super.onResume()
        appInBackground = false
        updateBackStatusInfo()
        backStatusHandler.removeCallbacks(backStatusTask)
        backStatusHandler.postDelayed(backStatusTask, 1_000L)
        checkLocalHourlyLightShow()
        scheduleNextHourlyLightShow()
        refreshGitHubBuildStatus()
        tabs.forEachIndexed { index, tab ->
            if (index == active) tab.web.onResume()
            else if (lowPowerEnabled() && prefs.getBoolean("low_power_pause_tabs", true)) tab.web.onPause()
        }
    }
    override fun onBackPressed(){val w=current();if(w?.canGoBack()==true)w.goBack()else if(tabs.size>1)closeTab()else super.onBackPressed()}
    override fun onDestroy(){
        backStatusHandler.removeCallbacksAndMessages(null)
        downloadHandler.removeCallbacksAndMessages(null)
        internetMeterHandler.removeCallbacksAndMessages(null)
        internetMeterText = null
        newsHandler.removeCallbacksAndMessages(null)
        githubHandler.removeCallbacksAndMessages(null)
        hourlyLightShowHandler.removeCallbacksAndMessages(null)
        try { unregisterReceiver(hourlyClockReceiver) } catch (_: Exception) {}
        sctRunning = false
        sctSessionId++
        sctHandler.removeCallbacksAndMessages(null)
        githubExecutor.shutdownNow()
        sctExecutor.shutdownNow()
        newsExecutor.shutdownNow()
        if (smsReceiverRegistered) try { unregisterReceiver(smsConsentReceiver) } catch (_: Exception) {}
        tabs.forEach{it.web.destroy()}
        downloadExecutor.shutdown()
        super.onDestroy()
    }
    private fun registerHourlyClockReceiver() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_TIME_TICK)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_DATE_CHANGED)
        }
        try {
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                registerReceiver(hourlyClockReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(hourlyClockReceiver, filter)
            }
        } catch (_: Exception) {
            // The aligned Handler below remains as a fallback.
        }
    }

    private fun checkLocalHourlyLightShow() {
        val localNow = java.util.Calendar.getInstance()
        if (localNow.get(java.util.Calendar.MINUTE) != 0) return
        val key = "%04d-%03d-%02d".format(
            java.util.Locale.US,
            localNow.get(java.util.Calendar.YEAR),
            localNow.get(java.util.Calendar.DAY_OF_YEAR),
            localNow.get(java.util.Calendar.HOUR_OF_DAY)
        )
        if (lastHourlyLightShowKey == key) return
        lastHourlyLightShowKey = key
        runHourlyButtonLightShow()
    }

    private fun scheduleNextHourlyLightShow() {
        // Calendar uses the device's current default time zone; recalculate after every run
        // and whenever Android reports a clock or time-zone change.
        val nextHour = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
            add(java.util.Calendar.HOUR_OF_DAY, 1)
        }
        val delay = (nextHour.timeInMillis - System.currentTimeMillis()).coerceAtLeast(1000L)
        hourlyLightShowHandler.removeCallbacks(hourlyLightShowTask)
        hourlyLightShowHandler.postDelayed(hourlyLightShowTask, delay)
    }

    private fun runHourlyButtonLightShow() {
        if (!::controlStatusInfo.isInitialized) return
        val normal = Color.rgb(75, 91, 105)
        val flash = Color.rgb(255, 190, 70)
        val animator = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 500L
            repeatCount = 9
            repeatMode = android.animation.ValueAnimator.REVERSE
            addUpdateListener { value ->
                controlStatusInfo.setBackgroundColor(
                    if (value.animatedFraction >= 0.5f) flash else normal
                )
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: android.animation.Animator) {
                    controlStatusInfo.background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(normal)
                        cornerRadius = dp(4).toFloat()
                        setStroke(dp(1), Color.rgb(205, 218, 225))
                    }
                }
                override fun onAnimationCancel(animation: android.animation.Animator) {
                    controlStatusInfo.background = android.graphics.drawable.GradientDrawable().apply {
                        setColor(normal)
                        cornerRadius = dp(4).toFloat()
                        setStroke(dp(1), Color.rgb(205, 218, 225))
                    }
                }
            })
        }
        animator.start()
    }

    private fun button(label:String,size:Float,bg:Int,action:()->Unit)=Button(this).apply {
        text=label
        tag=Color.rgb(20,52,76) // Original text colour for the hourly orange blink.
        textSize=size
        isAllCaps=false
        setTextColor(Color.rgb(20,52,76))
        // Reserve a narrow strip on the left for the small purpose icon.
        setPadding(dp(14),0,dp(1),0)
        minWidth=0; minimumWidth=0; minHeight=0; minimumHeight=0
        background = android.graphics.drawable.GradientDrawable().apply {
            setColor(bg)
            setStroke(dp(1), Color.rgb(190,160,105))
            cornerRadius = 0f
        }
        val buttonIcon = when {
            label.contains("Setup", true) -> "⚙"
            label.contains("Download", true) -> "↓"
            label.contains("Page", true) -> "↕"
            label.contains("Save", true) -> "▣"
            label.contains("Favorite", true) -> "★"
            label.contains("History", true) -> "◷"
            label.contains("File", true) -> "▤"
            label.contains("Cloudflare", true) -> "☁"
            label.contains("Send", true) -> "➤"
            label.contains("ChatGPT", true) -> "✦"
            label.equals("GO", true) || label.equals("Go", true) -> "→"
            label.contains("Refresh", true) || label.contains("Reload", true) -> "↻"
            label.contains("Back", true) -> "‹"
            label.contains("Forward", true) -> "›"
            label.contains("Home", true) -> "⌂"
            label.contains("Tab", true) -> "▣"
            label.contains("Close", true) || label == "×" -> "×"
            label.contains("Add", true) || label.contains("New", true) -> "+"
            label.contains("Delete", true) || label.contains("Remove", true) -> "−"
            label.contains("Edit", true) -> "✎"
            label.contains("Search", true) || label.contains("جست", true) -> "⌕"
            label.contains("Copy", true) -> "▢"
            label.contains("Create", true) || label.contains("New", true) -> "+"
            label.contains("Open", true) -> "↗"
            label.contains("Full Screen", true) -> "⛶"
            label.contains("Text Size", true) -> "A"
            label.contains("Past", true) -> "◷"
            label.contains("Play", true) || label.contains("Record", true) -> "▶"
            label.contains("Pause", true) -> "Ⅱ"
            label.contains("Next", true) -> "»"
            label.contains("Previous", true) -> "«"
            label.contains("Worker", true) -> "☁"
            label.contains("Token", true) -> "🔑"
            label.contains("Stop", true) || label.contains("توقف", true) -> "■"
            label.contains("Zoom", true) -> "⌕"
            else -> "•"
        }
        // Foreground overlay keeps the icon anchored at the button's upper-left corner.
        if (android.os.Build.VERSION.SDK_INT >= 23) {
            foreground = object : android.graphics.drawable.Drawable() {
                private val iconPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(20,52,76)
                    textSize = dp(11).toFloat()
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                }
                override fun draw(canvas: android.graphics.Canvas) {
                    canvas.drawText(buttonIcon, dp(3).toFloat(), dp(2).toFloat() + iconPaint.textSize, iconPaint)
                }
                override fun setAlpha(alpha: Int) { iconPaint.alpha = alpha }
                override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) { iconPaint.colorFilter = colorFilter }
                @Suppress("DEPRECATION")
                override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
            }
        }
        // Keep the requested font size as the maximum, then shrink it only as much
        // as needed to fit the widest line inside this button's measured width.
        val preferredSp = size
        val fitLabel: () -> Unit = {
            val available = (width - paddingLeft - paddingRight).coerceAtLeast(1)
            val measurePaint = android.graphics.Paint(this.paint)
            measurePaint.textSize = preferredSp * resources.displayMetrics.scaledDensity
            val widestLine = text?.toString()?.split('\n')?.maxOfOrNull { measurePaint.measureText(it) } ?: 0f
            val ratio = if (widestLine > 0f) (available.toFloat() / widestLine).coerceAtMost(1f) else 1f
            val fittedSp = (preferredSp * ratio).coerceAtLeast(7f)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, fittedSp)
        }
        addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> fitLabel() }
        setOnClickListener{action()}
    }
    private fun weight(w:Float,h:Int)=LinearLayout.LayoutParams(0,dp(h),w)
    private fun dp(v:Int)=(v*resources.displayMetrics.density).toInt()
    private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_SHORT).show()
}
