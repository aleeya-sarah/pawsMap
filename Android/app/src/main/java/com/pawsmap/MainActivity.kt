package com.pawsmap

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.location.Geocoder
import android.os.*
import android.view.*
import android.widget.*
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.maps.*
import com.google.android.gms.maps.model.*
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : AppCompatActivity(), OnMapReadyCallback {
    private var map: GoogleMap? = null
    private var currentLat: Double? = null
    private var currentLng: Double? = null
    private var draftPinLat: Double? = null
    private var draftPinLng: Double? = null
    private var draftMarker: Marker? = null

    private val categories = arrayOf("Needs Help", "Feeding Spot", "Up for Adoption")
    private val hues = floatArrayOf(
        BitmapDescriptorFactory.HUE_RED,
        BitmapDescriptorFactory.HUE_ORANGE,
        BitmapDescriptorFactory.HUE_GREEN
    )
    private val handler = Handler(Looper.getMainLooper())
    private val refresher = object : Runnable {
        override fun run() {
            loadReports()
            handler.postDelayed(this, 30_000)
        }
    }
    private val permission = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { showMyLocation() }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)

        // Sembunyikan ActionBar lama jika tema masih menampilkannya agar tidak double bar
        supportActionBar?.hide()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#FDF9F7"))
        }

        // Top bar tema Rosewood & Ivory dengan tombol back + judul + menu Refresh & About
        val toolbar = Toolbar(this).apply {
            setBackgroundColor(Color.parseColor("#9E4758"))
            setTitleTextColor(Color.parseColor("#FDF9F7"))
            title = getString(R.string.app_name)

            overflowIcon?.setTint(Color.parseColor("#FDF9F7"))
            menu.add(0, 1, 0, "Refresh").setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
            menu.add(0, 2, 1, "About").setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER)
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    1 -> {
                        loadReports()
                        toast("Refreshing reports...")
                        true
                    }
                    2 -> {
                        startActivity(Intent(this@MainActivity, AboutActivity::class.java))
                        true
                    }
                    else -> false
                }
            }
        }
        root.addView(toolbar, LinearLayout.LayoutParams(-1, LinearLayout.LayoutParams.WRAP_CONTENT))

        val frame = FrameLayout(this).apply { id = View.generateViewId() }
        root.addView(frame, LinearLayout.LayoutParams(-1, 0, 1f))

        val btnReport = MaterialButton(this).apply {
            text = getString(R.string.report_a_stray_here)
            setBackgroundColor(Color.parseColor("#C96A7B"))
            setTextColor(Color.parseColor("#FDF9F7"))
            cornerRadius = (12 * resources.displayMetrics.density).toInt()
            setOnClickListener { showForm() }
        }
        val btnParams = LinearLayout.LayoutParams(-1, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            val pad = (12 * resources.displayMetrics.density).toInt()
            setMargins(pad, pad / 2, pad, pad)
        }
        root.addView(btnReport, btnParams)

        setContentView(root)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                finish()
            }
        })

        val fragment = supportFragmentManager.findFragmentById(frame.id) as SupportMapFragment?
            ?: SupportMapFragment.newInstance().also {
                supportFragmentManager.beginTransaction().add(frame.id, it).commit()
            }
        fragment.getMapAsync(this)
    }

    override fun onMapReady(googleMap: GoogleMap) {
        map = googleMap
        val initialCenter = LatLng(4.2105, 101.9758)
        googleMap.moveCamera(CameraUpdateFactory.newLatLngZoom(initialCenter, 6f))

        googleMap.setInfoWindowAdapter(object : GoogleMap.InfoWindowAdapter {
            override fun getInfoWindow(marker: Marker): View? = null
            override fun getInfoContents(marker: Marker) = TextView(this@MainActivity).apply {
                text = getString(R.string.marker_snippet_fmt, marker.title ?: "", marker.snippet ?: "")
                maxWidth = (260 * resources.displayMetrics.density).toInt()
            }
        })

        // Tap atau long press pada peta untuk memindahkan marker pinpoint
        googleMap.setOnMapClickListener { latLng -> setDraftPin(latLng) }
        googleMap.setOnMapLongClickListener { latLng -> setDraftPin(latLng) }
        googleMap.setOnMarkerDragListener(object : GoogleMap.OnMarkerDragListener {
            override fun onMarkerDragStart(marker: Marker) {}
            override fun onMarkerDrag(marker: Marker) {}
            override fun onMarkerDragEnd(marker: Marker) {
                if (marker == draftMarker) {
                    setDraftPin(marker.position)
                }
            }
        })

        if (hasLocation()) showMyLocation() else permission.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )
        loadReports()
    }

    private fun setDraftPin(latLng: LatLng, moveCamera: Boolean = false) {
        draftPinLat = latLng.latitude
        draftPinLng = latLng.longitude
        currentLat = latLng.latitude
        currentLng = latLng.longitude

        val marker = draftMarker
        if (marker == null) {
            draftMarker = map?.addMarker(
                MarkerOptions()
                    .position(latLng)
                    .title("Pinpoint report location")
                    .snippet("Drag or tap map to adjust")
                    .draggable(true)
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ROSE))
            )
        } else {
            marker.position = latLng
        }

        if (moveCamera) {
            map?.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 16f))
        }
    }

    private fun hasLocation() = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    private fun showMyLocation() {
        if (!hasLocation()) return toast("Precise location permission is needed")
        map?.isMyLocationEnabled = true
        LocationServices.getFusedLocationProviderClient(this)
            .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    val latLng = LatLng(loc.latitude, loc.longitude)
                    currentLat = loc.latitude
                    currentLng = loc.longitude
                    if (draftPinLat == null || draftPinLng == null) {
                        setDraftPin(latLng, moveCamera = true)
                    } else {
                        map?.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, 16f))
                    }
                }
            }
    }

    private fun request(body: JSONObject? = null): String {
        val url = BuildConfig.SERVER_URL.trimEnd('/') + "/api/reports"
        android.util.Log.d("PawsMapNet", "Calling $url method=${if (body != null) "POST" else "GET"}")
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000
            c.readTimeout = 10_000
            c.requestMethod = if (body != null) "POST" else "GET"
            c.setRequestProperty(
                "User-Agent",
                "PawsMap/1.0 (Android ${Build.VERSION.RELEASE}; ${Build.MODEL})"
            )
            if (body != null) {
                c.doOutput = true
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val code = c.responseCode
            val stream = if (code in 200..299) c.inputStream else c.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            android.util.Log.d("PawsMapNet", "HTTP $code: $text")
            check(code in 200..299) { "Server error $code: $text" }
            return text
        } finally {
            c.disconnect()
        }
    }

    private fun loadReports() = thread {
        try {
            val list = JSONArray(request())
            runOnUiThread {
                val m = map ?: return@runOnUiThread
                val savedDraftLat = draftPinLat
                val savedDraftLng = draftPinLng
                m.clear()
                draftMarker = null

                for (i in 0 until list.length()) {
                    val r = list.getJSONObject(i)
                    val category = r.getString("category")
                    m.addMarker(
                        MarkerOptions()
                            .position(LatLng(r.getDouble("latitude"), r.getDouble("longitude")))
                            .title(category)
                            .snippet(
                                "${r.getString("description")}\nBy ${r.getString("username")}\n${r.getString("created_at")}"
                            )
                            .icon(
                                BitmapDescriptorFactory.defaultMarker(
                                    hues[categories.indexOf(category).coerceAtLeast(0)]
                                )
                            )
                    )
                }

                // Pulihkan marker pinpoint setelah peta di-refresh
                if (savedDraftLat != null && savedDraftLng != null) {
                    setDraftPin(LatLng(savedDraftLat, savedDraftLng))
                }
            }
        } catch (_: Exception) {
            runOnUiThread { toast("Cannot load reports. Check your connection.") }
        }
    }

    @SuppressLint("MissingPermission")
    private fun showForm() {
        if (!hasLocation()) return toast("Allow precise location to report")

        // Pastikan ada marker pinpoint awal di tengah kamera bila belum pernah di-tap
        if (draftPinLat == null || draftPinLng == null) {
            val center = map?.cameraPosition?.target
            if (center != null) {
                setDraftPin(center)
            }
        }

        val sheet = BottomSheetDialog(this)
        val view = layoutInflater.inflate(R.layout.bottom_sheet_new_report, null)
        sheet.setContentView(view)

        val etUsername = view.findViewById<TextInputEditText>(R.id.etUsername)
        val actCategory = view.findViewById<AutoCompleteTextView>(R.id.actCategory)
        val etDescription = view.findViewById<TextInputEditText>(R.id.etDescription)
        val etContact = view.findViewById<TextInputEditText>(R.id.etContact)
        val tvPinnedLocation = view.findViewById<TextView>(R.id.tvPinnedLocation)
        val btnCancel = view.findViewById<MaterialButton>(R.id.btnCancelReport)
        val btnSend = view.findViewById<MaterialButton>(R.id.btnSendReport)

        actCategory.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_list_item_1, categories)
        )
        if (actCategory.text.isNullOrBlank()) {
            actCategory.setText(categories.first(), false)
        }

        val lat = draftPinLat ?: currentLat
        val lng = draftPinLng ?: currentLng
        if (lat != null && lng != null) {
            tvPinnedLocation.text = getString(R.string.pinned_location_fmt, lat, lng)
        } else {
            LocationServices.getFusedLocationProviderClient(this)
                .getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { loc ->
                    if (loc != null) {
                        setDraftPin(LatLng(loc.latitude, loc.longitude))
                        tvPinnedLocation.text = getString(
                            R.string.pinned_location_fmt,
                            loc.latitude,
                            loc.longitude
                        )
                    }
                }
        }

        btnCancel.setOnClickListener { sheet.dismiss() }
        btnSend.setOnClickListener {
            val n = etUsername.text?.toString()?.trim().orEmpty()
            val selectedCategory = actCategory.text?.toString()?.trim().orEmpty().ifEmpty {
                categories.first()
            }
            val d = etDescription.text?.toString()?.trim().orEmpty()
            val p = etContact.text?.toString()?.trim().orEmpty()
            val isAdoption = selectedCategory.equals("Up for Adoption", ignoreCase = true)

            when {
                n.isEmpty() -> etUsername.error = "Enter your name"
                d.length < 5 -> etDescription.error = "Describe the animal"
                isAdoption && p.isEmpty() -> etContact.error = "Add a contact"
                else -> {
                    btnSend.isEnabled = false
                    val body = JSONObject()
                        .put("username", n)
                        .put("category", selectedCategory)
                        .put("description", if (p.isEmpty()) d else "$d (Contact: $p)")
                        .put("device", "${Build.MANUFACTURER} ${Build.MODEL}")
                    submit(body, sheet, btnSend)
                }
            }
        }

        sheet.show()
    }

    @SuppressLint("MissingPermission")
    private fun submit(body: JSONObject, sheet: BottomSheetDialog, btnSend: MaterialButton) {
        val mainHandler = Handler(Looper.getMainLooper())
        var finished = false

        fun finishOnce(action: () -> Unit) {
            if (finished) return
            finished = true
            mainHandler.removeCallbacksAndMessages(null)
            runOnUiThread { action() }
        }

        fun sendWithLocation(lat: Double, lng: Double) {
            thread {
                currentLat = lat
                currentLng = lng
                val address = try {
                    @Suppress("DEPRECATION")
                    Geocoder(this).getFromLocation(lat, lng, 1)
                        ?.firstOrNull()?.getAddressLine(0)
                } catch (_: Exception) {
                    null
                }
                body.put("latitude", lat)
                    .put("longitude", lng)
                    .put("location", address ?: "Unknown")
                try {
                    request(body)
                    finishOnce {
                        sheet.dismiss()
                        toast("Report sent")
                        loadReports()
                    }
                } catch (e: Exception) {
                    android.util.Log.e("PawsMapNet", "POST failed", e)
                    finishOnce {
                        btnSend.isEnabled = true
                        toast("Send failed: ${e.javaClass.simpleName}: ${e.message}")
                    }
                }
            }
        }

        val pinnedLat = draftPinLat
        val pinnedLng = draftPinLng
        if (pinnedLat != null && pinnedLng != null) {
            sendWithLocation(pinnedLat, pinnedLng)
            return
        }

        val client = LocationServices.getFusedLocationProviderClient(this)
        mainHandler.postDelayed({
            if (finished) return@postDelayed
            val cachedLat = currentLat
            val cachedLng = currentLng
            if (cachedLat != null && cachedLng != null) {
                sendWithLocation(cachedLat, cachedLng)
            } else {
                client.lastLocation
                    .addOnSuccessListener { last ->
                        if (last != null) {
                            sendWithLocation(last.latitude, last.longitude)
                        } else {
                            finishOnce {
                                btnSend.isEnabled = true
                                toast("GPS timeout. Set location on map & retry.")
                            }
                        }
                    }
                    .addOnFailureListener {
                        finishOnce {
                            btnSend.isEnabled = true
                            toast("GPS timeout. Try again.")
                        }
                    }
            }
        }, 5_000)

        client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
            .addOnSuccessListener { loc ->
                if (loc != null) {
                    sendWithLocation(loc.latitude, loc.longitude)
                } else {
                    client.lastLocation.addOnSuccessListener { last ->
                        val lat = last?.latitude ?: currentLat
                        val lng = last?.longitude ?: currentLng
                        if (lat != null && lng != null) {
                            sendWithLocation(lat, lng)
                        } else {
                            finishOnce {
                                btnSend.isEnabled = true
                                toast("No GPS fix. Turn on location.")
                            }
                        }
                    }
                }
            }
            .addOnFailureListener { e ->
                android.util.Log.e("PawsMapNet", "Location failed", e)
                val lat = currentLat
                val lng = currentLng
                if (lat != null && lng != null) {
                    sendWithLocation(lat, lng)
                } else {
                    finishOnce {
                        btnSend.isEnabled = true
                        toast("Location failed: ${e.message}")
                    }
                }
            }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    override fun onResume() {
        super.onResume()
        handler.post(refresher)
    }

    override fun onPause() {
        handler.removeCallbacks(refresher)
        super.onPause()
    }
}