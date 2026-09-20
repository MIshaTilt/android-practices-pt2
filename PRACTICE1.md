# Практическая работа № 1
### Clean Architecture в Android

## Слои

Зависимости направлены строго **внутрь** (к `domain`). Экран (`presentation`) вызывает `UseCase`, `UseCase` работает через интерфейс репозитория, а его реализация и работа с Android `Context` и `SharedPreferences` изолированы в слое `data`.

```mermaid
flowchart LR
  subgraph presentation["presentation"]
    UI["MainActivity"]
  end
  subgraph domain["domain"]
    UC["UseCase"]
    M["Entity / Model"]
    RI["Repository<br/>(интерфейс)"]
  end
  subgraph data["data"]
    IMPL["RepositoryImpl"]
    SRC["SharedPreferences<br/>или заглушка"]
  end
  UI --> UC
  UC --> RI
  UC --> M
  IMPL -. implements .-> RI
  IMPL --> SRC
```

| Слой | Содержимое | Зависимости |
|---|---|---|
| `presentation` | `MainActivity`, XML-разметка | `domain` (плюс создание `*Impl` в `Activity`, как в методичке) |
| `domain` | Сущности, `UseCase`, интерфейсы репозиториев | ни от кого (чистый Kotlin) |
| `data` | `*RepositoryImpl`, `SharedPreferences`, тестовые данные | `domain` |

---

## 1. Проектирование WeatherWardrobe

**WeatherWardrobe** — умный гардероб по погоде. **Гость** может просматривать текущую погоду (для Москвы по умолчанию), каталог рекомендованной одежды с фото и карточку конкретной вещи. **Авторизованный пользователь** наследует возможности гостя и дополнительно меняет город прогноза, ведёт личный гардероб (БД) и распознаёт одежду по фото через TensorFlow Lite.

Исходные диаграммы выполнены в `draw.io`:
- Use Case диаграмма: [`use_case_weather_wardrobe.drawio`](practices/diagrams_pr1/use_case_weather_wardrobe.drawio)
- Декомпозиция экранов и слоёв: [`layers_decomposition_weather_wardrobe.drawio`](practices/diagrams_pr1/layers_decomposition_weather_wardrobe.drawio)

### Акторы и сценарии (Use Cases)

```mermaid
flowchart LR
  Guest(["👤 Гость"])
  AuthUser(["👤 Авторизованный пользователь"])
  AuthUser -- "Обобщение" --> Guest

  subgraph System["Система: WeatherWardrobe"]
    direction TB
    UC1(["Авторизоваться (Login)"])
    UC2(["Зарегистрироваться (Register)"])
    UC3(["Просмотреть текущую погоду (JSON)"])
    UC4(["Просмотреть список одежды с фото"])
    UC5(["Подобрать одежду под температуру"])
    UC6(["Просмотреть страницу вещи"])
    UC7(["Просмотреть профиль"])
    UC8(["Изменить город в профиле"])
    UC9(["Просмотреть личный гардероб (БД)"])
    UC10(["Сохранить вещь в гардероб (БД)"])
    UC11(["Удалить вещь из гардероба (БД)"])
    UC12(["Распознать одежду по фото (TFLite)"])
  end

  Guest --- UC1
  Guest --- UC2
  Guest --- UC3
  Guest --- UC4
  Guest --- UC7

  AuthUser --- UC8
  AuthUser --- UC9
  AuthUser --- UC10
  AuthUser --- UC11
  AuthUser --- UC12

  UC5 -. "<<include>>" .-> UC3
  UC5 -. "<<extend>>" .-> UC4
  UC6 -. "<<extend>>" .-> UC4
  UC12 -. "<<extend>>" .-> UC10
```

### Декомпозиция по экранам

| Экран | Доступ | Основные Use Cases |
|---|---|---|
| Вход / Регистрация (`AuthActivity`) | Все | `LoginUseCase`, `RegisterUseCase`, `LogoutUseCase` |
| Каталог и Погода (`CatalogFragment`) | Все | `GetCurrentWeatherUseCase`, `GetClothingCatalogUseCase` |
| Детали вещи (`ClothingDetailsFragment`) | Все; сохранение — после входа | `GetClothingDetailsUseCase`, `SaveClothingToWardrobeUseCase` |
| Мой гардероб (`WardrobeFragment`) | Авторизованный | `GetUserWardrobeUseCase`, `RemoveClothingFromWardrobeUseCase` |
| ИИ-сканер (`AiScannerFragment`) | Авторизованный | `RecognizeClothingByPhotoUseCase`, `SaveClothingToWardrobeUseCase` |
| Профиль (`ProfileFragment`) | Все (разные права) | `GetUserProfileUseCase`, `SavePreferredCityUseCase` |

---

## 2. MovieProject

Учебный проект из § 2 методических указаний ([`MovieProject/`](MovieProject/)). На этапе Практики № 1 все три пакета (`presentation`, `domain`, `data`) находились внутри одного модуля, а в Практике № 2 проект был разделён на независимые Gradle-модули `:app`, `:domain` и `:data`.

```
MovieProject (этап Пр. 1, пакет ru.mirea.svinarenkomd.movieproject)
├── presentation/
│   └── MainActivity.kt
├── domain/
│   ├── models/Movie.kt
│   ├── repository/MovieRepository.kt
│   └── usecases/
│       ├── GetFavoriteFilmUseCase.kt
│       └── SaveFilmToFavoriteUseCase.kt
└── data/repository/
    └── MovieRepositoryImpl.kt
```

### Скриншоты

<p align="center">
  <img src="docs/practice1/movieproject-empty.png" alt="MovieProject: старт — Нет данных!" width="240"/>
  <img src="docs/practice1/movieproject-save.png" alt="MovieProject: сохранение фильма Interstellar" width="240"/>
  <img src="docs/practice1/movieproject-get.png" alt="MovieProject: чтение сохранённого фильма" width="240"/>
</p>

<p align="center">
  <sub>Слева — первый запуск («Нет данных!»). В центре — сохранение фильма «Interstellar» (<code>true</code>). Справа — чтение из <code>SharedPreferences</code> (<code>My favorite movie is Interstellar</code>).</sub>
</p>

### Разметка `activity_main.xml`

Идентификаторы элементов соответствуют заданию: `textViewMovie`, `buttonGetMovie`, `editTextMovie`, `buttonSaveMovie`.

```xml
<androidx.constraintlayout.widget.ConstraintLayout
    xmlns:android="http://schemas.android.com/apk/res/android"
    xmlns:app="http://schemas.android.com/apk/res-auto"
    android:id="@+id/main"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:padding="24dp">

    <TextView
        android:id="@+id/textViewMovie"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_marginTop="120dp"
        android:text="@string/no_data"
        android:textSize="18sp"
        app:layout_constraintEnd_toEndOf="parent"
        app:layout_constraintStart_toStartOf="parent"
        app:layout_constraintTop_toTopOf="parent" />

    <Button
        android:id="@+id/buttonGetMovie"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_marginTop="24dp"
        android:text="@string/show_favorite_movie" ... />

    <EditText
        android:id="@+id/editTextMovie"
        android:layout_width="240dp"
        android:layout_height="wrap_content"
        android:layout_marginTop="36dp"
        android:hint="@string/fill_me_hint" ... />

    <Button
        android:id="@+id/buttonSaveMovie"
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_marginTop="24dp"
        android:text="@string/save_favorite_movie" ... />
</androidx.constraintlayout.widget.ConstraintLayout>
```

### Слой `domain`

Модель, интерфейс репозитория и use-case классы написаны на чистом Kotlin без зависимостей от Android SDK:

```kotlin
data class Movie(
    val id: Int,
    val name: String
)

interface MovieRepository {
    fun saveMovie(movie: Movie): Boolean
    fun getMovie(): Movie
}
```

```kotlin
class SaveFilmToFavoriteUseCase(
    private val movieRepository: MovieRepository
) {
    fun execute(movie: Movie): Boolean {
        if (movie.name.isEmpty()) {
            return false
        }
        return movieRepository.saveMovie(movie)
    }
}

class GetFavoriteFilmUseCase(
    private val movieRepository: MovieRepository
) {
    fun execute(): Movie {
        return movieRepository.getMovie()
    }
}
```

### Слой `data` — `SharedPreferences`

На первом этапе `MovieRepositoryImpl` напрямую работал с `SharedPreferences`, изолируя `Context` внутри слоя `data`:

```kotlin
class MovieRepositoryImpl(context: Context) : MovieRepository {

    private val sharedPreferences: SharedPreferences =
        context.getSharedPreferences(SHARED_PREFS_NAME, Context.MODE_PRIVATE)

    override fun saveMovie(movie: Movie): Boolean {
        sharedPreferences.edit()
            .putInt(KEY_MOVIE_ID, movie.id)
            .putString(KEY_MOVIE_NAME, movie.name)
            .apply()
        return true
    }

    override fun getMovie(): Movie {
        val id = sharedPreferences.getInt(KEY_MOVIE_ID, 1)
        val movieName = sharedPreferences.getString(KEY_MOVIE_NAME, "Doctor Strange") ?: "Doctor Strange"
        return Movie(id, movieName)
    }

    companion object {
        private const val SHARED_PREFS_NAME = "shared_prefs_name"
        private const val KEY_MOVIE_ID = "movie_id"
        private const val KEY_MOVIE_NAME = "movie_name"
    }
}
```

---

## 3. Каркас WeatherWardrobe

На контрольном этапе создан каркас приложения [`WeatherWardrobe`](WeatherWardrobe/) с пакетом `ru.mirea.svinarenkomd.weatherwardrobe` (в одном модуле `:app` перед последующим вынесением в `:domain` и `:data`).

### Скриншот

<p align="center">
  <img src="docs/practice1/weatherwardrobe-stub.png" alt="WeatherWardrobe: каркас Clean Architecture (Практика 1)" width="260"/>
</p>

<p align="center">
  <sub>Сборка версии этапа Пр. 1: проверка <code>RecognizeClothingByPhotoUseCase</code>, погоды и рекомендаций из мока, а также сохранения в личный гардероб.</sub>
</p>

### Структура `domain` и тестовые реализации в `data`

- **Модели (`domain/models`)**: `ClothingItem`, `WeatherInfo`, `UserProfile`, `RecognitionResult`.
- **Интерфейсы (`domain/repository`)**: `AuthRepository`, `UserRepository`, `WeatherRepository`, `ClothingRepository`, `ClassifierRepository`.
- **Use Cases (`domain/usecases`)**: `LoginUseCase`, `RegisterUseCase`, `LogoutUseCase`, `GetUserProfileUseCase`, `SavePreferredCityUseCase`, `GetCurrentWeatherUseCase`, `GetClothingCatalogUseCase`, `GetClothingDetailsUseCase`, `GetUserWardrobeUseCase`, `SaveClothingToWardrobeUseCase`, `RemoveClothingFromWardrobeUseCase`, `RecognizeClothingByPhotoUseCase`.

В `data/repository` на этапе Пр. 1 реализованы заглушки с тестовыми данными и сохранением профиля в `SharedPreferences`:

```kotlin
class UserRepositoryImpl(context: Context) : UserRepository {
    private val prefs: SharedPreferences =
        context.getSharedPreferences(AuthRepositoryImpl.PREFS_NAME, Context.MODE_PRIVATE)

    override fun getUserProfile(): UserProfile {
        val email = prefs.getString(AuthRepositoryImpl.KEY_EMAIL, "student@mirea.ru") ?: "student@mirea.ru"
        val city = prefs.getString(AuthRepositoryImpl.KEY_CITY, "Москва") ?: "Москва"
        val isAuth = prefs.getBoolean(AuthRepositoryImpl.KEY_AUTHORIZED, true)
        return UserProfile(email = email, preferredCity = city, isAuthorized = isAuth)
    }
    ...
}
```

### Связывание в `MainActivity` (этап Пр. 1)

`MainActivity` создаёт реализации репозиториев и вызывает `UseCase` по нажатию на кнопки экрана (проверка города, каталога, ролевой модели Гость/Пользователь и тестового ИИ-распознавания):

```kotlin
val authRepository = AuthRepositoryImpl(this)
val userRepository = UserRepositoryImpl(this)
val weatherRepository = WeatherRepositoryImpl()
val clothingRepository = ClothingRepositoryImpl()
val classifierRepository = ClassifierRepositoryImpl()

val getCurrentWeatherUseCase = GetCurrentWeatherUseCase(weatherRepository)
val getClothingCatalogUseCase = GetClothingCatalogUseCase(clothingRepository)
val recognizeClothingByPhotoUseCase = RecognizeClothingByPhotoUseCase(classifierRepository)
```
