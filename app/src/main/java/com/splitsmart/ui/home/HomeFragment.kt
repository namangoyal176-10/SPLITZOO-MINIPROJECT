package com.splitsmart.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.splitsmart.MainActivity
import com.splitsmart.R
import com.splitsmart.data.repository.ExpenseRepository
import com.splitsmart.data.repository.WalletRepository
import com.splitsmart.databinding.FragmentHomeBinding

class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var walletRepo: WalletRepository
    private lateinit var expenseRepo: ExpenseRepository

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        walletRepo  = WalletRepository(requireContext())
        expenseRepo = ExpenseRepository(requireContext())
        expenseRepo.seedDefaultMembers()
        setupClickListeners()
    }

    override fun onResume() {
        super.onResume()
        updateStats()
    }

    private fun setupClickListeners() {
        binding.featScanBill.setOnClickListener {
            (activity as? MainActivity)?.let {
                it.findViewById<BottomNavigationView>(R.id.bottomNav).selectedItemId = R.id.nav_scan
            }
        }
        binding.featPlaces.setOnClickListener {
            parentFragmentManager.beginTransaction()
                .replace(R.id.fragmentContainer, com.splitsmart.ui.places.PlacesFragment(), "places")
                .addToBackStack(null)
                .commit()
        }
        binding.featWallet.setOnClickListener {
            (activity as? MainActivity)?.let {
                it.findViewById<BottomNavigationView>(R.id.bottomNav).selectedItemId = R.id.nav_wallet
            }
        }
        binding.featCurrency.setOnClickListener {
            (activity as? MainActivity)?.let {
                it.findViewById<BottomNavigationView>(R.id.bottomNav).selectedItemId = R.id.nav_currency
            }
        }
    }

    private fun updateStats() {
        val balance   = walletRepo.getBalance()
        val scanCount = walletRepo.getScanCount()
        val txCount   = walletRepo.getTransactions().size

        binding.statBalance.text = "₹${Math.abs(balance.toLong())}"
        binding.statScans.text   = scanCount.toString()
        binding.statTx.text      = txCount.toString()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
