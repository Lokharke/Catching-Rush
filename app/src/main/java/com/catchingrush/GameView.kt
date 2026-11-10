package com.catchingrush

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PointF
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.core.content.ContextCompat
import com.catchingrush.renderers.RodRenderer
import com.upakar.popo.GameLoop
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

private data class Particle(
    var x: Float, var y: Float,
    var vx: Float, var vy: Float,
    val color: Int,
    var lifeSec: Float, val maxLifeSec: Float,
    val radius: Float
)

private data class TapHalo(
    var x: Float, var y: Float,
    val color: Int,
    var lifeSec: Float, val maxLifeSec: Float,
    val maxRadius: Float
)

private data class FloatingText(
    val text: String,
    var x: Float,
    var y: Float,
    var lifeSec: Float,
    val color: Int
)

class GameView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : SurfaceView(context, attrs), SurfaceHolder.Callback {

    interface Listener {
        fun onScoreChanged(score: Int)
        fun onLivesChanged(lives: Int)
        fun onLevelChanged(level: Int, profile: LevelProfile)
        fun onGameOver(finalScore: Int, finalLevel: Int)
    }

    var listener: Listener? = null
    private var gameLoop: GameLoop? = null

    var world: World = World.ROD
        set(value) {
            if (field == value) return
            field = value
            if (screenW > 0f) {
                profile = LevelManager.profileFor(totalCatchesThisRun, level, world, rule)
                rebuildRack()
            }
        }

    var rule: RuleMode = RuleMode.SIMPLE
        set(value) {
            if (field == value) return
            field = value
            if (screenW > 0f) {
                profile = LevelManager.profileFor(totalCatchesThisRun, level, world, rule)
                rebuildRack()
            }
        }

    var rodType: RodShape = RodShape.ROD
        set(value) {
            if (field == value) return
            field = value
            if (screenW > 0f) rebuildRack()
        }

    private val MAX_LIVES = 1
    private var level = 1
    private var totalCatchesThisRun = 0
    private var profile: LevelProfile = LevelManager.profileFor(0, 1, World.ROD, RuleMode.SIMPLE)
    private var score = 0
    private var lives = MAX_LIVES
    private var collectsThisLevel = 0
    private var running = true
    private var elapsedSec = 0f
    private val soundManager = SoundManager()
    private val ruleEngine = RuleEngine()
    private val rodRenderer: RodRenderer by lazy { RodRenderer(context) }
    private val boyRenderer: BoyRenderer by lazy { BoyRenderer(context) }
    private val monkeyRenderer: MonkeyRenderer by lazy { MonkeyRenderer(context) }
    private val chefRenderer: ChefRenderer by lazy { ChefRenderer(context) }

    private val rods = mutableListOf<Rod>()
    private var nextRodId = 0L
    private val particles = mutableListOf<Particle>()
    private val tapHalos = mutableListOf<TapHalo>()
    private val floatingTexts = mutableListOf<FloatingText>()

    // States for dodging animation
    private val dodgingRods = mutableMapOf<Rod, Float>()

    private var missFlashAlpha = 0f
    private var screenShakeSec = 0f
    private var spawnAccumulatorMs = 0L
    private var nextSpawnDelayMs = 0L

    private var pendingRestore: RunSnapshot? = null
    private val pendingTaps = ConcurrentLinkedQueue<PointF>()
    private val updateLock = Any()

    private var screenW = 0f
    private var screenH = 0f
    private var barY = 0f
    private var floorTopY = 0f
    private var rodWidth = 0f

    private val rodBaseLength get() = screenW * 0.28f
    private val rodMaxLength get() = screenH * 0.22f
    private fun rodLengthFor(scale: Float): Float = (rodBaseLength * scale).coerceAtMost(rodMaxLength)

    private val pegRadius get() = screenW * 0.014f
    private val hangStemPx get() = screenW * when (world) {
        World.MONKEY -> 0.01f
        else -> 0.03f
    }

    private var charX = 0f
    private var charHeightPx = 0f
    private val charHeightFraction = 0.10f

    private enum class CharState { IDLE, CASTING, CELEBRATING, SAD, DUCKING, GAME_OVER }
    private var charState = CharState.IDLE
    private var charStateSec = 0f
    private var gameOverSec = 0f
    private var duckSec = 0f
    private var hasBounced = false

    private val castOutSec = 0.18f
    private val celebrateSec = 0.45f
    private val sadSec = 0.9f
    private val duckDurationSec = 0.55f
    private val fallSec = 1.2f

    private var castHandSide = 0
    private var castTargetRod: Rod? = null
    private var castRodX = 0f
    private var castRodY = 0f
    private var catchResolved = false
    private var lastFallX = 0f

    private var leftArmAngleDeg = 0f
    private var rightArmAngleDeg = 0f
    private var targetLeftArmAngleDeg = 0f
    private var targetRightArmAngleDeg = 0f
    private var headTiltDeg = 0f
    private var crouchPx = 0f
    private var characterExpression: BoyRenderer.Expression = BoyRenderer.Expression.NEUTRAL

    private var graceSec = 0f
    private val restoreGraceSec = 1.5f
    private var lastCatchTime = 0f
    private var comboCount = 0
    private var bubbleText = ""
    private var bubbleTimerSec = 0f
    private var bannerTimerSec = 0f
    private var continueSnapshot: RunSnapshot? = null
    private val pegBounceTimers = mutableMapOf<Int, Float>()

    private val dustParticles = mutableListOf<DustParticle>()

    private val fishingLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F5E9D5")
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val haloFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val haloRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val rackPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pegPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val floorLipPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val floorFacePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val floorSeamPaint = Paint().apply { color = Color.parseColor("#3A2716"); alpha = 180 }
    private val floorPlankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1B1108")
        alpha = 130
        strokeWidth = 1.5f
    }
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val missFlashPaint = Paint().apply { color = Color.parseColor("#FF4500") }
    private val bannerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
        color = Color.WHITE
        typeface = android.graphics.Typeface.DEFAULT_BOLD
    }
    private val bubbleBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    private val glassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#40FFFFFF")
        style = Paint.Style.FILL
    }

    private data class DustParticle(
        var x: Float, var y: Float,
        val speedY: Float,
        val radius: Float,
        val alpha: Int
    )

    init {
        holder.addCallback(this)
        holder.setFormat(PixelFormat.TRANSPARENT)
    }

    fun snapshot(): RunSnapshot = RunSnapshot(level, score, lives, collectsThisLevel, totalCatchesThisRun)
    fun getContinueSnapshot(): RunSnapshot? = continueSnapshot

    fun requestRestore(snapshot: RunSnapshot) {
        if (screenW > 0f) {
            restoreRun(snapshot)
            running = true  // start grace countdown immediately
        } else {
            pendingRestore = snapshot
        }
    }

    fun clearContinueSnapshot() { continueSnapshot = null }

    private fun restoreRun(snapshot: RunSnapshot) {
        level = snapshot.level
        totalCatchesThisRun = snapshot.totalCatchesThisRun
        profile = LevelManager.profileFor(totalCatchesThisRun, level, world, rule)
        score = snapshot.score
        lives = snapshot.lives
        collectsThisLevel = snapshot.collectsThisLevel

        // 1. Start paused
        running = false
        elapsedSec = 0f

        // 2. Wipe ALL transient state
        particles.clear()
        tapHalos.clear()
        floatingTexts.clear()
        dodgingRods.clear()          // ← was missing the clear in some paths
        pegBounceTimers.clear()      // ← clear bounce timers too
        pendingTaps.clear()
        missFlashAlpha = 0f
        screenShakeSec = 0f
        lastCatchTime = 0f

        // 3. Reset character state
        charState = CharState.IDLE
        charStateSec = 0f
        gameOverSec = 0f
        duckSec = 0f
        castTargetRod = null
        castHandSide = 0
        castRodX = 0f
        castRodY = 0f
        catchResolved = false
        characterExpression = BoyRenderer.Expression.NEUTRAL
        leftArmAngleDeg = 0f
        rightArmAngleDeg = 0f
        headTiltDeg = 0f
        crouchPx = 0f
        hasBounced = false

        // 4. Reset game-flow state
        comboCount = 0
        bubbleText = ""
        bubbleTimerSec = 0f
        bannerTimerSec = 3f
        spawnAccumulatorMs = 0L
        nextSpawnDelayMs = LevelManager.randomSpawnDelayMs(profile)

        // 5. GRACE
        graceSec = restoreGraceSec

        // 6. Rebuild rack fresh — no falling rods survive
        if (screenW > 0f) {
            rebuildRack()
            resetRodsOnly()
        }

        // 7. notify listener of score/lives
        listener?.onScoreChanged(score)
        listener?.onLivesChanged(lives)
        listener?.onLevelChanged(level, profile)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        screenW = width.toFloat()
        screenH = height.toFloat()
        recomputeLayout()
        buildStaticShaders()
        profile = LevelManager.profileFor(totalCatchesThisRun, level, world, rule)
        rebuildRack()

        // Initialize background dust
        if (dustParticles.isEmpty()) {
            repeat(40) {
                dustParticles.add(
                    DustParticle(
                        x = Random.nextFloat() * screenW,
                        y = Random.nextFloat() * screenH,
                        speedY = -(screenH * 0.02f + Random.nextFloat() * screenH * 0.05f),
                        radius = screenW * (0.002f + Random.nextFloat() * 0.004f),
                        alpha = (20 + Random.nextInt(30))
                    )
                )
            }
        }

        pendingRestore?.let { snap ->
            pendingRestore = null
            restoreRun(snap)
            running = true
        } ?: run {
            // Fresh start — show GET READY too
            graceSec = restoreGraceSec
        }
        gameLoop = GameLoop(holder, ::update, ::draw).also { it.start() }
        listener?.onLevelChanged(level, profile)
        listener?.onScoreChanged(score)
        listener?.onLivesChanged(lives)
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, w: Int, h: Int) {
        screenW = w.toFloat()
        screenH = h.toFloat()
        recomputeLayout()
        buildStaticShaders()
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        gameLoop?.stop()
        gameLoop = null
        soundManager.release()
    }

    private fun recomputeLayout() {
        barY = screenH * 0.14f
        floorTopY = screenH * 0.86f
        charX = screenW * 0.5f
        charHeightPx = screenH * charHeightFraction
    }

    fun pause() { gameLoop?.stop() }

    fun resumeGame() {
        val existing = gameLoop
        if (existing == null || !existing.isRunning) {
            gameLoop?.stop()
            gameLoop = GameLoop(holder, ::update, ::draw).also { it.start() }
        }
    }
    fun startGameAfterRestore() {
        running = true
        // Make sure the loop is alive — onResume may have missed it
        val existing = gameLoop
        if (existing == null || !existing.isRunning) {
            gameLoop?.stop()
            gameLoop = GameLoop(holder, ::update, ::draw).also { it.start() }
        }
    }
    fun restart() {
        level = 1
        totalCatchesThisRun = 0
        profile = LevelManager.profileFor(totalCatchesThisRun, level, world, rule)
        score = 0
        lives = MAX_LIVES
        collectsThisLevel = 0
        running = true
        elapsedSec = 0f
        particles.clear()
        tapHalos.clear()
        floatingTexts.clear()
        dodgingRods.clear()
        pendingTaps.clear()
        missFlashAlpha = 0f
        screenShakeSec = 0f
        pendingRestore = null
        charState = CharState.IDLE
        charStateSec = 0f
        gameOverSec = 0f
        duckSec = 0f
        castTargetRod = null
        castHandSide = 0
        catchResolved = false
        characterExpression = BoyRenderer.Expression.NEUTRAL
        leftArmAngleDeg = 0f
        rightArmAngleDeg = 0f
        headTiltDeg = 0f
        crouchPx = 0f
        graceSec = restoreGraceSec
        comboCount = 0
        bubbleText = ""
        bubbleTimerSec = 0f
        bannerTimerSec = 3f
        continueSnapshot = null
        hasBounced = false

        rebuildRack()
        listener?.onLevelChanged(level, profile)
        listener?.onScoreChanged(score)
        listener?.onLivesChanged(lives)
    }

    private fun resetRodsOnly() {
        if (screenW <= 0f) return
        val positions = RackLayout.pegPositions(profile.formation, profile.rackSize, screenW, barY)
        for ((i, rod) in rods.withIndex()) {
            if (i >= positions.size) break
            val p = positions[i]
            rods[i] = rod.copy(
                state = RodState.HANGING,
                pegX = p.x,
                pegY = p.y,
                y = p.y,
                dropX = p.x,
                fallSpeedPxPerSec = 0f,
                respawnTimerSec = 0f
            )
        }
        spawnAccumulatorMs = 0
        nextSpawnDelayMs = LevelManager.randomSpawnDelayMs(profile)
    }

    /** Picture world playing SEQUENCE: objects are matched by shape. */
    private val isShapeSequence: Boolean
        get() = world != World.ROD && profile.targetMode == TargetMode.SEQUENCE

    private fun rodShapeForCurrentMode(): RodShape {
        if (isShapeSequence) {
            val pool = LevelManager.shapesForLevel(world, level)
            // Lean toward the object currently asked for so the player isn't
            // left waiting through long runs of objects they must let fall.
            val required = ruleEngine.requiredShape()
            if (required != null && Random.nextFloat() < 0.30f) return required
            return pool.random()
        }
        return when (world) {
            World.ROD -> rodType
            World.MONKEY -> WorldObjects.shapesFor(World.MONKEY).random()
            World.CHEF -> WorldObjects.shapesFor(World.CHEF).random()
            World.MIXED -> WorldObjects.shapesFor(World.MIXED).random()
        }
    }

    private fun lengthForSpawn(): Float =
        if (profile.fixedRodLength) rodLengthFor(0.75f) else rodLengthFor(LevelManager.randomLengthScale())

    private fun rebuildRack() {
        if (screenW <= 0f) return
        rods.clear()
        spawnAccumulatorMs = 0
        nextSpawnDelayMs = LevelManager.randomSpawnDelayMs(profile)

        val colors = LevelManager.colorsForLevel(level)
        ruleEngine.onSequenceRolled = { _ ->
            spawnAccumulatorMs = 0
            nextSpawnDelayMs = LevelManager.randomSpawnDelayMs(profile)
        }
        ruleEngine.configure(profile, colors, LevelManager.shapesForLevel(world, level))

        val positions: List<PointF> = RackLayout.pegPositions(profile.formation, profile.rackSize, screenW, barY)
        rodWidth = safeRodWidthFor(positions)

        positions.forEachIndexed { i, p ->
            rods.add(
                Rod(
                    id = nextRodId++,
                    slotIndex = i,
                    color = colors[Random.nextInt(colors.size)],
                    type = rodShapeForCurrentMode(),
                    pegX = p.x,
                    pegY = p.y,
                    length = lengthForSpawn(),
                    state = RodState.HANGING,
                    y = p.y,
                    dropX = p.x
                )
            )
        }
    }

    private fun safeRodWidthFor(positions: List<PointF>): Float {
        val base = if (world == World.ROD) screenW * 0.11f else screenW * 0.15f
        if (positions.size < 2) return base
        var minDist = Float.MAX_VALUE
        for (i in positions.indices) {
            for (j in (i + 1) until positions.size) {
                val dx = positions[i].x - positions[j].x
                val dy = positions[i].y - positions[j].y
                val d = sqrt(dx * dx + dy * dy)
                if (d < minDist) minDist = d
            }
        }
        val safe = minDist * 0.8f
        return base.coerceAtMost(safe).coerceAtLeast(screenW * 0.05f)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_DOWN) return true
        pendingTaps.offer(PointF(event.x, event.y))
        return true
    }

    private fun processPendingTaps() {
        while (true) {
            val tap = pendingTaps.poll() ?: break
            handleTap(tap.x, tap.y)
        }
    }

    private fun tapPaddingXPx() = screenW * 0.075f * profile.tapPaddingScale
    private fun tapPaddingYPx() = screenW * (0.05f + (level - 1) * 0.003f).coerceAtMost(0.11f) * profile.tapPaddingScale

    private fun handleTap(tx: Float, ty: Float) {
        if (charState == CharState.GAME_OVER) return

        val padX = tapPaddingXPx()
        val padY = tapPaddingYPx()

        val candidates = rods
            .filter { it.state == RodState.FALLING }
            .filter { rod ->
                tx >= (rod.dropX - rodWidth / 2f - padX) &&
                        tx <= (rod.dropX + rodWidth / 2f + padX) &&
                        ty >= (rod.topY() - padY) &&
                        ty <= (rod.bottomY() + padY)
            }

        val hit = candidates
            .sortedWith(compareByDescending<Rod> { ruleEngine.judge(it) == TapResult.COLLECT }.thenByDescending { it.y })
            .firstOrNull()
            ?: return

        when (ruleEngine.judge(hit)) {
            TapResult.COLLECT -> beginCast(hit)
            TapResult.PENALTY -> penalizeWrongTap(hit)
        }
    }

    private fun beginCast(rod: Rod) {
        castHandSide = if (rod.dropX < charX) -1 else +1
        castTargetRod = rod
        charState = CharState.CASTING
        charStateSec = 0f
        catchResolved = false
        castRodX = rod.dropX
        castRodY = rod.y
        soundManager.playCatch()
    }

    private fun penalizeWrongTap(rod: Rod) {
        rod.state = RodState.COLLECTED
        rod.respawnTimerSec = LevelManager.respawnDelaySec()
        soundManager.playWrong()
        spawnBurst(rod, rodRenderer.colorFor(rod.color))
        screenShakeSec = 0.22f
        charReactSad()
        showBubble("Wrong!")
        loseLife(rod)
    }

    private fun dodgeSuccess(rod: Rod) {
        rod.state = RodState.MISSED
        rod.respawnTimerSec = LevelManager.respawnDelaySec()
        dodgingRods[rod] = 0f
        soundManager.playDodge()

        // Small dust puff at the base
        val cx = rod.dropX
        val cy = floorTopY
        repeat(5) {
            val angle = (Random.nextFloat() * Math.PI - Math.PI)
            val speed = screenW * (0.05f + Random.nextFloat() * 0.1f)
            particles.add(
                Particle(
                    x = cx, y = cy,
                    vx = (cos(angle) * speed).toFloat(),
                    vy = (sin(angle) * speed).toFloat() - (screenW * 0.02f),
                    color = Color.parseColor("#888888"), // Grey dust
                    lifeSec = 0.4f + Random.nextFloat() * 0.2f,
                    maxLifeSec = 0.6f,
                    radius = screenW * (0.008f + Random.nextFloat() * 0.008f)
                )
            )
        }
    }

    private fun characterHandPosition(side: Int, armAngleDeg: Float): Pair<Float, Float> {
        return when (world) {
            World.ROD, World.MIXED -> boyRenderer.handPosition(centerX = charX, groundY = floorTopY, heightPx = charHeightPx, side = side, armAngleDeg = armAngleDeg)
            World.MONKEY -> monkeyRenderer.handPosition(centerX = charX, groundY = floorTopY, heightPx = charHeightPx, side = side, armAngleDeg = armAngleDeg)
            World.CHEF -> chefRenderer.handPosition(centerX = charX, groundY = floorTopY, heightPx = charHeightPx, side = side, armAngleDeg = armAngleDeg)
        }
    }

    private fun drawCharacter(canvas: Canvas, fallRotDeg: Float, fallDropPx: Float) {
        val drawGroundY = floorTopY + crouchPx
        val lookUp = charState == CharState.IDLE

        var headgearColor: Int? = null
        var pulseScale = 1.0f

        if (ruleEngine.mode == TargetMode.SWAPPING) {
            val targets = ruleEngine.targetColors
            if (targets.isNotEmpty()) {
                headgearColor = rodRenderer.colorFor(targets.first())

                val progress = ruleEngine.swapProgress()
                if (progress > 0.7f) {
                    val speed = 10f + (progress - 0.7f) * 30f
                    pulseScale = 1.0f + abs(sin(elapsedSec * speed)) * 0.3f
                } else {
                    pulseScale = 1.0f + abs(sin(elapsedSec * 3f)) * 0.05f
                }
            }
        }

        when (world) {
            World.ROD, World.MIXED -> boyRenderer.draw(
                canvas = canvas, centerX = charX, groundY = drawGroundY, heightPx = charHeightPx,
                leftArmAngleDeg = leftArmAngleDeg, rightArmAngleDeg = rightArmAngleDeg,
                expression = characterExpression, headTiltDeg = headTiltDeg, lookUp = lookUp,
                fallRotationDeg = fallRotDeg, fallDropPx = fallDropPx,
                headgearColor = headgearColor,
                headgearPulse = pulseScale
            )
            World.MONKEY -> monkeyRenderer.draw(
                canvas = canvas, centerX = charX, groundY = drawGroundY, heightPx = charHeightPx,
                leftArmAngleDeg = leftArmAngleDeg, rightArmAngleDeg = rightArmAngleDeg,
                expression = boyExprToMonkeyExpr(characterExpression), headTiltDeg = headTiltDeg, lookUp = lookUp,
                fallRotationDeg = fallRotDeg, fallDropPx = fallDropPx,
                headgearColor = headgearColor,
                headgearPulse = pulseScale
            )
            World.CHEF -> chefRenderer.draw(
                canvas = canvas, centerX = charX, groundY = drawGroundY, heightPx = charHeightPx,
                leftArmAngleDeg = leftArmAngleDeg, rightArmAngleDeg = rightArmAngleDeg,
                expression = boyExprToChefExpr(characterExpression), headTiltDeg = headTiltDeg, lookUp = lookUp,
                fallRotationDeg = fallRotDeg, fallDropPx = fallDropPx,
                headgearColor = headgearColor,
                headgearPulse = pulseScale
            )
        }
    }

    private fun boyExprToMonkeyExpr(e: BoyRenderer.Expression): MonkeyRenderer.Expression =
        when (e) {
            BoyRenderer.Expression.NEUTRAL -> MonkeyRenderer.Expression.NEUTRAL
            BoyRenderer.Expression.HAPPY   -> MonkeyRenderer.Expression.HAPPY
            BoyRenderer.Expression.EXCITED -> MonkeyRenderer.Expression.EXCITED
            BoyRenderer.Expression.SAD     -> MonkeyRenderer.Expression.SAD
        }

    private fun boyExprToChefExpr(e: BoyRenderer.Expression): ChefRenderer.Expression =
        when (e) {
            BoyRenderer.Expression.NEUTRAL -> ChefRenderer.Expression.NEUTRAL
            BoyRenderer.Expression.HAPPY   -> ChefRenderer.Expression.HAPPY
            BoyRenderer.Expression.EXCITED -> ChefRenderer.Expression.EXCITED
            BoyRenderer.Expression.SAD     -> ChefRenderer.Expression.SAD
        }

    private fun updateCharacter(deltaSec: Float) {
        charStateSec += deltaSec
        duckSec += deltaSec

        when (charState) {
            CharState.IDLE -> {
                characterExpression = BoyRenderer.Expression.NEUTRAL
                leftArmAngleDeg = lerpTo(leftArmAngleDeg, 0f, deltaSec * 8f)
                rightArmAngleDeg = lerpTo(rightArmAngleDeg, 0f, deltaSec * 8f)
                headTiltDeg = lerpTo(headTiltDeg, 0f, deltaSec * 6f)
                crouchPx = lerpTo(crouchPx, 0f, deltaSec * 8f)
            }
            CharState.CASTING -> {
                val side = castHandSide
                val handPos = characterHandPosition(side, 0f)
                val dx = castRodX - handPos.first
                val dy = castRodY - handPos.second
                val targetAngle = -Math.toDegrees(Math.atan2(dx.toDouble(), -dy.toDouble())).toFloat()

                if (side < 0) targetLeftArmAngleDeg = targetAngle else targetRightArmAngleDeg = targetAngle

                val p = (charStateSec / castOutSec).coerceIn(0f, 1f)
                val ease = easeOutQuad(p)

                if (side < 0) leftArmAngleDeg = lerpTo(leftArmAngleDeg, targetLeftArmAngleDeg * ease, deltaSec * 14f)
                else rightArmAngleDeg = lerpTo(rightArmAngleDeg, targetRightArmAngleDeg * ease, deltaSec * 14f)

                headTiltDeg = lerpTo(headTiltDeg, if (castHandSide < 0) -8f else 8f, deltaSec * 12f)
                characterExpression = BoyRenderer.Expression.NEUTRAL

                if (charStateSec >= castOutSec) {
                    if (!catchResolved) { resolveCatch(); catchResolved = true }
                    castHandSide = 0
                    charState = CharState.CELEBRATING
                    charStateSec = 0f
                    characterExpression = BoyRenderer.Expression.HAPPY
                }
            }
            CharState.CELEBRATING -> {
                characterExpression = BoyRenderer.Expression.EXCITED
                leftArmAngleDeg = lerpTo(leftArmAngleDeg, 0f, deltaSec * 6f)
                rightArmAngleDeg = lerpTo(rightArmAngleDeg, 0f, deltaSec * 6f)
                headTiltDeg = lerpTo(headTiltDeg, 0f, deltaSec * 6f)

                if (charStateSec >= celebrateSec) {
                    castTargetRod = null
                    charState = CharState.IDLE
                    charStateSec = 0f
                }
            }
            CharState.DUCKING -> {
                characterExpression = BoyRenderer.Expression.NEUTRAL
                val p = (charStateSec / duckDurationSec).coerceIn(0f, 1f)
                val crouchAmount = when {
                    p < 0.35f -> p / 0.35f
                    p < 0.65f -> 1f
                    else -> 1f - (p - 0.65f) / 0.35f
                }.coerceIn(0f, 1f)

                crouchPx = charHeightPx * 0.22f * crouchAmount
                headTiltDeg = lerpTo(headTiltDeg, 20f * crouchAmount, deltaSec * 12f)
                leftArmAngleDeg = lerpTo(leftArmAngleDeg, -30f - 60f * crouchAmount, deltaSec * 14f)
                rightArmAngleDeg = lerpTo(rightArmAngleDeg, 30f + 60f * crouchAmount, deltaSec * 14f)

                if (charStateSec >= duckDurationSec) {
                    charState = CharState.IDLE
                    charStateSec = 0f
                }
            }
            CharState.SAD -> {
                characterExpression = BoyRenderer.Expression.SAD
                leftArmAngleDeg = lerpTo(leftArmAngleDeg, 0f, deltaSec * 6f)
                rightArmAngleDeg = lerpTo(rightArmAngleDeg, 0f, deltaSec * 6f)
                headTiltDeg = lerpTo(headTiltDeg, 0f, deltaSec * 6f)
                if (charStateSec >= sadSec) {
                    charState = CharState.IDLE
                    charStateSec = 0f
                }
            }
            CharState.GAME_OVER -> {
                gameOverSec += deltaSec
                characterExpression = BoyRenderer.Expression.SAD
                leftArmAngleDeg = lerpTo(leftArmAngleDeg, 0f, deltaSec * 4f)
                rightArmAngleDeg = lerpTo(rightArmAngleDeg, 0f, deltaSec * 4f)
                headTiltDeg = lerpTo(headTiltDeg, 12f, deltaSec * 6f)
            }
        }
    }

    private fun lerpTo(current: Float, target: Float, t: Float): Float {
        val k = t.coerceIn(0f, 1f)
        return current + (target - current) * k
    }

    private fun resolveCatch() {
        castTargetRod?.let { rod ->
            rod.state = RodState.COLLECTED
            rod.respawnTimerSec = celebrateSec + LevelManager.respawnDelaySec()

            // Update combo tracking (just for the visual text)
            if (elapsedSec - lastCatchTime < 1.8f) comboCount++ else comboCount = 1
            lastCatchTime = elapsedSec

            // --- THE FIX: Strictly add 1 point ---
            score += 1
            // --------------------------------------

            collectsThisLevel++
            totalCatchesThisRun++

            spawnBurst(rod, rodRenderer.colorFor(rod.color))
            listener?.onScoreChanged(score)

            // Show combo text if they are fast, but points are always +1
            showBubble(if (comboCount > 2) "COMBO x$comboCount!" else "Nice!")

            val baseColor = rodRenderer.colorFor(rod.color)
            floatingTexts.add(FloatingText("+1", rod.dropX, rod.y, 0.8f, baseColor))

            ruleEngine.advanceSequence()
            bannerTimerSec = 2f

            if (collectsThisLevel >= LevelManager.COLLECTS_TO_ADVANCE) {
                advanceLevel()
            }
        }
    }

    private fun charReactDuck() {
        if (charState == CharState.IDLE) {
            charState = CharState.DUCKING
            charStateSec = 0f
        }
    }

    private fun charReactSad() {
        if (charState == CharState.IDLE) {
            charState = CharState.SAD
            charStateSec = 0f
        }
    }

    private fun showBubble(text: String) {
        bubbleText = text
        bubbleTimerSec = 1.2f
    }

    private fun update(deltaSec: Float) {
        val dt = deltaSec.coerceIn(0f, 0.05f)
        synchronized(updateLock) {
            if (!running) {
                if (charState == CharState.GAME_OVER) {
                    updateCharacter(dt)
                    updateCosmeticsOnly(dt)
                }
                return
            }

            processPendingTaps()

            if (rods.isEmpty()) return
            elapsedSec += dt
            ruleEngine.update(dt)
            updateCharacter(dt)

            if (graceSec > 0f) {
                graceSec = (graceSec - dt).coerceAtLeast(0f)
                if (graceSec == 0f) {
                    // Give a small cushion after GET READY vanishes
                    nextSpawnDelayMs = 600L
                    spawnAccumulatorMs = 0L
                }
                updateCosmeticsOnly(dt)
                return
            }

            spawnAccumulatorMs += (dt * 1000).toLong()
            val fallingCount = rods.count { it.state == RodState.FALLING }
            if (spawnAccumulatorMs >= nextSpawnDelayMs && fallingCount < profile.maxConcurrent) {
                spawnAccumulatorMs = 0
                nextSpawnDelayMs = LevelManager.randomSpawnDelayMs(profile)
                triggerRandomFall()
            }

            val snapshot = rods.toList()
            for (rod in snapshot) {
                when (rod.state) {
                    RodState.FALLING -> {
                        if (rod === castTargetRod) continue

                        rod.y += rod.fallSpeedPxPerSec * dt
                        val overChar = abs(rod.dropX - charX) < charHeightPx * 0.30f

                        if (rod.bottomY() >= floorTopY) {
                            if (ruleEngine.judge(rod) == TapResult.COLLECT) {
                                // MISSED a required rod -> GAME OVER
                                rod.state = RodState.MISSED
                                rod.respawnTimerSec = LevelManager.respawnDelaySec()
                                loseLife(rod)
                            } else {
                                // DODGED a bad rod
                                dodgeSuccess(rod)
                            }
                        }
                    }
                    RodState.COLLECTED, RodState.MISSED -> {
                        rod.respawnTimerSec -= dt
                        if (rod.respawnTimerSec <= 0f) respawnAtSlot(rod)
                    }
                    RodState.HANGING -> Unit
                }
            }

            // Update dodging animations
            val dodgeIterator = dodgingRods.entries.iterator()
            while (dodgeIterator.hasNext()) {
                val entry = dodgeIterator.next()
                entry.setValue(entry.value + dt)
                if (entry.value >= 0.3f) {
                    dodgeIterator.remove()
                }
            }

            if (bubbleTimerSec > 0f) bubbleTimerSec -= dt
            if (bannerTimerSec > 0f) bannerTimerSec -= dt

            var i = floatingTexts.size - 1
            while (i >= 0) {
                val ft = floatingTexts[i]
                ft.lifeSec -= dt
                ft.y -= dt * 50f
                if (ft.lifeSec <= 0f) floatingTexts.removeAt(i)
                i--
            }

            updateCosmeticsOnly(dt)
        }
    }

    private fun updateCosmeticsOnly(deltaSec: Float) {
        var i = particles.size - 1
        while (i >= 0) {
            if (i >= particles.size) { i--; continue }
            val p = particles[i]
            p.x += p.vx * deltaSec
            p.y += p.vy * deltaSec
            p.vy += 260f * deltaSec
            p.lifeSec -= deltaSec
            if (p.lifeSec <= 0f) particles.removeAt(i)
            i--
        }

        i = tapHalos.size - 1
        while (i >= 0) {
            if (i >= tapHalos.size) { i--; continue }
            val h = tapHalos[i]
            h.lifeSec -= deltaSec
            if (h.lifeSec <= 0f) tapHalos.removeAt(i)
            i--
        }

        if (missFlashAlpha > 0f) missFlashAlpha = (missFlashAlpha - 200f * deltaSec).coerceAtLeast(0f)
        if (screenShakeSec > 0f) screenShakeSec = (screenShakeSec - deltaSec).coerceAtLeast(0f)

        // Update Peg Bounces
        val iterator = pegBounceTimers.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            entry.setValue(entry.value - deltaSec)
            if (entry.value <= 0f) iterator.remove()
        }

        // Update Dust
        for (dust in dustParticles) {
            dust.y += dust.speedY * deltaSec
            if (dust.y < -dust.radius) {
                dust.y = screenH + dust.radius
                dust.x = Random.nextFloat() * screenW
            }
        }
    }

    private fun spawnBurst(rod: Rod, color: Int) {
        val cx = rod.dropX
        val cy = (rod.topY() + rod.bottomY()) / 2f
        repeat(16) {
            val angle = Random.nextFloat() * (Math.PI * 2).toFloat()
            val speed = screenW * (0.25f + Random.nextFloat() * 0.35f)
            particles.add(
                Particle(
                    x = cx, y = cy, vx = cos(angle) * speed, vy = sin(angle) * speed,
                    color = color, lifeSec = 0.45f, maxLifeSec = 0.45f,
                    radius = screenW * (0.012f + Random.nextFloat() * 0.01f)
                )
            )
        }
    }

    private fun respawnAtSlot(rod: Rod) {
        val colors = LevelManager.colorsForLevel(level)
        val idx = rods.indexOf(rod)
        if (idx == -1) return
        rods[idx] = rod.copy(
            id = nextRodId++,
            color = colors[Random.nextInt(colors.size)],
            type = rodShapeForCurrentMode(),
            length = lengthForSpawn(),
            state = RodState.HANGING,
            y = rod.pegY,
            dropX = rod.pegX,
            fallSpeedPxPerSec = 0f,
            respawnTimerSec = 0f
        )
    }

    private fun triggerRandomFall() {
        val idle = rods.filter { it.state == RodState.HANGING }
        if (idle.isEmpty()) return
        val chosen = idle[Random.nextInt(idle.size)]
        val idx = rods.indexOf(chosen)
        if (idx == -1) return
        val drop = renderTop(chosen)
        soundManager.playFall()

        pegBounceTimers[chosen.slotIndex] = 0.3f

        rods[idx] = chosen.copy(
            state = RodState.FALLING,
            dropX = drop.x,
            y = drop.y,
            fallSpeedPxPerSec = LevelManager.fallSpeedPx(profile, screenH)
        )
    }

    private fun advanceLevel() {
        level++
        collectsThisLevel = 0
        profile = LevelManager.profileFor(totalCatchesThisRun, level, world, rule)
        ruleEngine.updateShapePool(LevelManager.shapesForLevel(world, level))
        relayoutRack()
        bannerTimerSec = 3f
        listener?.onLevelChanged(level, profile)
    }

    private fun relayoutRack() {
        if (screenW <= 0f) return
        val positions: List<PointF> = RackLayout.pegPositions(profile.formation, profile.rackSize, screenW, barY)
        rodWidth = safeRodWidthFor(positions)

        for ((i, rod) in rods.withIndex()) {
            if (i >= positions.size) break
            val p = positions[i]
            rods[i] = if (rod.state == RodState.HANGING) {
                rod.copy(pegX = p.x, pegY = p.y, y = p.y, dropX = p.x)
            } else {
                rod.copy(pegX = p.x, pegY = p.y)
            }
        }
    }

    private fun loseLife(fatalRod: Rod? = null) {
        if (graceSec > 0f) return
        if (charState == CharState.GAME_OVER) return
        if (fatalRod != null) {
            lastFallX = fatalRod.dropX
        }

        lives--
        continueSnapshot = RunSnapshot(level, score, 1, collectsThisLevel, totalCatchesThisRun)
        missFlashAlpha = 180f

        soundManager.playMiss()
        listener?.onLivesChanged(lives)

        running = false
        charState = CharState.GAME_OVER
        charStateSec = 0f
        gameOverSec = 0f
        hasBounced = false
        showBubble("Oh no...")
        soundManager.playGameOver()
        listener?.onGameOver(score, level)
    }

    private fun animatedPeg(rod: Rod): PointF {
        val off = RackMotionMath.offset(profile.motion, rod.slotIndex, elapsedSec, screenW)
        return PointF(rod.pegX + off.x, rod.pegY + off.y)
    }

    private fun renderTop(rod: Rod): PointF = when (rod.state) {
        RodState.HANGING -> {
            val peg = animatedPeg(rod)
            PointF(peg.x, peg.y + hangStemPx)
        }
        else -> PointF(rod.dropX, rod.y)
    }

    private fun buildStaticShaders() {
        if (screenW <= 0f || screenH <= 0f) return
        floorLipPaint.shader = LinearGradient(0f, floorTopY, 0f, floorTopY + screenH * 0.02f, Color.parseColor("#FFF3D6"), Color.parseColor("#C9A876"), Shader.TileMode.CLAMP)
        floorFacePaint.shader = LinearGradient(0f, floorTopY, 0f, screenH, Color.parseColor("#7A5636"), Color.parseColor("#241708"), Shader.TileMode.CLAMP)
    }

    @SuppressLint("MissingSuperCall")
    override fun draw(canvas: Canvas) {
        canvas.drawColor(ContextCompat.getColor(context, R.color.neutral_dark))

        val dustPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        for (dust in dustParticles) {
            dustPaint.alpha = dust.alpha
            canvas.drawCircle(dust.x, dust.y, dust.radius, dustPaint)
        }

        val rodSnapshot = rods.toList()
        drawBackdrop(canvas)

        canvas.save()
        if (screenShakeSec > 0f) {
            val amp = screenW * 0.012f * (screenShakeSec / 0.22f)
            canvas.translate((Random.nextFloat() - 0.5f) * 2f * amp, (Random.nextFloat() - 0.5f) * 2f * amp)
        }

        drawFloor(canvas)

        if (rodSnapshot.isNotEmpty()) {
            drawRackBar(canvas, rodSnapshot)
            for (rod in rodSnapshot) {
                if (rod.state == RodState.HANGING || rod.state == RodState.FALLING) {
                    drawRodConnector(canvas, rod)
                    val top = renderTop(rod)
                    rodRenderer.drawRod(canvas, rod.color, rod.type, top.x, top.y, rod.length, rodWidth / 2f, rod.state == RodState.FALLING, elapsedSec)
                } else if (rod.state == RodState.COLLECTED && charState == CharState.CELEBRATING && rod === castTargetRod) {
                    drawRodBeingPulled(canvas, rod)
                }
            }

            // Draw dodging rods (bounce & fade)
            // Draw dodging rods (shrink & fade)
            for ((rod, time) in dodgingRods) {
                val progress = (time / 0.3f).coerceIn(0f, 1f)
                // Shrink from 1.0 down to 0.0
                val scale = 1f - progress

                if (scale > 0f) {
                    canvas.save()
                    // Pivot the scale around the bottom center of the rod (so it shrinks into the floor)
                    val pivotX = rod.dropX
                    val pivotY = floorTopY
                    canvas.scale(scale, scale, pivotX, pivotY)

                    // We calculate the new topY so the bottom of the rod stays exactly on the floor as it shrinks
                    val shrunkLength = rod.length * scale
                    val topY = floorTopY - shrunkLength

                    rodRenderer.drawRod(
                        canvas, rod.color, rod.type,
                        rod.dropX, topY, shrunkLength, (rodWidth / 2f) * scale,
                        false, elapsedSec
                    )
                    canvas.restore()
                }
            }

            drawPegs(canvas, rodSnapshot)
        }

        drawParticles(canvas)
        drawTapHalos(canvas)
        drawCharacterAndLine(canvas)
        drawFloatingTexts(canvas)

        canvas.restore()

        drawMissFlash(canvas)

        if (ruleEngine.mode == TargetMode.SEQUENCE) {
            drawSequenceStrip(canvas)
        }

        if (graceSec > 0f) {
            val fraction = (graceSec / restoreGraceSec).coerceIn(0f, 1f)
            bannerTextPaint.textSize = screenH * 0.05f
            bannerTextPaint.textAlign = Paint.Align.CENTER
            bannerTextPaint.color = Color.WHITE
            bannerTextPaint.alpha = (fraction * 255f).toInt().coerceIn(0, 255)
            bannerTextPaint.setShadowLayer(8f, 0f, 4f, Color.BLACK)
            canvas.drawText("GET READY", screenW / 2f, screenH * 0.45f, bannerTextPaint)
            bannerTextPaint.clearShadowLayer()
            bannerTextPaint.alpha = 255
        }

        // --- GAME OVER DARKEN ---
        if (charState == CharState.GAME_OVER) {
            val darkenProgress = (gameOverSec / 1.0f).coerceIn(0f, 0.6f)
            if (darkenProgress > 0f) {
                val darkenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.BLACK
                    alpha = (darkenProgress * 255).toInt()
                }
                canvas.drawRect(0f, 0f, screenW, screenH, darkenPaint)
            }
        }
    }

    private fun drawSequenceStrip(canvas: Canvas) {
        if (ruleEngine.matchByShape) { drawShapeSequenceStrip(canvas); return }
        val colors = ruleEngine.sequence
        if (colors.isEmpty()) return

        val rowHeight = screenH * 0.045f
        val rowWidth = screenW * 0.75f
        val rowLeft = (screenW - rowWidth) / 2f
        val rowTop = screenH * 0.02f

        val pulse = abs(sin(elapsedSec * 6f))
        val spacing = rowWidth / colors.size
        val cardSize = rowHeight * 0.8f

        for ((i, c) in colors.withIndex()) {
            val isActive = i == ruleEngine.sequenceProgress
            val isCompleted = i < ruleEngine.sequenceProgress
            val cx = rowLeft + spacing * i + spacing / 2f
            val cy = rowTop + rowHeight / 2f
            val scale = if (isActive) 1.0f + (pulse * 0.15f) else 0.75f

            canvas.save()
            canvas.scale(scale, scale, cx, cy)
            canvas.drawRoundRect(RectF(cx - cardSize/2, cy - cardSize/2, cx + cardSize/2, cy + cardSize/2), cardSize/2, cardSize/2, glassPaint)

            val colorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = rodRenderer.colorFor(c)
                if (isActive) alpha = 255
                else if (isCompleted) alpha = 40
                else alpha = 100
            }
            canvas.drawRoundRect(RectF(cx - cardSize/2 + 4f, cy - cardSize/2 + 4f, cx + cardSize/2 - 4f, cy + cardSize/2 - 4f), cardSize/2, cardSize/2, colorPaint)

            if (isCompleted) {
                val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = Color.WHITE
                    style = Paint.Style.STROKE
                    strokeWidth = 3f
                    strokeCap = Paint.Cap.ROUND
                }
                val path = Path().apply {
                    moveTo(cx - cardSize * 0.15f, cy)
                    lineTo(cx - cardSize * 0.05f, cy + cardSize * 0.15f)
                    lineTo(cx + cardSize * 0.2f, cy - cardSize * 0.15f)
                }
                canvas.drawPath(path, checkPaint)
            }
            canvas.restore()
        }
    }

    /** Sequence strip for picture worlds: shows the objects themselves. */
    private fun drawShapeSequenceStrip(canvas: Canvas) {
        val shapes = ruleEngine.shapeSequence
        if (shapes.isEmpty()) return

        val rowHeight = screenH * 0.06f
        val rowWidth = screenW * 0.75f
        val rowLeft = (screenW - rowWidth) / 2f
        val rowTop = screenH * 0.015f

        val pulse = abs(sin(elapsedSec * 6f))
        val spacing = rowWidth / shapes.size
        val cardSize = minOf(rowHeight * 0.9f, spacing * 0.9f)

        val activeRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ContextCompat.getColor(context, R.color.primary)
            style = Paint.Style.STROKE
            strokeWidth = cardSize * 0.06f
        }
        val checkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = cardSize * 0.08f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        for ((i, shape) in shapes.withIndex()) {
            val isActive = i == ruleEngine.sequenceProgress
            val isCompleted = i < ruleEngine.sequenceProgress
            val cx = rowLeft + spacing * i + spacing / 2f
            val cy = rowTop + rowHeight / 2f
            val scale = if (isActive) 1.0f + (pulse * 0.12f) else 0.78f

            canvas.save()
            canvas.scale(scale, scale, cx, cy)
            val card = RectF(cx - cardSize / 2, cy - cardSize / 2, cx + cardSize / 2, cy + cardSize / 2)
            canvas.drawRoundRect(card, cardSize * 0.25f, cardSize * 0.25f, glassPaint)
            if (isActive) canvas.drawRoundRect(card, cardSize * 0.25f, cardSize * 0.25f, activeRing)

            val iconAlpha = when {
                isActive -> 255
                isCompleted -> 70
                else -> 150
            }
            rodRenderer.drawIcon(canvas, shape, cx, cy, cardSize * 0.78f, iconAlpha)

            if (isCompleted) {
                val path = Path().apply {
                    moveTo(cx - cardSize * 0.2f, cy)
                    lineTo(cx - cardSize * 0.05f, cy + cardSize * 0.17f)
                    lineTo(cx + cardSize * 0.24f, cy - cardSize * 0.18f)
                }
                canvas.drawPath(path, checkPaint)
            }
            canvas.restore()
        }
    }

    private fun drawRodBeingPulled(canvas: Canvas, rod: Rod) {
        val p = (charStateSec / celebrateSec).coerceIn(0f, 1f)
        val eased = easeInOutQuad(p)
        val startX = castRodX
        val startY = castRodY
        val handSide = if (startX < charX) -1 else +1
        val handAngle = if (handSide < 0) leftArmAngleDeg else rightArmAngleDeg
        val handPos = characterHandPosition(handSide, handAngle)
        val endX = handPos.first
        val endY = handPos.second
        val bowY = -screenH * 0.05f * (1f - eased) * eased * 4f
        val curX = startX + (endX - startX) * eased
        val curY = startY + (endY - startY) * eased + bowY
        val shrink = 1f - eased * 0.72f
        val length = rod.length * shrink
        val half = (rodWidth / 2f) * shrink
        val rodTopY = curY - length / 2f

        rodRenderer.drawRod(canvas, rod.color, rod.type, curX, rodTopY, length, half, false, elapsedSec)
    }

    private fun drawTapHalos(canvas: Canvas) {
        for (h in tapHalos) {
            val lifeFrac = (h.lifeSec / h.maxLifeSec).coerceIn(0f, 1f)
            val p = 1f - lifeFrac
            val r = (h.maxRadius * easeOutQuad(p)).coerceAtLeast(1f)
            val ringAlpha = (lifeFrac * 220).toInt().coerceIn(0, 255)
            val fillAlpha = (lifeFrac * 150).toInt().coerceIn(0, 255)
            val hr = Color.red(h.color)
            val hg = Color.green(h.color)
            val hb = Color.blue(h.color)

            haloFillPaint.shader = RadialGradient(h.x, h.y, r,
                intArrayOf(Color.argb(fillAlpha, hr, hg, hb), Color.argb((fillAlpha * 0.5f).toInt(), hr, hg, hb), Color.argb(0, hr, hg, hb)),
                floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)
            canvas.drawCircle(h.x, h.y, r, haloFillPaint)
            haloFillPaint.shader = null
            haloRingPaint.color = h.color
            haloRingPaint.alpha = ringAlpha
            haloRingPaint.strokeWidth = (rodWidth * 0.18f) * (1f - p * 0.5f)
            canvas.drawCircle(h.x, h.y, r, haloRingPaint)
        }
    }

    private fun drawCharacterAndLine(canvas: Canvas) {
        if (charHeightPx <= 0f) return

        if (charState == CharState.CASTING && castHandSide != 0) {
            val activeArm = if (castHandSide < 0) leftArmAngleDeg else rightArmAngleDeg
            val handPos = characterHandPosition(castHandSide, activeArm)
            fishingLinePaint.strokeWidth = screenW * 0.004f
            canvas.drawLine(handPos.first, handPos.second, castRodX, castRodY, fishingLinePaint)
        }

        // --- DEATH ANIMATION SEQUENCE ---
        var fallRotDeg = 0f
        var fallDropPx = 0f
        var fallOffsetX = 0f
        var squashScale = 1f

        if (charState == CharState.GAME_OVER) {
            val fallProgress = (gameOverSec / fallSec).coerceIn(0f, 1f)

            val fallDir = if (lastFallX < charX) 1f else -1f

            if (fallProgress < 0.6f) {
                val p = fallProgress / 0.6f
                val eased = p * p

                fallRotDeg = (90f * fallDir) * eased
                fallOffsetX = (charHeightPx * 0.4f * fallDir) * eased
                fallDropPx = -(charHeightPx * 0.2f) * sin(p * Math.PI).toFloat()
            } else {
                val bounceProgress = (fallProgress - 0.6f) / 0.4f

                if (!hasBounced && fallProgress > 0.7f) {
                    screenShakeSec = 0.25f
                    hasBounced = true
                }

                fallRotDeg = 90f * fallDir
                fallOffsetX = charHeightPx * 0.4f * fallDir

                val bounce = sin(bounceProgress * Math.PI).toFloat()
                fallDropPx = 0f
                squashScale = 1f - (0.2f * bounce)
            }
        }

        canvas.save()
        canvas.translate(fallOffsetX, fallDropPx)
        drawCharacter(canvas, fallRotDeg, 0f)
        canvas.restore()

        val headY = floorTopY - charHeightPx * 1.1f

        if (charState != CharState.GAME_OVER) {
            if (bannerTimerSec > 0f && ruleEngine.mode == TargetMode.SWAPPING) {
                val label = ruleEngine.label()
                bannerTextPaint.textSize = charHeightPx * 0.18f
                bannerTextPaint.textAlign = Paint.Align.CENTER
                val textWidth = bannerTextPaint.measureText(label)
                val pillW = textWidth + charHeightPx * 0.4f
                val pillH = charHeightPx * 0.3f
                val pillX = charX - pillW / 2f
                val pillY = headY - charHeightPx * 1.4f

                val alpha = if (bannerTimerSec < 0.5f) ((bannerTimerSec / 0.5f) * 255).toInt().coerceIn(0, 255) else 255

                val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (ruleEngine.inverted) Color.parseColor("#CCAA0000") else Color.parseColor("#CC000000")
                    this.alpha = alpha
                }

                canvas.drawRoundRect(RectF(pillX, pillY, pillX + pillW, pillY + pillH), pillH/2, pillH/2, pillPaint)
                bannerTextPaint.color = Color.WHITE
                bannerTextPaint.alpha = alpha
                canvas.drawText(label, charX, pillY + pillH * 0.7f, bannerTextPaint)
                bannerTextPaint.alpha = 255
                bannerTextPaint.color = Color.WHITE
            }

            if (bubbleTimerSec > 0f) {
                drawSpeechBubble(canvas, charX, headY)
            }
        }
    }

    private fun drawSpeechBubble(canvas: Canvas, centerX: Float, headY: Float) {
        val tf = android.graphics.Typeface.DEFAULT_BOLD
        bannerTextPaint.typeface = tf
        bannerTextPaint.textSize = charHeightPx * 0.15f
        bannerTextPaint.color = Color.BLACK

        val textWidth = bannerTextPaint.measureText(bubbleText)
        val paddingX = charHeightPx * 0.2f
        val paddingY = charHeightPx * 0.12f
        val bubbleW = textWidth + paddingX * 2
        val bubbleH = bannerTextPaint.textSize + paddingY * 2

        val bubbleX = centerX - bubbleW / 2f
        val bubbleY = headY - bubbleH - charHeightPx * 0.2f
        val cornerRadius = bubbleH / 2f

        val path = Path().apply {
            moveTo(bubbleX + cornerRadius, bubbleY)
            lineTo(bubbleX + bubbleW - cornerRadius, bubbleY)
            quadTo(bubbleX + bubbleW, bubbleY, bubbleX + bubbleW, bubbleY + cornerRadius)
            lineTo(bubbleX + bubbleW, bubbleY + bubbleH - cornerRadius)
            quadTo(bubbleX + bubbleW, bubbleY + bubbleH, bubbleX + bubbleW - cornerRadius, bubbleY + bubbleH)

            lineTo(centerX + cornerRadius * 0.8f, bubbleY + bubbleH)
            lineTo(centerX, bubbleY + bubbleH + charHeightPx * 0.12f)
            lineTo(centerX - cornerRadius * 0.8f, bubbleY + bubbleH)

            lineTo(bubbleX + cornerRadius, bubbleY + bubbleH)
            quadTo(bubbleX, bubbleY + bubbleH, bubbleX, bubbleY + bubbleH - cornerRadius)
            lineTo(bubbleX, bubbleY + cornerRadius)
            quadTo(bubbleX, bubbleY, bubbleX + cornerRadius, bubbleY)
            close()
        }

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#40000000")
            style = Paint.Style.FILL
            setShadowLayer(4f, 0f, 2f, Color.BLACK)
        }
        canvas.drawPath(path, shadowPaint)
        canvas.drawPath(path, bubbleBgPaint)

        bannerTextPaint.textAlign = Paint.Align.CENTER
        val textY = bubbleY + bubbleH / 2f - (bannerTextPaint.descent() + bannerTextPaint.ascent()) / 2f
        canvas.drawText(bubbleText, centerX, textY, bannerTextPaint)

        bannerTextPaint.color = Color.WHITE
        bannerTextPaint.alpha = 255
    }

    private fun drawFloatingTexts(canvas: Canvas) {
        for (ft in floatingTexts) {
            val alpha = (ft.lifeSec / 0.8f * 255).toInt().coerceIn(0, 255)
            bannerTextPaint.color = ft.color
            bannerTextPaint.alpha = alpha

            val progress = 1f - (ft.lifeSec / 0.8f)
            val scale = 1.0f + progress * 0.5f

            canvas.save()
            canvas.scale(scale, scale, ft.x, ft.y)

            bannerTextPaint.setShadowLayer(4f, 0f, 2f, Color.BLACK)
            bannerTextPaint.textSize = screenH * 0.035f
            canvas.drawText(ft.text, ft.x, ft.y, bannerTextPaint)

            bannerTextPaint.clearShadowLayer()
            canvas.restore()
        }
        bannerTextPaint.alpha = 255
        bannerTextPaint.color = Color.WHITE
    }

    private fun drawFloor(canvas: Canvas) {
        val lipBottom = floorTopY + screenH * 0.02f
        canvas.drawRect(0f, floorTopY, screenW, lipBottom, floorLipPaint)
        canvas.drawRect(0f, lipBottom, screenW, lipBottom + 2f, floorSeamPaint)
        canvas.drawRect(0f, lipBottom + 2f, screenW, screenH, floorFacePaint)

        val faceTop = lipBottom + 2f
        val faceHeight = screenH - faceTop
        for (i in 1..3) {
            val y = faceTop + faceHeight * i / 4f
            val centerPull = (i / 4f) * screenH * 0.02f
            canvas.drawLine(0f, y + centerPull, screenW, y - centerPull, floorPlankPaint)
        }
        for (i in 0..5) {
            val topX = screenW * i / 5f
            val pull = (topX - screenW / 2f) * 0.25f
            canvas.drawLine(topX, faceTop, topX + pull, screenH, floorPlankPaint)
        }
    }

    private fun drawRackBar(canvas: Canvas, source: List<Rod>) {
        when (world) {
            World.ROD, World.MIXED -> drawWoodenRackBar(canvas, source)
            World.MONKEY -> drawBranch(canvas, source)
            World.CHEF -> drawPotRack(canvas, source)
        }
    }

    private fun drawWoodenRackBar(canvas: Canvas, source: List<Rod>) {
        val sorted = source.sortedBy { it.slotIndex }
        val points = sorted.map { animatedPeg(it) }
        if (points.isEmpty()) return

        val minY = points.minOf { it.y }
        val maxY = points.maxOf { it.y }
        val gradTop = minY - 10f
        val gradBottom = max(maxY + 10f, gradTop + 20f)

        rackPaint.shader = LinearGradient(0f, gradTop, 0f, gradBottom, intArrayOf(Color.parseColor("#9A7548"), Color.parseColor("#4E3620"), Color.parseColor("#241708")), floatArrayOf(0f, 0.45f, 1f), Shader.TileMode.CLAMP)
        rackPaint.style = Paint.Style.STROKE
        rackPaint.strokeWidth = 16f
        rackPaint.strokeCap = Paint.Cap.ROUND
        rackPaint.strokeJoin = Paint.Join.ROUND

        val path = Path()
        points.forEachIndexed { i, p ->
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        canvas.drawPath(path, rackPaint)
        rackPaint.style = Paint.Style.FILL
    }

    private fun drawPotRack(canvas: Canvas, source: List<Rod>) {
        val sorted = source.sortedBy { it.slotIndex }
        val points = sorted.map { animatedPeg(it) }
        if (points.isEmpty()) return

        val barPath = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) lineTo(points[i].x, points[i].y)
        }

        rackPaint.shader = LinearGradient(0f, points.minOf { it.y } - screenW * 0.01f, 0f, points.maxOf { it.y } + screenW * 0.01f, intArrayOf(Color.parseColor("#8A8A8A"), Color.parseColor("#4A4A4A"), Color.parseColor("#1E1E1E")), floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        rackPaint.style = Paint.Style.STROKE
        rackPaint.strokeWidth = screenW * 0.014f
        rackPaint.strokeCap = Paint.Cap.ROUND
        rackPaint.strokeJoin = Paint.Join.ROUND
        canvas.drawPath(barPath, rackPaint)
        rackPaint.style = Paint.Style.FILL

        detailPaint.shader = null
        detailPaint.color = Color.parseColor("#2A2A2A")
        canvas.drawCircle(points.first().x, points.first().y, screenW * 0.008f, detailPaint)
        canvas.drawCircle(points.last().x, points.last().y, screenW * 0.008f, detailPaint)
    }

    private fun drawPegs(canvas: Canvas, source: List<Rod>) {
        when (world) {
            World.ROD , World.MIXED-> drawRoundPegs(canvas, source)
            World.MONKEY -> drawBranch(canvas, source)
            World.CHEF -> drawHooks(canvas, source)
        }
    }

    private fun drawRoundPegs(canvas: Canvas, source: List<Rod>) {
        val light = ContextCompat.getColor(context, R.color.neutral_light)
        val dark = ContextCompat.getColor(context, R.color.neutral)
        for (rod in source) {
            val p = animatedPeg(rod)
            val bounceTimer = pegBounceTimers[rod.slotIndex] ?: 0f
            val bounceScale = if (bounceTimer > 0f) {
                1f + sin(bounceTimer / 0.3f * Math.PI).toFloat() * 0.3f
            } else 1f

            canvas.save()
            canvas.scale(bounceScale, bounceScale, p.x, p.y)

            pegPaint.shader = RadialGradient(p.x - pegRadius * 0.3f, p.y - pegRadius * 0.3f, pegRadius * 1.4f, intArrayOf(light, dark), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
            canvas.drawCircle(p.x, p.y, pegRadius, pegPaint)

            canvas.restore()
        }
        pegPaint.shader = null
    }

    private val backdropLeafPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#1A3020"); alpha = 180 }
    private val backdropLeafHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2E4A2E"); alpha = 120 }

    private fun drawBackdrop(canvas: Canvas) {
        if (world != World.MONKEY) return
        val random = java.util.Random(42L)
        val cols = 6
        val rows = 10
        val cellW = screenW / cols
        val cellH = screenH / rows

        for (r in 0 until rows) {
            for (c in 0 until cols) {
                if (random.nextFloat() > 0.7f) continue
                val x = (c + random.nextFloat()) * cellW
                val y = (r + random.nextFloat()) * cellH
                val scale = 0.5f + random.nextFloat() * 0.8f
                val leafW = screenW * 0.018f * scale
                val leafH = screenW * 0.008f * scale
                val rotation = random.nextFloat() * 360f
                val paint = if (random.nextBoolean()) backdropLeafPaint else backdropLeafHighlightPaint

                canvas.save()
                canvas.rotate(rotation, x, y)
                val leafPath = Path().apply {
                    moveTo(x - leafW, y)
                    quadTo(x, y - leafH, x + leafW, y)
                    quadTo(x, y + leafH, x - leafW, y)
                    close()
                }
                canvas.drawPath(leafPath, paint)
                canvas.restore()
            }
        }
    }

    private fun drawBranch(canvas: Canvas, source: List<Rod>) {
        val sorted = source.sortedBy { it.slotIndex }
        val points = sorted.map { animatedPeg(it) }
        if (points.isEmpty()) return

        val branch = Path().apply {
            moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                val prev = points[i - 1]
                val curr = points[i]
                val midX = (prev.x + curr.x) / 2f
                val midY = (prev.y + curr.y) / 2f + screenW * 0.006f
                quadTo(midX, midY, curr.x, curr.y)
            }
        }

        rackPaint.shader = LinearGradient(0f, points.minOf { it.y } - screenW * 0.03f, 0f, points.maxOf { it.y } + screenW * 0.03f, intArrayOf(Color.parseColor("#6B4A2A"), Color.parseColor("#3A2514"), Color.parseColor("#1F0E05")), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        rackPaint.style = Paint.Style.STROKE
        rackPaint.strokeWidth = screenW * 0.018f
        rackPaint.strokeCap = Paint.Cap.ROUND
        rackPaint.strokeJoin = Paint.Join.ROUND
        canvas.drawPath(branch, rackPaint)
        rackPaint.style = Paint.Style.FILL
    }

    private fun drawHooks(canvas: Canvas, source: List<Rod>) {
        val metalLight = Color.parseColor("#B0B0B0")
        val metalDark = Color.parseColor("#3A3A3A")

        for (rod in source) {
            val p = animatedPeg(rod)
            val hookR = pegRadius * 1.5f

            pegPaint.shader = RadialGradient(p.x - hookR * 0.3f, p.y - hookR * 0.3f, hookR * 1.4f, intArrayOf(metalLight, metalDark), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
            canvas.drawCircle(p.x, p.y, hookR, pegPaint)

            pegPaint.shader = null
            pegPaint.color = Color.parseColor("#1A1A1A")
            canvas.drawCircle(p.x, p.y, hookR * 0.45f, pegPaint)
        }
    }

    private fun drawRodConnector(canvas: Canvas, rod: Rod) {
        if (rod.state != RodState.HANGING) return

        val peg = animatedPeg(rod)
        val top = renderTop(rod)

        when (world) {
            World.ROD -> {
                detailPaint.shader = null
                detailPaint.color = ContextCompat.getColor(context, R.color.neutral)
                detailPaint.alpha = 190
                detailPaint.strokeWidth = 3f
                canvas.drawLine(peg.x, peg.y, top.x, top.y, detailPaint)
            }
            World.MONKEY -> {
                detailPaint.shader = null
                detailPaint.color = Color.parseColor("#3A2514")
                detailPaint.alpha = 230
                detailPaint.strokeWidth = screenW * 0.004f
                canvas.drawLine(peg.x, peg.y, top.x, top.y, detailPaint)
            }
            World.CHEF -> {
                detailPaint.shader = null
                detailPaint.color = Color.parseColor("#6A6A6A")
                detailPaint.alpha = 190
                detailPaint.strokeWidth = screenW * 0.004f
                canvas.drawLine(peg.x, peg.y, top.x, top.y, detailPaint)
            }
            World.MIXED -> {
                detailPaint.shader = null
                detailPaint.color = Color.parseColor("#6A6A6A")
                detailPaint.alpha = 190
                detailPaint.strokeWidth = screenW * 0.004f
                canvas.drawLine(peg.x, peg.y, top.x, top.y, detailPaint)
            }
        }
        detailPaint.alpha = 255
    }

    private fun drawParticles(canvas: Canvas) {
        for (p in particles) {
            val f = (p.lifeSec / p.maxLifeSec).coerceIn(0f, 1f)
            particlePaint.color = p.color
            particlePaint.alpha = (f * 255).toInt()
            canvas.drawCircle(p.x, p.y, p.radius * f, particlePaint)
        }
    }

    private fun drawMissFlash(canvas: Canvas) {
        if (missFlashAlpha <= 0f) return
        missFlashPaint.alpha = missFlashAlpha.toInt().coerceIn(0, 255)
        canvas.drawRect(0f, 0f, screenW, screenH, missFlashPaint)
    }

    private fun easeOutQuad(t: Float): Float = 1f - (1f - t) * (1f - t)
    private fun easeInOutQuad(t: Float): Float =
        if (t < 0.5f) 2f * t * t else 1f - (-2f * t + 2f) * (-2f * t + 2f) / 2f
}