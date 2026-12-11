package com.splitsmart.ui.places

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.splitsmart.data.model.BadgeType
import com.splitsmart.data.model.Place
import com.splitsmart.databinding.FragmentPlacesBinding
import com.splitsmart.utils.Utils

class PlacesFragment : Fragment() {

    private var _binding: FragmentPlacesBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: PlacesAdapter

    private val locationPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) loadPlaces(true) else loadPlaces(false)
    }

    private val PLACES_DATA = listOf(
        Place("Domino's Pizza",     "Restaurant", "150m",  4.2, "Open Now",    "🍕", BadgeType.RESTAURANT),
        Place("McDonald's",         "Fast Food",  "300m",  4.0, "Open Now",    "🍔", BadgeType.RESTAURANT),
        Place("Cafe Coffee Day",    "Cafe",       "500m",  3.9, "Open Now",    "☕", BadgeType.RESTAURANT),
        Place("Punjab Grill",       "Restaurant", "700m",  4.5, "Open Now",    "🍛", BadgeType.RESTAURANT),
        Place("Haldiram's",         "Restaurant", "1.2km", 4.3, "Open Now",    "🥘", BadgeType.RESTAURANT),
        Place("Hotel Radisson",     "Hotel",      "2km",   4.6, "Open Now",    "🏨", BadgeType.HOTEL),
        Place("OYO Rooms",          "Hotel",      "1.5km", 3.8, "Open Now",    "🛏️", BadgeType.HOTEL),
        Place("Lal Qila (Red Fort)","Monument",   "5km",   4.8, "Open 9-6",   "🏯", BadgeType.MONUMENT),
        Place("Qutub Minar",        "Monument",   "8km",   4.7, "Open 7-6",   "🗼", BadgeType.MONUMENT),
        Place("India Gate",         "Landmark",   "6km",   4.9, "Always Open","🏛️", BadgeType.LANDMARK),
        Place("Select Citywalk",    "Mall",       "3km",   4.4, "Open 10-10", "🛍️", BadgeType.MALL),
        Place("DLF Mall of India",  "Mall",       "4km",   4.5, "Open 10-10", "🏬", BadgeType.MALL),
    )

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentPlacesBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        adapter = PlacesAdapter(PLACES_DATA) { place ->
            Utils.showToast(requireContext(), "\"${place.name}\" expense mein add kiya!")
        }
        binding.rvPlaces.layoutManager = LinearLayoutManager(requireContext())
        binding.rvPlaces.adapter = adapter

        binding.btnRefresh.setOnClickListener { checkLocationAndLoad() }
        checkLocationAndLoad()
    }

    private fun checkLocationAndLoad() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
            == PackageManager.PERMISSION_GRANTED) {
            loadPlaces(true)
        } else {
            locationPermLauncher.launch(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    private fun loadPlaces(locationGranted: Boolean) {
        if (locationGranted) {
            binding.tvLocationStatus.text = "📍 Location detected — Faridabad, Haryana"
            binding.tvLocationStatus.setBackgroundResource(com.splitsmart.R.drawable.bg_chip_success)
        } else {
            binding.tvLocationStatus.text = "📍 Location nahi mili — demo data dikh raha hai"
            binding.tvLocationStatus.setBackgroundResource(com.splitsmart.R.drawable.bg_chip_error)
        }
        adapter.notifyDataSetChanged()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
