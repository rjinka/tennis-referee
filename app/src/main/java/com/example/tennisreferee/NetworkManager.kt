package com.example.tennisreferee

import android.content.Context
import android.util.Log
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.*

class NetworkManager(private val context: Context) {

    private val strategy = Strategy.P2P_STAR
    private val serviceId = "com.example.tennisreferee.SERVICE_ID"
    
    // Callback for connection events
    var onConnectionInitiated: ((String, String) -> Unit)? = null
    var onEndpointConnected: ((String) -> Unit)? = null
    var onEndpointDisconnected: ((String) -> Unit)? = null
    var onDataReceived: ((String, ByteArray) -> Unit)? = null

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            Log.d("NetworkManager", "Connection initiated: ${info.endpointName}")
            onConnectionInitiated?.invoke(endpointId, info.endpointName)
            // Automatically accept for this demo
            Nearby.getConnectionsClient(context).acceptConnection(endpointId, payloadCallback)
        }

        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            when (result.status.statusCode) {
                ConnectionsStatusCodes.STATUS_OK -> {
                    Log.d("NetworkManager", "Connected to $endpointId")
                    onEndpointConnected?.invoke(endpointId)
                }
                else -> {
                    Log.e("NetworkManager", "Connection failed: ${result.status.statusCode}")
                }
            }
        }

        override fun onDisconnected(endpointId: String) {
            Log.d("NetworkManager", "Disconnected from $endpointId")
            onEndpointDisconnected?.invoke(endpointId)
        }
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            if (payload.type == Payload.Type.BYTES) {
                val bytes = payload.asBytes()
                if (bytes != null) {
                    onDataReceived?.invoke(endpointId, bytes)
                }
            }
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            // Handle transfer updates if needed
        }
    }

    fun startAdvertising(name: String) {
        val options = AdvertisingOptions.Builder().setStrategy(strategy).build()
        Nearby.getConnectionsClient(context)
            .startAdvertising(name, serviceId, connectionLifecycleCallback, options)
            .addOnSuccessListener { Log.d("NetworkManager", "Advertising started") }
            .addOnFailureListener { e -> Log.e("NetworkManager", "Advertising failed", e) }
    }

    fun startDiscovery(endpointName: String) {
        val options = DiscoveryOptions.Builder().setStrategy(strategy).build()
        Nearby.getConnectionsClient(context)
            .startDiscovery(serviceId, endpointDiscoveryCallback, options)
            .addOnSuccessListener { Log.d("NetworkManager", "Discovery started as $endpointName") }
            .addOnFailureListener { e -> Log.e("NetworkManager", "Discovery failed", e) }
            
        // Note: In P2P_STAR, the discoverer (client) doesn't broadcast a name during discovery itself usually,
        // but when requesting connection, we pass the name.
        // Actually, startDiscovery doesn't take a name. The name is passed in requestConnection.
        // So we need to store it or pass it to the callback.
        this.clientName = endpointName
    }
    
    private var clientName = "Camera Client"
    
    private val endpointDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
             Log.d("NetworkManager", "Endpoint found: ${info.endpointName}")
             Nearby.getConnectionsClient(context)
                 .requestConnection(clientName, endpointId, connectionLifecycleCallback)
        }

        override fun onEndpointLost(endpointId: String) {
             Log.d("NetworkManager", "Endpoint lost: $endpointId")
        }
    }

    fun stopAll() {
        Nearby.getConnectionsClient(context).stopAdvertising()
        Nearby.getConnectionsClient(context).stopDiscovery()
        Nearby.getConnectionsClient(context).stopAllEndpoints()
    }
}
