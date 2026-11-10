package com.catchingrush

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.catchingrush.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        enableEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { v, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or
                        WindowInsetsCompat.Type.displayCutout()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setContentView(binding.root)

        setupUI()
        setupClickListeners()
    }

    private fun setupUI() {
        // 1. Sound Toggle
        binding.rowSound.tvTitle.text = "Sound Effects"
        binding.rowSound.ivIcon.setImageResource(android.R.drawable.ic_lock_silent_mode_off)
        binding.rowSound.switchToggle.visibility = View.VISIBLE
        // Read from Prefs (assuming you add a soundEnabled boolean to PrefsManager)
        // binding.rowSound.switchToggle.isChecked = prefs.isSoundEnabled

        // 2. Rate Us
        binding.rowRateUs.tvTitle.text = "Rate Us"
        binding.rowRateUs.ivIcon.setImageResource(android.R.drawable.btn_star_big_on)

        // 3. Privacy Policy
        binding.rowPrivacy.tvTitle.text = "Privacy Policy"
        binding.rowPrivacy.ivIcon.setImageResource(android.R.drawable.ic_menu_manage)

        // 4. Contact Support
        binding.rowContact.tvTitle.text = "Contact Support"
        binding.rowContact.ivIcon.setImageResource(android.R.drawable.ic_menu_send)
    }

    private fun setupClickListeners() {
        binding.btnBack.setOnClickListener { finish() }

        // Sound Toggle
        binding.rowSound.root.setOnClickListener {
            binding.rowSound.switchToggle.isChecked = !binding.rowSound.switchToggle.isChecked
            // Save to prefs: prefs.isSoundEnabled = binding.rowSound.switchToggle.isChecked
        }

        // Rate Us (Opens Play Store)
        binding.rowRateUs.root.setOnClickListener {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")))
            } catch (e: Exception) {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$packageName")))
            }
        }

        // Privacy Policy (Opens Web Browser)
        binding.rowPrivacy.root.setOnClickListener {
            // Replace with your actual privacy policy URL
            val url = "https://lokharke.github.io/Catching-Rush/"
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }

        // Contact Support (Opens Email App)
        binding.rowContact.root.setOnClickListener {
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:") // Only email apps should handle this
                putExtra(Intent.EXTRA_EMAIL, arrayOf("lokharke.business@gmail.com"))
                putExtra(Intent.EXTRA_SUBJECT, "Catching Rush Support")
                putExtra(Intent.EXTRA_TEXT, "Device: ${android.os.Build.MODEL}\nAndroid Version: ${android.os.Build.VERSION.RELEASE}\n\nDescribe your issue here:")
            }
            try {
                startActivity(intent)
            } catch (e: Exception) {
                // If no email app is installed
            }
        }
    }
}