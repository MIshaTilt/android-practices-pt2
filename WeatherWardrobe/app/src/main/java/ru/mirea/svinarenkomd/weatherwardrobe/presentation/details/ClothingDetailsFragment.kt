package ru.mirea.svinarenkomd.weatherwardrobe.presentation.details

import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.squareup.picasso.Picasso
import ru.mirea.svinarenkomd.domain.models.ClothingItem
import ru.mirea.svinarenkomd.weatherwardrobe.R
import ru.mirea.svinarenkomd.weatherwardrobe.databinding.DialogEditClothingBinding
import ru.mirea.svinarenkomd.weatherwardrobe.databinding.FragmentClothingDetailsBinding
import ru.mirea.svinarenkomd.weatherwardrobe.presentation.main.MainViewModel
import ru.mirea.svinarenkomd.weatherwardrobe.presentation.main.ViewModelFactory
import java.io.File

class ClothingDetailsFragment : Fragment() {

    private var _binding: FragmentClothingDetailsBinding? = null
    private val binding get() = _binding!!

    private lateinit var mainViewModel: MainViewModel

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentClothingDetailsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        mainViewModel = ViewModelProvider(
            requireActivity(),
            ViewModelFactory(requireContext())
        ).get(MainViewModel::class.java)

        val renderDetails = {
            val item = mainViewModel.selectedClothingState.value
            val isAuthorized = mainViewModel.userProfileState.value?.isAuthorized == true
            if (item != null) {
                val minSign = if (item.minTemp > 0) "+${item.minTemp}" else "${item.minTemp}"
                val maxSign = if (item.maxTemp > 0) "+${item.maxTemp}" else "${item.maxTemp}"

                binding.textViewDetailsTitle.text = "${item.name} (${minSign}°C..${maxSign}°C)"
                binding.textViewDetailsCategory.text = "Категория: ${item.category}"
                binding.textViewDetailsDescription.text = item.description

                val iconRes = when {
                    item.category.contains("Верхняя", ignoreCase = true) -> R.drawable.ic_clothing_outerwear
                    item.category.contains("Низ", ignoreCase = true) -> R.drawable.ic_clothing_bottom
                    item.category.contains("Обувь", ignoreCase = true) -> R.drawable.ic_clothing_shoes
                    else -> R.drawable.ic_clothing_top
                }

                loadPhoto(item.imageUrl, iconRes)

                binding.buttonEditClothing.visibility =
                    if (isAuthorized && item.isFavorite) View.VISIBLE else View.GONE
                binding.buttonEditClothing.setOnClickListener {
                    showEditDialog(item)
                }

                when {
                    !isAuthorized -> {
                        binding.buttonToggleWardrobe.text = "Войдите, чтобы добавить в гардероб"
                        binding.buttonToggleWardrobe.setBackgroundResource(R.drawable.bg_btn_secondary)
                    }
                    item.isFavorite -> {
                        binding.buttonToggleWardrobe.text = "Удалить из моего гардероба"
                        binding.buttonToggleWardrobe.setBackgroundResource(R.drawable.bg_btn_secondary)
                    }
                    else -> {
                        binding.buttonToggleWardrobe.text = "Есть у меня, добавить в гардероб"
                        binding.buttonToggleWardrobe.setBackgroundResource(R.drawable.bg_btn_primary)
                    }
                }

                binding.buttonToggleWardrobe.setOnClickListener {
                    val deletingLocalScanned =
                        isAuthorized && item.isFavorite && item.imageUrl.startsWith("file://")
                    mainViewModel.toggleWardrobeItem(item)
                    if (deletingLocalScanned) {
                        findNavController().popBackStack()
                    }
                }
            }
        }

        mainViewModel.selectedClothingState.observe(viewLifecycleOwner) { renderDetails() }
        mainViewModel.userProfileState.observe(viewLifecycleOwner) { renderDetails() }

        binding.buttonBackToCatalog.setOnClickListener {
            findNavController().popBackStack()
        }
    }

    private fun showEditDialog(item: ClothingItem) {
        val dialogBinding = DialogEditClothingBinding.inflate(layoutInflater)
        dialogBinding.editTextDialogName.setText(item.name)
        dialogBinding.editTextDialogCategory.setText(item.category)
        dialogBinding.editTextDialogMinTemp.setText(item.minTemp.toString())
        dialogBinding.editTextDialogMaxTemp.setText(item.maxTemp.toString())
        dialogBinding.editTextDialogDescription.setText(item.description)

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Редактировать вещь")
            .setView(dialogBinding.root)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Сохранить", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val newName = dialogBinding.editTextDialogName.text?.toString()?.trim().orEmpty()
                if (newName.isBlank()) {
                    Toast.makeText(requireContext(), "Введите название вещи", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val newMin = dialogBinding.editTextDialogMinTemp.text?.toString()?.trim()?.toIntOrNull()
                val newMax = dialogBinding.editTextDialogMaxTemp.text?.toString()?.trim()?.toIntOrNull()
                if (newMin == null || newMax == null) {
                    Toast.makeText(
                        requireContext(),
                        "Укажите корректную температуру (целые числа)",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setOnClickListener
                }
                if (newMin > newMax) {
                    Toast.makeText(
                        requireContext(),
                        "Минимальная температура не может быть выше максимальной",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@setOnClickListener
                }
                val newCategory = dialogBinding.editTextDialogCategory.text?.toString()?.trim()
                    .orEmpty().ifEmpty { item.category }
                val newDesc = dialogBinding.editTextDialogDescription.text?.toString()?.trim()
                    .orEmpty().ifEmpty { item.description }

                mainViewModel.updateWardrobeItem(
                    item.copy(
                        name = newName,
                        category = newCategory,
                        minTemp = newMin,
                        maxTemp = newMax,
                        description = newDesc
                    )
                )
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun loadPhoto(imageUrl: String, iconRes: Int) {
        if (imageUrl.isBlank()) {
            binding.imageViewDetailsPhoto.setImageResource(iconRes)
            return
        }
        val request = if (imageUrl.startsWith("file://")) {
            val filePath = Uri.parse(imageUrl).path
            if (!filePath.isNullOrBlank()) {
                Picasso.get().load(File(filePath))
            } else {
                Picasso.get().load(imageUrl)
            }
        } else {
            Picasso.get().load(imageUrl)
        }
        request
            .placeholder(iconRes)
            .error(iconRes)
            .resize(600, 400)
            .centerCrop()
            .into(binding.imageViewDetailsPhoto)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
