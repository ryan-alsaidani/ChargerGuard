package com.ryan.chargerguard

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import android.graphics.Typeface
import android.graphics.Color

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var toggle: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestNotificationPermission()
        buildUi()
        if (GuardState.isArmed(this)) GuardService.start(this)
    }

    private fun buildUi() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 40, 32, 40)
            setBackgroundColor(Color.rgb(15, 17, 25))
        }
        val title = TextView(this).apply {
            text = "ChargerGuard"
            textSize = 30f
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        status = TextView(this).apply {
            textSize = 17f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 28, 0, 28)
        }
        toggle = Button(this).apply {
            textSize = 20f
            setOnClickListener { if (GuardState.isArmed(this@MainActivity)) requestDisarm() else requestArm() }
        }
        val hint = TextView(this).apply {
            text = "فعّل الحماية قبل تسليم الهاتف. تبدأ مراقبة الشاحن عند أول توصيل."
            textSize = 14f
            setTextColor(Color.LTGRAY)
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 0)
        }
        layout.addView(title)
        layout.addView(status)
        layout.addView(toggle)
        layout.addView(hint)
        setContentView(layout)
        refresh()
    }

    private fun refresh() {
        val armed = GuardState.isArmed(this)
        status.text = when {
            GuardState.isAlarm(this) -> "⚠ الإنذار نشط"
            GuardState.isMonitoring(this) -> "الحماية مفعّلة — مراقبة الشاحن"
            armed -> "الحماية مفعّلة — بانتظار أول توصيل للشاحن"
            else -> "الحماية متوقفة"
        }
        toggle.text = if (armed) "OFF — إيقاف الحماية" else "ON — تفعيل الحماية"
    }

    private fun requestArm() {
        if (!Security.hasPassword(this)) {
            passwordDialog("أنشئ كلمة سر لا تنساها", true) { pass ->
                Security.setPassword(this, pass)
                GuardState.arm(this)
                GuardService.start(this)
                refresh()
            }
        } else {
            passwordDialog("أدخل كلمة السر لتفعيل الحماية", false) { pass ->
                if (Security.verify(this, pass)) {
                    GuardState.arm(this)
                    GuardService.start(this)
                    refresh()
                } else toast("كلمة السر غير صحيحة")
            }
        }
    }

    private fun requestDisarm() {
        passwordDialog("أدخل كلمة السر لإيقاف الحماية", false) { pass ->
            if (Security.verify(this, pass)) {
                GuardState.disarm(this)
                GuardService.stop(this)
                refresh()
            } else toast("كلمة السر غير صحيحة")
        }
    }

    private fun passwordDialog(message: String, create: Boolean, onValid: (String) -> Unit) {
        val input = EditText(this).apply {
            inputType = 129
            hint = "كلمة السر"
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(40, 8, 40, 0)
            addView(input)
        }
        AlertDialog.Builder(this)
            .setTitle(message)
            .setView(box)
            .setCancelable(false)
            .setPositiveButton(if (create) "حفظ وتفعيل" else "تأكيد", null)
            .setNegativeButton("إلغاء", null)
            .create().also { dialog ->
                dialog.setOnShowListener {
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                        val pass = input.text.toString()
                        if (pass.length < 4) {
                            input.error = "استخدم 4 أحرف أو أرقام على الأقل"
                        } else {
                            dialog.dismiss()
                            onValid(pass)
                        }
                    }
                }
                dialog.show()
            }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 9)
        }
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refresh()
    }
}
