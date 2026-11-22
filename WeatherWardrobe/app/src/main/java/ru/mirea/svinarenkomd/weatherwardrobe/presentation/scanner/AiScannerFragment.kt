package ru.mirea.svinarenkomd.weatherwardrobe.presentation.scanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import com.google.android.material.bottomnavigation.BottomNavigationView
import ru.mirea.svinarenkomd.weatherwardrobe.R
import ru.mirea.svinarenkomd.weatherwardrobe.databinding.FragmentAiScannerBinding
import ru.mirea.svinarenkomd.weatherwardrobe.presentation.auth.AuthActivity
import ru.mirea.svinarenkomd.weatherwardrobe.presentation.main.MainViewModel
import ru.mirea.svinarenkomd.weatherwardrobe.presentation.main.ViewModelFactory
import java.io.File
import java.io.FileOutputStream

class AiScannerFragment : Fragment() {

    private var _binding: FragmentAiScannerBinding? = null
    private val binding get() = _binding!!

    private lateinit var mainViewModel: MainViewModel
    private var pendingCameraFile: File? = null
    private var pendingCameraUri: Uri? = null
    private var currentPreviewSource: String? = null

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            Toast.makeText(
                requireContext(),
                "Разрешение на камеру не выдано — выберите фото из галереи",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private val takePictureLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { success ->
        val capturedFile = pendingCameraFile
        if (success && capturedFile != null && capturedFile.exists() && capturedFile.length() > 0L) {
            val fileUri = Uri.fromFile(capturedFile).toString()
            showLocalFilePreview(capturedFile)
            currentPreviewSource = fileUri
            mainViewModel.recognizePhoto(fileUri)
        }
    }

    private val pickGalleryLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        val copiedFile = copyUriToScannedFile(uri)
        if (copiedFile != null) {
            val fileUri = Uri.fromFile(copiedFile).toString()
            showLocalFilePreview(copiedFile)
            currentPreviewSource = fileUri
            mainViewModel.recognizePhoto(fileUri)
        } else {
            Toast.makeText(requireContext(), "Не удалось открыть выбранное фото", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAiScannerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        mainViewModel = ViewModelProvider(
            requireActivity(),
            ViewModelFactory(requireContext())
        ).get(MainViewModel::class.java)

        mainViewModel.userProfileState.observe(viewLifecycleOwner) { profile ->
            if (profile.isAuthorized) {
                binding.layoutScannerGuest.visibility = View.GONE
                binding.layoutScannerContent.visibility = View.VISIBLE
            } else {
                binding.layoutScannerGuest.visibility = View.VISIBLE
                binding.layoutScannerContent.visibility = View.GONE
            }
        }

        mainViewModel.isScanning.observe(viewLifecycleOwner) { scanning ->
            binding.progressBarScanning.visibility = if (scanning) View.VISIBLE else View.GONE
            binding.buttonTakePhoto.isEnabled = !scanning
            binding.buttonPickGallery.isEnabled = !scanning
        }

        mainViewModel.recognitionState.observe(viewLifecycleOwner) { result ->
            if (result == null) {
                binding.layoutRecognitionResult.visibility = View.GONE
                if (currentPreviewSource == null) {
                    binding.imageViewScannerPreview.setImageDrawable(null)
                    binding.textViewPreviewPlaceholder.visibility = View.VISIBLE
                }
                return@observe
            }

            binding.buttonSaveScannedItem.isEnabled = true
            binding.layoutRecognitionResult.visibility = View.VISIBLE
            binding.layoutRecognitionResult.setBackgroundResource(
                if (result.isClothingDetected) R.drawable.bg_card_success else R.drawable.bg_card_surface
            )

            val minSign = if (result.suggestedMinTemp > 0) "+${result.suggestedMinTemp}" else "${result.suggestedMinTemp}"
            val maxSign = if (result.suggestedMaxTemp > 0) "+${result.suggestedMaxTemp}" else "${result.suggestedMaxTemp}"
            val confPct = (result.confidence * 100).toInt()

            binding.textViewRecognizedTitle.text = if (result.isClothingDetected) {
                "Распознано: ${result.recognizedLabel} ($confPct%)"
            } else {
                "Одежда не обнаружена ($confPct%)"
            }
            binding.textViewRecognizedDesc.text =
                "Категория: ${result.suggestedCategory} · от ${minSign}°C до ${maxSign}°C"
            binding.textViewModelDetails.text = if (result.topPredictions.isNotEmpty()) {
                "EfficientNet-Lite0 (TFLite): ${result.topPredictions.joinToString(", ")}"
            } else {
                "EfficientNet-Lite0 (TFLite)"
            }

            if (result.isClothingDetected) {
                binding.editTextScannedName.setText(result.recognizedLabel)
                binding.editTextScannedCategory.setText(result.suggestedCategory)
            } else {
                binding.editTextScannedName.setText("")
                binding.editTextScannedCategory.setText("")
            }
            binding.editTextScannedMinTemp.setText(result.suggestedMinTemp.toString())
            binding.editTextScannedMaxTemp.setText(result.suggestedMaxTemp.toString())
            if (currentPreviewSource == null && result.imageUri.startsWith("file://")) {
                Uri.parse(result.imageUri).path?.let { path ->
                    val file = File(path)
                    if (file.exists()) {
                        currentPreviewSource = result.imageUri
                        showLocalFilePreview(file)
                    }
                }
            }
        }

        mainViewModel.navigateToWardrobeEvent.observe(viewLifecycleOwner) { shouldNavigate ->
            if (shouldNavigate == true) {
                mainViewModel.consumeNavigateToWardrobe()
                currentPreviewSource = null
                binding.imageViewScannerPreview.setImageDrawable(null)
                binding.textViewPreviewPlaceholder.visibility = View.VISIBLE
                val bottomNav = requireActivity().findViewById<BottomNavigationView>(R.id.nav_view)
                if (bottomNav != null) {
                    bottomNav.selectedItemId = R.id.navigation_wardrobe
                } else {
                    findNavController().navigate(R.id.navigation_wardrobe)
                }
            }
        }

        binding.buttonScannerGuestLogin.setOnClickListener {
            startActivity(Intent(requireContext(), AuthActivity::class.java))
            requireActivity().finish()
        }

        binding.buttonTakePhoto.setOnClickListener {
            val granted = ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                launchCameraCapture()
            } else {
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }

        binding.buttonPickGallery.setOnClickListener {
            pickGalleryLauncher.launch("image/*")
        }

        binding.buttonSaveScannedItem.setOnClickListener {
            val minTemp = binding.editTextScannedMinTemp.text?.toString()?.trim()?.toIntOrNull()
            val maxTemp = binding.editTextScannedMaxTemp.text?.toString()?.trim()?.toIntOrNull()
            if (minTemp == null || maxTemp == null) {
                Toast.makeText(
                    requireContext(),
                    "Укажите корректную температуру (целые числа)",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }
            if (minTemp > maxTemp) {
                Toast.makeText(
                    requireContext(),
                    "Минимальная температура не может быть выше максимальной",
                    Toast.LENGTH_SHORT
                ).show()
                return@setOnClickListener
            }
            binding.buttonSaveScannedItem.isEnabled = false
            val customName = binding.editTextScannedName.text?.toString()
            val customCategory = binding.editTextScannedCategory.text?.toString()
            val persistedUri = currentPreviewSource ?: mainViewModel.recognitionState.value?.imageUri
            mainViewModel.saveRecognizedItemToWardrobe(
                customName = customName,
                customCategory = customCategory,
                customMinTemp = minTemp,
                customMaxTemp = maxTemp,
                persistedImageUri = persistedUri
            )
        }
    }

    private fun showLocalFilePreview(file: File) {
        val bmp = BitmapFactory.decodeFile(file.absolutePath)
        if (bmp != null) {
            binding.imageViewScannerPreview.setImageBitmap(bmp)
            binding.textViewPreviewPlaceholder.visibility = View.GONE
        }
    }

    private fun launchCameraCapture() {
        val dir = File(requireContext().filesDir, "scanned_clothes").apply { mkdirs() }
        val photoFile = File(dir, "scan_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            requireContext(),
            "${requireContext().packageName}.fileprovider",
            photoFile
        )
        pendingCameraFile = photoFile
        pendingCameraUri = uri
        takePictureLauncher.launch(uri)
    }

    private fun copyUriToScannedFile(sourceUri: Uri): File? {
        return try {
            val dir = File(requireContext().filesDir, "scanned_clothes").apply { mkdirs() }
            val dest = File(dir, "scan_${System.currentTimeMillis()}.jpg")
            requireContext().contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                }
            }
            if (dest.exists() && dest.length() > 0L) dest else null
        } catch (_: Exception) {
            null
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
