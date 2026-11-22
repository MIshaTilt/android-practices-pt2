package ru.mirea.svinarenkomd.weatherwardrobe.presentation.auth

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.ViewModelProvider
import ru.mirea.svinarenkomd.weatherwardrobe.databinding.ActivityAuthBinding
import ru.mirea.svinarenkomd.weatherwardrobe.presentation.MainActivity
import ru.mirea.svinarenkomd.weatherwardrobe.presentation.main.ViewModelFactory

class AuthActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAuthBinding
    private lateinit var authViewModel: AuthViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        authViewModel = ViewModelProvider(
            this,
            ViewModelFactory(this)
        ).get(AuthViewModel::class.java)

        if (authViewModel.userProfileState.value?.isAuthorized == true) {
            Log.d(TAG, "Active session detected, redirecting to MainActivity")
            openMainAndFinish()
            return
        }

        binding = ActivityAuthBinding.inflate(layoutInflater)
        setContentView(binding.root)

        Log.d(TAG, "AuthActivity created")

        authViewModel.userProfileState.observe(this) { profile ->
            if (profile.isAuthorized) {
                binding.textViewAuthStatus.text =
                    "Вы вошли как ${profile.email} · Город: ${profile.preferredCity}"
                binding.buttonContinueToMain.visibility = View.VISIBLE
            } else {
                binding.textViewAuthStatus.text =
                    "Войдите в аккаунт для синхронизации личного гардероба и ИИ-сканера"
                binding.buttonContinueToMain.visibility = View.GONE
            }
        }

        authViewModel.isLoadingState.observe(this) { isLoading ->
            val enabled = !isLoading
            binding.buttonLogin.isEnabled = enabled
            binding.buttonRegister.isEnabled = enabled
            binding.buttonGuest.isEnabled = enabled
        }

        authViewModel.authMessageState.observe(this) { message ->
            if (message.isNotBlank()) {
                binding.textViewAuthStatus.text = message
                Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
            }
        }

        authViewModel.navigateToMainEvent.observe(this) { shouldNavigate ->
            if (shouldNavigate == true) {
                authViewModel.onNavigatedToMain()
                openMainAndFinish()
            }
        }

        binding.buttonLogin.setOnClickListener {
            val email = binding.editTextEmail.text.toString().trim()
            val password = binding.editTextPassword.text.toString()
            authViewModel.login(email, password)
        }

        binding.buttonRegister.setOnClickListener {
            val email = binding.editTextEmail.text.toString().trim()
            val password = binding.editTextPassword.text.toString()
            authViewModel.register(email, password)
        }

        binding.buttonContinueToMain.setOnClickListener {
            openMainAndFinish()
        }

        binding.buttonGuest.setOnClickListener {
            authViewModel.continueAsGuest()
        }
    }

    private fun openMainAndFinish() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    companion object {
        private const val TAG = "AuthActivity"
    }
}
