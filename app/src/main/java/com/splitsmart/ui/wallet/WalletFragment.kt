package com.splitsmart.ui.wallet

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.RadioButton
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.splitsmart.R
import com.splitsmart.data.model.PaymentMethod
import com.splitsmart.data.model.Transaction
import com.splitsmart.data.model.TransactionType
import com.splitsmart.data.repository.WalletRepository
import com.splitsmart.databinding.*
import com.splitsmart.utils.Utils
import java.util.Random

class WalletFragment : Fragment() {

    private var _binding: FragmentWalletBinding? = null
    private val binding get() = _binding!!
    private lateinit var repo: WalletRepository
    private lateinit var txAdapter: TransactionAdapter

    private var selectedAddApp   = PaymentMethod.GPAY
    private var selectedSendApp  = PaymentMethod.GPAY

    private val cameraPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) openScanQRSheet()
        else Utils.showToast(requireContext(), "Camera permission chahiye QR scan ke liye")
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentWalletBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        repo = WalletRepository(requireContext())

        txAdapter = TransactionAdapter()
        binding.rvTransactions.layoutManager = LinearLayoutManager(requireContext())
        binding.rvTransactions.adapter = txAdapter

        // Quick Action Buttons
        binding.btnAddMoney.setOnClickListener { openAddMoneySheet() }
        binding.btnScanQR.setOnClickListener   { checkCameraAndScan() }
        binding.btnSendUPI.setOnClickListener  { openSendUPISheet() }
        binding.btnMyQR.setOnClickListener     { openMyQRSheet() }

        renderWallet()
    }

    override fun onResume() {
        super.onResume()
        renderWallet()
    }

    private fun renderWallet() {
        val balance  = repo.getBalance()
        val totalIn  = repo.getTotalIn()
        val totalOut = repo.getTotalOut()
        val upiCount = repo.getUpiPayCount()
        val txList   = repo.getTransactions()

        binding.tvBalance.text   = "₹${"%.2f".format(Math.abs(balance))}"
        binding.tvTxCount.text   = "${txList.size} transactions total"
        binding.tvMoneyIn.text   = "₹${totalIn.toLong()}"
        binding.tvMoneyOut.text  = "₹${totalOut.toLong()}"
        binding.tvUpiCount.text  = upiCount.toString()

        if (balance < 0) {
            binding.chipLowBalance.visibility = View.VISIBLE
        } else {
            binding.chipLowBalance.visibility = View.GONE
        }

        if (txList.isEmpty()) {
            binding.tvEmptyTx.visibility = View.VISIBLE
            binding.rvTransactions.visibility = View.GONE
        } else {
            binding.tvEmptyTx.visibility = View.GONE
            binding.rvTransactions.visibility = View.VISIBLE
            txAdapter.submitList(txList.reversed())
        }
    }

    // ── ADD MONEY SHEET ──────────────────────────────
    private fun openAddMoneySheet() {
        val dialog  = BottomSheetDialog(requireContext(), R.style.BottomSheetTheme)
        val shBinding = SheetAddMoneyBinding.inflate(layoutInflater)
        dialog.setContentView(shBinding.root)

        // UPI app selection
        var selectedAppLocal = PaymentMethod.GPAY
        shBinding.btnGpay.setOnClickListener   { selectedAppLocal = PaymentMethod.GPAY;    highlightApp(shBinding, 0) }
        shBinding.btnPhonepe.setOnClickListener { selectedAppLocal = PaymentMethod.PHONEPE; highlightApp(shBinding, 1) }
        shBinding.btnPaytm.setOnClickListener   { selectedAppLocal = PaymentMethod.PAYTM;   highlightApp(shBinding, 2) }
        shBinding.btnBhim.setOnClickListener    { selectedAppLocal = PaymentMethod.BHIM;    highlightApp(shBinding, 3) }
        highlightApp(shBinding, 0)

        shBinding.btnAddConfirm.setOnClickListener {
            val amt  = shBinding.etAmount.text.toString().toDoubleOrNull()
            val note = shBinding.etNote.text.toString().trim().ifEmpty { "Wallet Top-up" }
            if (amt == null || amt <= 0) {
                Utils.showToast(requireContext(), "Valid amount dalo")
                return@setOnClickListener
            }
            shBinding.btnAddConfirm.text = "Processing..."
            shBinding.btnAddConfirm.isEnabled = false

            binding.root.postDelayed({
                val tx = Transaction(
                    type        = TransactionType.CR,
                    amount      = amt,
                    description = note,
                    method      = selectedAppLocal,
                    timestamp   = Utils.getCurrentTimestamp()
                )
                repo.addTransaction(tx)
                dialog.dismiss()
                renderWallet()
                showPayStatus("success", "₹${amt.toLong()} Added!", "$note\nvia $selectedAppLocal\nWallet mein add ho gaya ✓")
            }, 1500)
        }

        dialog.show()
    }

    private fun highlightApp(b: SheetAddMoneyBinding, idx: Int) {
        val btns = listOf(b.btnGpay, b.btnPhonepe, b.btnPaytm, b.btnBhim)
        btns.forEachIndexed { i, btn ->
            btn.isSelected = (i == idx)
            btn.alpha = if (i == idx) 1f else 0.5f
        }
    }

    // ── SCAN QR SHEET ────────────────────────────────
    private fun checkCameraAndScan() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.CAMERA)
            == PackageManager.PERMISSION_GRANTED) {
            openScanQRSheet()
        } else {
            cameraPermLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun openScanQRSheet() {
        val dialog    = BottomSheetDialog(requireContext(), R.style.BottomSheetTheme)
        val shBinding = SheetScanQrBinding.inflate(layoutInflater)
        dialog.setContentView(shBinding.root)

        shBinding.btnStartScan.setOnClickListener {
            shBinding.btnStartScan.text = "Scanning..."
            shBinding.tvScanHint.text   = "QR detect ho raha hai..."
            // Simulate QR scan result
            binding.root.postDelayed({
                if (!dialog.isShowing) return@postDelayed
                val demoIds = listOf("merchant@oksbi","shop@ybl","restaurant@paytm","friend@upi")
                val names   = mapOf(
                    "merchant@oksbi"   to "Dukaan — Main Bazar",
                    "shop@ybl"         to "Fashion Store",
                    "restaurant@paytm" to "Punjab Grill Restaurant",
                    "friend@upi"       to "Rahul Kumar"
                )
                val detected = demoIds[Random().nextInt(demoIds.size)]
                shBinding.etScanUpiId.setText(detected)
                shBinding.etScanName.setText(names[detected] ?: "Unknown")
                shBinding.btnStartScan.text = "✓ QR Detected"
                shBinding.tvScanHint.text   = "UPI ID fill ho gaya — amount dalo"
                Utils.showToast(requireContext(), "QR detected: $detected")
            }, 2000)
        }

        shBinding.btnPayNow.setOnClickListener {
            val upi  = shBinding.etScanUpiId.text.toString().trim()
            val name = shBinding.etScanName.text.toString().trim().ifEmpty { upi }
            val amt  = shBinding.etScanAmt.text.toString().toDoubleOrNull()
            val note = shBinding.etScanRemark.text.toString().trim().ifEmpty { "UPI Payment" }

            if (upi.isEmpty()) { Utils.showToast(requireContext(), "UPI ID dalo"); return@setOnClickListener }
            if (amt == null || amt <= 0) { Utils.showToast(requireContext(), "Amount dalo"); return@setOnClickListener }

            shBinding.btnPayNow.text      = "Processing..."
            shBinding.btnPayNow.isEnabled = false

            binding.root.postDelayed({
                val success = Random().nextInt(10) > 0  // 90% success
                val tx = Transaction(
                    type        = TransactionType.DB,
                    amount      = amt,
                    description = "$note → $name",
                    method      = PaymentMethod.QR,
                    upiId       = upi,
                    timestamp   = Utils.getCurrentTimestamp()
                )
                repo.addTransaction(tx)
                dialog.dismiss()
                renderWallet()
                if (success) {
                    showPayStatus("success", "₹${amt.toLong()} Paid!", "To: $name\nUPI: $upi\n$note\nTxn: ${Utils.generateTransactionId()}")
                } else {
                    showPayStatus("fail", "Payment Failed", "Transaction unsuccessful\nPlease try again")
                }
            }, 2000)
        }

        dialog.show()
    }

    // ── SEND UPI SHEET ───────────────────────────────
    private fun openSendUPISheet() {
        val dialog    = BottomSheetDialog(requireContext(), R.style.BottomSheetTheme)
        val shBinding = SheetSendUpiBinding.inflate(layoutInflater)
        dialog.setContentView(shBinding.root)

        var chosenApp = PaymentMethod.GPAY
        shBinding.btnSendGpay.setOnClickListener    { chosenApp = PaymentMethod.GPAY;    highlightSendApp(shBinding, 0) }
        shBinding.btnSendPhonepe.setOnClickListener { chosenApp = PaymentMethod.PHONEPE; highlightSendApp(shBinding, 1) }
        shBinding.btnSendPaytm.setOnClickListener   { chosenApp = PaymentMethod.PAYTM;   highlightSendApp(shBinding, 2) }
        shBinding.btnSendBhim.setOnClickListener    { chosenApp = PaymentMethod.BHIM;    highlightSendApp(shBinding, 3) }
        highlightSendApp(shBinding, 0)

        // Quick contacts
        shBinding.btnContact1.setOnClickListener {
            shBinding.etSendTo.setText("rahul@oksbi")
            shBinding.etSendNote.setText("Split with Rahul")
        }
        shBinding.btnContact2.setOnClickListener {
            shBinding.etSendTo.setText("priya@ybl")
            shBinding.etSendNote.setText("Split with Priya")
        }
        shBinding.btnContact3.setOnClickListener {
            shBinding.etSendTo.setText("amit@paytm")
            shBinding.etSendNote.setText("Split with Amit")
        }

        shBinding.btnSendConfirm.setOnClickListener {
            val to   = shBinding.etSendTo.text.toString().trim()
            val amt  = shBinding.etSendAmt.text.toString().toDoubleOrNull()
            val note = shBinding.etSendNote.text.toString().trim().ifEmpty { "UPI Transfer" }
            if (to.isEmpty()) { Utils.showToast(requireContext(), "UPI ID ya number dalo"); return@setOnClickListener }
            if (amt == null || amt <= 0) { Utils.showToast(requireContext(), "Amount dalo"); return@setOnClickListener }

            shBinding.btnSendConfirm.text      = "Sending..."
            shBinding.btnSendConfirm.isEnabled = false

            binding.root.postDelayed({
                val tx = Transaction(
                    type        = TransactionType.DB,
                    amount      = amt,
                    description = "$note → $to",
                    method      = PaymentMethod.UPI,
                    upiId       = to,
                    timestamp   = Utils.getCurrentTimestamp()
                )
                repo.addTransaction(tx)
                dialog.dismiss()
                renderWallet()
                showPayStatus("success", "₹${amt.toLong()} Sent!", "To: $to\nvia $chosenApp\n$note\nTxn: ${Utils.generateTransactionId()}")
            }, 1800)
        }

        dialog.show()
    }

    private fun highlightSendApp(b: SheetSendUpiBinding, idx: Int) {
        listOf(b.btnSendGpay, b.btnSendPhonepe, b.btnSendPaytm, b.btnSendBhim).forEachIndexed { i, btn ->
            btn.isSelected = (i == idx)
            btn.alpha = if (i == idx) 1f else 0.5f
        }
    }

    // ── MY QR SHEET ──────────────────────────────────
    private fun openMyQRSheet() {
        val dialog    = BottomSheetDialog(requireContext(), R.style.BottomSheetTheme)
        val shBinding = SheetMyQrBinding.inflate(layoutInflater)
        dialog.setContentView(shBinding.root)

        val myUpi = repo.getMyUpiId()
        shBinding.etMyUpi.setText(myUpi)
        shBinding.tvMyUpiDisplay.text = myUpi
        refreshQR(shBinding, myUpi)

        shBinding.btnGenerateQr.setOnClickListener {
            val newUpi = shBinding.etMyUpi.text.toString().trim().ifEmpty { "me@oksbi" }
            repo.saveMyUpiId(newUpi)
            shBinding.tvMyUpiDisplay.text = newUpi
            refreshQR(shBinding, newUpi)
        }

        shBinding.btnCopyUpi.setOnClickListener {
            val upi = shBinding.etMyUpi.text.toString().trim()
            val clipboard = requireContext().getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("UPI ID", upi))
            Utils.showToast(requireContext(), "UPI ID copied: $upi")
        }

        shBinding.btnShareUpi.setOnClickListener {
            val upi = shBinding.etMyUpi.text.toString().trim()
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "Mere UPI ID pe pay karo: $upi — via SplitSmart")
            }
            startActivity(Intent.createChooser(intent, "Share UPI ID"))
        }

        dialog.show()
    }

    private fun refreshQR(b: SheetMyQrBinding, upiId: String) {
        val content = "upi://pay?pa=$upiId&pn=SplitSmart"
        val bmp     = Utils.generateQRCode(content, 512)
        b.ivQrCode.setImageBitmap(bmp)
    }

    // ── PAYMENT STATUS SHEET ─────────────────────────
    private fun showPayStatus(type: String, title: String, detail: String) {
        val dialog    = BottomSheetDialog(requireContext(), R.style.BottomSheetTheme)
        val shBinding = SheetPayStatusBinding.inflate(layoutInflater)
        dialog.setContentView(shBinding.root)

        val icon = when (type) { "success" -> "✅"; "fail" -> "❌"; else -> "⏳" }
        shBinding.tvStatusIcon.text   = icon
        shBinding.tvStatusTitle.text  = title
        shBinding.tvStatusDetail.text = detail

        if (type == "success") {
            Utils.vibrate(requireContext(), 80)
        }

        shBinding.btnDone.setOnClickListener { dialog.dismiss() }
        shBinding.btnShare.setOnClickListener {
            val intent = Intent(Intent.ACTION_SEND).apply {
                this.type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "$title\n$detail\nPowered by SplitSmart")
            }
            startActivity(Intent.createChooser(intent, "Share Receipt"))
        }

        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
