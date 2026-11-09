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

В [`WeatherWardrobe`](WeatherWardrobe/) ручные транзакции `FragmentManager` из Практики № 6 полностью заменены на **Jetpack Navigation Component** ([`nav_graph.xml`](WeatherWardrobe/app/src/main/res/navigation/nav_graph.xml)), стандартный `BottomNavigationView` ([`bottom_nav_menu.xml`](WeatherWardrobe/app/src/main/res/menu/bottom_nav_menu.xml)) и `ViewBinding` во всех экранах (`ActivityAuthBinding`, `ActivityMainBinding`, `FragmentCatalogBinding`, `FragmentWardrobeBinding`, `FragmentAiScannerBinding`, `FragmentProfileBinding`, `FragmentClothingDetailsBinding`, `ItemClothingBinding`).

В [`MainActivity.kt`](WeatherWardrobe/app/src/main/java/ru/mirea/svinarenkomd/weatherwardrobe/presentation/MainActivity.kt) настроено связывание `NavHostFragment` с нижней панелью:

```kotlin
val navHostFragment =
    supportFragmentManager.findFragmentById(R.id.nav_host_fragment) as NavHostFragment
val navController = navHostFragment.navController
NavigationUI.setupWithNavController(binding.navView, navController)
```

Переходы из каталога и гардероба на экран деталей (`action_catalog_to_details`, `action_wardrobe_to_details`) и переход к сканеру (`action_wardrobe_to_scanner`) выполняются через `findNavController().navigate(...)`.
