package com.saiesh.tele.app

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.saiesh.tele.R
import com.saiesh.tele.domain.model.AuthStep
import com.saiesh.tele.presentation.auth.AuthFragment
import com.saiesh.tele.presentation.auth.AuthViewModel
import com.saiesh.tele.presentation.media.BrowseFragment
import kotlinx.coroutines.launch

private const val EXIT_HINT_DELAY_MS = 2_000L

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        setupExitHandler()
        if (savedInstanceState == null) {
            supportFragmentManager
                .beginTransaction()
                .replace(R.id.main_browse_fragment, AuthFragment())
                .commitNow()
        }
        val authViewModel = ViewModelProvider(this)[AuthViewModel::class.java]
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                authViewModel.uiState.collect { state ->
                    val current = supportFragmentManager.findFragmentById(R.id.main_browse_fragment)
                    if (state.step == AuthStep.Authorized) {
                        if (current !is BrowseFragment) {
                            showBrowse()
                        }
                    } else if (state.step != AuthStep.Loading && current !is AuthFragment) {
                        supportFragmentManager.popBackStack()
                        supportFragmentManager
                            .beginTransaction()
                            .replace(R.id.main_browse_fragment, AuthFragment())
                            .commitAllowingStateLoss()
                    }
                }
            }
        }
    }

    fun showBrowse() {
        val current = supportFragmentManager.findFragmentById(R.id.main_browse_fragment)
        if (current !is BrowseFragment) {
            supportFragmentManager
                .beginTransaction()
                .replace(R.id.main_browse_fragment, BrowseFragment())
                .commitAllowingStateLoss()
        }
    }

    private var exitCallback: OnBackPressedCallback? = null

    private fun setupExitHandler() {
        if (exitCallback != null) return
        var waitingForExit = false
        val handler = Handler(Looper.getMainLooper())
        exitCallback =
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    val fragment = supportFragmentManager.findFragmentById(R.id.main_browse_fragment)
                    if (fragment is BrowseFragment) {
                        if (fragment.isShowingHeaders()) {
                            if (waitingForExit) {
                                finish()
                                return
                            }
                            waitingForExit = true
                            Toast
                                .makeText(this@MainActivity, R.string.toast_press_back_again, Toast.LENGTH_SHORT)
                                .show()
                            handler.removeCallbacksAndMessages(null)
                            handler.postDelayed({ waitingForExit = false }, EXIT_HINT_DELAY_MS)
                            return
                        }
                    }
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        onBackPressedDispatcher.addCallback(this, exitCallback!!)
    }
}
