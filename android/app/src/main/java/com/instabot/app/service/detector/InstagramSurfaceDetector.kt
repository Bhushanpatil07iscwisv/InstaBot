package com.instabot.app.service.detector

import android.view.accessibility.AccessibilityNodeInfo
import com.instabot.app.data.model.InstagramSurface
import java.security.MessageDigest

class InstagramSurfaceDetector {

    // Tracking state
    private var currentSurface: InstagramSurface = InstagramSurface.UNKNOWN
    private var activeReelSignature: String? = null
    private var lastObservedTimestamp: Long = 0L
    private var lastScrollTimestamp: Long = 0L
    private var recentSignaturesHistory = ArrayDeque<String>(10)
    private var isFirstReelInSession: Boolean = true

    companion object {
        const val INSTAGRAM_PACKAGE = "com.instagram.android"
        private const val MIN_DWELL_MS = 350L // Debounce fast accidental flicks
    }

    data class DetectionResult(
        val surface: InstagramSurface,
        val isNewReelTransition: Boolean,
        val signature: String?,
        val confidence: String, // HIGH, MEDIUM, LOW
        val explanation: String
    )

    /**
     * Inspects the accessibility node tree from Instagram and detects surface & transitions.
     */
    fun analyzeEvent(rootNode: AccessibilityNodeInfo?, eventType: Int): DetectionResult {
        if (rootNode == null) {
            return DetectionResult(
                surface = InstagramSurface.UNKNOWN,
                isNewReelTransition = false,
                signature = null,
                confidence = "LOW",
                explanation = "Null root accessibility node"
            )
        }

        // 1. Identify active surface
        val detectedSurface = classifySurface(rootNode)
        currentSurface = detectedSurface

        // 2. If comments bottom sheet is currently showing, preserve existing state and do NOT count
        if (detectedSurface == InstagramSurface.COMMENTS_SHEET) {
            return DetectionResult(
                surface = InstagramSurface.COMMENTS_SHEET,
                isNewReelTransition = false,
                signature = activeReelSignature,
                confidence = "HIGH",
                explanation = "Comments sheet active - suppressed transition trigger"
            )
        }

        // 3. If not in Reels viewer, reset active session flags
        if (detectedSurface != InstagramSurface.REELS_VIEWER) {
            isFirstReelInSession = true
            return DetectionResult(
                surface = detectedSurface,
                isNewReelTransition = false,
                signature = null,
                confidence = "HIGH",
                explanation = "Foreground surface is ${detectedSurface.name}"
            )
        }

        // 4. In Reels viewer: extract signatures (author, audio, interaction nodes)
        val extractedSignature = extractReelSignature(rootNode)
        val now = System.currentTimeMillis()

        if (extractedSignature.isNullOrEmpty()) {
            return DetectionResult(
                surface = InstagramSurface.REELS_VIEWER,
                isNewReelTransition = false,
                signature = activeReelSignature,
                confidence = "LOW",
                explanation = "In Reels viewer, but could not extract stable signature"
            )
        }

        // 5. First reel on entering Reels viewer
        if (isFirstReelInSession) {
            isFirstReelInSession = false
            activeReelSignature = extractedSignature
            lastObservedTimestamp = now
            addToHistory(extractedSignature)
            return DetectionResult(
                surface = InstagramSurface.REELS_VIEWER,
                isNewReelTransition = true,
                signature = extractedSignature,
                confidence = "HIGH",
                explanation = "First reel detected on entering Reels viewer"
            )
        }

        // 6. Deduplication: same signature without scroll -> Replay loop or redundant callback
        if (extractedSignature == activeReelSignature) {
            return DetectionResult(
                surface = InstagramSurface.REELS_VIEWER,
                isNewReelTransition = false,
                signature = extractedSignature,
                confidence = "HIGH",
                explanation = "Same reel visible - deduplicated redundant callback or replay loop"
            )
        }

        // Text/like-count updates alone must not count as another reel.
        if (now - lastScrollTimestamp > 2000L) {
            return DetectionResult(InstagramSurface.REELS_VIEWER, false, extractedSignature,
                "MEDIUM", "Changed content without a recent scroll; not counted")
        }

        // 7. Transition to new reel: verify dwell time to avoid counting rapid uncontrolled scrolling
        val dwellTime = now - lastObservedTimestamp
        if (dwellTime < MIN_DWELL_MS) {
            return DetectionResult(
                surface = InstagramSurface.REELS_VIEWER,
                isNewReelTransition = false,
                signature = extractedSignature,
                confidence = "MEDIUM",
                explanation = "Flick scroll below min dwell threshold (${dwellTime}ms < ${MIN_DWELL_MS}ms)"
            )
        }

        lastScrollTimestamp = 0L
        // 8. Deliberate transition or return
        val isDeliberateReturn = recentSignaturesHistory.contains(extractedSignature)
        activeReelSignature = extractedSignature
        lastObservedTimestamp = now
        addToHistory(extractedSignature)

        return DetectionResult(
            surface = InstagramSurface.REELS_VIEWER,
            isNewReelTransition = true,
            signature = extractedSignature,
            confidence = "HIGH",
            explanation = if (isDeliberateReturn) "Deliberate return to previously viewed reel" else "Transitioned to new reel"
        )
    }

    private fun addToHistory(sig: String) {
        if (recentSignaturesHistory.size >= 10) {
            recentSignaturesHistory.removeFirst()
        }
        recentSignaturesHistory.addLast(sig)
    }

    /**
     * Inspects accessibility nodes recursively to classify the surface.
     */
    fun classifySurface(rootNode: AccessibilityNodeInfo): InstagramSurface {
        var hasReelsActionButtons = false
        var hasLikeCommentShare = false
        var hasAudioPill = false
        var hasStoryIndicators = false
        var hasDirectMessageThread = false
        var hasFeedCardHeader = false
        var hasCommentsHeader = false

        fun traverse(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 12 || !node.isVisibleToUser) return

            val text = node.text?.toString()?.lowercase() ?: ""
            val desc = node.contentDescription?.toString()?.lowercase() ?: ""
            val viewId = node.viewIdResourceName?.lowercase() ?: ""
            val className = node.className?.toString() ?: ""

            // Comments Bottom Sheet indicators
            if (text.contains("add a comment") || desc.contains("add a comment") || text == "comments" || viewId.contains("comment")) {
                if (text.contains("add a comment") || desc.contains("add a comment")) {
                    hasCommentsHeader = true
                }
            }

            // Direct Message indicators
            if (viewId.contains("direct_thread") || viewId.contains("row_thread") || desc.contains("voice message") || text.contains("message...")) {
                hasDirectMessageThread = true
            }

            // Stories indicators
            if (viewId.contains("reel_viewer") && (desc.contains("send message") || text.contains("send message") || viewId.contains("progress_bar"))) {
                hasStoryIndicators = true
            }

            // Reels action cues (vertical action bar on Reels)
            if (desc.contains("remix") || desc.contains("audio") || desc.contains("use template") || desc.contains("original audio") || viewId.contains("clips_viewer") || viewId.contains("reels_viewer")) {
                hasAudioPill = true
            }
            if (desc.contains("like") || desc.contains("comment") || desc.contains("share reel") || desc.contains("save reel")) {
                hasLikeCommentShare = true
            }

            // Feed cues (carousels, header user icons)
            if (desc.contains("page 1 of") || desc.contains("photo by") || viewId.contains("feed_post")) {
                hasFeedCardHeader = true
            }

            for (i in 0 until node.childCount) {
                traverse(node.getChild(i), depth + 1)
            }
        }

        traverse(rootNode, 0)

        return when {
            hasCommentsHeader -> InstagramSurface.COMMENTS_SHEET
            hasDirectMessageThread -> InstagramSurface.DIRECT_MESSAGES
            hasStoryIndicators -> InstagramSurface.STORIES
            hasFeedCardHeader && !hasAudioPill -> InstagramSurface.FEED
            hasLikeCommentShare && hasAudioPill -> InstagramSurface.REELS_VIEWER
            hasAudioPill -> InstagramSurface.UNKNOWN
            else -> InstagramSurface.FEED // Default fallback if uncertain
        }
    }

    /**
     * Builds a hash fingerprint from visible reel text and content descriptions.
     */
    private fun extractReelSignature(rootNode: AccessibilityNodeInfo): String? {
        val tokens = mutableListOf<String>()

        fun collect(node: AccessibilityNodeInfo?, depth: Int) {
            if (node == null || depth > 10 || tokens.size > 8 || !node.isVisibleToUser) return

            val text = node.text?.toString()?.trim()
            val desc = node.contentDescription?.toString()?.trim()

            if (!text.isNullOrEmpty() && text.length > 3 && !text.equals("like", true) && !text.equals("comment", true)) {
                tokens.add(text)
            }
            if (!desc.isNullOrEmpty() && desc.length > 5 && (desc.contains("audio", true) || desc.contains("reel by", true))) {
                tokens.add(desc)
            }

            for (i in 0 until node.childCount) {
                collect(node.getChild(i), depth + 1)
            }
        }

        collect(rootNode, 0)

        if (tokens.isEmpty()) return null

        val combined = tokens.joinToString("|")
        return sha256(combined)
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return bytes.take(8).joinToString("") { "%02x".format(it) }
    }

    fun onScrolled() {
        lastScrollTimestamp = System.currentTimeMillis()
    }

    fun resetSession() {
        currentSurface = InstagramSurface.UNKNOWN
        activeReelSignature = null
        isFirstReelInSession = true
    }
}
