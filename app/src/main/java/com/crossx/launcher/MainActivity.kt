package com.crossx.launcher

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.content.Intent
import android.content.pm.PackageManager
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.text.Editable
import android.text.TextWatcher
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val bg = Color.rgb(8, 8, 10)
    private val panel = Color.rgb(22, 22, 26)
    private val white = Color.WHITE
    private val muted = Color.rgb(155, 155, 165)
    private lateinit var grid: GridLayout
    private lateinit var search: EditText
    private var apps: List<AppEntry> = emptyList()

    data class AppEntry(val label: String, val packageName: String, val icon: android.graphics.drawable.Drawable)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
        buildScreen()
    }

    override fun onResume() {
        super.onResume()
        if (::grid.isInitialized) loadApps(search.text?.toString().orEmpty())
    }

    private fun rounded(color: Int, radius: Float): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = radius }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(28), dp(22), dp(12))
            setBackgroundColor(bg)
        }
        val brand = TextView(this).apply {
            text = "✕"
            textSize = 46f
            setTextColor(white)
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            gravity = Gravity.CENTER
        }
        root.addView(brand, LinearLayout.LayoutParams(-1, dp(58)))
        val name = TextView(this).apply {
            text = "CROSSX"
            textSize = 22f
            letterSpacing = 0.28f
            setTextColor(white)
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }
        root.addView(name)
        val date = TextView(this).apply {
            text = SimpleDateFormat("EEEE, dd MMMM", Locale.getDefault()).format(Date())
            textSize = 13f
            setTextColor(muted)
            gravity = Gravity.CENTER
            setPadding(0, dp(5), 0, dp(22))
        }
        root.addView(date)
        search = EditText(this).apply {
            hint = "Search apps"
            setHintTextColor(muted)
            setTextColor(white)
            textSize = 15f
            setSingleLine(true)
            background = rounded(panel, dp(16).toFloat())
            setPadding(dp(18), 0, dp(18), 0)
        }
        root.addView(search, LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(18) })
        val heading = TextView(this).apply {
            text = "YOUR APPS"
            textSize = 11f
            letterSpacing = 0.16f
            setTextColor(muted)
            setPadding(dp(2), dp(2), 0, dp(12))
        }
        root.addView(heading)
        val scroll = ScrollView(this)
        grid = GridLayout(this).apply { columnCount = 4; useDefaultMargins = false }
        scroll.addView(grid)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val footer = TextView(this).apply {
            text = "CROSSX  •  MADE TO MOVE DIFFERENT"
            textSize = 10f
            letterSpacing = 0.12f
            setTextColor(muted)
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(8))
        }
        root.addView(footer)
        setContentView(root)
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { loadApps(s?.toString().orEmpty()) }
            override fun afterTextChanged(s: Editable?) {}
        })
        loadApps("")
    }

    private fun loadApps(query: String) {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        apps = resolved.mapNotNull {
            val info = it.activityInfo ?: return@mapNotNull null
            if (info.packageName == packageName) return@mapNotNull null
            AppEntry(it.loadLabel(pm).toString(), info.packageName, it.loadIcon(pm))
        }.distinctBy { it.packageName }.sortedBy { it.label.lowercase(Locale.getDefault()) }
        val filtered = apps.filter { it.label.contains(query, true) }
        grid.removeAllViews()
        val availableWidth = resources.displayMetrics.widthPixels - dp(44)
        val cellWidth = availableWidth / 4
        filtered.forEach { app ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(3), dp(8), dp(3), dp(12))
                isClickable = true
                isFocusable = true
                setOnClickListener { launchApp(app.packageName) }
            }
            val icon = android.widget.ImageView(this).apply {
                setImageDrawable(app.icon)
                scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            }
            item.addView(icon, LinearLayout.LayoutParams(dp(48), dp(48)))
            val label = TextView(this).apply {
                text = app.label
                textSize = 10f
                setTextColor(white)
                gravity = Gravity.CENTER
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
                setPadding(0, dp(7), 0, 0)
            }
            item.addView(label, LinearLayout.LayoutParams(-1, dp(34)))
            grid.addView(item, GridLayout.LayoutParams().apply {
                this.width = cellWidth
                height = dp(94)
            })
        }
        if (filtered.isEmpty()) {
            val empty = TextView(this).apply {
                text = if (apps.isEmpty()) "No launchable apps found" else "No apps match your search"
                setTextColor(muted)
                textSize = 14f
                gravity = Gravity.CENTER
            }
            grid.addView(empty, GridLayout.LayoutParams().apply {
                this.width = availableWidth
                height = dp(90)
            })
        }
    }

    private fun launchApp(pkg: String) {
        val launch = packageManager.getLaunchIntentForPackage(pkg) ?: return
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(launch)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
