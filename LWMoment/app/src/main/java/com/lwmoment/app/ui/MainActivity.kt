package com.lwmoment.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.lwmoment.app.R
import com.lwmoment.app.databinding.ActivityMainBinding
import com.lwmoment.app.manage.ManageActivity
import com.lwmoment.app.usb.NikonPTPManager

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var nikonManager: NikonPTPManager
    private val PERM_REQUEST = 100

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applySavedTheme()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupNikon()
        setupButtons()
        setupThemeToggle()
        checkPermissions()
    }

    private fun applySavedTheme() {
        val prefs = getSharedPreferences("lwmoment", MODE_PRIVATE)
        val isDark = prefs.getBoolean("dark_mode", false)
        AppCompatDelegate.setDefaultNightMode(
            if (isDark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
    }

    private fun setupThemeToggle() {
        binding.btnLightMode.setOnClickListener { setTheme(false) }
        binding.btnDarkMode.setOnClickListener { setTheme(true) }
    }

    private fun setTheme(dark: Boolean) {
        getSharedPreferences("lwmoment", MODE_PRIVATE).edit()
            .putBoolean("dark_mode", dark).apply()
        AppCompatDelegate.setDefaultNightMode(
            if (dark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
        )
        recreate()
    }

    private fun setupNikon() {
        nikonManager = NikonPTPManager(this)
        nikonManager.onConnectionChanged = { connected ->
            runOnUiThread {
                if (connected) {
                    binding.statusDot.setBackgroundResource(R.drawable.dot_success)
                    binding.statusText.text = "Nikon D3400 Terhubung"
                    binding.btnStart.isEnabled = true
                    binding.btnStart.alpha = 1.0f
                } else {
                    binding.statusDot.setBackgroundResource(R.drawable.dot_offline)
                    binding.statusText.text = "Hubungkan Nikon D3400"
                    binding.btnStart.isEnabled = false
                    binding.btnStart.alpha = 0.5f
                }
            }
        }
        nikonManager.onError = { }
        nikonManager.register()
    }

    private fun setupButtons() {
        binding.btnStart.setOnClickListener {
            startActivity(Intent(this, PhotoSessionActivity::class.java))
        }
        binding.manageCard.setOnClickListener {
            startActivity(Intent(this, ManageActivity::class.java))
        }
        binding.btnManage.setOnClickListener {
            startActivity(Intent(this, ManageActivity::class.java))
        }
        binding.btnStartWithoutDslr.setOnClickListener {
            val intent = Intent(this, PhotoSessionActivity::class.java)
            intent.putExtra("USE_TABLET_CAM", true)
            startActivity(intent)
        }
    }

    private fun checkPermissions() {
        val perms = mutableListOf(Manifest.permission.CAMERA)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            perms.add(Manifest.permission.READ_MEDIA_IMAGES)
        } else {
            perms.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            perms.add(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
        val missing = perms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), PERM_REQUEST)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        nikonManager.unregister()
    }
}
