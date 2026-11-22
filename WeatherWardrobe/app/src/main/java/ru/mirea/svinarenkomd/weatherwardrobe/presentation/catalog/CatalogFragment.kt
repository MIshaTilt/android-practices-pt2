package ru.mirea.svinarenkomd.weatherwardrobe.presentation.catalog

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import ru.mirea.svinarenkomd.weatherwardrobe.R
import ru.mirea.svinarenkomd.weatherwardrobe.databinding.FragmentCatalogBinding
import ru.mirea.svinarenkomd.weatherwardrobe.presentation.main.CatalogFilterMode
import ru.mirea.svinarenkomd.weatherwardrobe.presentation.main.MainViewModel
import ru.mirea.svinarenkomd.weatherwardrobe.presentation.main.ViewModelFactory

class CatalogFragment : Fragment() {

    private var _binding: FragmentCatalogBinding? = null
    private val binding get() = _binding!!

    private lateinit var mainViewModel: MainViewModel
    private lateinit var clothingAdapter: ClothingAdapter

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCatalogBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        mainViewModel = ViewModelProvider(
            requireActivity(),
            ViewModelFactory(requireContext())
        ).get(MainViewModel::class.java)

        clothingAdapter = ClothingAdapter { clickedItem ->
            mainViewModel.selectClothingItem(clickedItem)
            findNavController().navigate(R.id.action_catalog_to_details)
        }

        binding.recyclerViewCatalog.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerViewCatalog.adapter = clothingAdapter

        binding.chipFilterMyWardrobe.setOnClickListener {
            mainViewModel.setFilterMode(CatalogFilterMode.MY_WARDROBE_WEATHER)
        }

        binding.chipFilterRecommendations.setOnClickListener {
            mainViewModel.setFilterMode(CatalogFilterMode.RECOMMENDATIONS)
        }

        binding.chipFilterAll.setOnClickListener {
            mainViewModel.setFilterMode(CatalogFilterMode.ALL_CATALOG)
        }

        binding.buttonRefreshWeather.setOnClickListener {
            mainViewModel.refreshWeather()
        }

        mainViewModel.userProfileState.observe(viewLifecycleOwner) { profile ->
            binding.chipFilterMyWardrobe.visibility =
                if (profile.isAuthorized) View.VISIBLE else View.GONE
        }

        mainViewModel.isWeatherLoading.observe(viewLifecycleOwner) { loading ->
            binding.buttonRefreshWeather.isEnabled = !loading
            binding.buttonRefreshWeather.text = if (loading) "..." else "Обновить"
        }

        mainViewModel.weatherState.observe(viewLifecycleOwner) { weather ->
            val tempSign = if (weather.temperature > 0) "+${weather.temperature}" else "${weather.temperature}"
            binding.textViewAppBarCity.text = weather.city
            binding.textViewWeatherTitle.text =
                "${weather.city} · ${tempSign}°C · ${weather.condition} (Ветер ${weather.windSpeed} м/с)"
            binding.textViewWeatherDesc.text = weather.recommendation
            clothingAdapter.setItems(
                mainViewModel.combinedWardrobeState.value.orEmpty(),
                weather.temperature
            )
        }

        mainViewModel.filterMode.observe(viewLifecycleOwner) { mode ->
            updateFilterChips(mode)
            binding.textViewCatalogEmpty.text = if (mode == CatalogFilterMode.MY_WARDROBE_WEATHER) {
                "В вашем гардеробе пока нет вещей под текущую погоду. Посмотрите «Рекомендации» или добавьте вещь через «Сканер»."
            } else {
                "Нет вещей, подходящих под текущую температуру. Переключите фильтр на «Весь каталог»."
            }
        }

        mainViewModel.combinedWardrobeState.observe(viewLifecycleOwner) { items ->
            val currentTemp = mainViewModel.weatherState.value?.temperature
            clothingAdapter.setItems(items, currentTemp)
            binding.textViewCatalogEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun updateFilterChips(mode: CatalogFilterMode) {
        val activeColor = ContextCompat.getColor(requireContext(), R.color.text_info)
        val inactiveColor = ContextCompat.getColor(requireContext(), R.color.text_tertiary)
        val chips = listOf(
            binding.chipFilterMyWardrobe to CatalogFilterMode.MY_WARDROBE_WEATHER,
            binding.chipFilterRecommendations to CatalogFilterMode.RECOMMENDATIONS,
            binding.chipFilterAll to CatalogFilterMode.ALL_CATALOG
        )
        chips.forEach { (chip, chipMode) ->
            if (chipMode == mode) {
                chip.setBackgroundResource(R.drawable.bg_tab_active)
                chip.setTextColor(activeColor)
            } else {
                chip.setBackgroundResource(R.drawable.bg_card_surface)
                chip.setTextColor(inactiveColor)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
