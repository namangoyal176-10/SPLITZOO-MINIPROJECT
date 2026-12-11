package com.splitsmart.ui.currency

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.splitsmart.data.repository.CurrencyRepository
import com.splitsmart.databinding.FragmentCurrencyBinding
import kotlinx.coroutines.launch

class CurrencyFragment : Fragment() {

    private var _binding: FragmentCurrencyBinding? = null
    private val binding get() = _binding!!
    private val repo = CurrencyRepository()

    private val currencies = listOf(
        "INR", "USD", "EUR", "GBP", "AED", "JPY",
        "AUD", "CAD", "SGD", "CHF", "CNY", "THB", "MYR", "SAR"
    )

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentCurrencyBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val spinnerAdapter = ArrayAdapter(
            requireContext(),
            android.R.layout.simple_spinner_item,
            currencies
        ).also { it.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item) }

        binding.spinnerFrom.adapter = spinnerAdapter
        binding.spinnerTo.adapter   = spinnerAdapter
        binding.spinnerFrom.setSelection(0) // INR
        binding.spinnerTo.setSelection(1)   // USD

        binding.btnConvert.setOnClickListener { doConvert() }

        binding.btnSwap.setOnClickListener {
            val fromPos = binding.spinnerFrom.selectedItemPosition
            binding.spinnerFrom.setSelection(binding.spinnerTo.selectedItemPosition)
            binding.spinnerTo.setSelection(fromPos)
            doConvert()
        }

        // Fetch live rates
        lifecycleScope.launch {
            binding.tvRateBadge.text = "⏳ Rates fetch ho rahi hain..."
            val rates = repo.fetchRates()
            updateQuickRates()
            if (rates.isNotEmpty()) {
                binding.tvRateBadge.text = "✓ Live Rates — Updated just now"
            } else {
                binding.tvRateBadge.text = "📴 Offline rates (last known values)"
            }
        }
    }

    private fun doConvert() {
        val from   = binding.spinnerFrom.selectedItem?.toString() ?: "INR"
        val to     = binding.spinnerTo.selectedItem?.toString() ?: "USD"
        val amount = binding.etAmount.text.toString().toDoubleOrNull()
        if (amount == null || amount <= 0) return

        val result = repo.convert(amount, from, to)
        val rate   = repo.getRate(from, to)

        binding.tvConvertResult.text = "${"%.4f".format(result)} $to"
        binding.tvConvertResult.visibility = View.VISIBLE
        binding.tvRateBadge.text = "1 $from = ${"%.4f".format(rate)} $to  |  Live Rate"
    }

    private fun updateQuickRates() {
        val rates = repo.getQuickRates()
        binding.tvQuickRates.text = rates.joinToString("\n") {
            "1 INR  →  ${it.code.padEnd(5)}  ${"%.4f".format(it.rate)}"
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
