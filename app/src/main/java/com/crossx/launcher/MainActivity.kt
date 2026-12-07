package com.crossx.launcher

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.content.Context
import android.widget.EditText
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.text.TextWatcher
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {
    private val bg = Color.rgb(8, 8, 10)
    private val panel = Color.rgb(25, 25, 30)
    private val white = Color.WHITE
    private val muted = Color.rgb(155, 155, 165)
    private val handler = Handler(Looper.getMainLooper())
    private lateinit var prefs: SharedPreferences
    private lateinit var root: LinearLayout
    private lateinit var clock: TextView
    private lateinit var dateView: TextView
    private lateinit var grid: GridLayout
    private lateinit var search: EditText
    private var apps: List<AppEntry> = emptyList()
    private var drawerOpen = false
    private var wallpaper = 0
    private var downY = 0f
    private val clockTick = object : Runnable {
        override fun run() {
            if (::clock.isInitialized && !drawerOpen) {
                clock.text = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
                dateView.text = SimpleDateFormat("EEEE, dd MMMM", Locale.getDefault()).format(Date())
            }
            handler.postDelayed(this, 30_000)
        }
    }

    data class AppEntry(val label: String, val packageName: String, val icon: android.graphics.drawable.Drawable)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = getSharedPreferences("crossx_launcher", Context.MODE_PRIVATE)
        wallpaper = prefs.getInt("wallpaper", 0)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
        loadInstalledApps()
        showHome()
    }

    override fun onResume() {
        super.onResume()
        loadInstalledApps()
        handler.removeCallbacks(clockTick)
        handler.post(clockTick)
        if (drawerOpen && ::grid.isInitialized) renderApps(search.text.toString())
    }

    override fun onPause() {
        handler.removeCallbacks(clockTick)
        super.onPause()
    }

    private fun rounded(color: Int, radius: Float): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = radius }

    private fun text(value: String, size: Float, color: Int = white, bold: Boolean = false): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        }

    private fun baseScreen(): LinearLayout {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(18), dp(22), dp(12))
            setBackgroundColor(when (wallpaper) {
                1 -> Color.rgb(19, 24, 32)
                2 -> Color.rgb(24, 20, 29)
                else -> bg
            })
            setOnTouchListener { _, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN -> { downY = event.y; false }
                    MotionEvent.ACTION_UP -> {
                        val delta = event.y - downY
                        if (!drawerOpen && delta < -dp(90)) { showDrawer(""); true }
                        else if (drawerOpen && delta > dp(90)) { showHome(); true }
                        else false
                    }
                    else -> false
                }
            }
        }
        return root
    }

    private fun header(showSettings: Boolean = true): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val brand = text("✕  CROSSX", 19f, white, true).apply { letterSpacing = 0.12f }
        row.addView(brand, LinearLayout.LayoutParams(0, dp(48), 1f))
        if (showSettings) {
            val settings = text("⚙", 23f, white).apply {
                gravity = Gravity.CENTER
                background = rounded(panel, dp(16).toFloat())
                setOnClickListener { showSettings() }
            }
            row.addView(settings, LinearLayout.LayoutParams(dp(48), dp(44)))
        }
        return row
    }

    private fun showHome() {
        drawerOpen = false
        val screen = baseScreen()
        screen.addView(header())
        screen.addView(View(this), LinearLayout.LayoutParams(1, dp(42)))
        clock = text(SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date()), 64f).apply {
            gravity = Gravity.CENTER
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            letterSpacing = -0.04f
        }
        screen.addView(clock, LinearLayout.LayoutParams(-1, dp(82)))
        dateView = text(SimpleDateFormat("EEEE, dd MMMM", Locale.getDefault()).format(Date()), 14f, muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(28))
        }
        screen.addView(dateView)
        screen.addView(text("⌕   Search apps", 15f, muted).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), 0, dp(18), 0)
            background = rounded(panel, dp(17).toFloat())
            isClickable = true
            setOnClickListener { showDrawer("") }
        }, LinearLayout.LayoutParams(-1, dp(54)))
        screen.addView(View(this), LinearLayout.LayoutParams(1, dp(28)))
        screen.addView(text("FAVOURITES", 11f, muted, true).apply {
            letterSpacing = 0.15f
            setPadding(dp(2), 0, 0, dp(12))
        })
        val favScroll = ScrollView(this)
        val favGrid = GridLayout(this).apply { columnCount = 4; useDefaultMargins = false }
        favScroll.addView(favGrid)
        screen.addView(favScroll, LinearLayout.LayoutParams(-1, dp(150)))
        val favorites = getFavorites()
        favorites.forEach { pkg ->
            apps.firstOrNull { it.packageName == pkg }?.let { addAppTile(favGrid, it, true) }
        }
        if (favorites.isEmpty()) {
            favGrid.addView(text("Open All Apps and long-press an app to add it here.", 13f, muted).apply {
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(16), dp(8), dp(16))
            }, GridLayout.LayoutParams().apply { width = -1; height = dp(65); columnSpec = GridLayout.spec(0, 4) })
        }
        screen.addView(View(this), LinearLayout.LayoutParams(1, 0, 1f))
        screen.addView(text("↑     ALL APPS", 13f, white, true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.12f
            background = rounded(panel, dp(18).toFloat())
            setOnClickListener { showDrawer("") }
        }, LinearLayout.LayoutParams(-1, dp(54)))
        screen.addView(text("SWIPE UP TO OPEN APP DRAWER", 9f, muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, dp(3))
            letterSpacing = 0.12f
        })
        setContentView(screen)
    }

    private fun showDrawer(initialQuery: String) {
        drawerOpen = true
        val screen = baseScreen()
        screen.addView(header(false))
        screen.addView(text("All applications", 25f, white, true).apply {
            setPadding(0, dp(20), 0, dp(16))
        })
        search = EditText(this).apply {
            hint = "Search apps"
            setHintTextColor(muted)
            setTextColor(white)
            textSize = 15f
            setSingleLine(true)
            background = rounded(panel, dp(16).toFloat())
            setPadding(dp(18), 0, dp(18), 0)
        }
        screen.addView(search, LinearLayout.LayoutParams(-1, dp(52)).apply { bottomMargin = dp(16) })
        val scroll = ScrollView(this)
        grid = GridLayout(this).apply { columnCount = 4; useDefaultMargins = false }
        scroll.addView(grid)
        screen.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        screen.addView(text("Long-press an app to add or remove it from Favourites", 10f, muted).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(10), 0, dp(6))
        })
        search.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { renderApps(s?.toString().orEmpty()) }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
        search.setText(initialQuery)
        renderApps(initialQuery)
        setContentView(screen)
    }

    private fun loadInstalledApps() {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        apps = resolved.mapNotNull {
            val info = it.activityInfo ?: return@mapNotNull null
            if (info.packageName == packageName) return@mapNotNull null
            AppEntry(it.loadLabel(packageManager).toString(), info.packageName, it.loadIcon(packageManager))
        }.distinctBy { it.packageName }.sortedBy { it.label.lowercase(Locale.getDefault()) }
    }

    private fun renderApps(query: String) {
        if (!::grid.isInitialized) return
        grid.removeAllViews()
        val filtered = apps.filter { it.label.contains(query.trim(), true) }
        val width = (resources.displayMetrics.widthPixels - dp(44)) / 4
        filtered.forEach { addAppTile(grid, it, false) }
        if (filtered.isEmpty()) {
            grid.addView(text("No matching apps", 14f, muted).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(30), 0, dp(30))
            }, GridLayout.LayoutParams().apply { this.width = width * 4; height = dp(80) })
        }
    }

    private fun addAppTile(target: GridLayout, app: AppEntry, isFavorite: Boolean) {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(3), dp(8), dp(3), dp(10))
            isClickable = true
            isFocusable = true
            setOnClickListener { launchApp(app.packageName) }
            setOnLongClickListener {
                toggleFavorite(app.packageName)
                if (drawerOpen) renderApps(search.text.toString()) else showHome()
                true
            }
        }
        val icon = ImageView(this).apply {
            setImageDrawable(app.icon)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        item.addView(icon, LinearLayout.LayoutParams(dp(48), dp(48)))
        item.addView(text(app.label, 10f, white).apply {
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(0, dp(7), 0, 0)
        }, LinearLayout.LayoutParams(-1, dp(36)))
        val actualWidth = (resources.displayMetrics.widthPixels - dp(44)) / 4
        target.addView(item, GridLayout.LayoutParams().apply {
            this.width = actualWidth
            height = dp(92)
        })
    }

    private fun launchApp(pkg: String) {
        val launch = packageManager.getLaunchIntentForPackage(pkg) ?: return
        try {
            startActivity(launch)
        } catch (_: Exception) {
            loadInstalledApps()
            if (drawerOpen) renderApps(search.text.toString())
        }
    }

    private fun getFavorites(): List<String> {
        val saved = prefs.getStringSet("favorites", null)
        if (saved != null) return saved.toList()
        return apps.take(4).map { it.packageName }
    }

    private fun toggleFavorite(pkg: String) {
        val favorites = getFavorites().toMutableSet()
        if (!favorites.add(pkg)) favorites.remove(pkg)
        prefs.edit().putStringSet("favorites", favorites).apply()
    }

    private fun showSettings() {
        val choices = arrayOf("Deep Black", "Midnight Blue", "Dark Plum")
        AlertDialog.Builder(this)
            .setTitle("CROSSX Settings")
            .setItems(arrayOf("Wallpaper: ${choices[wallpaper]}", "Refresh installed apps", "About CROSSX")) { _, which ->
                when (which) {
                    0 -> AlertDialog.Builder(this).setTitle("Choose wallpaper").setSingleChoiceItems(choices, wallpaper) { dialog, selected ->
                        wallpaper = selected
                        prefs.edit().putInt("wallpaper", wallpaper).apply()
                        dialog.dismiss()
                        showHome()
                    }.setNegativeButton("Cancel", null).show()
                    1 -> { loadInstalledApps(); showHome() }
                    2 -> AlertDialog.Builder(this).setTitle("CROSSX Launcher").setMessage("A clean, minimal home screen for Android 7 and newer.\n\nVersion 2.0").setPositiveButton("OK", null).show()
                }
            }.setNegativeButton("Close", null).show()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
