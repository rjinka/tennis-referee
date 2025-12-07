package com.example.tennisreferee

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.tennisreferee.databinding.ActivityMainBinding
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var viewBinding: ActivityMainBinding
    private lateinit var cameraManager: CameraManager
    private lateinit var refereeSystem: RefereeSystem
    private lateinit var networkManager: NetworkManager
    
    private var connectedCamerasCount = 0

    private val requestPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissions ->
            if (permissions.all { it.value }) {
                startCamera()
            } else {
                Toast.makeText(this, R.string.permission_required, Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        viewBinding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(viewBinding.root)

        refereeSystem = RefereeSystem(this)
        networkManager = NetworkManager(this)
        
        setupNetworkCallbacks()

        if (allPermissionsGranted()) {
            startCamera()
        } else {
            requestPermissions()
        }

        viewBinding.btnConnect.setOnClickListener {
            networkManager.startAdvertising("Referee Tablet")
            Toast.makeText(this, "Advertising as Referee Tablet...", Toast.LENGTH_SHORT).show()
            viewBinding.btnConnect.isEnabled = false
            viewBinding.btnJoin.isEnabled = false
            viewBinding.spinnerZone.isEnabled = false
        }

        // Populate Spinner
        val zones = CourtZone.values()
        val adapter = android.widget.ArrayAdapter(this, android.R.layout.simple_spinner_item, zones.map { it.humanName })
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        viewBinding.spinnerZone.adapter = adapter

        viewBinding.btnJoin.setOnClickListener {
            val selectedZone = zones[viewBinding.spinnerZone.selectedItemPosition]
            // We pass the zone ID as the endpoint name for simplicity in this demo
            // In a real app, we would send a handshake packet after connection
            networkManager.startDiscovery(selectedZone.id)
            
            Toast.makeText(this, "Joining as ${selectedZone.humanName}...", Toast.LENGTH_SHORT).show()
            viewBinding.btnConnect.isEnabled = false
            viewBinding.btnJoin.isEnabled = false
            viewBinding.spinnerZone.isEnabled = false
        }
    }

    private val connectedCameras = mutableMapOf<String, String>() // EndpointID -> ZoneID

    private fun setupNetworkCallbacks() {
        networkManager.onConnectionInitiated = { endpointId, endpointName ->
            // Store the zone name (endpointName) for this connection
            connectedCameras[endpointId] = endpointName
        }

        networkManager.onEndpointConnected = { endpointId ->
            connectedCamerasCount++
            val zoneName = connectedCameras[endpointId] ?: "Unknown"
            runOnUiThread {
                viewBinding.tvConnectedCameras.text = getString(R.string.connected_cameras, connectedCamerasCount)
                Toast.makeText(this, "Camera Connected: $zoneName", Toast.LENGTH_SHORT).show()
            }
        }
        
        networkManager.onEndpointDisconnected = { endpointId ->
            connectedCamerasCount--
            connectedCameras.remove(endpointId)
            runOnUiThread {
                viewBinding.tvConnectedCameras.text = getString(R.string.connected_cameras, connectedCamerasCount)
            }
        }
        
        // Handle data from remote cameras (e.g. ball coordinates)
        networkManager.onDataReceived = { endpointId, data ->
            // Parse data (assuming simple string "x,y" for demo)
            val message = String(data)
            try {
                val parts = message.split(",")
                if (parts.size == 2) {
                    val x = parts[0].toFloat()
                    val y = parts[1].toFloat()
                    val zoneId = connectedCameras[endpointId] ?: "remote"
                    refereeSystem.processBallPosition(x, y, zoneId)
                }
            } catch (e: Exception) {
                Log.e("MainActivity", "Error parsing data", e)
            }
        }
    }

    private fun startCamera() {
        cameraManager = CameraManager(
            this,
            this,
            viewBinding.viewFinder
        ) { x, y ->
            // On Ball Detected
            runOnUiThread {
                refereeSystem.processBallPosition(x, y)
                
                // Visual feedback for debug
                if (x < 0.1f || x > 0.9f) { // Simple visual check matching RefereeSystem logic
                     viewBinding.tvStatus.visibility = android.view.View.VISIBLE
                     viewBinding.tvStatus.postDelayed({
                         viewBinding.tvStatus.visibility = android.view.View.GONE
                     }, 1000)
                }
            }
        }
        cameraManager.startCamera()
    }

    private fun requestPermissions() {
        requestPermissionLauncher.launch(REQUIRED_PERMISSIONS)
    }

    private fun allPermissionsGranted() = REQUIRED_PERMISSIONS.all {
        ContextCompat.checkSelfPermission(baseContext, it) == PackageManager.PERMISSION_GRANTED
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::cameraManager.isInitialized) {
            cameraManager.shutdown()
        }
        refereeSystem.shutdown()
        networkManager.stopAll()
    }

    companion object {
        private val REQUIRED_PERMISSIONS = mutableListOf(
            Manifest.permission.CAMERA,
            Manifest.permission.RECORD_AUDIO
        ).apply {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_SCAN)
                add(Manifest.permission.BLUETOOTH_ADVERTISE)
                add(Manifest.permission.BLUETOOTH_CONNECT)
            }
            // Add location for older Android versions if needed for Bluetooth
            if (android.os.Build.VERSION.SDK_INT <= android.os.Build.VERSION_CODES.R) {
                 add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }.toTypedArray()
    }
}
