package pl.gymbro

import android.app.Application
import pl.gymbro.net.WatchLinkService

/**
 * Start procesu = start pilota, cokolwiek ten proces obudziło.
 *
 * Zmierzone 30.11 na HyperOS z włączonym autostartem: po czyszczeniu pamięci
 * system podnosi proces GymBro w 1,2 s, żeby zrestartować usługę pilota - ale
 * menedżer energii HyperOS (SmartPower, „service end" w logcacie) kończy ten
 * restart, zanim usługa ruszy. Proces stał pusty z zamkniętym portem ponad dwie
 * minuty, a zegarek nadawał w próżnię. Aplikacja w tym procesie startuje
 * normalnie, więc to ona stawia pilota sama, zamiast czekać na restart, który
 * system połyka.
 *
 * Tylko start, nigdy stop: proces wstaje też dla pilota w czasie treningu przy
 * wyłączonym „Działa też poza treningiem", a zatrzymanie go tutaj ubiłoby
 * właśnie ten trening.
 */
class GymBroApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        CrashLog.install(this)
        if (WatchLinkService.always(this)) {
            // Bez powiązania z zegarkiem system może nie pozwolić na start
            // usługi pierwszoplanowej z tła - wtedy pilot wstanie przy
            // otwarciu aplikacji, jak dotąd. Wyjątek nie może wywrócić procesu.
            runCatching { WatchLinkService.start(this) }
                .onFailure { CrashLog.note(this, "pilot nie wstal przy starcie procesu", it) }
        }
    }
}
