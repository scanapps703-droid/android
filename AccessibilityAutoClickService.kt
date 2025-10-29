package com.example.autoclicker

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import com.example.autoclicker.models.ClickStep

class AccessibilityAutoClickService : AccessibilityService() {
    
    companion object {
        private const val TAG = "AutoClickService"
        var isRunning = false
        var currentConfig: List<ClickStep>? = null
        var currentStepIndex = 0
        var shouldLoop = true
        
        // Callback untuk update UI
        var onStepChanged: ((Int, String) -> Unit)? = null
        var onServiceStatusChanged: ((Boolean) -> Unit)? = null
    }
    
    private val handler = Handler(Looper.getMainLooper())
    
    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.d(TAG, "Accessibility service connected")
        isRunning = true
        onServiceStatusChanged?.invoke(true)
    }
    
    override fun onInterrupt() {
        Log.d(TAG, "Accessibility service interrupted")
        isRunning = false
        onServiceStatusChanged?.invoke(false)
    }
    
    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "Accessibility service destroyed")
        isRunning = false
        onServiceStatusChanged?.invoke(false)
        handler.removeCallbacksAndMessages(null)
    }
    
    fun startAutoClick(config: List<ClickStep>, loop: Boolean = true) {
        currentConfig = config
        shouldLoop = loop
        currentStepIndex = 0
        isRunning = true
        
        handler.post {
            executeNextStep()
        }
    }
    
    fun stopAutoClick() {
        handler.removeCallbacksAndMessages(null)
        isRunning = false
        currentStepIndex = 0
        onStepChanged?.invoke(0, "Stopped")
    }
    
    private fun executeNextStep() {
        val config = currentConfig ?: return
        
        if (currentStepIndex >= config.size) {
            if (shouldLoop) {
                currentStepIndex = 0
                Log.d(TAG, "Restarting auto-click sequence")
            } else {
                Log.d(TAG, "Auto-click sequence completed")
                return
            }
        }
        
        val currentStep = config[currentStepIndex]
        Log.d(TAG, "Executing step: ${currentStep.stepName}, looking for: '${currentStep.targetText}'")
        
        onStepChanged?.invoke(currentStepIndex, "Looking for: '${currentStep.targetText}'")
        
        findAndClickNodeWithText(currentStep.targetText, currentStep)
    }
    
    private fun findAndClickNodeWithText(targetText: String, step: ClickStep, retryCount: Int = 0) {
        val maxRetries = (step.maxWaitTime / step.retryInterval).toInt()
        
        if (retryCount >= maxRetries) {
            Log.w(TAG, "Failed to find text '$targetText' after $maxRetries retries")
            if (step.stepName.contains("critical", true)) {
                stopAutoClick()
                return
            } else {
                moveToNextStep()
                return
            }
        }
        
        // Cari node dengan text yang sesuai
        val rootNode = rootInActiveWindow ?: run {
            Log.w(TAG, "No root node available")
            handler.postDelayed({
                findAndClickNodeWithText(targetText, step, retryCount + 1)
            }, step.retryInterval)
            return
        }
        
        val targetNodes = mutableListOf<AccessibilityNodeInfo>()
        findNodesWithText(rootNode, targetText, targetNodes)
        
        if (targetNodes.isNotEmpty()) {
            val node = targetNodes.first()
            Log.d(TAG, "Found text '$targetText' at position: ${node.boundsInScreen}")
            
            // Delay sebelum click
            handler.postDelayed({
                performClick(node)
                handler.postDelayed({
                    moveToNextStep()
                }, 500) // Delay setelah click sebelum lanjut ke step berikutnya
            }, step.delayBeforeClick)
        } else {
            Log.d(TAG, "Text '$targetText' not found, retrying... (${retryCount + 1}/$maxRetries)")
            handler.postDelayed({
                findAndClickNodeWithText(targetText, step, retryCount + 1)
            }, step.retryInterval)
        }
        
        // Recycle nodes untuk menghindari memory leak
        targetNodes.forEach { it.recycle() }
        rootNode.recycle()
    }
    
    private fun findNodesWithText(
        node: AccessibilityNodeInfo, 
        targetText: String, 
        result: MutableList<AccessibilityNodeInfo>
    ) {
        if (node.text?.toString()?.contains(targetText, ignoreCase = true) == true) {
            if (node.isClickable) {
                result.add(AccessibilityNodeInfo.obtain(node))
            }
        }
        
        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            child?.let {
                findNodesWithText(it, targetText, result)
                it.recycle()
            }
        }
    }
    
    private fun performClick(node: AccessibilityNodeInfo) {
        if (node.isClickable) {
            node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            Log.d(TAG, "Performed click action")
        } else {
            // Jika node tidak clickable, gunakan gesture untuk click di coordinates
            val bounds = node.boundsInScreen
            val centerX = (bounds.left + bounds.right) / 2f
            val centerY = (bounds.top + bounds.bottom) / 2f
            
            val path = Path()
            path.moveTo(centerX, centerY)
            
            val gestureDescription = GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(path, 0, 50))
                .build()
            
            dispatchGesture(gestureDescription, object : GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    super.onCompleted(gestureDescription)
                    Log.d(TAG, "Gesture click completed at ($centerX, $centerY)")
                }
                
                override fun onCancelled(gestureDescription: GestureDescription?) {
                    super.onCancelled(gestureDescription)
                    Log.w(TAG, "Gesture click cancelled")
                }
            }, null)
        }
    }
    
    private fun moveToNextStep() {
        currentStepIndex++
        executeNextStep()
    }
}