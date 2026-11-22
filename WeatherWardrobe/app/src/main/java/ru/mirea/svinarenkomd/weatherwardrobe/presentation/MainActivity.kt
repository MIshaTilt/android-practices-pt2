package ru.mirea.svinarenkomd.weatherwardrobe.presentation

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.NavigationUI
import ru.mirea.svinarenkomd.weatherwardrobe.R
import ru.mirea.svinarenkomd.weatherwardrobe.databinding.ActivityMainBinding
import ru.mirea.svinarenkomd.weatherwardrobe.presentation.main.MainViewModel
import ru.mirea.svinarenkomd.weatherwardrobe.presentation.main.ViewModelFactory

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var mainViewModel: MainViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Отключаем встроенные отступы BottomNavigationView, чтобы их обрабатывал контейнер
        ViewCompat.setOnApplyWindowInsetsListener(binding.navView) { _, _ ->
            WindowInsetsCompat.CONSUMED
        }

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { root, insets ->
            val topBars = insets.getInsets(
                WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())

            root.setPadding(navBars.left, topBars.top, navBars.right, ime.bottom)
            binding.bottomNavContainer.setPadding(
                0,
                0,
                0,
                if (ime.bottom > 0) 0 else navBars.bottom
            )
            WindowInsetsCompat.CONSUMED
        }

        Log.d(TAG, "MainActivity created")

        mainViewModel = ViewModelProvider(
            this,
            ViewModelFactory(this)
        ).get(MainViewModel::class.java)

        val navHostFragment =
            supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        val navController = navHostFragment.navController
        NavigationUI.setupWithNavController(binding.navView, navController)

        mainViewModel.actionStatusState.observe(this) { statusMsg ->
            if (statusMsg.isNotBlank()) {
                Toast.makeText(this, statusMsg, Toast.LENGTH_SHORT).show()
                mainViewModel.consumeActionStatus()
            }
        }
    }

    companion object {
        private const val TAG = "MainActivity"
    }
}
