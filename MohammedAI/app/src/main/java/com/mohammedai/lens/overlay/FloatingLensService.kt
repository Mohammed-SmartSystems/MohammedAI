package com.mohammedai.lens.overlay

import android.annotation.SuppressLint
import android.app.Notification
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.PixelFormat
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.core.app.NotificationCompat
import com.mohammedai.lens.MohammedAiApp
import com.mohammedai.lens.R
import com.mohammedai.lens.ai.model.VisionAnalysisResult
import com.mohammedai.lens.capture.MediaProjectionPermissionActivity
import com.mohammedai.lens.search.model.SearchSourceItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Core Floating Smart Lens Window (TYPE_APPLICATION_OVERLAY).
 * - Centered, ~50% screen size by default.
 * - Draggable, resizable, closeable.
 * - Keeps underlying video/app alive without launching a fullscreen Activity.
 */
class FloatingLensService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var analysisJob: Job? = null

    private lateinit var windowManager: WindowManager
    private var overlayView: View? = null
    private lateinit var layoutParams: WindowManager.LayoutParams

    private var activeBitmap: Bitmap? = null
    private var latestAnalysis: VisionAnalysisResult? = null
    private var latestSources: List<SearchSourceItem> = emptyList()
    private var isExpanded = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startForegroundCompat()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, R.string.overlay_blocked_fallback, Toast.LENGTH_LONG).show()
            stopSelf()
            return START_NOT_STICKY
        }

        val imagePath = intent?.getStringExtra(EXTRA_IMAGE_PATH)
        if (!imagePath.isNullOrBlank()) {
            loadBitmapAndShow(imagePath)
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCompat() {
        val notification: Notification =
            NotificationCompat.Builder(this, MohammedAiApp.CHANNEL_LENS_SERVICE)
                .setContentTitle(getString(R.string.app_name))
                .setContentText(getString(R.string.notif_lens_active))
                .setSmallIcon(R.drawable.ic_smart_lens_tile)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun loadBitmapAndShow(imagePath: String) {
        serviceScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                BitmapFactory.decodeFile(imagePath)
            }
            if (bitmap == null) {
                Toast.makeText(this@FloatingLensService, "تعذر قراءة الصورة الملتقطة", Toast.LENGTH_SHORT).show()
                stopSelf()
                return@launch
            }

            activeBitmap?.recycle()
            activeBitmap = bitmap
            runCatching { File(imagePath).delete() }

            if (overlayView == null) {
                createOverlayWindow()
            } else {
                overlayView?.visibility = View.VISIBLE
            }

            overlayView?.findViewById<CropZoomImageView>(R.id.cropZoomImageView)
                ?.setCapturedBitmap(bitmap)

            runAutomaticAnalysis(bitmap, userPrompt = null)
        }
    }

    @SuppressLint("ClickableViewAccessibility", "InflateParams")
    private fun createOverlayWindow() {
        val metrics = DisplayMetrics()
        @Suppress("DEPRECATION")
        windowManager.defaultDisplay.getMetrics(metrics)

        val defaultWidth = (metrics.widthPixels * 0.90f).toInt()
        val defaultHeight = (metrics.heightPixels * 0.52f).toInt()

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        layoutParams = WindowManager.LayoutParams(
            defaultWidth,
            defaultHeight,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (metrics.widthPixels - defaultWidth) / 2
            y = (metrics.heightPixels - defaultHeight) / 2
        }

        val view = LayoutInflater.from(this).inflate(R.layout.layout_floating_lens, null)
        overlayView = view
        bindOverlayControls(view, metrics)

        try {
            windowManager.addView(view, layoutParams)
        } catch (e: Exception) {
            Toast.makeText(this, R.string.overlay_blocked_fallback, Toast.LENGTH_LONG).show()
            stopSelf()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun bindOverlayControls(view: View, metrics: DisplayMetrics) {
        val dragHeader = view.findViewById<View>(R.id.dragHeader)
        val btnResizeToggle = view.findViewById<Button>(R.id.btnResizeToggle)
        val btnClose = view.findViewById<Button>(R.id.btnCloseLens)
        val cropView = view.findViewById<CropZoomImageView>(R.id.cropZoomImageView)
        val btnCropRegion = view.findViewById<Button>(R.id.btnCropRegion)
        val btnRecapture = view.findViewById<Button>(R.id.btnRecapture)

        val tabAi = view.findViewById<Button>(R.id.tabAi)
        val tabOcr = view.findViewById<Button>(R.id.tabOcr)
        val tabSearch = view.findViewById<Button>(R.id.tabSearch)
        val sectionAi = view.findViewById<View>(R.id.sectionAi)
        val sectionOcr = view.findViewById<View>(R.id.sectionOcr)
        val sectionSearch = view.findViewById<View>(R.id.sectionSearch)

        val etLensQuery = view.findViewById<EditText>(R.id.etLensQuery)
        val btnAnalyze = view.findViewById<Button>(R.id.btnAnalyze)
        val btnCopyText = view.findViewById<Button>(R.id.btnCopyText)
        val btnOpenTopSource = view.findViewById<Button>(R.id.btnOpenTopSource)
        val btnSaveAndClose = view.findViewById<Button>(R.id.btnSaveAndClose)

        // Draggable header
        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f
        dragHeader.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = layoutParams.x
                    initialY = layoutParams.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    layoutParams.x = initialX + (event.rawX - touchX).toInt()
                    layoutParams.y = initialY + (event.rawY - touchY).toInt()
                    windowManager.updateViewLayout(view, layoutParams)
                    true
                }
                else -> false
            }
        }

        // Resize toggle (~52% <-> ~80% height)
        btnResizeToggle.setOnClickListener {
            isExpanded = !isExpanded
            layoutParams.height = if (isExpanded) {
                (metrics.heightPixels * 0.80f).toInt()
            } else {
                (metrics.heightPixels * 0.52f).toInt()
            }
            windowManager.updateViewLayout(view, layoutParams)
        }

        // Close without saving
        btnClose.setOnClickListener { stopSelf() }

        // Crop / region select
        btnCropRegion.setOnClickListener {
            cropView.isCropMode = !cropView.isCropMode
            Toast.makeText(
                this,
                if (cropView.isCropMode) "اسحب بإصبعك لتحديد جزء من الصورة" else "تم إلغاء التحديد",
                Toast.LENGTH_SHORT
            ).show()
        }

        cropView.onRegionSelected = { croppedBitmap ->
            activeBitmap = croppedBitmap
            cropView.setCapturedBitmap(croppedBitmap)
            runAutomaticAnalysis(croppedBitmap, userPrompt = null)
        }

        // Re-capture for changing video frames
        btnRecapture.setOnClickListener {
            view.visibility = View.GONE
            val intent = Intent(this, MediaProjectionPermissionActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
            }
            startActivity(intent)
        }

        // Segment switching
        fun selectTab(active: Int) {
            sectionAi.visibility = if (active == 0) View.VISIBLE else View.GONE
            sectionOcr.visibility = if (active == 1) View.VISIBLE else View.GONE
            sectionSearch.visibility = if (active == 2) View.VISIBLE else View.GONE
        }
        tabAi.setOnClickListener { selectTab(0) }
        tabOcr.setOnClickListener { selectTab(1) }
        tabSearch.setOnClickListener { selectTab(2) }

        // Allow typing in EditText only when tapped so video focus isn't disturbed otherwise
        etLensQuery.setOnTouchListener { _, _ ->
            if ((layoutParams.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE) != 0) {
                layoutParams.flags = layoutParams.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
                windowManager.updateViewLayout(view, layoutParams)
            }
            false
        }

        fun submitQuery() {
            val bmp = activeBitmap ?: return
            val queryText = etLensQuery.text.toString().trim().ifBlank { null }
            // Restore non-focusable flag so background video/app stays undisturbed
            layoutParams.flags = layoutParams.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
            windowManager.updateViewLayout(view, layoutParams)
            selectTab(0)
            runAutomaticAnalysis(bmp, userPrompt = queryText)
        }

        btnAnalyze.setOnClickListener { submitQuery() }
        etLensQuery.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                submitQuery()
                true
            } else false
        }

        // Copy extracted text + AI summary
        btnCopyText.setOnClickListener {
            val analysis = latestAnalysis ?: return@setOnClickListener
            val textToCopy = buildString {
                if (analysis.ocrText.isNotBlank()) {
                    appendLine(analysis.ocrText)
                    appendLine()
                }
                appendLine(analysis.summary)
            }.trim()
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("MOHAMMED_AI_LENS", textToCopy))
            Toast.makeText(this, R.string.copied_to_clipboard, Toast.LENGTH_SHORT).show()
        }

        // Open top credible source
        btnOpenTopSource.setOnClickListener {
            val topUrl = latestSources.firstOrNull()?.url
                ?: latestAnalysis?.urls?.firstOrNull()
            if (topUrl != null) {
                openUrl(topUrl)
            } else {
                Toast.makeText(this, R.string.no_sources_found, Toast.LENGTH_SHORT).show()
            }
        }

        // Save & Close -> Persist to Room & return seamlessly to previous app/video
        btnSaveAndClose.setOnClickListener {
            val bmp = activeBitmap
            val analysis = latestAnalysis
            if (bmp == null || analysis == null) {
                stopSelf()
                return@setOnClickListener
            }
            serviceScope.launch {
                val container = (application as MohammedAiApp).container
                val sourcesFormatted = latestSources.joinToString("\n") { "${it.title}: ${it.url}" }
                container.historyRepository.saveResult(
                    bitmap = bmp,
                    title = analysis.title,
                    summary = analysis.summary,
                    explanation = analysis.explanation,
                    translation = analysis.translation,
                    ocrText = analysis.ocrText,
                    sourcesText = sourcesFormatted
                )
                Toast.makeText(this@FloatingLensService, R.string.saved_and_closed, Toast.LENGTH_SHORT).show()
                stopSelf()
            }
        }
    }

    private fun runAutomaticAnalysis(bitmap: Bitmap, userPrompt: String?) {
        val view = overlayView ?: return
        val progress = view.findViewById<ProgressBar>(R.id.progressAnalysis)
        val tvAiStatusBanner = view.findViewById<TextView>(R.id.tvAiStatusBanner)
        val tvAiResult = view.findViewById<TextView>(R.id.tvAiResult)
        val tvOcrEntities = view.findViewById<TextView>(R.id.tvOcrEntities)
        val tvOcrText = view.findViewById<TextView>(R.id.tvOcrText)
        val tvSearchStatus = view.findViewById<TextView>(R.id.tvSearchStatus)
        val searchContainer = view.findViewById<LinearLayout>(R.id.searchResultsContainer)

        analysisJob?.cancel()
        analysisJob = serviceScope.launch {
            progress.visibility = View.VISIBLE
            tvAiResult.text = getString(R.string.analyzing_frame)
            tvSearchStatus.text = getString(R.string.searching_sources)
            searchContainer.removeAllViews()

            val container = (application as MohammedAiApp).container
            val lang = container.preferences.preferredLanguage

            val result = container.aiOrchestrator.analyzeBitmap(
                bitmap = bitmap,
                userPrompt = userPrompt,
                language = lang
            )
            latestAnalysis = result

            // Update AI Section
            if (!result.statusNotice.isNullOrBlank()) {
                tvAiStatusBanner.text = result.statusNotice
                tvAiStatusBanner.visibility = View.VISIBLE
            } else {
                tvAiStatusBanner.visibility = View.GONE
            }

            tvAiResult.text = buildString {
                appendLine("📌 ${result.title}")
                appendLine()
                appendLine(result.summary)
                if (result.objects.isNotEmpty()) {
                    appendLine()
                    appendLine("🔎 العناصر: ${result.objects.joinToString("، ")}")
                }
                if (result.explanation.isNotBlank()) {
                    appendLine()
                    appendLine("💡 الشرح: ${result.explanation}")
                }
                if (result.translation.isNotBlank()) {
                    appendLine()
                    appendLine("🌐 الترجمة: ${result.translation}")
                }
            }.trim()

            // Update OCR Section
            tvOcrText.text = result.ocrText.ifBlank { getString(R.string.no_text_detected) }
            tvOcrEntities.text = buildString {
                if (result.urls.isNotEmpty()) appendLine("🔗 الروابط: ${result.urls.joinToString(" | ")}")
                if (result.dates.isNotEmpty()) appendLine("📅 التواريخ: ${result.dates.joinToString("، ")}")
                if (result.keywords.isNotEmpty()) appendLine("🏷️ الكلمات المفتاحية: ${result.keywords.joinToString("، ")}")
            }.trim()

            // Trigger Real Web Search from extracted queries
            val queryToSearch = result.searchQueries.firstOrNull()
                ?: result.keywords.take(3).joinToString(" ")
            val searchState = container.webSearchEngine.search(queryToSearch, lang)
            latestSources = searchState.items

            if (searchState.isOffline) {
                tvSearchStatus.text = getString(R.string.offline_notice)
            } else if (searchState.items.isEmpty()) {
                tvSearchStatus.text = getString(R.string.no_sources_found)
            } else {
                tvSearchStatus.text = "المصادر (${searchState.items.size}) — عبر ${searchState.provider}"
                searchState.items.forEach { item ->
                    val itemView = LayoutInflater.from(this@FloatingLensService)
                        .inflate(R.layout.item_search_source, searchContainer, false)
                    itemView.findViewById<TextView>(R.id.tvSourceTitle).text = item.title
                    itemView.findViewById<TextView>(R.id.tvSourceDomain).text =
                        "${item.domain} • الموثوقية ${item.credibilityScore}%"
                    itemView.findViewById<TextView>(R.id.tvSourceSnippet).text = item.snippet
                    itemView.setOnClickListener { openUrl(item.url) }
                    searchContainer.addView(itemView)
                }
            }

            progress.visibility = View.GONE
        }
    }

    private fun openUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        }
    }

    override fun onDestroy() {
        analysisJob?.cancel()
        serviceScope.cancel()
        overlayView?.let { runCatching { windowManager.removeView(it) } }
        overlayView = null
        activeBitmap?.recycle()
        activeBitmap = null
        super.onDestroy()
    }

    companion object {
        const val ACTION_SHOW_LENS = "com.mohammedai.lens.action.SHOW_LENS"
        const val EXTRA_IMAGE_PATH = "extra_image_path"
        private const val NOTIFICATION_ID = 2002
    }
}
