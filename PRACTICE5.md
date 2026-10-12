# Практическая работа № 5
### Сеть: Retrofit, Gson, Picasso

## 1. RetrofitApp: список дел

Пакет `ru.mirea.svinarenkomd.retrofitapp`. Используется `Retrofit 2.11.0`, `converter-gson 2.11.0`, `Picasso 2.8` ([`Practice5/gradle/libs.versions.toml`](Practice5/gradle/libs.versions.toml)), в `AndroidManifest.xml` прописано разрешение `android.permission.INTERNET`.

### Модель `Todo` и интерфейс `ApiService`

```kotlin
data class Todo(
    @SerializedName("userId")
    @Expose
    var userId: Int? = null,

    @SerializedName("id")
    @Expose
    var id: Int? = null,

    @SerializedName("title")
    @Expose
    var title: String? = null,

    @SerializedName("completed")
    @Expose
    var completed: Boolean? = null
)
```

```kotlin
interface ApiService {
    @GET("todos")
    fun getTodos(): Call<List<Todo>>

    @PUT("todos/{id}")
    fun updateTodo(
        @Path("id") id: Int,
        @Body todo: Todo
    ): Call<Todo>
}
```

### Асинхронный запрос `enqueue` и обработка ошибок

Запрос к `https://jsonplaceholder.typicode.com/` выполняется асинхронно через `call.enqueue(...)`. В `onResponse` проверяется `response.isSuccessful && response.body() != null`, а сетевые сбои обрабатываются в `onFailure` с логированием и `Toast`:

```kotlin
apiService.getTodos().enqueue(object : Callback<List<Todo>> {
    override fun onResponse(call: Call<List<Todo>>, response: Response<List<Todo>>) {
        if (response.isSuccessful && response.body() != null) {
            val todos = response.body()!!
            todoAdapter = TodoAdapter(this@MainActivity, todos, apiService)
            recyclerView.adapter = todoAdapter
        } else {
            Log.e(TAG, "onResponse: ${response.code()}")
            Toast.makeText(this@MainActivity, "Ошибка ответа сервера: ${response.code()}", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onFailure(call: Call<List<Todo>>, t: Throwable) {
        Log.e(TAG, "onFailure: ${t.message}")
        Toast.makeText(this@MainActivity, "Ошибка загрузки списка дел: ${t.message}", Toast.LENGTH_LONG).show()
    }
})
```

<p align="center">
  <img src="docs/practice5/retrofitapp.png" alt="RetrofitApp: список дел с фото из сети" width="260"/>
</p>

<p align="center">
  <sub>Список <code>todos</code> с <code>jsonplaceholder.typicode.com</code> и миниатюры, загруженные через <code>Picasso</code>.</sub>
</p>

---

## 2. Обновление Todo по чекбоксу

Перед установкой `isChecked` слушатель чекбокса сбрасывается (`setOnCheckedChangeListener(null)`), чтобы переиспользование `ViewHolder` при прокрутке не вызывало лишних HTTP-запросов. При нажатии отправляется `apiService.updateTodo(todoId, todo).enqueue(...)`:

```kotlin
holder.checkBoxCompleted.setOnCheckedChangeListener(null)
holder.checkBoxCompleted.isChecked = todo.completed == true

holder.checkBoxCompleted.setOnCheckedChangeListener { _, isChecked ->
    todo.completed = isChecked
    val todoId = todo.id ?: return@setOnCheckedChangeListener

    apiService.updateTodo(todoId, todo).enqueue(object : Callback<Todo> {
        override fun onResponse(call: Call<Todo>, response: Response<Todo>) {
            if (response.isSuccessful) {
                Log.d(TAG, "Todo #$todoId updated: completed=$isChecked (HTTP ${response.code()})")
                Toast.makeText(context, "Todo #$todoId обновлён на сервере (completed=$isChecked)", Toast.LENGTH_SHORT).show()
            } else {
                Log.e(TAG, "updateTodo error code: ${response.code()}")
            }
        }

        override fun onFailure(call: Call<Todo>, t: Throwable) {
            Log.e(TAG, "updateTodo onFailure: ${t.message}")
        }
    })
}
```

---

## 3. Picasso

В [`TodoAdapter.kt`](Practice5/RetrofitApp/src/main/java/ru/mirea/svinarenkomd/retrofitapp/TodoAdapter.kt) для каждого элемента списка по круговому индексу подставляется URL фотографии, настраиваются размер, кадрирование, заглушка ожидания и иконка ошибки:

```kotlin
Picasso.get()
    .load(imageUrl)
    .placeholder(R.drawable.ic_todo_placeholder)
    .error(R.drawable.ic_todo_error)
    .resize(140, 140)
    .centerCrop()
    .into(holder.imageViewAvatar)
```

---

## 4. WeatherWardrobe: Retrofit и фотографии одежды

На этапе Практики № 5 в модуле `:data` собственного приложения [`WeatherWardrobe`](WeatherWardrobe/) добавлен Retrofit-клиент [`RetrofitApiService`](WeatherWardrobe/data/src/main/java/ru/mirea/svinarenkomd/data/network/RetrofitApiService.kt) и асинхронный разбор JSON с помощью `Gson` внутри [`NetworkApi`](WeatherWardrobe/data/src/main/java/ru/mirea/svinarenkomd/data/network/NetworkApi.kt) (с резервным оффлайн-каталогом при ошибке сети), а в [`ClothingViewHolder`](WeatherWardrobe/app/src/main/java/ru/mirea/svinarenkomd/weatherwardrobe/presentation/catalog/ClothingViewHolder.kt) подключена загрузка фотографий одежды через `Picasso`:

```kotlin
Picasso.get()
    .load(item.imageUrl)
    .placeholder(iconRes)
    .error(iconRes)
    .resize(200, 200)
    .centerCrop()
    .into(imageViewClothing)
```

<p align="center">
  <img src="docs/practice5/weatherwardrobe-catalog.png" alt="WeatherWardrobe: каталог с фото через Picasso" width="260"/>
</p>

<p align="center">
  <sub>Сборка этапа Пр. 5: вместо векторных заглушек из Пр. 4 в карточках отображаются реальные фотографии вещей, загруженные через <code>Picasso</code>.</sub>
</p>
