package com.example.autoclicker

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.autoclicker.databinding.ActivityMainBinding
import com.example.autoclicker.models.ClickStep

class MainActivity : AppCompatActivity() {
    
    private lateinit var binding: ActivityMainBinding
    private var isAccessibilityEnabled = false
    private var isServiceBound = false
    private var autoClickService: AutoClickService? = null
    
    private val requestAccessibilityLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        checkAccessibilityService()
    }
    
    private val overlayPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (Settings.canDrawOverlays(this)) {
                startAutoClickService()
            } else {
                Toast.makeText(this, "Overlay permission required", Toast.LENGTH_SHORT).show()
            }
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        
        setupUI()
        setupAccessibilityListener()
        checkAccessibilityService()
    }
    
    override fun onResume() {
        super.onResume()
        checkAccessibilityService()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        // Unregister listener
        AccessibilityAutoClickService.onStepChanged = null
        AccessibilityAutoClickService.onServiceStatusChanged = null
    }
    
    private fun setupUI() {
        binding.btnEnableAccessibility.setOnClickListener {
            requestAccessibilityPermission()
        }
        
        binding.btnStartService.setOnClickListener {
            if (isAccessibilityEnabled) {
                requestOverlayPermission()
            } else {
                Toast.makeText(this, "Please enable accessibility service first", Toast.LENGTH_SHORT).show()
            }
        }
        
        binding.btnStopService.setOnClickListener {
            stopAutoClickService()
        }
        
        binding.btnAddStep.setOnClickListener {
            addClickStep()
        }
        
        binding.btnStartAutoClick.setOnClickListener {
            startAutoClickSequence()
        }
        
        binding.btnStopAutoClick.setOnClickListener {
            stopAutoClickSequence()
        }
        
        updateUIStatus()
    }
    
    private fun setupAccessibilityListener() {
        AccessibilityAutoClickService.onStepChanged = { stepIndex, status ->
            runOnUiThread {
                binding.tvStatus.text = "Step ${stepIndex + 1}: $status"
            }
        }
        
        AccessibilityAutoClickService.onServiceStatusChanged = { isRunning ->
            runOnUiThread {
                binding.tvServiceStatus.text = if (isRunning) "Running" else "Stopped"
                updateUIStatus()
            }
        }
    }
    
    private fun checkAccessibilityService() {
        isAccessibilityEnabled = isAccessibilityServiceEnabled()
        updateUIStatus()
    }
    
    private fun isAccessibilityServiceEnabled(): Boolean {
        val expectedServiceName = ComponentName(this, AccessibilityAutoClickService::class.java)
        val enabledServicesSetting = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        
        return enabledServicesSetting.contains(expectedServiceName.flattenToString())
    }
    
    private fun requestAccessibilityPermission() {
        try {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            requestAccessibilityLauncher.launch(intent)
        } catch (e: Exception) {
            Log.e("MainActivity", "Error opening accessibility settings", e)
            Toast.makeText(this, "Error opening accessibility settings", Toast.LENGTH_SHORT).show()
        }
    }
    
    private fun requestOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                data = Uri.parse("package:$packageName")
            }
            overlayPermissionLauncher.launch(intent)
        } else {
            startAutoClickService()
        }
    }
    
    private fun startAutoClickService() {
        val serviceIntent = Intent(this, AutoClickService::class.java)
        ContextCompat.startForegroundService(this, serviceIntent)
        
        Toast.makeText(this, "Auto click service started", Toast.LENGTH_SHORT).show()
        updateUIStatus()
    }
    
    private fun stopAutoClickService() {
        stopAutoClickSequence()
        
        val serviceIntent = Intent(this, AutoClickService::class.java)
        stopService(serviceIntent)
        
        Toast.makeText(this, "Auto click service stopped", Toast.LENGTH_SHORT).show()
        updateUIStatus()
    }
    
    private fun addClickStep() {
        val stepName = binding.etStepName.text.toString().trim()
        val targetText = binding.etTargetText.text.toString().trim()
        
        if (stepName.isEmpty() || targetText.isEmpty()) {
            Toast.makeText(this, "Please enter step name and target text", Toast.LENGTH_SHORT).show()
            return
        }
        
        val clickStep = ClickStep(
            stepName = stepName,
            targetText = targetText,
            delayBeforeClick = binding.etDelay.text.toString().toLongOrNull() ?: 1000,
            maxWaitTime = binding.etMaxWait.text.toString().toLongOrNull() ?: 30000,
            retryInterval = binding.etRetryInterval.text.toString().toLongOrNull() ?: 1000
        )
        
        // Tambahkan ke list (dalam implementasi real, gunakan RecyclerView)
        binding.tvSteps.append("Step: $stepName -> Find: '$targetText'\n")
        
        // Clear input fields
        binding.etStepName.text.clear()
        binding.etTargetText.text.clear()
    }
    
    private fun startAutoClickSequence() {
        if (!AccessibilityAutoClickService.isRunning) {
            Toast.makeText(this, "Accessibility service not running", Toast.LENGTH_SHORT).show()
            return
        }
        
        // Contoh sequence - dalam implementasi real, ambil dari list yang sudah ditambahkan
        val steps = listOf(
            ClickStep("Find A", "A", 1000, 30000, 1000),
            ClickStep("Find B", "B", 1000, 30000, 1000),
            ClickStep("Find C", "C", 1000, 30000, 1000)
        )
        
        AccessibilityAutoClickService.isRunning = true
        autoClickService?.startAutoClickSequence(steps)
        
        // Untuk demo, langsung start accessibility service
        val accessibilityService = getAccessibilityServiceInstance()
        accessibilityService?.startAutoClick(steps, true)
        
        Toast.makeText(this, "Auto click sequence started", Toast.LENGTH_SHORT).show()
        updateUIStatus()
    }
    
    private fun stopAutoClickSequence() {
        val accessibilityService = getAccessibilityServiceInstance()
        accessibilityService?.stopAutoClick()
        
        autoClickService?.stopAutoClickSequence()
        
        Toast.makeText(this, "Auto click sequence stopped", Toast.LENGTH_SHORT).show()
        updateUIStatus()
    }
    
    private fun getAccessibilityServiceInstance(): AccessibilityAutoClickService? {
        // Dalam implementasi real, Anda perlu mengelola instance service dengan baik
        // Ini adalah simplified version
        return if (AccessibilityAutoClickService.isRunning) {
            // Return service instance (dalam real implementation, gunakan proper service binding)
            null
        } else {
            null
        }
    }
    
    private fun updateUIStatus() {
        runOnUiThread {
            binding.tvAccessibilityStatus.text = if (isAccessibilityEnabled) "Enabled" else "Disabled"
            binding.tvServiceStatus.text = if (AutoClickService.isRunning) "Running" else "Stopped"
            
            val isRunning = AccessibilityAutoClickService.isRunning
            binding.btnStartAutoClick.isEnabled = isAccessibilityEnabled && !isRunning
            binding.btnStopAutoClick.isEnabled = isRunning
            binding.btnStartService.isEnabled = isAccessibilityEnabled && !AutoClickService.isRunning
            binding.btnStopService.isEnabled = AutoClickService.isRunning
            binding.btnEnableAccessibility.isEnabled = !isAccessibilityEnabled
        }
    }
}