package com.example.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ConnectionType {
  WIFI,
  CELLULAR,
  ETHERNET,
  VPN,
  OFFLINE;

  val isWifi: Boolean
    get() = this == WIFI

  val isMobile: Boolean
    get() = this == CELLULAR

  val isConnected: Boolean
    get() = this != OFFLINE
}

class NetworkInfoProvider(context: Context) {

  private val connectivityManager =
    context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

  private val _connectionType = MutableStateFlow(readCurrentConnectionType())
  val connectionType: StateFlow<ConnectionType> = _connectionType.asStateFlow()

  private var registered = false

  private val networkCallback =
    object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        _connectionType.value = readCurrentConnectionType()
      }

      override fun onCapabilitiesChanged(
        network: Network,
        networkCapabilities: NetworkCapabilities,
      ) {
        _connectionType.value = readCurrentConnectionType()
      }

      override fun onLost(network: Network) {
        _connectionType.value = readCurrentConnectionType()
      }

      override fun onUnavailable() {
        _connectionType.value = ConnectionType.OFFLINE
      }
    }

  fun start() {
    if (registered) return
    _connectionType.value = readCurrentConnectionType()
    try {
      connectivityManager.registerDefaultNetworkCallback(networkCallback)
      registered = true
    } catch (_: Exception) {
      // Some older or restricted devices may throw if callback limit exceeded
    }
  }

  fun stop() {
    if (!registered) return
    try {
      connectivityManager.unregisterNetworkCallback(networkCallback)
    } catch (_: Exception) {
      // Ignore if already unregistered
    } finally {
      registered = false
    }
  }

  fun readCurrentConnectionType(): ConnectionType {
    val active = connectivityManager.activeNetwork ?: return ConnectionType.OFFLINE
    val caps = connectivityManager.getNetworkCapabilities(active) ?: return ConnectionType.OFFLINE
    val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    if (!hasInternet) return ConnectionType.OFFLINE

    return when {
      caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> ConnectionType.WIFI
      caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> ConnectionType.CELLULAR
      caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> ConnectionType.ETHERNET
      caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> ConnectionType.VPN
      else -> ConnectionType.WIFI
    }
  }
}
