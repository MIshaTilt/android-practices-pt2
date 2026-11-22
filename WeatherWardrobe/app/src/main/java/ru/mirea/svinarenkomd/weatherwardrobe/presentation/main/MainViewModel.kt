package ru.mirea.svinarenkomd.weatherwardrobe.presentation.main

import android.util.Log
import androidx.lifecycle.LiveData
import androidx.lifecycle.MediatorLiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import ru.mirea.svinarenkomd.domain.models.ClothingItem
import ru.mirea.svinarenkomd.domain.models.RecognitionResult
import ru.mirea.svinarenkomd.domain.models.UserProfile
import ru.mirea.svinarenkomd.domain.models.WeatherInfo
import ru.mirea.svinarenkomd.domain.repository.AuthRepository
import ru.mirea.svinarenkomd.domain.repository.ClassifierRepository
import ru.mirea.svinarenkomd.domain.repository.ClothingRepository
import ru.mirea.svinarenkomd.domain.repository.UserRepository
import ru.mirea.svinarenkomd.domain.repository.WeatherRepository
import ru.mirea.svinarenkomd.domain.usecases.GetClothingCatalogUseCase
import ru.mirea.svinarenkomd.domain.usecases.GetClothingDetailsUseCase
import ru.mirea.svinarenkomd.domain.usecases.GetCurrentWeatherUseCase
import ru.mirea.svinarenkomd.domain.usecases.GetUserProfileUseCase
import ru.mirea.svinarenkomd.domain.usecases.GetUserWardrobeUseCase
import ru.mirea.svinarenkomd.domain.usecases.LogoutUseCase
import ru.mirea.svinarenkomd.domain.usecases.RecognizeClothingByPhotoUseCase
import ru.mirea.svinarenkomd.domain.usecases.RemoveClothingFromWardrobeUseCase
import ru.mirea.svinarenkomd.domain.usecases.SaveClothingToWardrobeUseCase
import ru.mirea.svinarenkomd.domain.usecases.SavePreferredCityUseCase
import ru.mirea.svinarenkomd.domain.usecases.UpdateClothingInWardrobeUseCase
import java.util.concurrent.Executors

enum class CatalogFilterMode {
    MY_WARDROBE_WEATHER,
    RECOMMENDATIONS,
    ALL_CATALOG
}

class MainViewModel(
    clothingRepository: ClothingRepository,
    weatherRepository: WeatherRepository,
    userRepository: UserRepository,
    authRepository: AuthRepository,
    classifierRepository: ClassifierRepository
) : ViewModel() {

    private val getCurrentWeatherUseCase = GetCurrentWeatherUseCase(weatherRepository)
    private val getClothingCatalogUseCase = GetClothingCatalogUseCase(clothingRepository)
    private val getClothingDetailsUseCase = GetClothingDetailsUseCase(clothingRepository)
    private val getUserWardrobeUseCase = GetUserWardrobeUseCase(clothingRepository)
    private val saveClothingToWardrobeUseCase = SaveClothingToWardrobeUseCase(clothingRepository)
    private val updateClothingInWardrobeUseCase = UpdateClothingInWardrobeUseCase(clothingRepository)
    private val removeClothingFromWardrobeUseCase = RemoveClothingFromWardrobeUseCase(clothingRepository)
    private val recognizeClothingByPhotoUseCase = RecognizeClothingByPhotoUseCase(classifierRepository)
    private val getUserProfileUseCase = GetUserProfileUseCase(userRepository)
    private val savePreferredCityUseCase = SavePreferredCityUseCase(userRepository)
    private val logoutUseCase = LogoutUseCase(authRepository)

    private val ioExecutor = Executors.newSingleThreadExecutor()

    private val _userProfileState = MutableLiveData<UserProfile>()
    val userProfileState: LiveData<UserProfile> = _userProfileState

    private val _weatherState = MutableLiveData<WeatherInfo>()
    val weatherState: LiveData<WeatherInfo> = _weatherState

    private val _isWeatherLoading = MutableLiveData(false)
    val isWeatherLoading: LiveData<Boolean> = _isWeatherLoading

    private val _filterMode = MutableLiveData(CatalogFilterMode.RECOMMENDATIONS)
    val filterMode: LiveData<CatalogFilterMode> = _filterMode

    private val _networkCatalogLiveData = MutableLiveData<List<ClothingItem>>()
    val networkCatalogState: LiveData<List<ClothingItem>> = _networkCatalogLiveData

    private val _roomWardrobeLiveData = MutableLiveData<List<ClothingItem>>()
    val roomWardrobeState: LiveData<List<ClothingItem>> = _roomWardrobeLiveData

    private val _recognitionState = MutableLiveData<RecognitionResult?>()
    val recognitionState: LiveData<RecognitionResult?> = _recognitionState

    private val _isScanning = MutableLiveData(false)
    val isScanning: LiveData<Boolean> = _isScanning

    private val _selectedClothingState = MutableLiveData<ClothingItem?>()
    val selectedClothingState: LiveData<ClothingItem?> = _selectedClothingState

    private val _actionStatusState = MutableLiveData<String>()
    val actionStatusState: LiveData<String> = _actionStatusState

    private val _navigateToWardrobeEvent = MutableLiveData(false)
    val navigateToWardrobeEvent: LiveData<Boolean> = _navigateToWardrobeEvent

    @Volatile
    private var isSavingItem = false

    val combinedWardrobeState = MediatorLiveData<List<ClothingItem>>()

    init {
        Log.d(TAG, "MainViewModel created")

        val mergeSources = {
            val networkList = _networkCatalogLiveData.value.orEmpty()
            val roomList = _roomWardrobeLiveData.value.orEmpty()
            val roomById = roomList.associateBy { it.id }
            val mode = _filterMode.value ?: CatalogFilterMode.RECOMMENDATIONS
            val currentTemp = _weatherState.value?.temperature

            val merged = mutableListOf<ClothingItem>()
            when (mode) {
                CatalogFilterMode.MY_WARDROBE_WEATHER -> {
                    roomList.forEach { roomItem ->
                        if (currentTemp == null || currentTemp in roomItem.minTemp..roomItem.maxTemp) {
                            merged.add(roomItem.copy(isFavorite = true))
                        }
                    }
                }
                CatalogFilterMode.RECOMMENDATIONS -> {
                    networkList.forEach { netItem ->
                        val savedOverride = roomById[netItem.id]
                        if (savedOverride != null) {
                            if (currentTemp == null || currentTemp in savedOverride.minTemp..savedOverride.maxTemp) {
                                merged.add(savedOverride.copy(isFavorite = true))
                            }
                        } else {
                            merged.add(netItem.copy(isFavorite = false))
                        }
                    }
                    roomList.forEach { roomItem ->
                        val matchesTemp = currentTemp == null || currentTemp in roomItem.minTemp..roomItem.maxTemp
                        if (matchesTemp && merged.none { it.id == roomItem.id }) {
                            merged.add(roomItem.copy(isFavorite = true))
                        }
                    }
                }
                CatalogFilterMode.ALL_CATALOG -> {
                    networkList.forEach { netItem ->
                        val savedOverride = roomById[netItem.id]
                        merged.add(savedOverride?.copy(isFavorite = true) ?: netItem.copy(isFavorite = false))
                    }
                    roomList.forEach { roomItem ->
                        if (merged.none { it.id == roomItem.id }) {
                            merged.add(roomItem.copy(isFavorite = true))
                        }
                    }
                }
            }
            combinedWardrobeState.value = merged
            _selectedClothingState.value?.let { currentSelected ->
                _selectedClothingState.value = roomById[currentSelected.id]?.copy(isFavorite = true)
                    ?: merged.find { it.id == currentSelected.id }
                    ?: currentSelected.copy(isFavorite = false)
            }
        }

        combinedWardrobeState.addSource(_networkCatalogLiveData) { mergeSources() }
        combinedWardrobeState.addSource(_roomWardrobeLiveData) { mergeSources() }
        combinedWardrobeState.addSource(_filterMode) { mergeSources() }
        combinedWardrobeState.addSource(_weatherState) { mergeSources() }

        val initialProfile = getUserProfileUseCase.execute()
        _userProfileState.value = initialProfile
        _filterMode.value = if (initialProfile.isAuthorized) {
            CatalogFilterMode.MY_WARDROBE_WEATHER
        } else {
            CatalogFilterMode.RECOMMENDATIONS
        }
        loadWeatherAndCatalog(initialProfile.preferredCity)
        _selectedClothingState.value = getClothingDetailsUseCase.execute(1)
    }

    fun selectClothingItem(item: ClothingItem) {
        val roomOverride = _roomWardrobeLiveData.value.orEmpty().find { it.id == item.id }
        _selectedClothingState.value = roomOverride?.copy(isFavorite = true)
            ?: item.copy(isFavorite = false)
    }

    fun setFilterMode(mode: CatalogFilterMode) {
        val isAuthorized = _userProfileState.value?.isAuthorized == true
        val resolvedMode = if (!isAuthorized && mode == CatalogFilterMode.MY_WARDROBE_WEATHER) {
            CatalogFilterMode.RECOMMENDATIONS
        } else {
            mode
        }
        if (_filterMode.value == resolvedMode) return
        _filterMode.value = resolvedMode
        val temp = _weatherState.value?.temperature ?: 14
        val onlyMatchingWeather = resolvedMode != CatalogFilterMode.ALL_CATALOG
        ioExecutor.execute {
            val items = getClothingCatalogUseCase.execute(temp, onlyMatchingWeather)
            _networkCatalogLiveData.postValue(items)
        }
    }

    fun loadWeatherAndCatalog(cityInput: String) {
        val city = cityInput.trim().ifEmpty { "Москва" }
        val profile = getUserProfileUseCase.execute()
        if (profile.isAuthorized) {
            savePreferredCityUseCase.execute(city)
        }
        val updatedProfile = getUserProfileUseCase.execute()
        _userProfileState.value = updatedProfile
        if (!updatedProfile.isAuthorized && _filterMode.value == CatalogFilterMode.MY_WARDROBE_WEATHER) {
            _filterMode.value = CatalogFilterMode.RECOMMENDATIONS
        }
        _isWeatherLoading.value = true

        val onlyMatchingWeather = _filterMode.value != CatalogFilterMode.ALL_CATALOG
        ioExecutor.execute {
            val weather = getCurrentWeatherUseCase.execute(city)
            val catalog = getClothingCatalogUseCase.execute(weather.temperature, onlyMatchingWeather)
            val wardrobe = if (updatedProfile.isAuthorized) {
                getUserWardrobeUseCase.execute()
            } else {
                emptyList()
            }
            _weatherState.postValue(weather)
            _networkCatalogLiveData.postValue(catalog)
            _roomWardrobeLiveData.postValue(wardrobe)
            _isWeatherLoading.postValue(false)
        }
    }

    fun refreshWeather() {
        val currentCity = _weatherState.value?.city
            ?: _userProfileState.value?.preferredCity
            ?: "Москва"
        loadWeatherAndCatalog(currentCity)
    }

    fun toggleWardrobeItem(item: ClothingItem) {
        val profile = getUserProfileUseCase.execute()
        if (!profile.isAuthorized) {
            _actionStatusState.value =
                "Режим Гостя: войдите в аккаунт, чтобы сохранять вещи в гардероб."
            return
        }
        ioExecutor.execute {
            if (item.isFavorite) {
                removeClothingFromWardrobeUseCase.execute(item.id)
                _roomWardrobeLiveData.postValue(getUserWardrobeUseCase.execute())
                _actionStatusState.postValue("Вещь «${item.name}» удалена из гардероба")
            } else {
                saveClothingToWardrobeUseCase.execute(item.copy(isFavorite = true))
                _roomWardrobeLiveData.postValue(getUserWardrobeUseCase.execute())
                _actionStatusState.postValue("Вещь «${item.name}» добавлена в гардероб!")
            }
        }
    }

    fun updateWardrobeItem(updatedItem: ClothingItem) {
        val profile = getUserProfileUseCase.execute()
        if (!profile.isAuthorized) {
            _actionStatusState.value =
                "Режим Гостя: войдите в аккаунт для редактирования вещей."
            return
        }
        val cleanName = updatedItem.name.trim()
        if (cleanName.isBlank()) return
        val sanitized = updatedItem.copy(
            name = cleanName,
            category = updatedItem.category.trim().ifEmpty { "Одежда" },
            minTemp = minOf(updatedItem.minTemp, updatedItem.maxTemp),
            maxTemp = maxOf(updatedItem.minTemp, updatedItem.maxTemp),
            description = updatedItem.description.trim(),
            isFavorite = true
        )
        ioExecutor.execute {
            updateClothingInWardrobeUseCase.execute(sanitized)
            _selectedClothingState.postValue(sanitized)
            _roomWardrobeLiveData.postValue(getUserWardrobeUseCase.execute())
            _actionStatusState.postValue("Вещь «${sanitized.name}» обновлена")
        }
    }

    fun recognizePhoto(imagePath: String) {
        val profile = getUserProfileUseCase.execute()
        if (!profile.isAuthorized) {
            _actionStatusState.value =
                "ИИ-сканер TFLite доступен только авторизованным пользователям."
            return
        }
        _isScanning.value = true
        ioExecutor.execute {
            val result = recognizeClothingByPhotoUseCase.execute(imagePath)
            _recognitionState.postValue(result)
            _isScanning.postValue(false)
            if (result.isClothingDetected) {
                _actionStatusState.postValue(
                    "TFLite: ${result.recognizedLabel} (${(result.confidence * 100).toInt()}%)"
                )
            } else {
                _actionStatusState.postValue(
                    "Одежда не определена (${result.rawModelLabel})"
                )
            }
        }
    }

    fun saveRecognizedItemToWardrobe(
        customName: String? = null,
        customCategory: String? = null,
        customMinTemp: Int? = null,
        customMaxTemp: Int? = null,
        persistedImageUri: String? = null
    ) {
        if (isSavingItem) return
        val profile = getUserProfileUseCase.execute()
        if (!profile.isAuthorized) {
            _actionStatusState.value =
                "Режим Гостя: войдите в аккаунт для сохранения распознанной вещи."
            return
        }
        val recognition = _recognitionState.value
        if (recognition == null) {
            _actionStatusState.value = "Сначала выберите или сфотографируйте вещь для распознавания"
            return
        }
        isSavingItem = true
        val resolvedName = customName?.trim().orEmpty().ifEmpty { recognition.recognizedLabel }
        val resolvedCategory = customCategory?.trim().orEmpty().ifEmpty { recognition.suggestedCategory }
        val rawMin = customMinTemp ?: recognition.suggestedMinTemp
        val rawMax = customMaxTemp ?: recognition.suggestedMaxTemp
        val resolvedMinTemp = minOf(rawMin, rawMax)
        val resolvedMaxTemp = maxOf(rawMin, rawMax)
        val resolvedImage = persistedImageUri?.takeIf { it.isNotBlank() } ?: recognition.imageUri
        val generatedId = 1000 + (System.currentTimeMillis() % 100000L).toInt()
        val topNote = recognition.topPredictions.firstOrNull()?.let { " (TFLite: $it)" } ?: ""
        val newItem = ClothingItem(
            id = generatedId,
            name = resolvedName,
            category = resolvedCategory,
            minTemp = resolvedMinTemp,
            maxTemp = resolvedMaxTemp,
            imageUrl = resolvedImage,
            description = "Добавлено через ИИ-сканер EfficientNet-Lite0$topNote.",
            isFavorite = true
        )
        ioExecutor.execute {
            try {
                saveClothingToWardrobeUseCase.execute(newItem)
                _roomWardrobeLiveData.postValue(getUserWardrobeUseCase.execute())
                _recognitionState.postValue(null)
                _navigateToWardrobeEvent.postValue(true)
                _actionStatusState.postValue("Вещь «${newItem.name}» сохранена в гардероб!")
            } finally {
                isSavingItem = false
            }
        }
    }

    fun consumeNavigateToWardrobe() {
        if (_navigateToWardrobeEvent.value == true) {
            _navigateToWardrobeEvent.value = false
        }
    }

    fun logout() {
        logoutUseCase.execute()
        _userProfileState.value = getUserProfileUseCase.execute()
        _filterMode.value = CatalogFilterMode.RECOMMENDATIONS
        _roomWardrobeLiveData.value = emptyList()
        _recognitionState.value = null
    }

    fun consumeActionStatus() {
        if (!_actionStatusState.value.isNullOrEmpty()) {
            _actionStatusState.value = ""
        }
    }

    override fun onCleared() {
        Log.d(TAG, "MainViewModel cleared")
        ioExecutor.shutdown()
        super.onCleared()
    }

    companion object {
        private const val TAG = "MainViewModel"
    }
}
