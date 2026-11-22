# Практическая работа № 7
### Навигация: View Binding, Navigation Component, нижняя панель и шторка

## 1. BottomNavigationApp

Пакет `ru.mirea.svinarenkomd.bottomnavigationapp`. Три пункта меню и графа навигации: **Главная** (`navigation_home`), **О приложении** (`navigation_info`), **Профиль** (`navigation_profile`). Используются собственные векторные иконки (`ic_home`, `ic_info`, `ic_profile`) и синяя цветовая схема (`#1565C0`).

В [`activity_main.xml`](Practice7/BottomNavigationApp/src/main/res/layout/activity_main.xml) размещён `FragmentContainerView` с `NavHostFragment` (`app:defaultNavHost="true"`, `app:navGraph="@navigation/navigation"`) и `BottomNavigationView`. В [`MainActivity.kt`](Practice7/BottomNavigationApp/src/main/java/ru/mirea/svinarenkomd/bottomnavigationapp/MainActivity.kt) используется `ActivityMainBinding`:

```kotlin
binding = ActivityMainBinding.inflate(layoutInflater)
setContentView(binding.root)

val navHostFragment =
    supportFragmentManager.findFragmentById(R.id.nav_host) as NavHostFragment
val navController = navHostFragment.navController
NavigationUI.setupWithNavController(binding.navView, navController)
```

Фрагменты `HomeFragment`, `InfoFragment` и `ProfileFragment` также используют View Binding с обнулением `_binding = null` в `onDestroyView()`.

<p align="center">
  <img src="docs/practice7/bottom-home.png" alt="BottomNavigationApp: Главная" width="240"/>
  <img src="docs/practice7/bottom-info.png" alt="BottomNavigationApp: О приложении" width="240"/>
  <img src="docs/practice7/bottom-profile.png" alt="BottomNavigationApp: Профиль" width="240"/>
</p>

<p align="center">
  <sub>Переключение вкладок <code>BottomNavigationView</code> через <code>NavController</code>: Главная, О приложении и Профиль студента (Свинаренко М. Д., БСБО-09-23, № 20).</sub>
</p>

---

## 2. NavigationDrawerApp

Пакет `ru.mirea.svinarenkomd.navigationdrawerapp`. Разметка состоит из `DrawerLayout` ([`activity_main.xml`](Practice7/NavigationDrawerApp/src/main/res/layout/activity_main.xml)), `CoordinatorLayout` + `Toolbar` ([`app_bar_main.xml`](Practice7/NavigationDrawerApp/src/main/res/layout/app_bar_main.xml)) и `NavHostFragment` ([`content_main.xml`](Practice7/NavigationDrawerApp/src/main/res/layout/content_main.xml)). Заголовок бокового меню (`nav_header_main.xml`) отображает ФИО, группу и номер по списку.

В [`MainActivity.kt`](Practice7/NavigationDrawerApp/src/main/java/ru/mirea/svinarenkomd/navigationdrawerapp/MainActivity.kt) настроены `AppBarConfiguration` с `setOpenableLayout(binding.drawerLayout)`, `NavigationUI.setupActionBarWithNavController`, `onSupportNavigateUp()` и `OnBackPressedCallback`, закрывающий открытую шторку при нажатии системной кнопки «Назад»:

```kotlin
onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
    override fun handleOnBackPressed() {
        if (binding.drawerLayout.isDrawerOpen(GravityCompat.START)) {
            binding.drawerLayout.closeDrawer(GravityCompat.START)
        } else {
            isEnabled = false
            onBackPressedDispatcher.onBackPressed()
            isEnabled = true
        }
    }
})
```

<p align="center">
  <img src="docs/practice7/drawer-home.png" alt="NavigationDrawerApp: стартовый экран" width="240"/>
  <img src="docs/practice7/drawer-menu.png" alt="NavigationDrawerApp: открытое боковое меню" width="240"/>
  <img src="docs/practice7/drawer-profile.png" alt="NavigationDrawerApp: экран профиля" width="240"/>
</p>

<p align="center">
  <sub>Слева — главный экран с кнопкой-гамбургером. В центре — открытая шторка <code>NavigationView</code>. Справа — переход на экран профиля.</sub>
</p>

---

## 3. WeatherWardrobe: Navigation Component и View Binding

В финальной версии [`WeatherWardrobe`](WeatherWardrobe/) ручные транзакции `FragmentManager` из Практики № 6 полностью заменены на **Jetpack Navigation Component** ([`nav_graph.xml`](WeatherWardrobe/app/src/main/res/navigation/nav_graph.xml)), стандартный `BottomNavigationView` ([`bottom_nav_menu.xml`](WeatherWardrobe/app/src/main/res/menu/bottom_nav_menu.xml)) и `ViewBinding` во всех экранах (`ActivityAuthBinding`, `ActivityMainBinding`, `FragmentCatalogBinding`, `FragmentWardrobeBinding`, `FragmentAiScannerBinding`, `FragmentProfileBinding`, `FragmentClothingDetailsBinding`, `ItemClothingBinding`, `DialogEditClothingBinding`).

В [`MainActivity.kt`](WeatherWardrobe/app/src/main/java/ru/mirea/svinarenkomd/weatherwardrobe/presentation/MainActivity.kt) настроены `enableEdgeToEdge()`, обработка `WindowInsets` и связывание `NavHostFragment` с нижней панелью:

```kotlin
val navHostFragment =
    supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
val navController = navHostFragment.navController
NavigationUI.setupWithNavController(binding.navView, navController)
```

Переходы из каталога и гардероба на экран деталей (`action_catalog_to_details`, `action_wardrobe_to_details`) и переход к сканеру (`action_wardrobe_to_scanner`) выполняются через `findNavController().navigate(...)`.

---

## 4. Живая погода с Open-Meteo API

В финальном [`NetworkApi.kt`](WeatherWardrobe/data/src/main/java/ru/mirea/svinarenkomd/data/network/NetworkApi.kt) добавлены два реальных Retrofit-сервиса ([`RetrofitApiService.kt`](WeatherWardrobe/data/src/main/java/ru/mirea/svinarenkomd/data/network/RetrofitApiService.kt)):
- `OpenMeteoGeocodingService` (`https://geocoding-api.open-meteo.com/v1/search`) — определяет координаты города;
- `OpenMeteoForecastService` (`https://api.open-meteo.com/v1/forecast`) — получает текущую температуру (`temperature_2m`), код погоды WMO (`weather_code`) и скорость ветра (`wind_speed_10m`). При отсутствии сети срабатывает оффлайн-фолбек.

В [`CatalogFragment`](WeatherWardrobe/app/src/main/java/ru/mirea/svinarenkomd/weatherwardrobe/presentation/catalog/CatalogFragment.kt) добавлены три фильтра: **«Из гардероба»**, **«Рекомендации»** и **«Весь каталог»**, а также кнопка ручного обновления погоды.

<p align="center">
  <img src="docs/practice7/weatherwardrobe-catalog.png" alt="WeatherWardrobe: каталог с живой погодой Open-Meteo" width="260"/>
</p>

<p align="center">
  <sub>Сборка с эмулятора: Open-Meteo вернул живую погоду для Москвы (<code>-5°C · Переменная облачность · Ветер 2 м/с</code>), каталог отфильтрован под морозную температуру, изображения загружены через Picasso.</sub>
</p>

---

## 5. Детали, гардероб Room и редактирование

В [`ClothingDetailsFragment`](WeatherWardrobe/app/src/main/java/ru/mirea/svinarenkomd/weatherwardrobe/presentation/details/ClothingDetailsFragment.kt) добавлено редактирование сохранённой в `Room` вещи через диалог [`dialog_edit_clothing.xml`](WeatherWardrobe/app/src/main/res/layout/dialog_edit_clothing.xml) (`UpdateClothingInWardrobeUseCase`), а в [`ProfileFragment`](WeatherWardrobe/app/src/main/java/ru/mirea/svinarenkomd/weatherwardrobe/presentation/profile/ProfileFragment.kt) — смена города прогноза с пересчётом каталога и выход из аккаунта Firebase.

<p align="center">
  <img src="docs/practice7/weatherwardrobe-details.png" alt="WeatherWardrobe: детали вещи" width="240"/>
  <img src="docs/practice7/weatherwardrobe-wardrobe.png" alt="WeatherWardrobe: личный гардероб Room" width="240"/>
  <img src="docs/practice7/weatherwardrobe-profile.png" alt="WeatherWardrobe: профиль пользователя" width="240"/>
</p>

<p align="center">
  <sub>Слева — <code>ClothingDetailsFragment</code> (доступно редактирование и удаление из <code>Room</code>). В центре — <code>WardrobeFragment</code> с вещами из БД <code>Room</code> (включая распознанное худи). Справа — <code>ProfileFragment</code> (<code>wardrobe.test20@mirea.dev</code>).</sub>
</p>

---

## 6. ИИ-сканер одежды на TensorFlow Lite (EfficientNet-Lite0)

В модуле `:data` подключён рантайм **LiteRT / TensorFlow Lite** (`com.google.ai.edge.litert:litert:1.4.0`), а в assets добавлены квантованная модель [`efficientnet_lite0.tflite`](WeatherWardrobe/data/src/main/assets/efficientnet_lite0.tflite) и 1000 классов ImageNet ([`imagenet_labels.txt`](WeatherWardrobe/data/src/main/assets/imagenet_labels.txt)). В Gradle-конфигах `:app` и `:data` указано `noCompress += "tflite"`.

[`TFLiteClothingClassifier`](WeatherWardrobe/data/src/main/java/ru/mirea/svinarenkomd/data/ml/TFLiteClothingClassifier.kt) декодирует фото с учётом EXIF-ориентации, обрезает центр и масштабирует до входа модели (`224×224`), выполняет инференс в фоновом потоке `MainViewModel` (`ioExecutor`), сопоставляет top-5 предсказаний с категориями одежды и рекомендуемым температурным диапазоном. В [`AiScannerFragment`](WeatherWardrobe/app/src/main/java/ru/mirea/svinarenkomd/weatherwardrobe/presentation/scanner/AiScannerFragment.kt) поддерживаются съёмка камерой (`FileProvider` + `ActivityResultContracts.TakePicture`) и выбор изображения из галереи (`ActivityResultContracts.GetContent`), после чего пользователь может скорректировать поля и сохранить вещь в БД `Room`.

<p align="center">
  <img src="docs/practice7/weatherwardrobe-scanner.png" alt="WeatherWardrobe: экран сканера до выбора фото" width="240"/>
  <img src="docs/practice7/weatherwardrobe-scanner-result.png" alt="WeatherWardrobe: результат распознавания EfficientNet-Lite0" width="240"/>
</p>

<p align="center">
  <sub>Слева — экран <code>AiScannerFragment</code> до съёмки. Справа — после выбора <code>01_hoodie_gray.jpg</code> из галереи: модель <code>EfficientNet-Lite0</code> распознала <code>sweatshirt (97%)</code> → «Худи / Свитшот / Свитер», категория «Верх (Тёплый верх)», <code>+8°C..+18°C</code>, и вещь сохранена в <code>Room</code>.</sub>
</p>
