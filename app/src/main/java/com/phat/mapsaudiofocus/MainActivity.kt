package com.phat.mapsaudiofocus

import android.annotation.SuppressLint
import android.app.Activity
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    @Suppress("DEPRECATION")
    @SuppressLint("WorldReadableFiles")
    private fun openWorldReadablePrefs(): SharedPreferences? {
        return try {
            getSharedPreferences(Prefs.PREFS_NAME, MODE_WORLD_READABLE)
        } catch (_: SecurityException) {
            null
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = openWorldReadablePrefs()
        val isActivated = prefs != null

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(24), dp(20), dp(24))
        }

        // 1. Tiêu đề và trạng thái kết nối Vector
        val title = TextView(this).apply {
            text = "Maps AudioFocus Fix"
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
        }
        val status = TextView(this).apply {
            text = if (isActivated) {
                "Trạng thái: Đã kết nối Vector (gạt là ăn ngay)"
            } else {
                "Chưa kích hoạt trong Vector hoặc chưa khởi động lại máy sau khi cài bản mới."
            }
            setTextColor(if (isActivated) Color.parseColor("#2E7D32") else Color.parseColor("#C62828"))
            setPadding(0, dp(6), 0, dp(18))
        }
        root.addView(title)
        root.addView(status)

        // 2. Công tắc bật/tắt tổng
        val swEnabled = Switch(this).apply {
            text = "Bật chặn Audio Focus"
            isChecked = prefs?.getBoolean(Prefs.KEY_ENABLED, true) ?: true
            isEnabled = isActivated
            setPadding(0, dp(10), 0, dp(10))
            setOnCheckedChangeListener { _, checked ->
                prefs?.edit()?.putBoolean(Prefs.KEY_ENABLED, checked)?.apply()
            }
        }
        root.addView(swEnabled)

        // 3. Công tắc chọn chế độ Tầng 2 (System Framework)
        val swOnlyTarget = Switch(this).apply {
            text = "Tầng 2: Chỉ chặn gói mục tiêu"
            isChecked = prefs?.getBoolean(Prefs.KEY_ONLY_TARGET_IN_SYSTEM, true) ?: true
            isEnabled = isActivated
            setPadding(0, dp(10), 0, dp(4))
            setOnCheckedChangeListener { _, checked ->
                prefs?.edit()?.putBoolean(Prefs.KEY_ONLY_TARGET_IN_SYSTEM, checked)?.apply()
            }
        }
        val tvModeHint = TextView(this).apply {
            text = "BẬT: Chỉ chặn danh sách gói bên dưới.\nTẮT: Chặn rộng kiểu DisableAudioFocus (vẫn chừa cuộc gọi và báo thức)."
            textSize = 12f
            setPadding(0, 0, 0, dp(14))
        }
        root.addView(swOnlyTarget)
        root.addView(tvModeHint)

        // 4. Công tắc bật log soi gói lọt
        val swDebug = Switch(this).apply {
            text = "Ghi log soi tên gói trong Vector"
            isChecked = prefs?.getBoolean(Prefs.KEY_DEBUG_LOG, false) ?: false
            isEnabled = isActivated
            setPadding(0, dp(8), 0, dp(16))
            setOnCheckedChangeListener { _, checked ->
                prefs?.edit()?.putBoolean(Prefs.KEY_DEBUG_LOG, checked)?.apply()
            }
        }
        root.addView(swDebug)

        // 5. Ô nhập danh sách package mục tiêu (dùng cho Tầng 2)
        val tvTargetsLabel = TextView(this).apply {
            text = "Danh sách gói mục tiêu Tầng 2 (mỗi dòng 1 gói):"
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(4), 0, dp(6))
        }
        val etTargets = EditText(this).apply {
            setText(prefs?.getString(Prefs.KEY_TARGET_PACKAGES, Prefs.DEFAULT_TARGETS) ?: Prefs.DEFAULT_TARGETS)
            isEnabled = isActivated
            minLines = 4
            gravity = Gravity.TOP or Gravity.START
            hint = "com.google.android.apps.maps"
        }
        val btnSave = Button(this).apply {
            text = "Lưu danh sách gói"
            isEnabled = isActivated
            setOnClickListener {
                val cleaned = etTargets.text.toString()
                    .split('\n', ',')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                    .joinToString("\n")
                etTargets.setText(cleaned)
                prefs?.edit()?.putString(Prefs.KEY_TARGET_PACKAGES, cleaned)?.apply()
                Toast.makeText(this@MainActivity, "Đã lưu danh sách gói", Toast.LENGTH_SHORT).show()
            }
        }
        root.addView(tvTargetsLabel)
        root.addView(etTargets)
        root.addView(btnSave)

        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)
    }
}
