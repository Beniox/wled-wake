package io.github.beniox.wledalarm.wled

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.ext.SdkExtensions
import java.io.IOException
import kotlin.coroutines.resume
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class DiscoveredWled(val name: String, val address: DeviceAddress)

class WledDiscovery(context: Context) {
    private val nsd = context.getSystemService(NsdManager::class.java)
    private val wifi = context.applicationContext.getSystemService(WifiManager::class.java)
    private val hasModernNsd = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        SdkExtensions.getExtensionVersion(Build.VERSION_CODES.TIRAMISU) >= NSD_EXTENSION

    suspend fun find(onDevice: (DiscoveredWled) -> Unit) {
        val seen = mutableSetOf<DeviceAddress>()
        withTimeoutOrNull(SCAN_MILLIS) {
            browse().collect { service ->
                val resolved = resolve(service) ?: return@collect
                val address = resolved.address() ?: return@collect
                if (!seen.add(address)) return@collect
                if (withContext(Dispatchers.IO) { WledClient().isWledDevice(address) }) {
                    onDevice(DiscoveredWled(resolved.serviceName.orEmpty().toDeviceLabel(), address))
                }
            }
        }
    }

    private fun browse() = callbackFlow {
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) = Unit
            override fun onDiscoveryStopped(serviceType: String) {
                close()
            }
            override fun onStartDiscoveryFailed(serviceType: String, code: Int) {
                close(IOException("NSD $code"))
            }
            override fun onStopDiscoveryFailed(serviceType: String, code: Int) {
                close(IOException("NSD $code"))
            }
            override fun onServiceLost(service: NsdServiceInfo) = Unit
            override fun onServiceFound(service: NsdServiceInfo) {
                trySend(service)
            }
        }
        val multicast = if (hasModernNsd) null else wifi?.createMulticastLock("wledalarm:discovery")
        multicast?.acquire()
        try {
            nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
            awaitClose { ignoreCompletedOperation { nsd.stopServiceDiscovery(listener) } }
        } finally {
            multicast?.release()
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun resolve(service: NsdServiceInfo): NsdServiceInfo? =
        suspendCancellableCoroutine { continuation ->
            val listener = object : NsdManager.ResolveListener {
                override fun onResolveFailed(service: NsdServiceInfo, code: Int) {
                    continuation.resume(null)
                }
                override fun onServiceResolved(service: NsdServiceInfo) {
                    continuation.resume(service)
                }
            }
            nsd.resolveService(service, listener)
            continuation.invokeOnCancellation {
                if (hasModernNsd) ignoreCompletedOperation { nsd.stopServiceResolution(listener) }
            }
        }

    @Suppress("DEPRECATION")
    private fun NsdServiceInfo.address(): DeviceAddress? {
        if (port != HTTP_PORT) return null
        val addresses = if (hasModernNsd) hostAddresses else listOfNotNull(host)
        return addresses.firstNotNullOfOrNull { DeviceAddress.parse(it.hostAddress.orEmpty()) }
    }

    private fun ignoreCompletedOperation(stop: () -> Unit) {
        try {
            stop()
        } catch (_: IllegalArgumentException) {
            // NSD may already have removed the listener after delivering a failure.
        }
    }

    private companion object {
        const val SERVICE_TYPE = "_wled._tcp."
        const val HTTP_PORT = 80
        const val SCAN_MILLIS = 10_000L
        const val NSD_EXTENSION = 7
    }
}
