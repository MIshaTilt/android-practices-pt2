# Практическая работа № 6
### Фрагменты: транзакция, общая ViewModel, Fragment Result API

## 1. FragmentApp: фрагмент и номер по списку

Пакет `ru.mirea.svinarenkomd.fragmentapp`. В [`activity_main.xml`](Practice6/FragmentApp/src/main/res/layout/activity_main.xml) определён контейнер `FragmentContainerView` (`@+id/fragment_container_view`) без `android:name`. При `savedInstanceState == null` в транзакцию передаётся `Bundle` с номером студента по списку (**20**):

```kotlin
if (savedInstanceState == null) {
    val bundle = Bundle()
    bundle.putInt("my_number_student", 20)

    supportFragmentManager.beginTransaction()
        .setReorderingAllowed(true)
        .add(R.id.fragment_container_view, BlankFragment::class.java, bundle)
        .commit()
}
```

[`BlankFragment`](Practice6/FragmentApp/src/main/java/ru/mirea/svinarenkomd/fragmentapp/BlankFragment.kt) считывает аргумент в `onViewCreated` через `requireArguments().getInt("my_number_student")` и выводит на экран:

<p align="center">
  <img src="docs/practice6/fragmentapp.png" alt="FragmentApp: номер по списку 20" width="260"/>
</p>

<p align="center">
  <sub>Фрагмент получил аргумент <code>my_number_student = 20</code> и отобразил данные студента (Свинаренко М. Д., БСБО-09-23).</sub>
</p>

---

## 2. FragmentManagerApp: список и подробности

Пакет `ru.mirea.svinarenkomd.fragmentmanagerapp`. В [`activity_main.xml`](Practice6/FragmentManagerApp/src/main/res/layout/activity_main.xml) размещены два контейнера (`headerContainerView` и `detailsContainerView`). При первом создании Activity оба фрагмента (`HeaderFragment` и `DetailsFragment`) добавляются транзакцией `FragmentManager`.

Обмен выбранной страной между фрагментами реализован через общую [`ShareViewModel`](Practice6/FragmentManagerApp/src/main/java/ru/mirea/svinarenkomd/fragmentmanagerapp/ShareViewModel.kt), привязанную к области жизни Activity (`ViewModelProvider(requireActivity())`):

```kotlin
class ShareViewModel : ViewModel() {
    private val selectedItem = MutableLiveData<String>()

    fun selectItem(item: String) {
        selectedItem.value = item
    }

    fun getSelectedItem(): LiveData<String> = selectedItem
}
```

<p align="center">
  <img src="docs/practice6/fragmentmanager-details.png" alt="FragmentManagerApp: список стран и детали Японии" width="260"/>
</p>

<p align="center">
  <sub>Сверху — <code>HeaderFragment</code> со списком стран. Снизу — <code>DetailsFragment</code>, обновившийся при выборе «Япония» через <code>ShareViewModel</code>.</sub>
</p>

---

## 3. ResultApiFragmentApp: результат между фрагментами

Пакет `ru.mirea.svinarenkomd.resultapifragmentapp`. В [`DataFragment`](Practice6/ResultApiFragmentApp/src/main/java/ru/mirea/svinarenkomd/resultapifragmentapp/DataFragment.kt) по нажатию на кнопку введённый текст кладётся в `Bundle` с ключом `"key"` и отправляется через `childFragmentManager.setFragmentResult("requestKey", bundle)` перед открытием `BottomSheetFragment`:

```kotlin
button.setOnClickListener {
    val text = editText.text.toString()
    val bundle = Bundle()
    bundle.putString("key", text)

    childFragmentManager.setFragmentResult("requestKey", bundle)
    parentFragmentManager.setFragmentResult("requestKey", bundle)

    val bottomSheet = BottomSheetFragment()
    bottomSheet.show(childFragmentManager, "ModalBottomSheet")
}
```

[`BottomSheetFragment`](Practice6/ResultApiFragmentApp/src/main/java/ru/mirea/svinarenkomd/resultapifragmentapp/BottomSheetFragment.kt) (`BottomSheetDialogFragment`) регистрирует слушатель на `"requestKey"` через `parentFragmentManager.setFragmentResultListener("requestKey", this)` и выводит полученный текст.

<p align="center">
  <img src="docs/practice6/resultapi.png" alt="ResultApiFragmentApp: BottomSheet с полученным текстом" width="260"/>
</p>

<p align="center">
  <sub>Модальное окно <code>BottomSheetFragment</code> отобразило строку «Привет из DataFragment!», переданную через Fragment Result API.</sub>
</p>

---

## 4. WeatherWardrobe: фрагменты, детали, гардероб, сканер и профиль

На этапе Практики № 6 интерфейс `WeatherWardrobe` перенесён из монолитной Activity в 5 отдельных фрагментов под управлением `supportFragmentManager` с `replace` и `addToBackStack`, а в `MainActivity` оставлена единая нижняя панель из 4 вкладок:

- `CatalogFragment` — погода и список рекомендованной одежды;
- `ClothingDetailsFragment` — страница сущности (подробная карточка вещи с фото и кнопкой сохранения в `Room`);
- `WardrobeFragment` — личный гардероб пользователя из БД `Room` (в режиме гостя показывает экран-заглушку с предложением войти);
- `AiScannerFragment` — экран ИИ-сканера (на этапе Пр. 6 — с тестовым распознаванием по нажатию кнопки);
- `ProfileFragment` — профиль пользователя (`FirebaseAuth` + `SharedPreferences`), выбор города прогноза погоды и кнопка выхода.

```kotlin
private fun navigateToFragment(fragment: Fragment, tag: String) {
    val current = supportFragmentManager.findFragmentById(R.id.fragmentContainerView)
    if (current != null && current::class == fragment::class) return

    supportFragmentManager.beginTransaction()
        .setReorderingAllowed(true)
        .replace(R.id.fragmentContainerView, fragment, tag)
        .addToBackStack(tag)
        .commit()
}
```

### Скриншоты фрагментов (сборка этапа Пр. 6)

<p align="center">
  <img src="docs/practice6/weatherwardrobe-catalog.png" alt="WeatherWardrobe: CatalogFragment" width="220"/>
  <img src="docs/practice6/weatherwardrobe-details.png" alt="WeatherWardrobe: ClothingDetailsFragment" width="220"/>
  <img src="docs/practice6/weatherwardrobe-wardrobe.png" alt="WeatherWardrobe: WardrobeFragment" width="220"/>
</p>

<p align="center">
  <sub>Слева — <code>CatalogFragment</code>. В центре — <code>ClothingDetailsFragment</code> (страница выбранной ветровки). Справа — <code>WardrobeFragment</code> (вещи из БД <code>Room</code>).</sub>
</p>

<p align="center">
  <img src="docs/practice6/weatherwardrobe-scanner.png" alt="WeatherWardrobe: AiScannerFragment" width="240"/>
  <img src="docs/practice6/weatherwardrobe-profile.png" alt="WeatherWardrobe: ProfileFragment" width="240"/>
</p>

<p align="center">
  <sub>Слева — <code>AiScannerFragment</code> (тестовый запуск распознавания на этапе Пр. 6). Справа — <code>ProfileFragment</code> с данными авторизованного аккаунта и настройкой города.</sub>
</p>
