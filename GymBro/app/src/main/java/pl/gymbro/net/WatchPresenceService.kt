package pl.gymbro.net

import android.companion.AssociationInfo
import android.companion.CompanionDeviceService
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import pl.gymbro.CrashLog
import pl.gymbro.data.Db
import kotlin.concurrent.thread

/**
 * Pobudka od systemu: zegarek połączył się z telefonem.
 *
 * Usługę podpina system, gdy GymBro jest powiązany z zegarkiem
 * ([WatchCompanion]) - także wtedy, gdy proces był ubity, bo do tego właśnie
 * to służy. Podpięta trzyma proces przy życiu, dopóki zegarek jest w pobliżu;
 * tutaj zostaje już tylko postawić pilota.
 */
@RequiresApi(Build.VERSION_CODES.S)
class WatchPresenceService : CompanionDeviceService() {

    // Android 13 i nowsze.
    override fun onDeviceAppeared(associationInfo: AssociationInfo) = obudz()

    // Android 12.
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onDeviceAppeared(address: String) = obudz()

    // Zniknięcie zegarka nie zmienia niczego: pilot stoi dalej, a serie
    // i tak czekają w kolejce zegarka, aż ten wróci w zasięg.
    override fun onDeviceDisappeared(associationInfo: AssociationInfo) {}

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onDeviceDisappeared(address: String) {}

    private fun obudz() {
        CrashLog.install(this)
        Log.i(TAG, "zegarek polaczony - pilot wstaje")
        // Ta sama decyzja co przy otwarciu aplikacji: pilot na stałe albo
        // tylko w czasie treningu.
        if (WatchLinkService.always(this)) {
            postaw(this)
            return
        }
        // Trening sprawdzamy samym odczytem, nie przez SessionRepository.active:
        // tamto sprząta porzucone sesje, a pobudka od systemu nie ma prawa
        // niczego zmieniać w historii.
        val app = applicationContext
        thread(name = "gymbro-presence") {
            val trwa = runCatching {
                Db.get(app).readableDatabase
                    .rawQuery("SELECT 1 FROM session WHERE ended_at IS NULL LIMIT 1", null)
                    .use { it.moveToFirst() }
            }.getOrDefault(false)
            if (trwa) postaw(app)
        }
    }

    private companion object {
        const val TAG = "GymBroLink"

        /**
         * Start pilota z tła. Powiązanie daje do tego prawo, ale gdyby system
         * mimo to odmówił, wyjątek wywróciłby proces bez śladu - a to jedyna
         * droga, którą pilot wraca bez otwierania aplikacji.
         */
        fun postaw(context: android.content.Context) {
            runCatching { WatchLinkService.start(context) }
                .onFailure { CrashLog.note(context, "pilot nie wstal po pobudce od zegarka", it) }
        }
    }
}
