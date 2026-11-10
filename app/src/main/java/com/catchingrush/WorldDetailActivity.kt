package com.catchingrush

import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.catchingrush.databinding.ActivityWorldDetailBinding

class WorldDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityWorldDetailBinding
    private lateinit var prefs: PrefsManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityWorldDetailBinding.inflate(layoutInflater)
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
        binding.btnBack.setOnClickListener { finish() }

        setupUI()
    }

    private fun setupUI() {
        val world = prefs.selectedWorld

        // Set Title & Description
        when (world) {
            World.ROD -> {
                binding.tvTitle.text = "SIMPLE WORLD"
                binding.tvDescription.text = "The classic game with colored rods. Pick a rule below to change how you play."
            }
            World.MONKEY -> {
                binding.tvTitle.text = "MONKEY WORLD"
                binding.tvDescription.text = "The monkey is hungry! Catch the fresh fruit falling from the jungle vines."
            }
            World.CHEF -> {
                binding.tvTitle.text = "CHEF WORLD"
                binding.tvDescription.text = "The chef needs ingredients! Catch the food falling from the kitchen rack."
            }
            World.MIXED -> {
                binding.tvTitle.text = "MIXED WORLD"
                binding.tvDescription.text = "A wild mix of candles, wood, bottles and pencils. Catch them as they fall!"
            }
        }

        buildRuleCards(world)

        // Populate Object Grid
        val shapes = WorldObjects.shapesFor(world)
        binding.recyclerObjects.layoutManager = GridLayoutManager(this, 3)
        binding.recyclerObjects.adapter = ObjectGridAdapter(shapes, world)
    }

    /** One tappable card per rule this world supports. The selected one is highlighted
     *  and is the rule used when the player presses PLAY. */
    private fun buildRuleCards(world: World) {
        val container = binding.rulesContainer
        container.removeAllViews()
        container.visibility = View.VISIBLE

        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()

        container.addView(TextView(this).apply {
            text = "RULES  •  TAP TO CHOOSE"
            setTextColor(ContextCompat.getColor(this@WorldDetailActivity, R.color.plaque_text))
            textSize = 14f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 0, 0, dp(8))
        })

        val selected = prefs.ruleFor(world)
        for (rule in RuleMode.allowedFor(world)) {
            val isSelected = rule == selected
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(12), dp(16), dp(12))
                setBackgroundResource(if (isSelected) R.drawable.bg_card_selected else R.drawable.bg_card)
                isClickable = true
                isFocusable = true
                contentDescription = "${RuleMode.shortLabel(rule)} rule" + if (isSelected) ", selected" else ""
                setOnClickListener {
                    prefs.setRuleFor(world, rule)
                    buildRuleCards(world)
                }
            }
            card.addView(TextView(this).apply {
                text = if (isSelected) "${RuleMode.shortLabel(rule)}  ✓" else RuleMode.shortLabel(rule)
                setTextColor(ContextCompat.getColor(
                    this@WorldDetailActivity,
                    if (isSelected) R.color.primary else R.color.plaque_text
                ))
                textSize = 16f
                runCatching { typeface = ResourcesCompat.getFont(this@WorldDetailActivity, R.font.fredoka_semi_bold) }
            })
            card.addView(TextView(this).apply {
                text = RuleMode.description(world, rule)
                setTextColor(ContextCompat.getColor(this@WorldDetailActivity, R.color.plaque_text_dim))
                textSize = 14f
                setPadding(0, dp(4), 0, 0)
            })
            container.addView(card, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) })
        }
    }

    // Inner adapter for the grid
    private inner class ObjectGridAdapter(
        private val shapes: List<RodShape>,
        private val world: World
    ) : RecyclerView.Adapter<ObjectGridAdapter.ViewHolder>() {

        private val colors = LevelManager.colorsForLevel(1)

        inner class ViewHolder(view: android.view.View) : RecyclerView.ViewHolder(view) {
            val objView: ObjectPreviewView = view.findViewById(R.id.viewObject)
        }

        override fun onCreateViewHolder(parent: android.view.ViewGroup, viewType: Int): ViewHolder {
            val view = layoutInflater.inflate(R.layout.item_world_object, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val shape = shapes[position]
            holder.objView.shape = shape

            // Assign a nice color if it's a ROD shape
            if (shape == RodShape.ROD) {
                holder.objView.color = colors[position % colors.size]
            }
        }

        override fun getItemCount(): Int = shapes.size
    }
}