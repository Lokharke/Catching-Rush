package com.catchingrush

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.catchingrush.databinding.ActivityGameBinding
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.OnUserEarnedRewardListener
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback

class GameActivity : AppCompatActivity(), GameView.Listener {

    private lateinit var binding: ActivityGameBinding
    private lateinit var prefs: PrefsManager
    private lateinit var world: World
    private lateinit var rule: RuleMode
    private var sessionCatches = 0

    private var rewardedAd: RewardedAd? = null
    private var adView: AdView? = null

    // Tracks if the user clicked the button while the ad was still loading
    private var wantsToContinue = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityGameBinding.inflate(layoutInflater)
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

        world = runCatching {
            World.valueOf(intent.getStringExtra(EXTRA_WORLD) ?: prefs.selectedWorld.name)
        }.getOrDefault(prefs.selectedWorld)

        val requestedRule = runCatching {
            RuleMode.valueOf(intent.getStringExtra(EXTRA_RULE) ?: prefs.ruleFor(world).name)
        }.getOrDefault(prefs.ruleFor(world))
        rule = RuleMode.effective(world, requestedRule)

        binding.gameView.listener = this
        binding.gameView.world = world
        binding.gameView.rule = rule
        binding.gameView.rodType = WorldObjects.representativeShape(world)

        val continueRun = intent.getBooleanExtra(EXTRA_CONTINUE, false) &&
                prefs.hasSavedRun &&
                prefs.savedWorld == world &&
                prefs.savedRule == rule

        if (continueRun) {
            binding.gameView.requestRestore(
                RunSnapshot(
                    level = prefs.savedLevel,
                    score = prefs.savedScore,
                    lives = prefs.savedLives,
                    collectsThisLevel = prefs.savedCollects,
                    totalCatchesThisRun = prefs.savedTotalCatches
                )
            )
        }

        binding.btnContinue.setOnClickListener {
            wantsToContinue = true
            showRewardedAdAndContinue()
        }

        binding.btnRestart.setOnClickListener {
            sessionCatches = 0
            wantsToContinue = false
            prefs.clearRun()
            binding.gameOverOverlay.visibility = View.GONE
            binding.gameView.pause()
            binding.gameView.restart()
            binding.gameView.resumeGame()
        }

        binding.btnGoHome.setOnClickListener {
            persistRun()
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }

        loadRewardedAd()
        loadBannerAd()
    }

    override fun onPause() {
        super.onPause()
        persistRun()
        binding.gameView.pause()
    }

    override fun onStop() {
        super.onStop()
        persistRun()
    }

    override fun onResume() {
        super.onResume()
        binding.gameView.rodType = WorldObjects.representativeShape(world)
        if (binding.gameOverOverlay.visibility != View.VISIBLE) {
            binding.gameView.resumeGame()
        }
    }

    override fun onDestroy() {
        adView?.destroy()
        adView = null
        super.onDestroy()
    }

    private fun persistRun() {
        val snap = binding.gameView.snapshot()
        if (snap.lives > 0) {
            prefs.saveRun(
                world, rule,
                snap.level, snap.score, snap.lives,
                snap.collectsThisLevel, snap.totalCatchesThisRun
            )
        } else {
            prefs.clearRun()
        }
    }

    override fun onScoreChanged(score: Int) {
        sessionCatches++
        runOnUiThread {
            binding.tvScore.text = score.toString()
            animateScorePop()
        }
        prefs.addCatches(world, rule, 1)
    }

    private fun animateScorePop() {
        binding.tvScore.animate().cancel()
        binding.tvScore.scaleX = 1.4f
        binding.tvScore.scaleY = 1.4f
        binding.tvScore.animate()
            .scaleX(1.0f)
            .scaleY(1.0f)
            .setDuration(250)
            .setInterpolator(android.view.animation.OvershootInterpolator())
            .start()
    }

    override fun onLivesChanged(lives: Int) {
        persistRun()
    }

    override fun onLevelChanged(level: Int, profile: LevelProfile) {
        prefs.reportLevelReached(world, rule, level)
        persistRun()
    }

    override fun onGameOver(finalScore: Int, finalLevel: Int) {
        runOnUiThread {
            prefs.reportLevelReached(world, rule, finalLevel)
            prefs.reportScore(world, rule, finalScore)

            Handler(Looper.getMainLooper()).postDelayed({
                if (!isFinishing && !isDestroyed) {
                    binding.tvGameOverStats.text = "$finalScore  •  Lv $finalLevel"
                    binding.gameOverOverlay.visibility = View.VISIBLE
                    binding.gameOverOverlay.alpha = 0f
                    binding.gameOverOverlay.animate().alpha(1f).setDuration(300).start()

                    // ALWAYS show the continue button.
                    // We can visually disable it if the ad isn't ready, but keep it visible.
                    binding.btnContinue.visibility = View.VISIBLE
                    updateContinueButtonState()

                    loadRewardedAd()
                }
            }, 1500) // Wait for death animation
        }
    }

    private fun updateContinueButtonState() {
        if (rewardedAd != null) {
            binding.btnContinue.isEnabled = true
            binding.btnContinue.alpha = 1.0f
            binding.btnContinue.text = "WATCH AD TO CONTINUE"
        } else {
            binding.btnContinue.isEnabled = false
            binding.btnContinue.alpha = 0.5f
            binding.btnContinue.text = "LOADING AD..."
        }
    }

    // ---------------- Ads ----------------

    private fun loadRewardedAd() {
        val request = AdRequest.Builder().build()
        RewardedAd.load(
            this,
            BuildConfig.ADMOB_REWARDED_ID, // Test ID
            request,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    rewardedAd = ad
                    runOnUiThread {
                        if (binding.gameOverOverlay.visibility == View.VISIBLE) {
                            updateContinueButtonState()

                            // If they clicked while it was loading, show it now!
                            if (wantsToContinue) {
                                showRewardedAdAndContinue()
                            }
                        }
                    }
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    rewardedAd = null
                    runOnUiThread {
                        if (binding.gameOverOverlay.visibility == View.VISIBLE) {
                            updateContinueButtonState()
                        }
                    }
                }
            }
        )
    }

    private fun showRewardedAdAndContinue() {
        val ad = rewardedAd
        if (ad == null) {
            Toast.makeText(this, "Ad is still loading. Please wait.", Toast.LENGTH_SHORT).show()
            return
        }

        wantsToContinue = false // Reset flag
        var pendingContinueSnapshot: RunSnapshot? = null

        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                rewardedAd = null
                loadRewardedAd()
                pendingContinueSnapshot?.let { snap ->
                    pendingContinueSnapshot = null
                    binding.gameView.clearContinueSnapshot()
                    binding.gameOverOverlay.visibility = View.GONE
                    binding.gameView.requestRestore(snap)
                    binding.gameView.startGameAfterRestore()
                }
            }
            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                rewardedAd = null
                loadRewardedAd()
                pendingContinueSnapshot = null
            }
        }

        ad.show(this, OnUserEarnedRewardListener {
            pendingContinueSnapshot = binding.gameView.getContinueSnapshot()
            rewardedAd = null
            loadRewardedAd()
        })
    }

    private fun loadBannerAd() {
        val container = binding.adContainerGame ?: return
        val ad = AdView(this)
        ad.adUnitId = BuildConfig.ADMOB_BANNER_ID // Test ID

        val dm = resources.displayMetrics
        val widthDp = (dm.widthPixels / dm.density).toInt()
        ad.setAdSize(AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(this, widthDp))

        container.removeAllViews()
        container.addView(
            ad,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val request = AdRequest.Builder().build()
        ad.loadAd(request)
        adView = ad
    }

    companion object {
        const val EXTRA_CONTINUE = "extra_continue"
        const val EXTRA_WORLD = "extra_world"
        const val EXTRA_RULE = "extra_rule"

        fun intentFor(
            from: Context,
            world: World,
            rule: RuleMode,
            continueRun: Boolean
        ): Intent =
            Intent(from, GameActivity::class.java)
                .putExtra(EXTRA_WORLD, world.name)
                .putExtra(EXTRA_RULE, rule.name)
                .putExtra(EXTRA_CONTINUE, continueRun)
    }
}