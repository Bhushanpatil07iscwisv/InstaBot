package com.instabot.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import com.instabot.app.data.model.InstagramSurface
import com.instabot.app.data.repository.ReelsTrackerRepository
import com.instabot.app.service.detector.InstagramSurfaceDetector
import com.instabot.app.ui.InterventionActivity
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collect

class InstagramAccessibilityService : AccessibilityService() {
    private val detector = InstagramSurfaceDetector()
    private lateinit var repository: ReelsTrackerRepository
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var connected = false
    private var lastIntervention = 0L
    private var lastSurface = InstagramSurface.UNKNOWN

    override fun onServiceConnected() {
        super.onServiceConnected()

        // Do not inspect any accessibility content unless the user first accepted
        // the dedicated in-app disclosure from PermissionScreen.
        val disclosureAccepted = getSharedPreferences("instabot_privacy", MODE_PRIVATE)
            .getBoolean("accessibility_disclosure_accepted", false)
        if (!disclosureAccepted) {
            disableSelf()
            return
        }

        repository = ReelsTrackerRepository.getInstance(applicationContext)
        connected = true
        repository.trackerConnected.value = true
        serviceScope.launch {
            repository.logDiagnostic("ACCESSIBILITY_CONNECTED", "Reel detector connected")
            repository.isLimitInterventionRequired.collect { triggerIntervention(it) }
        }
        serviceScope.launch {
            var previous = SystemClock.elapsedRealtime()
            while (isActive) {
                delay(1000)
                inspectInstagram()
                val now = SystemClock.elapsedRealtime()
                // Do not credit service suspension or process downtime as monitoring.
                val elapsed = (now - previous) / 1000
                previous = now
                if (elapsed in 1..3) repository.recordMonitoring(elapsed)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!connected || event == null) return
        if (event.packageName?.toString() != InstagramSurfaceDetector.INSTAGRAM_PACKAGE) return
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) detector.onScrolled()
        inspectInstagram()
    }

    private fun inspectInstagram() {
        val root = rootInActiveWindow
        // Only inspect node content belonging to Instagram.
        if (root?.packageName?.toString() != InstagramSurfaceDetector.INSTAGRAM_PACKAGE) {
            repository.setForegroundStatus(false)
            repository.setSurface(InstagramSurface.UNKNOWN)
            return
        }
        repository.setForegroundStatus(true)
        val result = detector.analyzeEvent(root, AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED)
        repository.setSurface(result.surface)
        if (lastSurface != result.surface) {
            lastSurface = result.surface
            serviceScope.launch { repository.logDiagnostic("SURFACE_DETECTED", result.explanation, result.confidence) }
        }
        if (result.isNewReelTransition && result.signature != null) {
            serviceScope.launch { repository.recordReelTransition(result.signature, result.confidence) }
        }
        if (result.surface == InstagramSurface.REELS_VIEWER) serviceScope.launch {
            val today = repository.reconcileActiveDay()
            if (!today.overrideUsed && today.observedCount >= today.committedLimit) triggerIntervention(today.committedLimit)
        }
    }

    private fun triggerIntervention(limit: Int) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastIntervention < 5000) return
        lastIntervention = now
        runCatching {
            startActivity(Intent(this, InterventionActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(InterventionActivity.EXTRA_LIMIT, limit)
            })
        }.onFailure { error ->
            serviceScope.launch { repository.logDiagnostic("INTERVENTION_FAILED", error.javaClass.simpleName) }
        }
    }

    override fun onInterrupt() {
        if (connected) serviceScope.launch { repository.logDiagnostic("ACCESSIBILITY_INTERRUPTED", "System interrupted service feedback") }
    }

    override fun onDestroy() {
        if (connected) {
            repository.trackerConnected.value = false
            repository.setForegroundStatus(false)
        }
        connected = false
        serviceScope.cancel()
        detector.resetSession()
        super.onDestroy()
    }
}
