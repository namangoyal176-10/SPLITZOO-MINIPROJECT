package com.splitsmart.ui.scan

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import com.splitsmart.data.repository.WalletRepository
import com.splitsmart.databinding.FragmentScanBinding
import com.splitsmart.utils.Utils
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class ScanFragment : Fragment() {

    private var _binding: FragmentScanBinding? = null
    private val binding get() = _binding!!

    private var cameraExecutor: ExecutorService? = null
    private var camera: Camera? = null
    private var cameraProvider: ProcessCameraProvider? = null
    private var lastScannedTotal = 0.0
    private lateinit var walletRepo: WalletRepository

    private val cameraPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startCamera() else Utils.showToast(requireContext(), "Camera permission chahiye")
    }

    private val imagePickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { processImageUri(it) }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentScanBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        walletRepo = WalletRepository(requireContext())
        cameraExecutor = Executors.newSingleThreadExecutor()

        binding.btnCamera.setOnClickListener { checkCameraAndStart() }
        binding.btnUpload.setOnClickListener { imagePickerLauncher.launch("image/*") }
        binding.btnCapture.setOnClickListener { captureAndProcess() }
        binding.btnStopCamera.setOnClickListener { stopCamera() }
        binding.etSplitPeople.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { calcSplit() }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
    }

    private fun checkCameraAndStart() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            cameraPermLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCamera() {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(requireContext())
        cameraProviderFuture.addListener({
            cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(binding.cameraPreview.surfaceProvider)
            }
            val cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
            try {
                cameraProvider?.unbindAll()
                camera = cameraProvider?.bindToLifecycle(viewLifecycleOwner, cameraSelector, preview)
                binding.cameraPreview.visibility = View.VISIBLE
                binding.ivBillPreview.visibility = View.GONE
                binding.scanOverlay.visibility = View.VISIBLE
                binding.btnCapture.visibility = View.VISIBLE
                binding.btnStopCamera.visibility = View.VISIBLE
                binding.btnCamera.visibility = View.GONE
            } catch (e: Exception) {
                Utils.showToast(requireContext(), "Camera start nahi hua")
            }
        }, ContextCompat.getMainExecutor(requireContext()))
    }

    private fun stopCamera() {
        cameraProvider?.unbindAll()
        binding.cameraPreview.visibility = View.GONE
        binding.ivBillPreview.visibility = View.GONE
        binding.scanOverlay.visibility = View.GONE
        binding.btnCapture.visibility = View.GONE
        binding.btnStopCamera.visibility = View.GONE
        binding.btnCamera.visibility = View.VISIBLE
    }

    private fun captureAndProcess() {
        stopCamera()
        simulateOcrProcessing()
    }

    private fun processImageUri(uri: Uri) {
        try {
            binding.ivBillPreview.setImageURI(uri)
            binding.ivBillPreview.visibility = View.VISIBLE
            simulateOcrProcessing()
        } catch (e: Exception) {
            Utils.showToast(requireContext(), "Image load nahi hua")
        }
    }

    private fun simulateOcrProcessing() {
        binding.ocrResultCard.visibility = View.VISIBLE
        binding.tvOcrTotal.text = "Scanning..."
        binding.tvOcrText.text  = ""
        binding.splitSection.visibility = View.GONE

        binding.root.postDelayed({
            if (_binding == null) return@postDelayed
            val subtotal = 781
            val gst      = (subtotal * 0.05).toInt()
            val total    = subtotal + gst
            lastScannedTotal = total.toDouble()

            val billText = Utils.simulateBillText(total)

            binding.tvOcrTotal.text = "Total Detected: ₹$total"
            binding.tvOcrText.text  = billText
            binding.splitSection.visibility = View.VISIBLE
            calcSplit()

            walletRepo.incrementScanCount()
            Utils.vibrate(requireContext())
            Utils.showToast(requireContext(), "Bill scan hua! Total: ₹$total")
        }, 1200)
    }

    private fun calcSplit() {
        val people = binding.etSplitPeople.text.toString().toIntOrNull() ?: 1
        val each   = if (people > 0) lastScannedTotal / people else lastScannedTotal
        binding.tvSplitAmount.text = "₹${"%.2f".format(each)}"
    }

    override fun onDestroyView() {
        super.onDestroyView()
        stopCamera()
        cameraExecutor?.shutdown()
        _binding = null
    }
}
