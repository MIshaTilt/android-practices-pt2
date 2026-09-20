# Практическая работа № 3
### MVVM: ViewModel, LiveData, MediatorLiveData

## Слои после внедрения MVVM

Зависимости направлены внутрь: `Activity` больше не вызывает `UseCase` и не инстанцирует репозитории напрямую. Этим занимается `ViewModelFactory`, а `ViewModel` оперирует только `UseCase`-классами из `:domain` и публикует состояние через `LiveData`.

```mermaid
flowchart LR
  subgraph presentation["app (presentation)"]
    UI["Activity"]
    VM["ViewModel"]
    F["ViewModelFactory"]
  end
  subgraph domain["domain"]
    UC["UseCase"]
    M["Model"]
    RI["Repository Interface"]
  end
  subgraph data["data"]
    IMPL["RepositoryImpl"]
    SRC["SharedPrefs / Room / NetworkApi"]
  end
  UI -->|observe LiveData| VM
  UI --> F
  F --> VM
  F --> IMPL
  VM --> UC
  UC --> RI
  UC --> M
  IMPL -. implements .-> RI
  IMPL --> SRC
```

---

## 1. MovieProject: ViewModel и LiveData

Экран `MovieProject` визуально остался прежним, но вся работа с `SaveFilmToFavoriteUseCase` и `GetFavoriteFilmUseCase` перенесена в [`MainViewModel`](MovieProject/app/src/main/java/ru/mirea/svinarenkomd/movieproject/presentation/MainViewModel.kt).

### Скриншоты

<p align="center">
  <img src="docs/practice3/movieproject-empty.png" alt="MovieProject: стартовое состояние" width="240"/>
  <img src="docs/practice3/movieproject-get.png" alt="MovieProject: отображение фильма из LiveData" width="240"/>
</p>

<p align="center">
  <sub>Слева — старт до вызова методов ViewModel (<code>Нет данных!</code>). Справа — после нажатия «Отобразить любимый фильм» текст пришёл через <code>LiveData</code>.</sub>
</p>

### `MainViewModel` и `ViewModelFactory`

```kotlin
class MainViewModel(
    private val movieRepository: MovieRepository
) : ViewModel() {

    private val favoriteMovie = MutableLiveData<String>()

    init {
        Log.d(MainViewModel::class.java.simpleName, "MainViewModel created")
    }

    fun getFavoriteMovie(): MutableLiveData<String> = favoriteMovie

    fun setText(movie: Movie) {
        val result = SaveFilmToFavoriteUseCase(movieRepository).execute(movie)
        favoriteMovie.value = result.toString()
    }

    fun getText() {
        val movie = GetFavoriteFilmUseCase(movieRepository).execute()
        favoriteMovie.value = String.format("My favorite movie is %s", movie.name)
    }

    override fun onCleared() {
        Log.d(MainViewModel::class.java.simpleName, "MainViewModel cleared")
        super.onCleared()
    }
}
```

[`ViewModelFactory`](MovieProject/app/src/main/java/ru/mirea/svinarenkomd/movieproject/presentation/ViewModelFactory.kt) принимает `Context`, инициализирует `SharedPrefMovieStorage` и `MovieRepositoryImpl` и передаёт репозиторий в `MainViewModel`:

```kotlin
class ViewModelFactory(
    private val context: Context
) : ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val sharedPrefMovieStorage: MovieStorage = SharedPrefMovieStorage(context)
        val movieRepository: MovieRepository = MovieRepositoryImpl(sharedPrefMovieStorage)
        return MainViewModel(movieRepository) as T
    }
}
```

### Поворот экрана и жизненный цикл

`MainActivity` получает `MainViewModel` через `ViewModelProvider(this, ViewModelFactory(this)).get(MainViewModel::class.java)`. При смене ориентации экрана Activity пересоздаётся, но `ViewModel` сохраняет `favoriteMovie`, поэтому надпись не сбрасывается.

<p align="center">
  <img src="docs/practice3/movieproject-rotate.png" alt="MovieProject: поворот экрана с сохранением LiveData" width="520"/>
</p>

<p align="center">
  <sub>Альбомная ориентация после поворота: значение «My favorite movie is Interstellar» восстановлено из <code>LiveData</code> без повторного чтения из <code>SharedPreferences</code>.</sub>
</p>

---

## 2. WeatherWardrobe: ViewModel на экранах

В `WeatherWardrobe` появились два `ViewModel` и единая фабрика [`ViewModelFactory`](WeatherWardrobe/app/src/main/java/ru/mirea/svinarenkomd/weatherwardrobe/presentation/main/ViewModelFactory.kt):

- [`AuthViewModel`](WeatherWardrobe/app/src/main/java/ru/mirea/svinarenkomd/weatherwardrobe/presentation/auth/AuthViewModel.kt) — инкапсулирует `LoginUseCase`, `RegisterUseCase`, `LogoutUseCase`, `GetUserProfileUseCase`, а также `LiveData`-состояния `userProfileState`, `authMessageState`, `isLoadingState` и `navigateToMainEvent`.
- [`MainViewModel`](WeatherWardrobe/app/src/main/java/ru/mirea/svinarenkomd/weatherwardrobe/presentation/main/MainViewModel.kt) — инкапсулирует загрузку погоды, каталога, гардероба из `Room` и ИИ-сканер.

```kotlin
class ViewModelFactory(context: Context) : ViewModelProvider.Factory {
    private val appContext: Context = context.applicationContext

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        val userStorage = SharedPrefUserStorage(appContext)
        val clothingStorage = RoomClothingStorage(appContext)
        val networkApi = NetworkApi()
        ...
        return when {
            modelClass.isAssignableFrom(MainViewModel::class.java) -> MainViewModel(...) as T
            modelClass.isAssignableFrom(AuthViewModel::class.java) -> AuthViewModel(...) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
```

---

## 3. MediatorLiveData: сеть и БД Room

В `MainViewModel` (`WeatherWardrobe`) определены раздельные `LiveData` для сетевой части (`_networkCatalogLiveData`) и локальной БД (`_roomWardrobeLiveData`). Объект `MediatorLiveData` — `combinedWardrobeState` (а на этапе Пр. 3 дополнительно `dashboardTextState`) — подписан на оба источника и автоматически пересчитывает итоговый список/сводку при обновлении любого из них:

```kotlin
val combinedWardrobeState = MediatorLiveData<List<ClothingItem>>()

init {
    val mergeSources = {
        val networkList = _networkCatalogLiveData.value.orEmpty()
        val roomList = _roomWardrobeLiveData.value.orEmpty()
        val roomIds = roomList.map { it.id }.toSet()

        val merged = mutableListOf<ClothingItem>()
        networkList.forEach { netItem ->
            merged.add(netItem.copy(isFavorite = netItem.id in roomIds))
        }
        roomList.forEach { roomItem ->
            if (merged.none { it.id == roomItem.id }) {
                merged.add(roomItem.copy(isFavorite = true))
            }
        }
        combinedWardrobeState.value = merged
    }

    combinedWardrobeState.addSource(_networkCatalogLiveData) { mergeSources() }
    combinedWardrobeState.addSource(_roomWardrobeLiveData) { mergeSources() }
}
```

### Скриншоты (сборка этапа Пр. 3)

<p align="center">
  <img src="docs/practice3/weatherwardrobe-mvvm.png" alt="WeatherWardrobe: MediatorLiveData в портретной ориентации" width="240"/>
  <img src="docs/practice3/weatherwardrobe-rotate.png" alt="WeatherWardrobe: сохранение состояния после поворота экрана" width="460"/>
</p>

<p align="center">
  <sub>Сборка этапа Пр. 3. Слева — сохранение ветровки в <code>Room</code> и пересчёт <code>MediatorLiveData</code> (Сеть + БД <code>Room</code>). Справа — поворот в альбомную ориентацию: состояние <code>MainViewModel</code> сохранилось без повторного запроса.</sub>
</p>
