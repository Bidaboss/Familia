package fr.familia.app.feature.photothrow

import android.content.Context
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.AdvertisingOptions
import com.google.android.gms.nearby.connection.ConnectionInfo
import com.google.android.gms.nearby.connection.ConnectionLifecycleCallback
import com.google.android.gms.nearby.connection.ConnectionResolution
import com.google.android.gms.nearby.connection.ConnectionsClient
import com.google.android.gms.nearby.connection.ConnectionsStatusCodes
import com.google.android.gms.nearby.connection.DiscoveredEndpointInfo
import com.google.android.gms.nearby.connection.DiscoveryOptions
import com.google.android.gms.nearby.connection.EndpointDiscoveryCallback
import com.google.android.gms.nearby.connection.Payload
import com.google.android.gms.nearby.connection.PayloadCallback
import com.google.android.gms.nearby.connection.PayloadTransferUpdate
import com.google.android.gms.nearby.connection.Strategy
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

/** A phone of the family found nearby, ready to catch: [endpointId] for Nearby, [memberId] for its round. */
data class NearbyCatcher(val endpointId: String, val memberId: String)

/** A photo that arrived from a phone of the family next to this one. */
data class CaughtPhoto(val fromMemberId: String, val path: String, val album: String?)

/**
 * The link between two phones of the family (Nearby Connections, Bluetooth and Wi-Fi, offline, no
 * server). Every phone open on Familia, with the permission, *catches*: it shows itself nearby under
 * [ThrowProtocol.endpointName] and accepts on its own a throw of its family, never one of another.
 * The phone that throws *looks* for 8 s at most, then connects to the round chosen, sends the throw
 * and leaves. Nothing runs when Familia is not on screen: [startCatching] at the start of the
 * screens, [stopCatching] when they stop.
 *
 * One per app ([of]): a phone catches and throws with the same client.
 */
class PhotoThrowLink private constructor(private val client: ConnectionsClient) {

    private val caught = MutableSharedFlow<CaughtPhoto>(extraBufferCapacity = 4)

    /** The photos thrown to this phone while it catches. Shown at once, kept nowhere. */
    val incoming: SharedFlow<CaughtPhoto> = caught.asSharedFlow()

    @Volatile private var catchingAs: String? = null
    @Volatile private var catchingMark: String? = null

    /** Who is on the other side of each connection received: read from its name, checked again with the throw. */
    private val senders = ConcurrentHashMap<String, String>()

    /** The connections this phone asked for while throwing, until they answer. */
    private val outgoing = ConcurrentHashMap<String, CompletableDeferred<Boolean>>()
    private val sends = ConcurrentHashMap<Long, CompletableDeferred<Boolean>>()

    // ——— Catching ———

    /** Shows this phone to the family nearby. Again with the same [mark] and [memberId]: nothing. */
    fun startCatching(mark: String, memberId: String) {
        val name = ThrowProtocol.endpointName(mark, memberId)
        if (catchingAs == name) return
        if (catchingAs != null) client.stopAdvertising()
        catchingAs = name
        catchingMark = mark
        client.startAdvertising(name, ThrowProtocol.SERVICE_ID, catcherLife, options())
            .addOnFailureListener { if (catchingAs == name) catchingAs = null }
    }

    fun stopCatching() {
        if (catchingAs == null) return
        catchingAs = null
        catchingMark = null
        client.stopAdvertising()
    }

    private val catcherLife = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            val mark = catchingMark
            val sender = mark?.let { ThrowProtocol.memberOf(info.endpointName, it) }
            if (sender == null) {
                // Another family, or an older Familia: refused, never shown.
                client.rejectConnection(endpointId)
                return
            }
            senders[endpointId] = sender
            client.acceptConnection(endpointId, catcherPayloads)
        }

        override fun onConnectionResult(endpointId: String, resolution: ConnectionResolution) {
            if (resolution.status.statusCode != ConnectionsStatusCodes.STATUS_OK) senders.remove(endpointId)
        }

        override fun onDisconnected(endpointId: String) {
            senders.remove(endpointId)
        }
    }

    private val catcherPayloads = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) {
            val sender = senders[endpointId]
            val mark = catchingMark
            val bytes = payload.asBytes()
            val toss = if (sender != null && mark != null && payload.type == Payload.Type.BYTES && bytes != null) {
                ThrowProtocol.decode(bytes, mark, sender)
            } else {
                null
            }
            toss?.let { caught.tryEmit(CaughtPhoto(it.from, it.path, it.album)) }
            // One throw per connection: the other phone leaves too.
            client.disconnectFromEndpoint(endpointId)
            senders.remove(endpointId)
        }

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) = Unit
    }

    // ——— Throwing ———

    /**
     * The phones of the family of [mark] found nearby, without this one ([selfId]), as long as the
     * flow is collected. The screen stops at 8 s with nobody (écran F).
     */
    fun look(mark: String, selfId: String): Flow<List<NearbyCatcher>> = callbackFlow {
        val found = LinkedHashMap<String, NearbyCatcher>()
        val callback = object : EndpointDiscoveryCallback() {
            override fun onEndpointFound(endpointId: String, info: DiscoveredEndpointInfo) {
                val member = ThrowProtocol.memberOf(info.endpointName, mark) ?: return
                if (member == selfId) return
                // A phone met again after a cut keeps one round only.
                found.entries.removeAll { it.value.memberId == member }
                found[endpointId] = NearbyCatcher(endpointId, member)
                trySend(found.values.toList())
            }

            override fun onEndpointLost(endpointId: String) {
                if (found.remove(endpointId) != null) trySend(found.values.toList())
            }
        }
        trySend(emptyList())
        client.startDiscovery(ThrowProtocol.SERVICE_ID, callback, DiscoveryOptions.Builder().setStrategy(STRATEGY).build())
            .addOnFailureListener { close(it) }
        awaitClose { client.stopDiscovery() }
    }

    /**
     * Throws [toss] to [catcher]: connects, sends, leaves. True once the other phone has it; false
     * when it refused, went away or did not answer in [timeoutMs].
     */
    suspend fun throwTo(catcher: NearbyCatcher, toss: PhotoToss, selfId: String, timeoutMs: Long = THROW_TIMEOUT_MS): Boolean {
        val connected = CompletableDeferred<Boolean>()
        outgoing[catcher.endpointId] = connected
        return try {
            val ok = withTimeoutOrNull(timeoutMs) {
                client.requestConnection(ThrowProtocol.endpointName(toss.family, selfId), catcher.endpointId, throwerLife)
                    .addOnFailureListener { connected.complete(false) }
                if (!connected.await()) return@withTimeoutOrNull false
                val payload = Payload.fromBytes(ThrowProtocol.encode(toss))
                val sent = CompletableDeferred<Boolean>()
                sends[payload.id] = sent
                client.sendPayload(catcher.endpointId, payload).addOnFailureListener { sent.complete(false) }
                sent.await().also { sends.remove(payload.id) }
            }
            ok == true
        } finally {
            outgoing.remove(catcher.endpointId)
            client.disconnectFromEndpoint(catcher.endpointId)
        }
    }

    private val throwerLife = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(endpointId: String, info: ConnectionInfo) {
            if (outgoing.containsKey(endpointId)) {
                client.acceptConnection(endpointId, throwerPayloads)
            } else {
                client.rejectConnection(endpointId)
            }
        }

        override fun onConnectionResult(endpointId: String, resolution: ConnectionResolution) {
            outgoing[endpointId]?.complete(resolution.status.statusCode == ConnectionsStatusCodes.STATUS_OK)
        }

        override fun onDisconnected(endpointId: String) {
            outgoing[endpointId]?.complete(false)
        }
    }

    private val throwerPayloads = object : PayloadCallback() {
        override fun onPayloadReceived(endpointId: String, payload: Payload) = Unit

        override fun onPayloadTransferUpdate(endpointId: String, update: PayloadTransferUpdate) {
            when (update.status) {
                PayloadTransferUpdate.Status.SUCCESS -> sends[update.payloadId]?.complete(true)
                PayloadTransferUpdate.Status.FAILURE, PayloadTransferUpdate.Status.CANCELED -> sends[update.payloadId]?.complete(false)
                else -> Unit
            }
        }
    }

    private fun options() = AdvertisingOptions.Builder().setStrategy(STRATEGY).build()

    companion object {
        /** Each phone catches and looks at once, several phones together. */
        private val STRATEGY: Strategy = Strategy.P2P_CLUSTER

        /** Écran F: nobody found in 8 s. */
        const val LOOK_MS = 8_000L
        private const val THROW_TIMEOUT_MS = 10_000L

        @Volatile private var instance: PhotoThrowLink? = null

        fun of(context: Context): PhotoThrowLink =
            instance ?: synchronized(this) {
                instance ?: PhotoThrowLink(Nearby.getConnectionsClient(context.applicationContext)).also { instance = it }
            }
    }
}
