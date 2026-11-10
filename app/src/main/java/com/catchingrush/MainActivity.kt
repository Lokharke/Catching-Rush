package com.catchingrush

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.viewpager2.widget.ViewPager2
import com.catchingrush.databinding.ActivityMainBinding
import com.google.android.material.tabs.TabLayoutMediator

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var prefs: PrefsManager
    private lateinit var pagerAdapter: WorldPagerAdapter

    // The order of worlds in the tab bar
    private val worlds = listOf(World.ROD, World.MONKEY, World.CHEF, World.MIXED)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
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

        prefs = PrefsManager(this)

        setupViewPagerAndTabs()
        setupClickListeners()
        animateTitle()
        loadBannerAd()
    }

    private fun setupClickListeners() {
        // Play Button
        binding.btnPlay.setOnClickListener {
            val world = prefs.selectedWorld
            val rule = prefs.ruleFor(world)
            prefs.clearRun()
            startActivity(
                GameActivity.intentFor(this, world, rule, continueRun = false)
            )
        }

        // Settings Button
        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        binding.btnInfo.setOnClickListener {
            showWorldInfoDialog()
        }

        // Rule Selector Arrows (Only used in ROD World)
        binding.btnRuleLeft.setOnClickListener { cycleRule(-1) }
        binding.btnRuleRight.setOnClickListener { cycleRule(1) }
    }

    private fun showWorldInfoDialog() {
        startActivity(Intent(this, WorldDetailActivity::class.java))
    }

    private fun setupViewPagerAndTabs() {
        // 1. Initialize Adapter
        val shape = WorldObjects.representativeShape(prefs.selectedWorld)
        pagerAdapter = WorldPagerAdapter(worlds, shape)
        binding.viewPager.adapter = pagerAdapter

        // 2. Set initial page based on saved prefs
        val initialIndex = worlds.indexOf(prefs.selectedWorld).coerceAtLeast(0)
        binding.viewPager.setCurrentItem(initialIndex, false)

        // 3. Connect Tabs to ViewPager
        TabLayoutMediator(binding.worldTabs, binding.viewPager) { tab, position ->
            val iconRes = when (worlds[position]) {
                World.ROD -> R.drawable.ic_world_simple
                World.MONKEY -> R.drawable.ic_world_monkey
                World.CHEF -> R.drawable.ic_world_chef
                World.MIXED -> R.drawable.ic_world_mixed
            }
            tab.setIcon(iconRes)
        }.attach()

        // 4. Initial Color Pass
        updateTabColors(initialIndex)

        // 5. Listen for page changes (swiping)
        binding.viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                val newWorld = worlds[position]
                if (prefs.selectedWorld != newWorld) {
                    prefs.selectedWorld = newWorld

                    updateTabColors(position)
                    updateUI()
                }
            }
        })

        updateUI()
    }

    private fun cycleRule(direction: Int) {
        val rules = RuleMode.allowedFor(prefs.selectedWorld)
        val currentIndex = rules.indexOf(prefs.selectedRule)
        val nextIndex = (currentIndex + direction + rules.size) % rules.size
        prefs.selectedRule = rules[nextIndex]

        updateUI()
    }

    private fun updateTabColors(selectedIndex: Int) {
        for (i in 0 until binding.worldTabs.tabCount) {
            val tab = binding.worldTabs.getTabAt(i)
            val icon = tab?.icon
            if (icon != null) {
                val tint = if (i == selectedIndex) {
                    ContextCompat.getColor(this, R.color.primary) // Gold for selected
                } else {
                    ContextCompat.getColor(this, R.color.plaque_text_dim) // Muted for unselected
                }
                icon.setTint(tint)
            }
        }
    }

    private fun updateUI() {
        val world = prefs.selectedWorld
        val rule = prefs.selectedRule

        // Generate the highly informative text
        val worldName = when (world) {
            World.ROD -> "SIMPLE WORLD"
            World.MONKEY -> "MONKEY WORLD"
            World.CHEF -> "CHEF WORLD"
            World.MIXED -> "MIXED WORLD"
        }
        val infoText = "$worldName • ${RuleMode.shortLabel(rule)}"

        binding.tvRuleName.text = infoText

        // --- THE FIX: Only show arrows in ROD world ---
        val showArrows = false // rules are picked from the world info screen
        binding.btnRuleLeft.visibility = if (showArrows) View.VISIBLE else View.INVISIBLE
        binding.btnRuleRight.visibility = if (showArrows) View.VISIBLE else View.INVISIBLE
        // -----------------------------------------------

        // Update Stats Cards
        binding.tvTotalCatches.text = prefs.totalCatches(world, rule).toString()
    }

    private fun animateTitle() {
        binding.tvTitleCatching.alpha = 0f
        binding.tvTitleCatching.translationY = -50f

        binding.tvTitleRush.alpha = 0f
        binding.tvTitleRush.translationY = 50f

        binding.tvTitleCatching.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(600)
            .setInterpolator(android.view.animation.OvershootInterpolator(1.5f))
            .start()

        binding.tvTitleRush.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(200)
            .setDuration(600)
            .setInterpolator(android.view.animation.OvershootInterpolator(1.5f))
            .withEndAction {
                // Breathing effect for the whole title container
                val scaleAnimator = android.animation.ObjectAnimator.ofPropertyValuesHolder(
                    binding.titleContainer,
                    android.animation.PropertyValuesHolder.ofFloat("scaleX", 1f, 1.05f),
                    android.animation.PropertyValuesHolder.ofFloat("scaleY", 1f, 1.05f)
                )
                scaleAnimator.duration = 2000
                scaleAnimator.repeatCount = android.animation.ValueAnimator.INFINITE
                scaleAnimator.repeatMode = android.animation.ValueAnimator.REVERSE
                scaleAnimator.interpolator = android.view.animation.AccelerateDecelerateInterpolator()
                scaleAnimator.start()
            }
            .start()
    }

    private fun loadBannerAd() {
        val container = binding.adContainerMain // Make sure your binding ID matches
        val ad = com.google.android.gms.ads.AdView(this)
        ad.adUnitId = BuildConfig.ADMOB_BANNER_ID // Test ID

        val dm = resources.displayMetrics
        val widthDp = (dm.widthPixels / dm.density).toInt()
        ad.setAdSize(com.google.android.gms.ads.AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(this, widthDp))

        container.removeAllViews()
        container.addView(ad, android.widget.FrameLayout.LayoutParams(
            android.widget.FrameLayout.LayoutParams.MATCH_PARENT,
            android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
        ))

        val request = com.google.android.gms.ads.AdRequest.Builder().build()
        ad.loadAd(request)
    }

    // Call loadBannerAd() in onCreate()

    override fun onResume() {
        super.onResume()
        // Refresh UI in case settings changed or stats updated
        updateUI()
    }
}