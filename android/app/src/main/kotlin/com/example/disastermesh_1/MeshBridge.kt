package com.example.disastermesh

import android.util.Log
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel
import io.flutter.plugin.common.EventChannel

import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.*

// Channels
private const val METHOD_CHANNEL = "mesh_channel"
private const val EVENT_CHANNEL = "mesh_events"
private const val SERVICE_ID = "disastermesh_service"

class MeshBridge(private val activity: FlutterActivity) {
    private val connectionsClient: ConnectionsClient = Nearby.getConnectionsClient(activity)
    private var localEndpointName: String = "AndroidDevice"
    private var connectedEndpoints: MutableSet<String> = mutableSetOf()

    private var eventSink: EventChannel.EventSink? = null

    fun setup(flutterEngine: FlutterEngine) {
        // MethodChannel
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, METHOD_CHANNEL).setMethodCallHandler { call, result ->
            when (call.method) {
                "init" -> {
                    startAdvertising()
                    startDiscovery()
                    result.success("Mesh initialized")
                }
                "send" -> {
                    val msg = call.argument<String>("msg") ?: ""
                    sendMessage(msg)
                    result.success("Message sent: $msg")
                }
                else -> result.notImplemented()
            }
        }

        // EventChannel
        EventChannel(flutterEngine.dartExecutor.binaryMessenger, EVENT_CHANNEL).setStreamHandler(
            object : EventChannel.StreamHandler {
                override fun onListen(arguments: Any?, events: EventChannel.EventSink?) {
                    eventSink = events
                }
                override fun onCancel(arguments: Any?) {
                    eventSink = null
                }
            }
        )
    }

    private fun startAdvertising() {
        val advertisingOptions = AdvertisingOptions.Builder().setStrategy(Strategy.P2P_CLUSTER).build()
        connectionsClient.startAdvertising(
            localEndpointName,
            SERVICE_ID,
            connectionLifecycleCallback,
            advertisingOptions
        ).addOnSuccessListener {
            Log.d("Mesh", "Started advertising")
        }.addOnFailureListener {
            Log.e("Mesh", "Advertising failed: ${it.message}")
        }
    }

    private fun startDiscovery() {
        val discoveryOptions = DiscoveryOptions.Builder().setStrategy(Strategy.P2P_CLUSTER).build()
        connectionsClient.startDiscovery(
            SERVICE_ID,
            endpointDiscoveryCallback,
            discoveryOptions
        ).addOnSuccessListener {
            Log.d("Mesh", "Started discovery")
        }.addOnFailureListener {
            Log.e("Mesh", "Discovery failed: ${it.message}")
        }
    }

    private val endpointDiscoveryCallback = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
            Log.d("Mesh", "Found endpoint: $endpointId (${info.endpointName})")
            connectionsClient.requestConnection(localEndpointName, endpointId, connectionLifecycleCallback)
        }
        override fun onEndpointLost(endpointId: String) {
            Log.d("Mesh", "Lost endpoint: $endpointId")
            connectedEndpoints.remove(endpointId)
        }
    }

    private val connectionLifecycleCallback = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, connectionInfo: ConnectionInfo) {
            Log.d("Mesh", "Connection initiated: $endpointId")
            connectionsClient.acceptConnection(endpointId, payloadCallback)
        }
        override fun onConnectionResult(endpointId: String, result: ConnectionResolution) {
            if (result.status.isSuccess) {
                Log.d("Mesh", "Connected: $endpointId")
                connectedEndpoints.add(endpointId)
            } else {
                Log.e("Mesh", "Connection failed: $endpointId")
            }
        }
        override fun onDisconnected(endpointId: String) {
            Log.d("Mesh", "Disconnected: $endpointId")
            connectedEndpoints.remove(endpointId)
        }
    }

    private val payloadCallback = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            payload.asBytes()?.let {
                val message = String(it)
                Log.d("Mesh", "Received from $endpointId: $message")
                eventSink?.success(message) // send to Flutter
            }
        }
        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {}
    }

    private fun sendMessage(message: String) {
        val payload = Payload.fromBytes(message.toByteArray())
        for (endpoint in connectedEndpoints) {
            connectionsClient.sendPayload(endpoint, payload)
        }
        Log.d("Mesh", "Sent: $message to $connectedEndpoints")
    }
}
