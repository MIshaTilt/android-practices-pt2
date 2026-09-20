# Практическая работа № 2
### Модули, storage, Firebase Auth, три источника данных

## 1. MovieProject: storage, модели, модули

Интерфейс экрана остался прежним, но архитектура переведена на три независимых модуля Gradle и чёткое разделение `Repository` ↔ `Storage`.

<p align="center">
  <img src="docs/practice2/movieproject.png" alt="MovieProject: многомодульная версия" width="260"/>
</p>

<p align="center">
  <sub>Экран после разделения на <code>:app</code>, <code>:domain</code>, <code>:data</code> и вынесения <code>SharedPreferences</code> в <code>SharedPrefMovieStorage</code>.</sub>
</p>

### Модули

```
MovieProject/
├── app/       presentation (MainActivity), layout
├── domain/    Kotlin/JVM Library — модели, MovieRepository, UseCases (без Android SDK)
└── data/      Android Library — SharedPrefMovieStorage, MovieRepositoryImpl
```

В [`MovieProject/settings.gradle.kts`](MovieProject/settings.gradle.kts):

```kotlin
rootProject.name = "MovieProject"
include(":app")
include(":data")
include(":domain")
```

### Storage и мапперы

В `data/storage` введены интерфейс `MovieStorage`, отдельная storage-модель `Movie(id, name, localDate)` и реализация [`SharedPrefMovieStorage.kt`](MovieProject/data/src/main/java/ru/mirea/svinarenkomd/data/storage/sharedprefs/SharedPrefMovieStorage.kt):

```kotlin
package ru.mirea.svinarenkomd.data.storage.models

data class Movie(
    val id: Int,
    val name: String,
    val localDate: String
)
```

```kotlin
class SharedPrefMovieStorage(context: Context) : MovieStorage {

    private val sharedPreferences: SharedPreferences =
        context.getSharedPreferences(SHARED_PREFS_NAME, Context.MODE_PRIVATE)

    override fun get(): Movie {
        val movieName = sharedPreferences.getString(KEY, "unknown") ?: "unknown"
        val movieDate = sharedPreferences.getString(DATE_KEY, LocalDate.now().toString())
            ?: LocalDate.now().toString()
        val movieId = sharedPreferences.getInt(ID_KEY, -1)
        return Movie(movieId, movieName, movieDate)
    }

    override fun save(movie: Movie): Boolean {
        sharedPreferences.edit()
            .putString(KEY, movie.name)
            .putString(DATE_KEY, LocalDate.now().toString())
            .putInt(ID_KEY, movie.id)
            .commit()
        return true
    }
}
```

[`MovieRepositoryImpl.kt`](MovieProject/data/src/main/java/ru/mirea/svinarenkomd/data/repository/MovieRepositoryImpl.kt) преобразует модели между `domain` и `storage`:

```kotlin
class MovieRepositoryImpl(
    private val movieStorage: MovieStorage
) : MovieRepository {

    override fun saveMovie(movie: DomainMovie): Boolean {
        movieStorage.save(mapToStorage(movie))
        return true
    }

    override fun getMovie(): DomainMovie {
        return mapToDomain(movieStorage.get())
    }

    private fun mapToStorage(movie: DomainMovie): StorageMovie =
        StorageMovie(id = 2, name = movie.name, localDate = LocalDate.now().toString())

    private fun mapToDomain(movie: StorageMovie): DomainMovie =
        DomainMovie(id = movie.id, name = movie.name)
}
```

---

## 2. Прототип WeatherWardrobe

Подготовлен интерактивный прототип всех 6 экранов приложения в Figma: [WeatherWardrobe — Прототип 6 экранов (Пр. 2)](https://www.figma.com/design/kYcB0cBCITZ9qTZ6PM1fuy/WeatherWardrobe-%E2%80%94-%D0%9F%D1%80%D0%BE%D1%82%D0%BE%D1%82%D0%B8%D0%BF-6-%D1%8D%D0%BA%D1%80%D0%B0%D0%BD%D0%BE%D0%B2--%D0%9F%D1%80.-2-?node-id=0-1&p=f).

<p align="center">
  <a href="https://www.figma.com/design/kYcB0cBCITZ9qTZ6PM1fuy/WeatherWardrobe-%E2%80%94-%D0%9F%D1%80%D0%BE%D1%82%D0%BE%D1%82%D0%B8%D0%BF-6-%D1%8D%D0%BA%D1%80%D0%B0%D0%BD%D0%BE%D0%B2--%D0%9F%D1%80.-2-?node-id=0-1&p=f">
    <img src="docs/practice2/weatherwardrobe-design.png" alt="Прототип 6 экранов WeatherWardrobe" width="900"/>
  </a>
</p>

<p align="center">
  <sub>Спроектированные экраны: 1. Авторизация, 2. Каталог и Погода, 3. Детали вещи, 4. Мой гардероб (Room), 5. ИИ-сканер TFLite, 6. Профиль клиента.</sub>
</p>

---

## 3. Модули WeatherWardrobe

Собственный проект также разделён на три Gradle-модуля ([`WeatherWardrobe/settings.gradle.kts`](WeatherWardrobe/settings.gradle.kts)):

```
WeatherWardrobe/
├── app/       AuthActivity, MainActivity, адаптеры, фрагменты и UI
├── domain/    чистый Kotlin-модуль: модели, интерфейсы репозиториев, 13 UseCase-классов
└── data/      Android Library: Firebase Auth, SharedPreferences, Room DB, NetworkApi, TFLite
```

Модуль `:domain` не зависит от Android SDK и Firebase. Модуль `:app` подключает `:domain` и `:data`.

---

## 4. Авторизация Firebase

Логика авторизации распределена по трём модулям:
- `:domain`: интерфейс [`AuthRepository`](WeatherWardrobe/domain/src/main/java/ru/mirea/svinarenkomd/domain/repository/AuthRepository.kt), `LoginUseCase`, `RegisterUseCase`, `LogoutUseCase` — без зависимостей от Firebase SDK;
- `:data`: [`AuthRepositoryImpl`](WeatherWardrobe/data/src/main/java/ru/mirea/svinarenkomd/data/repository/AuthRepositoryImpl.kt) с `FirebaseAuth` и синхронизацией статуса в [`SharedPrefUserStorage`](WeatherWardrobe/data/src/main/java/ru/mirea/svinarenkomd/data/storage/sharedprefs/SharedPrefUserStorage.kt);
- `:app`: стартовая [`AuthActivity`](WeatherWardrobe/app/src/main/java/ru/mirea/svinarenkomd/weatherwardrobe/presentation/auth/AuthActivity.kt) с входом, регистрацией и режимом гостя. Конфигурация подключена через `WeatherWardrobe/app/google-services.json`.

### Скриншоты

<p align="center">
  <img src="docs/practice2/weatherwardrobe-auth-login.png" alt="Экран входа WeatherWardrobe" width="240"/>
  <img src="docs/practice2/weatherwardrobe-auth-error.png" alt="Ошибка входа Firebase Auth" width="240"/>
  <img src="docs/practice2/weatherwardrobe-auth-register.png" alt="Успешная регистрация и статус сессии" width="240"/>
</p>

<p align="center">
  <sub>Сборка версии этапа Пр. 2. Слева — экран входа (<code>AuthActivity</code>). В центре — сообщение об ошибке от Firebase при неверных данных. Справа — статус после регистрации тестового аккаунта <code>wardrobe.p2.201704@mirea.dev</code>.</sub>
</p>

### Фрагмент `AuthRepositoryImpl`

```kotlin
class AuthRepositoryImpl(
    private val userStorage: UserStorage
) : AuthRepository {

    private val firebaseAuth: FirebaseAuth? = try {
        FirebaseAuth.getInstance()
    } catch (_: Exception) {
        null
    }

    override fun login(
        email: String,
        password: String,
        onResult: ((Boolean, String) -> Unit)?
    ): Boolean {
        val auth = firebaseAuth ?: ...
        auth.signInWithEmailAndPassword(email, password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val user = auth.currentUser
                    val resolvedEmail = user?.email ?: email
                    userStorage.saveAuthUser(resolvedEmail, true)
                    onResult?.invoke(
                        true,
                        "Firebase Auth: вход выполнен ($resolvedEmail, UID: ${user?.uid})"
                    )
                } else {
                    val errorMsg = task.exception?.localizedMessage ?: "Ошибка авторизации Firebase"
                    onResult?.invoke(false, "Ошибка входа: $errorMsg")
                }
            }
        return true
    }
}
```

---

## 5. Три источника данных

В модуле `:data` объединены все три типа источников данных:

| Источник | Классы | Назначение |
|---|---|---|
| `SharedPreferences` | [`SharedPrefUserStorage`](WeatherWardrobe/data/src/main/java/ru/mirea/svinarenkomd/data/storage/sharedprefs/SharedPrefUserStorage.kt) | Email клиента, флаг авторизации, предпочитаемый город, дата синхронизации |
| Локальная БД `Room` | [`WardrobeDatabase`](WeatherWardrobe/data/src/main/java/ru/mirea/svinarenkomd/data/storage/room/WardrobeDatabase.kt), [`WardrobeDao`](WeatherWardrobe/data/src/main/java/ru/mirea/svinarenkomd/data/storage/room/WardrobeDao.kt), [`RoomClothingStorage`](WeatherWardrobe/data/src/main/java/ru/mirea/svinarenkomd/data/storage/room/RoomClothingStorage.kt) | Таблица `wardrobe_items` (`ClothingEntity`) — личный гардероб пользователя |
| Сетевая часть (мок) | [`NetworkApi`](WeatherWardrobe/data/src/main/java/ru/mirea/svinarenkomd/data/network/NetworkApi.kt) | На этапе Пр. 2 возвращает мок-каталог одежды и прогноз погоды (`ClothingDto`, `WeatherDto`) |

<p align="center">
  <img src="docs/practice2/weatherwardrobe-sources.png" alt="WeatherWardrobe: работа трёх источников данных" width="260"/>
</p>

<p align="center">
  <sub>Сборка этапа Пр. 2: данные пользователя из <code>SharedPreferences</code>, погода и каталог из <code>NetworkApi</code> и сохранённые вещи из БД <code>Room</code> (3 шт.).</sub>
</p>
