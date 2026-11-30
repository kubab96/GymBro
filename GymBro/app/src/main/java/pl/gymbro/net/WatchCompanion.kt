package pl.gymbro.net

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.companion.AssociationInfo
import android.companion.AssociationRequest
import android.companion.BluetoothDeviceFilter
import android.companion.CompanionDeviceManager
import android.content.Context
import android.content.IntentSender
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log

/**
 * Powiązanie GymBro z zegarkiem w systemowym menedżerze urządzeń
 * towarzyszących (CompanionDeviceManager).
 *
 * Sama usługa pierwszoplanowa pilota nie wystarcza na HyperOS. 28.11
 * czyszczenie pamięci („OneKeyClean" w `dumpsys activity exit-info`) trzy razy
 * ubiło ją razem z Zepp, a zablokowany autostart nie pozwolił jej wstać -
 * START_STICKY i [BootReceiver] nie dawały nic i pilot leżał martwy do
 * ręcznego otwarcia aplikacji. Zegarek nadawał w tym czasie w próżnię.
 *
 * Powiązanie to droga, którą Android przewidział dla aplikacji do zegarków:
 * - przy każdym połączeniu zegarka z telefonem system sam budzi GymBro przez
 *   [WatchPresenceService], choćby proces był ubity,
 * - powiązana aplikacja dostaje wyjątek od oszczędzania baterii bez osobnego
 *   okna i prawo startu usługi pierwszoplanowej z tła.
 *
 * Czego nie daje: na Androidzie 13 system nie podpina aplikacji ponownie po
 * ubiciu procesu, dopóki zegarek się nie rozłączy i nie połączy - w AOSP stoi
 * w tym miejscu TODO. Na ubicie przy stałym połączeniu pomaga dopiero
 * autostart, patrz [WatchLinkService.autostartAllowed].
 */
object WatchCompanion {

    private const val TAG = "GymBroLink"

    /** Urządzenie sparowane z telefonem - kandydat na zegarek. */
    data class Device(val name: String, val address: String)

    /** Zegarek przedstawia się nazwą w rodzaju „Amazfit Balance-C548". */
    private val WATCH = Regex("amazfit", RegexOption.IGNORE_CASE)

    /** Sparowane urządzenia, które wyglądają na zegarek, bez powtórek. */
    fun watches(devices: List<Device>): List<Device> =
        devices.filter { WATCH.containsMatchIn(it.name) }.distinctBy { it.address.uppercase() }

    /**
     * Zegarek do powiązania bez pytania: dokładnie jeden pasujący albo nic.
     *
     * Przy dwóch zegarkach zgadywanie byłoby gorsze niż pytanie - pilot
     * budziłby się na ten, który leży w szufladzie.
     */
    fun pick(devices: List<Device>): Device? = watches(devices).singleOrNull()

    /**
     * Czy ten telefon to umie. Budzenie na obecność zegarka jest od Androida
     * 12; wcześniej powiązanie dawałoby sam wyjątek od baterii, a ten ma
     * w Profilu osobny przycisk.
     */
    fun supported(context: Context): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_COMPANION_DEVICE_SETUP)

    /** Adresy zegarków powiązanych z GymBro, wielkimi literami. */
    fun linked(context: Context): List<String> {
        if (!supported(context)) return emptyList()
        val cdm = context.getSystemService(CompanionDeviceManager::class.java) ?: return emptyList()
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                cdm.myAssociations.mapNotNull { it.deviceMacAddress?.toString()?.uppercase() }
            } else {
                @Suppress("DEPRECATION")
                cdm.associations.map { it.uppercase() }
            }
        }.getOrDefault(emptyList())
    }

    /** Czy wolno czytać listę sparowanych - od Androida 12 to zgoda na urządzenia w pobliżu. */
    fun canReadBonded(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED

    /** Sparowane urządzenia albo null, gdy brakuje zgody, żeby je przeczytać. */
    @SuppressLint("MissingPermission")
    fun bonded(context: Context): List<Device>? {
        if (!canReadBonded(context)) return null
        val adapter = context.getSystemService(BluetoothManager::class.java)?.adapter
            ?: return emptyList()
        return runCatching {
            adapter.bondedDevices.map { Device(it.name ?: it.address, it.address) }
        }.getOrDefault(emptyList())
    }

    /**
     * Prośba o powiązanie z jednym, znanym zegarkiem.
     *
     * Adres i `singleDevice` razem, bo tylko wtedy system szuka także wśród
     * sparowanych urządzeń i pokazuje jedno pytanie. Bez adresu szukałby
     * zegarka skanowaniem, a zegarek połączony z telefonem się nie rozgłasza -
     * lista zostawałaby pusta.
     *
     * @param onChooser systemowe okno do pokazania; jego wynik wraca do ekranu
     * @param onError powód, gdy system odmówił od razu
     */
    fun associate(
        context: Context,
        address: String,
        onChooser: (IntentSender) -> Unit,
        onError: (String) -> Unit
    ) {
        val cdm = context.getSystemService(CompanionDeviceManager::class.java)
        if (cdm == null) {
            onError("Ten telefon nie obsługuje powiązań")
            return
        }
        val request = AssociationRequest.Builder()
            .addDeviceFilter(BluetoothDeviceFilter.Builder().setAddress(address).build())
            .setSingleDevice(true)
            .build()
        val callback = object : CompanionDeviceManager.Callback() {
            // Android 13 i nowsze.
            override fun onAssociationPending(intentSender: IntentSender) = onChooser(intentSender)

            // Android 12 - ten sam moment pod starą nazwą.
            @Suppress("OVERRIDE_DEPRECATION")
            override fun onDeviceFound(intentSender: IntentSender) = onChooser(intentSender)

            // Obserwacja od razu tutaj, nie dopiero w wyniku okna: ekran mógł
            // zniknąć w międzyczasie, a powiązanie bez obserwacji nic nie budzi.
            override fun onAssociationCreated(associationInfo: AssociationInfo) =
                observe(context, address)

            override fun onFailure(error: CharSequence?) =
                onError(error?.toString()?.takeIf { it.isNotBlank() } ?: NIE_POWIAZANO)
        }
        runCatching { cdm.associate(request, callback, null) }
            .onFailure { onError(it.message ?: NIE_POWIAZANO) }
    }

    /**
     * Od tej chwili system budzi GymBro, gdy zegarek łączy się z telefonem.
     *
     * Powtórzone nic nie zmienia - system pomija wywołanie, gdy już obserwuje -
     * więc można je wołać przy każdym starcie bez obawy o pętlę pobudek.
     */
    fun observe(context: Context, address: String) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val cdm = context.getSystemService(CompanionDeviceManager::class.java) ?: return
        runCatching { cdm.startObservingDevicePresence(address) }
            .onFailure { Log.w(TAG, "obserwacja zegarka", it) }
    }

    @Volatile
    private var observedAll = false

    /**
     * Każde powiązanie obserwowane - raz na proces.
     *
     * Na wypadek, gdyby aplikacja zginęła między zgodą w oknie a obserwacją:
     * takie powiązanie wygląda w Profilu na gotowe, a niczego nie budzi.
     */
    fun observeAll(context: Context) {
        if (observedAll) return
        observedAll = true
        linked(context).forEach { observe(context, it) }
    }

    private const val NIE_POWIAZANO = "System nie pozwolił powiązać zegarka"
}
