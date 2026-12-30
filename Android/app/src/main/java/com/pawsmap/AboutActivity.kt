package com.pawsmap

import android.graphics.Color
import android.os.Bundle
import android.text.util.Linkify
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar

class AboutActivity : AppCompatActivity() {
    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        supportActionBar?.hide()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#FDF9F7"))
        }

        val toolbar = Toolbar(this).apply {
            setBackgroundColor(Color.parseColor("#9E4758"))
            setTitleTextColor(Color.parseColor("#FDF9F7"))
            title = "About"
            navigationIcon = getDrawable(androidx.appcompat.R.drawable.abc_ic_ab_back_material)
            navigationContentDescription = "Back"
            navigationIcon?.setTint(Color.parseColor("#FDF9F7"))
            setNavigationOnClickListener {
                onBackPressedDispatcher.onBackPressed()
            }
        }
        root.addView(toolbar, LinearLayout.LayoutParams(-1, LinearLayout.LayoutParams.WRAP_CONTENT))

        val view = TextView(this).apply {
            textSize = 17f
            setPadding(48, 48, 48, 48)
            setTextColor(Color.parseColor("#231F20"))
            setLinkTextColor(Color.parseColor("#9E4758"))
            autoLinkMask = Linkify.WEB_URLS
            text = """PawsMap: Community Stray Animal Map

Group: RCDCDS2405A

DEVELOPERS 
1. ALEEYA SHAFIQAH SARAH BINTI MOHD AZRI [2024680844]
2. SITI ZULAIKHA BINTI MOHAMAD AMIN [2024222334]
3. NOOR AFIQAH BINTI NOOR AHMAD [2024806856]
4. FAKHIRA AINIE BINTI HAMDAN [2024645448]

© 2026 PawsMap Team. All rights reserved.

https://github.com/aleeya-sarah/PawsMap"""
        }

        val scroll = ScrollView(this).apply { addView(view) }
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        setContentView(root)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                finish()
            }
        })
    }
}