package ru.mirea.svinarenkomd.weatherwardrobe.presentation.auth

import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import ru.mirea.svinarenkomd.domain.models.UserProfile
import ru.mirea.svinarenkomd.domain.repository.AuthRepository
import ru.mirea.svinarenkomd.domain.repository.UserRepository
import ru.mirea.svinarenkomd.domain.usecases.GetUserProfileUseCase
import ru.mirea.svinarenkomd.domain.usecases.LoginUseCase
import ru.mirea.svinarenkomd.domain.usecases.LogoutUseCase
import ru.mirea.svinarenkomd.domain.usecases.RegisterUseCase

class AuthViewModel(
    authRepository: AuthRepository,
    userRepository: UserRepository
) : ViewModel() {

    private val loginUseCase = LoginUseCase(authRepository)
    private val registerUseCase = RegisterUseCase(authRepository)
    private val logoutUseCase = LogoutUseCase(authRepository)
    private val getUserProfileUseCase = GetUserProfileUseCase(userRepository)

    private val _userProfileState = MutableLiveData<UserProfile>()
    val userProfileState: LiveData<UserProfile> = _userProfileState

    private val _authMessageState = MutableLiveData<String>()
    val authMessageState: LiveData<String> = _authMessageState

    private val _isLoadingState = MutableLiveData(false)
    val isLoadingState: LiveData<Boolean> = _isLoadingState

    private val _navigateToMainEvent = MutableLiveData(false)
    val navigateToMainEvent: LiveData<Boolean> = _navigateToMainEvent

    init {
        Log.d(TAG, "AuthViewModel created")
        refreshProfile()
    }

    fun refreshProfile() {
        _userProfileState.value = getUserProfileUseCase.execute()
    }

    fun login(email: String, password: String) {
        val cleanEmail = email.trim()
        if (!validateCredentials(cleanEmail, password)) return

        _isLoadingState.value = true
        _authMessageState.value = "Выполняется вход..."
        loginUseCase.execute(cleanEmail, password) { success, message ->
            _isLoadingState.postValue(false)
            _authMessageState.postValue(message)
            _userProfileState.postValue(getUserProfileUseCase.execute())
            if (success) {
                _navigateToMainEvent.postValue(true)
            }
        }
    }

    fun register(email: String, password: String) {
        val cleanEmail = email.trim()
        if (!validateCredentials(cleanEmail, password)) return

        _isLoadingState.value = true
        _authMessageState.value = "Создание аккаунта..."
        registerUseCase.execute(cleanEmail, password) { success, message ->
            _isLoadingState.postValue(false)
            _authMessageState.postValue(message)
            _userProfileState.postValue(getUserProfileUseCase.execute())
            if (success) {
                _navigateToMainEvent.postValue(true)
            }
        }
    }

    fun continueAsGuest() {
        logoutUseCase.execute()
        refreshProfile()
        _authMessageState.value = "Вход в режиме Гостя"
        _navigateToMainEvent.value = true
    }

    fun onNavigatedToMain() {
        _navigateToMainEvent.value = false
    }

    private fun validateCredentials(email: String, password: String): Boolean {
        if (email.isBlank() || !email.contains("@")) {
            _authMessageState.value = "Введите корректный адрес электронной почты"
            return false
        }
        if (password.length < 6) {
            _authMessageState.value = "Пароль должен содержать не менее 6 символов"
            return false
        }
        return true
    }

    override fun onCleared() {
        Log.d(TAG, "AuthViewModel cleared")
        super.onCleared()
    }

    companion object {
        private const val TAG = "AuthViewModel"
    }
}
