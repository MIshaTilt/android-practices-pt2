# Практическая работа № 4
### Списки: ScrollView, ListView, RecyclerView

## 1. ScrollViewApp

Пакет `ru.mirea.svinarenkomd.scrollviewapp`. В [`activity_main.xml`](Practice4/ScrollViewApp/src/main/res/layout/activity_main.xml) находится `ScrollView` с контейнером `LinearLayout` (`@+id/wrapper`). В цикле с помощью `layoutInflater.inflate(R.layout.item, wrapper, false)` добавляются **100** элементов геометрической прогрессии $2^0, 2^1, \ldots, 2^{99}$ с использованием `BigInteger`:

```kotlin
val wrapper = findViewById<LinearLayout>(R.id.wrapper)
val base = BigInteger.valueOf(2)

for (i in 0 until 100) {
    val view = layoutInflater.inflate(R.layout.item, wrapper, false)
    val text = view.findViewById<TextView>(R.id.textView)
    val value = base.pow(i)
    text.text = String.format("Элемент #%d (2^%d): %s", i + 1, i, value.toString())
    wrapper.addView(view)
}
```

<p align="center">
  <img src="docs/practice4/scrollview.png" alt="ScrollViewApp: 100 элементов геометрической прогрессии" width="260"/>
</p>

<p align="center">
  <sub>Начало прокручиваемого списка: элементы <code>#1 (2^0): 1</code> … <code>#16 (2^15): 32768</code>.</sub>
</p>

---

## 2. ListViewApp

Пакет `ru.mirea.svinarenkomd.listviewapp`. Используется `ListView` (`@+id/book_list_view`) и собственный `ArrayAdapter<BookItem>` на базе двустрочного шаблона `android.R.layout.simple_list_item_2`. В список добавлено **35** книг (зарубежная и русская литература, классика IT-литературы):

```kotlin
val adapter = object : ArrayAdapter<BookItem>(
    this,
    android.R.layout.simple_list_item_2,
    android.R.id.text1,
    books
) {
    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = super.getView(position, convertView, parent)
        val text1 = view.findViewById<TextView>(android.R.id.text1)
        val text2 = view.findViewById<TextView>(android.R.id.text2)
        val item = getItem(position)
        text1.text = "${position + 1}. ${item?.author.orEmpty()}"
        text2.text = "Книга: «${item?.title.orEmpty()}»"
        return view
    }
}

bookListView.adapter = adapter
```

<p align="center">
  <img src="docs/practice4/listview.png" alt="ListViewApp: список авторов и книг" width="260"/>
</p>

<p align="center">
  <sub>Двухстрочный список авторов и названий книг в <code>ListView</code>.</sub>
</p>

---

## 3. RecyclerViewApp

Пакет `ru.mirea.svinarenkomd.recyclerviewapp`. Реализован список исторических событий и открытий с карточками `CardView` ([`event_item_view.xml`](Practice4/RecyclerViewApp/src/main/res/layout/event_item_view.xml)), векторными иконками (`ic_event_history`, `ic_event_science`, `ic_event_computer`, `ic_event_space`), [`EventViewHolder`](Practice4/RecyclerViewApp/src/main/java/ru/mirea/svinarenkomd/recyclerviewapp/EventViewHolder.kt) и [`EventRecyclerViewAdapter`](Practice4/RecyclerViewApp/src/main/java/ru/mirea/svinarenkomd/recyclerviewapp/EventRecyclerViewAdapter.kt).

```kotlin
override fun onBindViewHolder(holder: EventViewHolder, position: Int) {
    val event = events[position]
    val resId = context.resources.getIdentifier(event.imageResName, "drawable", context.packageName)
    if (resId != 0) {
        holder.imageView.setImageResource(resId)
    }
    holder.eventNameView.text = event.eventName
    holder.descriptionView.text = event.description

    holder.itemView.setOnClickListener {
        Toast.makeText(context, "Выбрано событие: ${event.eventName}", Toast.LENGTH_SHORT).show()
    }
}
```

<p align="center">
  <img src="docs/practice4/recyclerview.png" alt="RecyclerViewApp: список исторических событий" width="260"/>
</p>

<p align="center">
  <sub>Карточки исторических событий с иконками, годом, заголовком и описанием в <code>RecyclerView</code>.</sub>
</p>

---

## 4. WeatherWardrobe: каталог в RecyclerView

В контрольном задании текстовая заглушка списка в `WeatherWardrobe` заменена на `RecyclerView` с карточками `ClothingItem` (`ClothingAdapter` + `ClothingViewHolder`).

```mermaid
flowchart LR
  API["NetworkApi / Room"] --> Repo["ClothingRepositoryImpl"]
  Repo --> UC["GetClothingCatalogUseCase"]
  UC --> VM["MainViewModel (MediatorLiveData)"]
  VM -->|observe| Act["MainActivity"]
  Act --> Ad["ClothingAdapter"]
  Ad --> RV["RecyclerView"]
```

На этапе Практики № 4 (до подключения Picasso в Практике № 5) `ClothingViewHolder` подставлял тематические векторные иконки категорий (`ic_clothing_outerwear`, `ic_clothing_top`, `ic_clothing_bottom`, `ic_clothing_shoes`) и бейдж статуса (`Каталог` / `В гардеробе ★`), а нажатие на карточку переключало сохранение вещи в БД `Room`.

<p align="center">
  <img src="docs/practice4/weatherwardrobe-catalog.png" alt="WeatherWardrobe: каталог одежды в RecyclerView" width="260"/>
</p>

<p align="center">
  <sub>Сборка этапа Пр. 4: список одежды из <code>MediatorLiveData</code> в <code>RecyclerView</code> с векторными иконками категорий и отметками из БД <code>Room</code>.</sub>
</p>
