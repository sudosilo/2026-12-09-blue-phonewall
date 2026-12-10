package wtf.mohave.phonewall

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class SetupActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val i = intent
        if (i != null && i.hasExtra("slot")) {
            val count = i.getIntExtra("count", FlowPrefs.count(this)).coerceIn(1, 6)
            FlowPrefs.save(this, i.getIntExtra("slot", 0).coerceIn(0, count - 1), count)
            if (i.hasExtra("mode")) FlowPrefs.saveMode(this, i.getIntExtra("mode", 1))
            if (i.getBooleanExtra("apply", false)) { applyWallpaper(); }
        }
        build()
    }

    private fun build() {
        val d = resources.displayMetrics.density
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((20 * d).toInt(), (20 * d).toInt(), (20 * d).toInt(), (20 * d).toInt())
            setBackgroundColor(Color.WHITE)
        }
        fun label(s: String) = TextView(this).apply {
            text = s; textSize = 17f; setTextColor(Color.rgb(20, 40, 80)); setPadding(0, (14 * d).toInt(), 0, (6 * d).toInt())
        }
        fun btn(s: String, color: Int, on: () -> Unit) = Button(this).apply {
            text = s; setTextColor(Color.WHITE); isAllCaps = false; textSize = 16f
            background = GradientDrawable().apply { setColor(color); cornerRadius = 12 * d; setStroke((2 * d).toInt(), Color.BLACK) }
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, (54 * d).toInt()).apply { topMargin = (8 * d).toInt() }
            setOnClickListener { on() }
        }
        status = TextView(this).apply { textSize = 16f; setTextColor(Color.rgb(45, 125, 255)); gravity = Gravity.CENTER_HORIZONTAL }
        root.addView(TextView(this).apply { text = "Phonewall"; textSize = 26f; setTextColor(Color.rgb(45, 125, 255)) })
        root.addView(status)
        root.addView(label("How many phones sit side by side"))
        val counts = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (n in 1..6) counts.addView(Button(this).apply {
            text = n.toString(); layoutParams = LinearLayout.LayoutParams(0, (48 * d).toInt(), 1f)
            setOnClickListener { FlowPrefs.save(this@SetupActivity, FlowPrefs.slot(this@SetupActivity).coerceAtMost(n - 1), n); refresh() }
        })
        root.addView(counts)
        root.addView(label("This phone's color, left to right"))
        for (s in 0 until 6) root.addView(btn(FlowPrefs.NAMES[s], FlowPrefs.PALETTE[s]) {
            val c = FlowPrefs.count(this).coerceAtLeast(s + 1)
            FlowPrefs.save(this, s, c); refresh()
        })
        root.addView(label("Style"))
        val modes = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        modes.addView(Button(this).apply { text = "Ribbons"; isAllCaps = false; layoutParams = LinearLayout.LayoutParams(0, (48 * d).toInt(), 1f); setOnClickListener { FlowPrefs.saveMode(this@SetupActivity, 0); refresh() } })
        modes.addView(Button(this).apply { text = "Tiles"; isAllCaps = false; layoutParams = LinearLayout.LayoutParams(0, (48 * d).toInt(), 1f); setOnClickListener { FlowPrefs.saveMode(this@SetupActivity, 1); refresh() } })
        root.addView(modes)
        root.addView(btn("Set as live wallpaper", Color.rgb(45, 125, 255)) { applyWallpaper() })
        setContentView(ScrollView(this).apply { addView(root) })
        refresh()
    }

    private fun refresh() {
        val s = FlowPrefs.slot(this); val c = FlowPrefs.count(this)
        status.text = "This phone: " + FlowPrefs.NAMES[s] + "   Phones in the row: " + c + "   Style: " + (if (FlowPrefs.mode(this) == 1) "Tiles" else "Ribbons")
    }

    private fun applyWallpaper() {
        val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(
            WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
            ComponentName(this, FlowWallpaperService::class.java)
        )
        try { startActivity(intent) } catch (e: Exception) {
            startActivity(Intent(WallpaperManager.ACTION_LIVE_WALLPAPER_CHOOSER))
        }
    }
}
