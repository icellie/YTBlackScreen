package com.example.ytblackscreen

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.GestureDetector
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.FrameLayout
import android.widget.TextView

class YouTubeMonitorService : AccessibilityService() {

    private lateinit var windowManager: WindowManager
    private var blackOverlayView: View? = null
    private var isScreenLocked = false
    
    // Запоминаем название видео, которое играло в момент блокировки экрана
    private var lockedVideoTitle: String? = null
    private var isStoppingProcess = false

    companion object {
        var instance: YouTubeMonitorService? = null
    }

    fun isBlackScreenActive(): Boolean = isScreenLocked

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
    }

    /**
     * Включает черный экран поверх YouTube и запоминает текущее видео
     */
    fun enableBlackScreen() {
        if (isScreenLocked) return

        // 1. Фиксируем название текущего ролика перед блокировкой
        lockedVideoTitle = extractCurrentVideoTitle(rootInActiveWindow)
        isStoppingProcess = false

        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                WindowManager.LayoutParams.TYPE_PHONE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_FULLSCREEN,
            PixelFormat.OPAQUE
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            screenBrightness = 0.01f // Минимальная яркость подсветки
        }

        val container = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
        }

        val hintText = TextView(this).apply {
            text = "Дважды коснитесь экрана, чтобы разблокировать"
            setTextColor(Color.DKGRAY)
            textSize = 14f
            gravity = Gravity.CENTER
        }
        container.addView(hintText)

        // Разблокировка только по двойному тапу (защита от случайных касаний в кармане)
        val gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                disableBlackScreen()
                return true
            }
        })

        container.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            true
        }

        windowManager.addView(container, layoutParams)
        blackOverlayView = container
        isScreenLocked = true
    }

    /**
     * Выключает черный экран
     */
    fun disableBlackScreen() {
        if (!isScreenLocked || blackOverlayView == null) return
        windowManager.removeView(blackOverlayView)
        blackOverlayView = null
        isScreenLocked = false
        lockedVideoTitle = null
    }

    /**
     * Отслеживание событий в интерфейсе YouTube
     */
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!isScreenLocked || isStoppingProcess || event == null) return
        if (event.packageName != "com.google.android.youtube") return

        val rootNode = rootInActiveWindow ?: return

        // Проверка 1: Появилась кнопка «Повтор» (автовоспроизведение в YouTube выключено)
        val hasReplay = findNodeByDescriptionOrText(rootNode, listOf("Повтор", "Replay", "Повторить видео"))
        
        // Проверка 2: Появился экран автовоспроизведения следующего видео (кнопка «Отмена» или текст «Далее»)
        val hasAutoplayCountdown = findNodeByDescriptionOrText(rootNode, listOf("Отмена", "Cancel")) &&
                findNodeByDescriptionOrText(rootNode, listOf("Далее", "Up next", "Следующее"))

        // Проверка 3: Заголовок видео изменился (YouTube уже переключился на следующий ролик)
        val currentTitle = extractCurrentVideoTitle(rootNode)
        val isVideoChanged = !lockedVideoTitle.isNullOrBlank() &&
                !currentTitle.isNullOrBlank() &&
                lockedVideoTitle != currentTitle

        if (hasReplay || hasAutoplayCountdown || isVideoChanged) {
            isStoppingProcess = true
            stopYouTubeAndLockDevice()
        }
    }

    /**
     * Пытается извлечь заголовок текущего открытого видео из дерева элементов YouTube
     */
    private fun extractCurrentVideoTitle(root: AccessibilityNodeInfo?): String? {
        if (root == null) return null
        
        val titleNodes = root.findAccessibilityNodeInfosByViewId("com.google.android.youtube:id/title")
        if (!titleNodes.isNullOrEmpty()) {
            val text = titleNodes[0].text?.toString()
            if (!text.isNullOrBlank()) return text
        }
        return null
    }

    /**
     * Рекурсивный поиск элемента по тексту или contentDescription
     */
    private fun findNodeByDescriptionOrText(node: AccessibilityNodeInfo?, targets: List<String>): Boolean {
        if (node == null) return false

        val desc = node.contentDescription?.toString() ?: ""
        val text = node.text?.toString() ?: ""

        for (target in targets) {
            if (desc.equals(target, ignoreCase = true) || text.equals(target, ignoreCase = true)) {
                return true
            }
        }

        for (i in 0 until node.childCount) {
            if (findNodeByDescriptionOrText(node.getChild(i), targets)) {
                return true
            }
        }
        return false
    }

    /**
     * Ставит видео на паузу, закрывает YouTube, убирает черный слой и блокирует телефон
     */
    private fun stopYouTubeAndLockDevice() {
        // 1. Посылаем системную команду паузы медиа-плеера (мгновенно глушит звук)
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val eventDown = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE)
        val eventUp = KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE)
        audioManager.dispatchMediaKeyEvent(eventDown)
        audioManager.dispatchMediaKeyEvent(eventUp)

        // 2. Сворачиваем YouTube на домашний экран
        performGlobalAction(GLOBAL_ACTION_HOME)

        // 3. Открываем экран «О приложении» для YouTube и нажимаем «Остановить»
        Handler(Looper.getMainLooper()).postDelayed({
            val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.parse("package:com.google.android.youtube")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)

            Handler(Looper.getMainLooper()).postDelayed({
                clickForceStopButton()
                disableBlackScreen()

                // 4. Физически блокируем экран смартфона (Android 9.0 / API 28+)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
                }
            }, 600)
        }, 400)
    }

    private fun clickForceStopButton() {
        val sysRoot = rootInActiveWindow ?: return
        val stopNodes = sysRoot.findAccessibilityNodeInfosByText("Остановить")
            .ifEmpty { sysRoot.findAccessibilityNodeInfosByText("Force stop") }

        for (node in stopNodes) {
            if (node.isClickable) {
                node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                break
            } else if (node.parent?.isClickable == true) {
                node.parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                break
            }
        }
    }

    override fun onInterrupt() {
        disableBlackScreen()
    }

    override fun onDestroy() {
        super.onDestroy()
        disableBlackScreen()
        instance = null
    }
}

