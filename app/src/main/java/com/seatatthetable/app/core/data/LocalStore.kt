package com.seatatthetable.app.core.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStoreFile
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeParseException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps the demo data on the phone, so posts, requests and rides are still there after the app closes.
 * Only for the demo build: a real backend (such as Firebase) replaces this.
 */
interface DemoStore {
    /** False until the saved data has loaded. The splash screen stays up until then. */
    val ready: StateFlow<Boolean>

    /** Loads the saved data, then saves every change. Call once, when the app starts. */
    fun start(scope: CoroutineScope)

    /** Wipes the saved data and goes back to the starting demo data, signed out. */
    suspend fun reset()
}

/** All iftar data in one piece, for saving. */
@Serializable
data class AppData(
    val currentUserId: String? = null,
    val users: List<User> = emptyList(),
    val mosques: List<Mosque> = emptyList(),
    val seats: List<Seat> = emptyList(),
    val requests: List<SeatRequest> = emptyList(),
    val reports: List<Report> = emptyList(),
    val notices: List<Notice> = emptyList(),
)

/** All prayer place and carpool data in one piece, for saving. */
@Serializable
data class CommunityData(
    val places: List<PrayerPlace> = emptyList(),
    val carpools: List<Carpool> = emptyList(),
    val rideRequests: List<RideRequest> = emptyList(),
    val rideReports: List<RideReport> = emptyList(),
)

/** What goes into the file. [version] changes when the saved shape changes, so old files are ignored. */
@Serializable
data class SavedState(
    val version: Int = 0,
    val app: AppData? = null,
    val community: CommunityData? = null,
) {
    companion object {
        const val VERSION = 1
    }
}

/** JSON for [SavedState]. Unknown fields are skipped, so adding a field never breaks an old file. */
object SavedStateJson {
    private val json = Json { ignoreUnknownKeys = true }
    fun encode(state: SavedState): String = json.encodeToString(SavedState.serializer(), state)
    fun decode(text: String): SavedState = json.decodeFromString(SavedState.serializer(), text)
}

private object SavedStateSerializer : Serializer<SavedState> {
    override val defaultValue = SavedState()

    override suspend fun readFrom(input: InputStream): SavedState = try {
        SavedStateJson.decode(input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("The saved data could not be read.", e)
    } catch (e: IllegalArgumentException) {
        throw CorruptionException("The saved data could not be read.", e)
    } catch (e: DateTimeParseException) {
        throw CorruptionException("The saved data has a bad date.", e)
    }

    override suspend fun writeTo(t: SavedState, output: OutputStream) {
        output.write(SavedStateJson.encode(t).encodeToByteArray())
    }
}

/** Saves the in-memory demo repositories to a JSON file with DataStore. */
@Singleton
class LocalStore @Inject constructor(
    @ApplicationContext context: Context,
    private val app: FakeRepository,
    private val community: FakeCommunityRepository,
) : DemoStore {

    private val store: DataStore<SavedState> = DataStoreFactory.create(
        serializer = SavedStateSerializer,
        // A broken file is replaced with an empty one, and the app starts from the demo data.
        corruptionHandler = ReplaceFileCorruptionHandler { SavedState() },
        produceFile = { context.dataStoreFile(FILE_NAME) },
    )

    private val _ready = MutableStateFlow(false)
    override val ready: StateFlow<Boolean> = _ready.asStateFlow()
    private var started = false

    @OptIn(FlowPreview::class)
    override fun start(scope: CoroutineScope) {
        if (started) return
        started = true
        scope.launch {
            try {
                val saved = withTimeoutOrNull(LOAD_TIMEOUT_MS) { store.data.first() }
                if (saved != null && saved.version == SavedState.VERSION && saved.app != null) {
                    app.restore(saved.app)
                    saved.community?.let(community::restore)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Could not load the saved data. Starting from the demo data.", e)
            } finally {
                _ready.value = true
            }
            // Save shortly after each change. Many quick changes (one tap can change several lists) become one write.
            merge(app.changes, community.changes)
                .debounce(SAVE_DELAY_MS)
                .collect { save() }
        }
    }

    override suspend fun reset() {
        app.resetToDemo()
        community.resetToDemo()
        save()
    }

    private suspend fun save() {
        try {
            store.updateData { SavedState(SavedState.VERSION, app.snapshot(), community.snapshot()) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Could not save the data.", e)
        }
    }

    private companion object {
        const val TAG = "LocalStore"
        const val FILE_NAME = "seat_demo_data.json"
        const val LOAD_TIMEOUT_MS = 3_000L
        const val SAVE_DELAY_MS = 300L
    }
}

// ---------- Dates and times as ISO text ("2026-12-09", "16:48", "2026-12-09T16:48") ----------

object LocalDateAsString : KSerializer<LocalDate> {
    override val descriptor = PrimitiveSerialDescriptor("seat.LocalDate", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDate = LocalDate.parse(decoder.decodeString())
}

object LocalTimeAsString : KSerializer<LocalTime> {
    override val descriptor = PrimitiveSerialDescriptor("seat.LocalTime", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalTime) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalTime = LocalTime.parse(decoder.decodeString())
}

object LocalDateTimeAsString : KSerializer<LocalDateTime> {
    override val descriptor = PrimitiveSerialDescriptor("seat.LocalDateTime", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDateTime) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDateTime = LocalDateTime.parse(decoder.decodeString())
}
