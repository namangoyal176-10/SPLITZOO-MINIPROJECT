package com.splitsmart

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.splitsmart.databinding.ActivityMainBinding
import com.splitsmart.ui.currency.CurrencyFragment
import com.splitsmart.ui.expense.ExpenseFragment
import com.splitsmart.ui.home.HomeFragment
import com.splitsmart.ui.places.PlacesFragment
import com.splitsmart.ui.scan.ScanFragment
import com.splitsmart.ui.wallet.WalletFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var activeFragment: Fragment? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        supportActionBar?.hide()

        setupBottomNav()
        if (savedInstanceState == null) loadFragment(HomeFragment(), "home")
    }

    private fun setupBottomNav() {
        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home     -> { loadFragment(HomeFragment(),     "home");     true }
                R.id.nav_scan     -> { loadFragment(ScanFragment(),     "scan");     true }
                R.id.nav_expense  -> { loadFragment(ExpenseFragment(),  "expense");  true }
                R.id.nav_wallet   -> { loadFragment(WalletFragment(),   "wallet");   true }
                R.id.nav_currency -> { loadFragment(CurrencyFragment(), "currency"); true }
                else              -> false
            }
        }
    }

    private fun loadFragment(fragment: Fragment, tag: String) {
        val existing = supportFragmentManager.findFragmentByTag(tag)
        supportFragmentManager.beginTransaction().apply {
            activeFragment?.let { hide(it) }
            if (existing != null) {
                show(existing); activeFragment = existing
            } else {
                add(R.id.fragmentContainer, fragment, tag); activeFragment = fragment
            }
        }.commit()
    }

    fun navigateToExpense() { binding.bottomNav.selectedItemId = R.id.nav_expense }
    fun navigateToWallet()  { binding.bottomNav.selectedItemId = R.id.nav_wallet  }
}
