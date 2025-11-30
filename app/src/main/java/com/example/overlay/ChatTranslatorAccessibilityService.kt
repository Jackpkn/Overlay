package com.example.overlay

import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.TextView
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import android.util.Log

class ChatTranslatorAccessibilityService : AccessibilityService() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var translatedTextView: TextView? = null
    private var translator: Translator? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        setupOverlay()
        setupTranslator()
        Log.d("Overlay", "Service Connected")
    }

    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var isModelReady = false
    private var isRussianToEnglish = true // Default: Russian -> English
    private var languageStatusText: TextView? = null

    private fun setupTranslator() {
        val sourceLang = if (isRussianToEnglish) TranslateLanguage.RUSSIAN else TranslateLanguage.ENGLISH
        val targetLang = if (isRussianToEnglish) TranslateLanguage.ENGLISH else TranslateLanguage.RUSSIAN

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(sourceLang)
            .setTargetLanguage(targetLang)
            .build()
        
        // Close existing translator if any
        translator?.close()
        translator = Translation.getClient(options)

        downloadModel()
    }

    private fun downloadModel() {
        val conditions = DownloadConditions.Builder().build()
        isModelReady = false
        
        val direction = if (isRussianToEnglish) "RU ➡ EN" else "EN ➡ RU"
        updateLanguageStatus(direction)
        updateOverlay("Downloading model ($direction)...")
        
        // Timeout warning
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({
            if (!isModelReady) {
                updateOverlay("Downloading is taking long...\nCheck internet & Tap to retry.")
            }
        }, 30000)

        translator?.downloadModelIfNeeded(conditions)
            ?.addOnSuccessListener {
                handler.removeCallbacksAndMessages(null)
                isModelReady = true
                Log.d("Overlay", "Model downloaded")
                updateOverlay("Ready! ($direction)\nWaiting for chat...")
            }
            ?.addOnFailureListener { exception ->
                handler.removeCallbacksAndMessages(null)
                Log.e("Overlay", "Model download failed", exception)
                updateOverlay("Download failed: ${exception.message}\nTap to retry.")
            }
    }

    private fun switchLanguage() {
        isRussianToEnglish = !isRussianToEnglish
        setupTranslator()
    }

    private fun deleteAndRetryModel() {
        isModelReady = false
        updateOverlay("Deleting old model & retrying...")
        
        val russianModel = com.google.mlkit.nl.translate.TranslateRemoteModel.Builder(TranslateLanguage.RUSSIAN).build()
        val englishModel = com.google.mlkit.nl.translate.TranslateRemoteModel.Builder(TranslateLanguage.ENGLISH).build()
        
        val modelManager = com.google.mlkit.common.model.RemoteModelManager.getInstance()
        
        modelManager.deleteDownloadedModel(russianModel)
            .addOnCompleteListener {
                 modelManager.deleteDownloadedModel(englishModel)
                    .addOnCompleteListener {
                        downloadModel()
                    }
            }
    }

    private var isExpanded = true
    private var scrollContainer: View? = null
    private var opacityContainer: View? = null
    private var btnMinimize: android.widget.Button? = null
    
    // Drag variables
    private var initialY = 0
    private var initialTouchY = 0f

    private fun setupOverlay() {
        overlayView = LayoutInflater.from(this).inflate(R.layout.overlay_layout, null)
        translatedTextView = overlayView?.findViewById(R.id.translated_text)
        languageStatusText = overlayView?.findViewById(R.id.language_status)
        scrollContainer = overlayView?.findViewById(R.id.scroll_container)
        opacityContainer = overlayView?.findViewById(R.id.opacity_container)
        btnMinimize = overlayView?.findViewById(R.id.btn_minimize)
        
        val header = overlayView?.findViewById<View>(R.id.overlay_header)
        
        val btnSwitch = overlayView?.findViewById<android.widget.Button>(R.id.btn_switch)
        btnSwitch?.setOnClickListener {
            switchLanguage()
        }

        val btnCopy = overlayView?.findViewById<android.widget.Button>(R.id.btn_copy)
        btnCopy?.setOnClickListener {
            copyToClipboard()
        }

        btnMinimize?.setOnClickListener {
            toggleExpansion()
        }
        
        val seekBar = overlayView?.findViewById<android.widget.SeekBar>(R.id.opacity_seekbar)
        seekBar?.setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: android.widget.SeekBar?, progress: Int, fromUser: Boolean) {
                updateOpacity(progress)
            }
            override fun onStartTrackingTouch(seekBar: android.widget.SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: android.widget.SeekBar?) {}
        })
        
        // Make text clickable to retry download
        translatedTextView?.setOnClickListener {
            if (!isModelReady) {
                deleteAndRetryModel()
            }
        }

        val metrics = windowManager!!.currentWindowMetrics
        val screenHeight = metrics.bounds.height()

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            screenHeight / 2, // Start expanded
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or 
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or 
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.BOTTOM
        params.y = 0
        
        // Drag Listener
        header?.setOnTouchListener { view, event ->
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    initialY = params.y
                    initialTouchY = event.rawY
                    true
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    // Calculate new Y (distance from bottom)
                    // Dragging UP (rawY decreases) -> y increases
                    val deltaY = (initialTouchY - event.rawY).toInt()
                    params.y = initialY + deltaY
                    
                    try {
                        windowManager?.updateViewLayout(overlayView, params)
                    } catch (e: Exception) {
                        Log.e("Overlay", "Error dragging", e)
                    }
                    true
                }
                else -> false
            }
        }

        try {
            windowManager?.addView(overlayView, params)
        } catch (e: Exception) {
            Log.e("Overlay", "Error adding view", e)
        }
    }

    private fun copyToClipboard() {
        val text = translatedTextView?.text.toString()
        if (text.isNotEmpty() && text != "Waiting for chat...") {
            val clipboard = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            val clip = android.content.ClipData.newPlainText("Translated Text", text)
            clipboard.setPrimaryClip(clip)
            android.widget.Toast.makeText(this, "Copied to clipboard!", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateOpacity(progress: Int) {
        // Map 0-100 to alpha 0-255 (but keep minimum visibility)
        // Min alpha 50 (approx 20%), Max 255 (100%)
        val alpha = (50 + (progress * 2.05)).toInt()
        val hexAlpha = String.format("%02x", alpha)
        
        // Update background color with new alpha
        // Base color is black #000000
        val colorString = "#${hexAlpha}000000"
        
        // We need to update the background of the root view or the specific container
        // Since we used a drawable before, let's just set color for now or update drawable alpha
        // Simple approach: Set background color of the root layout
        overlayView?.findViewById<View>(R.id.scroll_container)?.setBackgroundColor(android.graphics.Color.parseColor(colorString))
        overlayView?.findViewById<View>(R.id.overlay_header)?.setBackgroundColor(android.graphics.Color.parseColor(colorString))
    }

    private fun toggleExpansion() {
        isExpanded = !isExpanded
        
        val params = overlayView?.layoutParams as? WindowManager.LayoutParams ?: return
        val metrics = windowManager!!.currentWindowMetrics
        val screenHeight = metrics.bounds.height()

        if (isExpanded) {
            // Expand
            params.height = screenHeight / 2
            params.width = WindowManager.LayoutParams.MATCH_PARENT
            scrollContainer?.visibility = View.VISIBLE
            opacityContainer?.visibility = View.VISIBLE
            btnMinimize?.text = "➖"
        } else {
            // Minimize
            params.height = WindowManager.LayoutParams.WRAP_CONTENT
            params.width = WindowManager.LayoutParams.WRAP_CONTENT
            scrollContainer?.visibility = View.GONE
            opacityContainer?.visibility = View.GONE
            btnMinimize?.text = "➕"
        }

        try {
            windowManager?.updateViewLayout(overlayView, params)
        } catch (e: Exception) {
            Log.e("Overlay", "Error updating view", e)
        }
    }

    private var scanRunnable: Runnable? = null

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Debounce: Cancel previous scan request and schedule a new one
        // This prevents translating 100 times while scrolling
        if (scanRunnable != null) {
            handler.removeCallbacks(scanRunnable!!)
        }

        scanRunnable = Runnable {
            scanAndTranslateScreen()
        }
        handler.postDelayed(scanRunnable!!, 500) // Wait 500ms for scroll to settle
    }

    private val languageIdentifier = com.google.mlkit.nl.languageid.LanguageIdentification.getClient()

    private fun scanAndTranslateScreen() {
        val rootNode = rootInActiveWindow ?: return
        val allText = mutableListOf<String>()
        traverseNode(rootNode, allText)
        
        if (allText.isNotEmpty()) {
            val combinedText = allText.joinToString("\n\n") // Double newline for separation
            
            // Detect Language
            languageIdentifier.identifyLanguage(combinedText)
                .addOnSuccessListener { languageCode ->
                    if (languageCode == "ru" && !isRussianToEnglish) {
                        // Detected Russian, but we are in EN->RU mode. Switch to RU->EN
                        Log.d("Overlay", "Auto-switching to RU -> EN")
                        isRussianToEnglish = true
                        setupTranslator()
                        updateLanguageStatus("Auto: RU ➡ EN")
                        // Translation will happen after setup in downloadModel success? 
                        // No, downloadModel is async. We might miss this translation if we don't queue it.
                        // For simplicity, we'll just switch for now, and the NEXT scan will pick it up correctly 
                        // or we can try to translate after a delay.
                        // But actually, if models are downloaded, it's fast.
                    } else if (languageCode == "en" && isRussianToEnglish) {
                        // Detected English, but we are in RU->EN mode. Switch to EN->RU
                        Log.d("Overlay", "Auto-switching to EN -> RU")
                        isRussianToEnglish = false
                        setupTranslator()
                        updateLanguageStatus("Auto: EN ➡ RU")
                    } else {
                        // Language matches current direction or is undetermined
                         translateText(combinedText)
                    }
                }
                .addOnFailureListener {
                    // Detection failed, just translate with current settings
                    translateText(combinedText)
                }
        }
    }

    private fun traverseNode(node: AccessibilityNodeInfo?, collectedText: MutableList<String>) {
        if (node == null) return

        if (node.text != null && node.text.isNotEmpty()) {
            val text = node.text.toString()
            // Filter out very short text or timestamps if possible, but keep it simple for now
            if (text.length > 2) { 
                collectedText.add(text)
            }
        }

        for (i in 0 until node.childCount) {
            traverseNode(node.getChild(i), collectedText)
        }
    }

    private fun translateText(text: String) {
        if (!isModelReady) {
            // If model isn't ready (e.g. switching), we can't translate yet.
            // Maybe show a "Switching..." status?
            return 
        }

        translator?.translate(text)
            ?.addOnSuccessListener { translatedText ->
                updateOverlay(translatedText)
            }
            ?.addOnFailureListener { exception ->
                 Log.e("Overlay", "Translation failed", exception)
            }
    }

    private fun updateOverlay(text: String) {
        // Run on main thread if needed, though callbacks usually are on main
        translatedTextView?.text = text
    }

    private fun updateLanguageStatus(text: String) {
        languageStatusText?.text = text
    }

    override fun onInterrupt() {
        // Handle interruption
    }

    override fun onDestroy() {
        super.onDestroy()
        if (overlayView != null) {
            windowManager?.removeView(overlayView)
        }
        translator?.close()
    }
}
