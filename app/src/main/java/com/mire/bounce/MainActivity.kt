package com.mire.bounce

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.WindowManager

class MainActivity : Activity() {

    private var gameView: GameView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val v = GameView(this, onQuit = { runOnUiThread { finish() } })
        gameView = v
        setContentView(v)
    }

    override fun onPause() {
        super.onPause()
        gameView?.onActivityPause()
    }

    override fun onResume() {
        super.onResume()
        gameView?.onActivityResume()
    }

    override fun onDestroy() {
        super.onDestroy()
        gameView?.onActivityDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        val v = gameView
        if (v != null && v.handleBack()) return
        super.onBackPressed()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemUi()
    }

    @Suppress("DEPRECATION")
    private fun hideSystemUi() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
            )
    }
}
