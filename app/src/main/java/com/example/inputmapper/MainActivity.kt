package com.example.inputmapper

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.example.inputmapper.databinding.ActivityMainBinding
import com.example.inputmapper.input.InputEventHub
import com.example.inputmapper.ui.editor.EditorFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val inputHub by lazy { InputEventHub.getInstance() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setSupportActionBar(binding.toolbar)

        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        val navController = navHostFragment.navController

        // BottomNavigationView supports a maximum of five destinations.
        // Secondary destinations (Macros and Settings) live in the toolbar overflow menu.
        binding.bottomNav.setupWithNavController(navController)
        binding.toolbar.inflateMenu(R.menu.main_toolbar_menu)
        binding.toolbar.setOnMenuItemClickListener { item ->
            when (item.itemId) {
                R.id.macrosFragment -> {
                    navController.navigate(R.id.macrosFragment)
                    true
                }
                R.id.settingsFragment -> {
                    navController.navigate(R.id.settingsFragment)
                    true
                }
                else -> false
            }
        }

        navController.addOnDestinationChangedListener { _, destination, _ ->
            binding.toolbar.title = destination.label
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        // Editor key-capture takes priority
        val navHost = supportFragmentManager.findFragmentById(R.id.nav_host_fragment)
        val current = navHost?.childFragmentManager?.primaryNavigationFragment
        if (current is EditorFragment && current.handleKeyEvent(event)) {
            return true
        }
        // System-wide key events are supplied by GlobalKeyCaptureService when
        // the user enables it. Avoid publishing duplicate events here.
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        inputHub.onGenericMotionEvent(event)
        return super.dispatchGenericMotionEvent(event)
    }
}
