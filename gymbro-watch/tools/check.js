/*
 * Przejście przez aplikację zegarka bez zegarka.
 *
 * Ładuje prawdziwy `page/index.js`, podstawia zaślepki pod `@zos/*` i pod
 * telefon, a potem przechodzi scenariusze tak, jak robi to palec: naciśnij,
 * przesuń, wróć. Powstało po tym, jak dodatkowa seria po ukończeniu planu
 * zaczęła przeskakiwać na inne ćwiczenie i wyszło to dopiero na siłowni.
 *
 * Nie zastąpi oczu - nie powie, że napis się obcina ani że przejście mruga.
 * Pilnuje tego, co da się sprawdzić bez patrzenia: przepływu ekranów, licznika
 * serii, tego, na którym ćwiczeniu stoimy, i tego, że żaden klawisz nie
 * wypada do systemu.
 *
 * Uruchomienie: node tools/check.js
 */

const fs = require('fs')
const path = require('path')

// ---- Zaślepki systemu -----------------------------------------------------

const DEVICE_WIDTH = 480
const DEVICE_HEIGHT = 480

// Kolejka wywolan zwrotnych animacji. Na poziomie modulu, bo fabryka
// widgetow nie widzi zmiennych z loadPage().
const ANIMACJE = { wolne: false, czeka: [] }
// Odpala odlozone dotkniecia pol (KLIK_ZWLOKA_MS w stronie) - ustawiane
// przez harness, wolane przez onClick pola.
const KLIKI = {
  listy: [],
  // Strona bywa ladowana kilka razy - kazda ma swoje zegary.
  pusc: () => KLIKI.listy.forEach((zegary) => zegary
    .filter((z) => z.zywy && z.ms === 190)
    .forEach((z) => { z.zywy = false; z.fn() })),
  odczekaj: null
}

function makeWidget(type, options) {
  const w = {
    type: type,
    attrs: Object.assign({}, options),
    onClick: options && options.click_func,
    writes: 0,
    visible: true,
    setProperty(prop, value) {
      this.writes += 1
      if (prop === 'VISIBLE') {
        this.visible = !!value
        return
      }
      if (prop === 'ANIM') {
        this.anim = value
        // Przejście animuje się natychmiast; pętla przewijania nazwy nie ma
        // końca, więc jej wywołania zwrotnego nie ma czego udawać.
        //
        // W trybie `wolneAnimacje` wywołanie zwrotne czeka w kolejce zamiast
        // odpalić się od razu. Natychmiastowe kończenie ukrywało całą klasę
        // błędów: na zegarku animacja trwa 240 ms i w tym czasie da się
        // machnąć palcem drugi raz, a tu nie dało się tego odtworzyć wcale.
        if (typeof value.anim_complete_func === 'function') {
          if (ANIMACJE.wolne) ANIMACJE.czeka.push(value.anim_complete_func)
          else value.anim_complete_func()
        }
        return
      }
      if (prop === 'ANIM_STATUS') {
        this.animStatus = value
        if (!value) this.anim = null
        return
      }
      if (prop === 'MORE') {
        Object.assign(this.attrs, value)
        return
      }
      this.attrs[prop] = value
    },
    getProperty(prop) {
      return this.attrs[prop]
    },
    // Dotyk na widgecie, ktory nie jest przyciskiem - np. odliczanie przerwy.
    // Scenariusz wola go przez onClick, tak jak przycisk.
    addEventListener(event, fn) {
      this.sluchacze = this.sluchacze || {}
      this.sluchacze[event] = fn
      // onClick pola to dotkniecie i odczekanie, az zadziala.
      if (event === 'CLICK_UP') {
        this.onClick = (info) => {
          // Prawdziwe dotkniecie przychodzi chwile po poprzednim gescie,
          // nie w tej samej milisekundzie.
          if (KLIKI.odczekaj) KLIKI.odczekaj()
          fn(info)
          if (KLIKI.pusc) KLIKI.pusc()
        }
      }
    }
  }
  return w
}

const hmUI = {
  widget: { TEXT: 'TEXT', BUTTON: 'BUTTON', FILL_RECT: 'FILL_RECT', ARC: 'ARC', IMG: 'IMG' },
  event: { CLICK_UP: 'CLICK_UP', CLICK_DOWN: 'CLICK_DOWN', MOVE: 'MOVE', MOVE_OUT: 'MOVE_OUT' },
  prop: {
    MORE: 'MORE', VISIBLE: 'VISIBLE', ANIM: 'ANIM',
    X: 'X', Y: 'Y', W: 'W', H: 'H', ALPHA: 'ALPHA'
  },
  align: { CENTER_H: 'CH', CENTER_V: 'CV', LEFT: 'L', RIGHT: 'R' },
  text_style: { NONE: 'NONE', WRAP: 'WRAP', ELLIPSIS: 'ELLIPSIS' },
  createWidget: makeWidget,
  // Pomiar napisu, tak jak robi to system zegarka. Szerokosc znaku zalezy
  // od pisma, wiec scenariusz moze ja ustawic i sprawdzic obie drogi:
  // z pomiarem i bez niego, gdy system go nie udostepnia.
  getTextLayout(text, opcje) {
    if (hmUI.brakPomiaru) throw new Error('brak pomiaru')
    return {
      width: Math.ceil(String(text).length * hmUI.szerokoscZnaku),
      height: 30
    }
  },
  szerokoscZnaku: 9,
  brakPomiaru: false
}

const GESTURE_LEFT = 'left'
const GESTURE_RIGHT = 'right'
const GESTURE_UP = 'up'
const GESTURE_DOWN = 'down'
const KEY_HOME = 'home'
const KEY_BACK = 'back'
const KEY_SELECT = 'select'
const KEY_SHORTCUT = 'shortcut'
const KEY_EVENT_CLICK = 'click'

const VIBRATOR_SCENE_SHORT_LIGHT = 'light'
const VIBRATOR_SCENE_SHORT_MIDDLE = 'middle'
const VIBRATOR_SCENE_SHORT_STRONG = 'strong'
const VIBRATOR_SCENE_DURATION = 'duration'
const VIBRATOR_SCENE_DURATION_LONG = 'duration-long'
const VIBRATOR_SCENE_NOTIFICATION = 'notification'
const VIBRATOR_SCENE_STRONG_REMINDER = 'reminder'

const buzzes = []

class HeartRate {
  getCurrent() { return 120 }
  getLast() { return 120 }
  onCurrentChange() {}
  offCurrentChange() {}
}

class Calorie {
  getCurrent() { return Calorie.wartosc }
  onChange() {
    // Nie kazda wersja systemu musi to mieć - kod ma to przezyc.
    if (Calorie.bezNasluchu) throw new Error('brak nasluchu')
  }
  offChange() {}
}
Calorie.wartosc = 300
Calorie.bezNasluchu = false

const LICZNIK = { ile: 0, bajtow: 0, klucze: {}, odczyty: {} }
class LocalStorage {
  constructor() { this.dane = LocalStorage.dane }
  setItem(k, v) { const t = String(v); LICZNIK.ile++; LICZNIK.bajtow += t.length; LICZNIK.klucze[k] = (LICZNIK.klucze[k] || 0) + 1; this.dane[k] = t }
  // Odczyt pliku kosztuje na zegarku tyle co zapis - liczymy i jego.
  getItem(k, d) { LICZNIK.odczyty[k] = (LICZNIK.odczyty[k] || 0) + 1; return this.dane[k] === undefined ? d : this.dane[k] }
  removeItem(k) { delete this.dane[k]; return true }
  clear() { Object.keys(this.dane).forEach((k) => delete this.dane[k]) }
}
LocalStorage.dane = {}

class Vibrator {
  start(option) { buzzes.push(option && option.mode) }
  stop() {}
}

// ---- Zaślepka telefonu ----------------------------------------------------

/**
 * Odpowiada dokładnie tak jak `WatchApi` na telefonie, z tą samą regułą
 * wyboru bieżącego ćwiczenia: pierwsze nieukończone, a gdy wszystkie są
 * zrobione - ostatnie. To właśnie ta reguła wywracała dodatkowe serie.
 */
function makePhone() {
  const plan = [
    { id: 1, name: 'Przysiad ze sztangą', sets: 2, weight: 80, reps: 8, step: 2.5, restSec: 180, repsFrom: 8, repsTo: 10 },
    { id: 2, name: 'Wyciskanie sztangi leżąc', sets: 2, weight: 70, reps: 10, step: 2.5, restSec: 180, repsFrom: 8, repsTo: 10 },
    { id: 3, name: 'OHP', sets: 2, weight: 36, reps: 10, step: 2.5, restSec: 105, repsFrom: 8, repsTo: 10 }
  ]
  // Najdluzsza nazwa, jaka ma sens w planie silowym - do sprawdzenia tarczy.
  // Osiem cwiczen, zeby sprawdzic, co robi lista dluzsza niz ekran.
  const dodatkowe = [4, 5, 6, 7, 8].map((id) => ({
    id: id, name: "Cwiczenie numer " + id, sets: 2, weight: 20, reps: 10,
    step: 2.5, restSec: 90, repsFrom: 8, repsTo: 10
  }))
  const DLUGA = 'Wyciskanie hantli nad glowa w siadzie z oparciem'
  const phone = {
    active: false,
    done: {},
    log: [],
    polecenia: [],
    // Slady po zniknieciu aplikacji - jak awarie.txt. Telefon sprzed tej
    // zmiany nie zna sciezki i odmawia.
    slady: [],
    bezSladow: false,
    seen: {},
    localIds: {},
    starty: [],
    gubiOdpowiedz: false,
    wstrzymane: false,
    zatrzymane: [],
    paused: false,
    wpisy: {},
    kolejnyId: 1,
    dluga: false,
    setDlugaNazwa(on) { phone.dluga = on },
    duzo: false,
    setDuzoCwiczen(on) { phone.duzo = on },
    glucha: false,
    twardyDol: false,
    setTwardyDol(on) { phone.twardyDol = on },
    // Lista progow podana wprost - stos z talerzykiem albo z wlasnym koncem.
    twardaGora: false,
    drabinka: null,
    setDrabinka(progi, twarda) { phone.drabinka = progi; phone.twardaGora = !!twarda },
    // Skok ustawiony przy cwiczeniu w planie; null - ten z planu powyzej.
    krok: null,
    setKrok(kg) { phone.krok = kg },
    ladderOf(ex) {
      if (phone.drabinka) return phone.drabinka.slice()
      const w = ex.weight
      const out = []
      for (let i = -3; i <= 3; i++) out.push(Math.round((w + i * 2.5) * 100) / 100)
      return out
    },
    setGlucha(on) { phone.glucha = on },
    // Jak LiveSession na telefonie: na nastepna serie idzie to, co stoi
    // w ostatniej zapisanej. Za przelacznikiem, bo reszta scenariuszy
    // liczy na staly ciezar z planu.
    jakOstatnia: false,
    setJakOstatnia(on) { phone.jakOstatnia = on },
    zOstatniej(e) {
      const wpisy = phone.wpisy[e.id] || []
      const ost = wpisy[wpisy.length - 1]
      if (!phone.jakOstatnia || !ost) return e
      return Object.assign({}, e, { weight: ost.weight, reps: ost.reps })
    },
    // Odpowiedzi czekaja, zamiast wracac od razu. Tak zachowuje sie telefon,
    // gdy odpowiedz juz leci, a w miedzyczasie dzieje sie cos na zegarku.
    wstrzymajOdpowiedzi(on) { phone.wstrzymane = on },
    // Jedna, najstarsza. Objaw widac wlasnie POMIEDZY odpowiedziami,
    // wiec zwolnienie wszystkich naraz by go przykrylo.
    puscJedna() {
      const f = phone.zatrzymane.shift()
      if (f) f()
      return !!f
    },
    puscOdpowiedzi() {
      const czekajace = phone.zatrzymane.splice(0)
      czekajace.forEach((f) => f())
      return czekajace.length
    },
    // Telefon wykonuje polecenie, ale odpowiedz ginie po drodze.
    // Najgrozniejszy przypadek: zegarek nie wie, czy doszlo.
    setGubiOdpowiedz(on) { phone.gubiOdpowiedz = on },
    DLUGA: DLUGA,
    reset() {
      phone.active = false
      phone.done = {}
      phone.log = []
      phone.wpisy = {}
      phone.kolejnyId = 1
    },
    // Plan jednostki tak, jakby trening dopiero sie zaczynal.
    podglad() {
      return plan.map((e) => ({
        id: e.id, name: e.name, done: 0, sets: e.sets,
        weight: e.weight, reps: e.reps, step: phone.krok || e.step,
        repsFrom: e.repsFrom, repsTo: e.repsTo, entries: [],
        ladder: phone.ladderOf(e), atMin: false, atMax: false,
        restSec: e.restSec, hasWeight: true, unit: 'kg'
      }))
    },
    state() {
      if (!phone.active) return { active: false, next: phone.kolejna() }
      phone.stany += 1
      const lista = phone.duzo ? plan.concat(dodatkowe) : plan
      const exercises = lista.map((e) => phone.zOstatniej(e)).map((e) => ({
        id: e.id, name: phone.dluga && e.id === 1 ? DLUGA : e.name,
        done: phone.done[e.id] || 0,
        sets: e.sets, weight: e.weight, reps: e.reps, step: phone.krok || e.step,
        repsFrom: e.repsFrom, repsTo: e.repsTo,
        entries: (phone.wpisy[e.id] || []).map((w) => {
          const wpis = {
            id: w.id, weight: w.weight, reps: w.reps,
            rir: w.rir === undefined ? -1 : w.rir, warmup: false
          }
          // Jak WatchApi.entries: godzina zapisu to tozsamosc serii.
          // Telefon sprzed tej zmiany jej nie wysylal.
          if (!phone.bezGodzin) wpis.doneAt = w.doneAt
          return wpis
        }),
        ladder: phone.ladderOf(e),
        atMin: phone.twardyDol,
        atMax: phone.twardaGora,
        restSec: e.restSec, hasWeight: true, unit: 'kg'
      }))
      let current = exercises.findIndex((e) => e.done < e.sets)
      if (current < 0) current = exercises.length - 1
      const sets = exercises.reduce((n, e) => n + e.done, 0)
      return {
        active: true,
        plan: 'A - sztanga',
        elapsedMin: 10,
        elapsedSec: 600,
        paused: !!phone.paused,
        sessionId: 101,
        localId: phone.lokalny || '',
        planId: phone.planId || 1,
        next: phone.kolejna(),
        hrZones: { max: 187, easy: 112, aerobic: 131, tempo: 150, anaerobic: 168 },
        current: current,
        totals: {
          sets: sets, reps: sets * 8, tonnage: sets * 640,
          complete: exercises.every((e) => e.done >= e.sets)
        },
        exercises: exercises
      }
    },
    // Telefon sprzed paczek: BATCH to dla niego nieznane zadanie.
    starePaczki: false,
    paczki: 0,
    // Telefon sprzed odpowiedzi samym potwierdzeniem - na lite 2 odsyla stan.
    bezPotwierdzen: false,
    // Ile pelnych stanow telefon wyslal w odpowiedzi na polecenia.
    stany: 0,
    // Kiedy jednostka byla ostatnio robiona - jak lastFinishedAll w telefonie.
    lastDone: { 1: 3000, 2: 1000, 3: 2000 },
    planId: null,
    jednostki: [
      { id: 1, name: 'A - sztanga' },
      { id: 2, name: 'B - hantle' },
      { id: 3, name: 'C - wyciągi' }
    ],
    // Kolejnosc treningow jak UnitOrder w telefonie: { order, pos, from, counted }.
    // Bez niej zaslepka jest telefonem sprzed tej zmiany - najdawniej robiona,
    // pierwsza przy remisie.
    kolejnosc: null,
    policz(planId, kto) {
      const k = phone.kolejnosc
      const n = k.order.length
      for (let i = 0; i < n; i++) {
        if (k.order[(k.pos + i) % n] === planId) {
          k.pos = (k.pos + i + 1) % n
          k.counted.push(kto)
          return
        }
      }
    },
    odNastepnej() {
      const k = phone.kolejnosc
      if (!k) return phone.jednostki
      const n = k.order.length
      const ids = k.order.map((_, i) => k.order[(k.pos + i) % n]).filter((id, i, a) => a.indexOf(id) === i)
      return ids.map((id) => phone.jednostki.filter((u) => u.id === id)[0])
    },
    kolejna() {
      if (phone.kolejnosc) {
        const u = phone.odNastepnej()[0]
        return { id: u.id, name: u.name }
      }
      let k = phone.jednostki[0]
      phone.jednostki.forEach((u) => { if ((phone.lastDone[u.id] || 0) < (phone.lastDone[k.id] || 0)) k = u })
      return { id: k.id, name: k.name }
    },
    // Jak ack() w WatchApi.
    potwierdzenie() {
      if (!phone.active) return { ok: true, active: false, next: phone.kolejna() }
      let sets = 0
      let reps = 0
      let kg = 0
      let rirs = 0
      Object.keys(phone.wpisy).forEach((k) => phone.wpisy[k].forEach((w) => {
        sets += 1
        reps += w.reps || 0
        kg += Math.round((w.weight || 0) * 100)
        rirs += w.rir === undefined || w.rir === null ? -1 : w.rir
      }))
      const p = {
        ok: true, ack: true, active: true, sessionId: 101, localId: phone.lokalny || '',
        sets: sets, reps: reps, paused: !!phone.paused
      }
      // Ciezar i zapas w sumie kontrolnej - telefon sprzed tej zmiany ich nie podawal.
      if (!phone.bezGodzin) { p.kg = kg; p.rirs = rirs }
      return p
    },
    // Znaczniki polecen -> numer serii, ktora zalozyly. Jak w WatchApi.
    serieZnacznikow: {},
    setIdOf(params) {
      if (params.setId) return params.setId
      if (params.ref) return phone.serieZnacznikow[params.ref] || 0
      return 0
    },
    request(req) {
      if (req.method === 'TRACE') {
        if (phone.bezSladow) return { error: 'nieznana sciezka', reject: true }
        const t = req.params.text
        // Jak slad() w WatchApi: ponowiony po zgubionej odpowiedzi - raz.
        if (phone.slady[phone.slady.length - 1] !== t) phone.slady.push(t)
        return { ok: true }
      }
      if (req.method === 'BATCH') {
        if (phone.starePaczki) return { error: 'nieznana sciezka', reject: true }
        phone.paczki += 1
        const results = (req.params.items || []).map((it) => {
          const r = phone.wykonaj({ method: it.m, params: it.p || {} })
          if (r && r.error) return { error: r.error }
          const w = { ok: true }
          if (r && r.setId) w.setId = r.setId
          return w
        })
        const ack = req.params.lite === 2 && !phone.bezPotwierdzen
        return { results: results, state: ack ? phone.potwierdzenie() : phone.state() }
      }
      const wynik = phone.wykonaj(req)
      // Samo potwierdzenie zamiast stanu - jak stan() w WatchApi przy lite 2.
      // START i odpowiedzi bez stanu (odmowa, FINISH) zostaja jak byly.
      const ack = req.params && req.params.lite === 2 && !phone.bezPotwierdzen
      if (ack && wynik && !wynik.error && wynik.exercises) {
        const p = phone.potwierdzenie()
        if (wynik.setId) p.setId = wynik.setId
        phone.stany -= 1
        return p
      }
      return wynik
    },
    wykonaj(req) {
      const cid = req.params && req.params.cid
      if (cid && phone.seen[cid]) {
        const st = phone.state()
        if (phone.serieZnacznikow[cid]) st.setId = phone.serieZnacznikow[cid]
        return st
      }
      const wynik = phone.obsluz(req)
      // Jak w WatchApi: znacznik zapamietany dopiero po udanym wykonaniu.
      if (cid && !(wynik && wynik.error)) {
        phone.seen[cid] = true
        if (wynik && wynik.setId) phone.serieZnacznikow[cid] = wynik.setId
      }
      return wynik
    },
    obsluz(req) {
      if (req.params && String(req.params.sid || '').indexOf('w-obcy') === 0) {
        return { error: 'brak trwajacego treningu', reject: true }
      }
      switch (req.method) {
        case 'STATE':
          return phone.state()
        case 'UNITS': {
          // Jednostka niesie caly swoj plan: z tego zegarek sklada trening,
          // gdy telefonu nie ma w zasiegu.
          const lista = {
            program: 'FBW',
            hrZones: { max: 187, easy: 112, aerobic: 131, tempo: 150, anaerobic: 168 },
            burn: { k0: -6.1, k1: 0.116 },
            units: phone.odNastepnej().map((u) => {
              const j = {
                id: u.id, name: u.name, exercises: 3,
                next: u.id === phone.kolejna().id,
                plan: phone.podglad()
              }
              if (!phone.kolejnosc) j.lastDone = phone.lastDone[u.id] || 0
              return j
            })
          }
          const kol = phone.kolejnosc
          if (kol && req.params && req.params.order) {
            lista.order = kol.order.slice()
            lista.pos = kol.pos
            lista.orderFrom = kol.from
            lista.counted = kol.counted.slice()
          }
          // Skrot jak w WatchApi.units: ta sama lista - samo "bez zmian".
          // Telefon sprzed tej zmiany skrotu nie zna i zawsze odsyla calosc.
          if (phone.bezSkrotu) return lista
          const tekst = JSON.stringify(lista)
          let h = 0
          for (let i = 0; i < tekst.length; i++) h = (h * 31 + tekst.charCodeAt(i)) | 0
          const v = 'v' + (h >>> 0).toString(16)
          if (req.params && req.params.v === v) {
            phone.unitsBezZmian = (phone.unitsBezZmian || 0) + 1
            return { same: true, v: v }
          }
          phone.unitsPelne = (phone.unitsPelne || 0) + 1
          lista.v = v
          return lista
        }
        case 'START': {
          // Sesja moze przyjsc ze znacznikiem nadanym na zegarku. Powtorzone
          // zgloszenie trafia na te sama sesje i nie zaklada drugiej - tak
          // samo jak w telefonie, gdzie pilnuje tego indeks jednoznaczny.
          const lid = req.params.localId
          if (lid && phone.localIds[lid]) return phone.state()
          if (lid) phone.localIds[lid] = true
          // Nowa sesja na telefonie zaczyna sie niewstrzymana - podsumowanie
          // poprzedniego treningu zostawialo tu wstrzymanie na nastepny.
          phone.paused = false
          phone.active = true
          phone.planId = req.params.planId || null
          phone.lokalny = lid || ''
          phone.done = {}
          phone.wpisy = {}
          phone.starty.push({
            localId: lid || null,
            startedAt: req.params.startedAt || null,
            planId: req.params.planId
          })
          return phone.state()
        }
        case 'SET': {
          const id = req.params.exerciseId
          // Jak WatchApi.addSet: ta sama godzina zapisu w tym cwiczeniu to ta
          // sama seria - takze wtedy, gdy pamiec powtorek zginela z usluga.
          const godzina = req.params.doneAt
          const juz = !phone.bezGodzin && godzina
            ? (phone.wpisy[id] || []).filter((w) => w.doneAt === godzina)[0]
            : null
          if (juz) {
            const st = phone.state()
            st.setId = juz.id
            return st
          }
          phone.done[id] = (phone.done[id] || 0) + 1
          const wpis = {
            id: phone.kolejnyId++, weight: req.params.weight, reps: req.params.reps,
            rir: req.params.rir === undefined || req.params.rir < 0 ? undefined : req.params.rir,
            doneAt: godzina || null
          }
          if (!phone.wpisy[id]) phone.wpisy[id] = []
          phone.wpisy[id].push(wpis)
          phone.log.push({
            id: id, weight: wpis.weight, reps: wpis.reps,
            doneAt: req.params.doneAt || null
          })
          const st = phone.state()
          st.setId = wpis.id
          return st
        }
        case 'EDIT': {
          const setId = phone.setIdOf(req.params)
          let trafiony = null
          Object.keys(phone.wpisy).forEach((k) => {
            phone.wpisy[k].forEach((w) => { if (w.id === setId) trafiony = w })
          })
          if (!trafiony) return { error: 'nie ma takiej serii' }
          if (req.params.weight !== undefined) trafiony.weight = req.params.weight
          if (req.params.reps !== undefined) trafiony.reps = req.params.reps
          if (req.params.rir !== undefined) trafiony.rir = req.params.rir
          phone.log.push({
            setId: setId, weight: trafiony.weight, reps: trafiony.reps,
            rir: trafiony.rir
          })
          return phone.state()
        }
        case 'RIR': {
          // Zapas dla ostatniej serii cwiczenia - bez numeru serii, tak jak
          // robi to telefon. Zegarek pyta o zapas zanim pozna ten numer.
          const eid = req.params.exerciseId
          const lista = phone.wpisy[eid] || []
          const wskazany = phone.setIdOf(req.params)
          const ost = wskazany ? lista.filter((w) => w.id === wskazany)[0] : lista[lista.length - 1]
          if (!ost) return { error: 'nie ma takiej serii' }
          ost.rir = req.params.rir
          phone.log.push({ setId: ost.id, weight: ost.weight, reps: ost.reps, rir: ost.rir })
          return phone.state()
        }
        case 'DELETE': {
          const sid = phone.setIdOf(req.params)
          Object.keys(phone.wpisy).forEach((k) => {
            const i = phone.wpisy[k].findIndex((w) => w.id === sid)
            if (i < 0) return
            phone.wpisy[k].splice(i, 1)
            phone.done[k] = Math.max(0, (phone.done[k] || 0) - 1)
          })
          return phone.state()
        }
        case 'UNDO': {
          const id = req.params.exerciseId
          phone.done[id] = Math.max(0, (phone.done[id] || 0) - 1)
          if (phone.wpisy[id]) phone.wpisy[id].pop()
          return phone.state()
        }
        case 'FINISH':
          phone.active = false
          phone.endedAt = req.params.endedAt || null
          if (phone.planId) phone.lastDone[phone.planId] = Date.now()
          // Trening bez serii nie przesuwa kolejnosci.
          if (phone.kolejnosc && Object.keys(phone.wpisy).some((x) => phone.wpisy[x].length)) {
            phone.policz(phone.planId, phone.lokalny || '101')
          }
          return { active: false, next: phone.kolejna() }
        case 'PAUSE':
          phone.paused = true
          phone.polecenia.push('PAUSE')
          return phone.state()
        case 'RESUME':
          phone.paused = false
          phone.polecenia.push('RESUME')
          return phone.state()
        default:
          return { error: 'nieznane zadanie' }
      }
    }
  }
  return phone
}

// ---- Ładowanie strony -----------------------------------------------------

/**
 * Prawdziwy `shared/message.js` na zaślepce Bluetooth.
 *
 * Reszta harnessu podstawia gotowy `messageBuilder`, więc nasłuchy zostające
 * po nieudanych żądaniach nie były nigdzie widoczne.
 */
function loadMessage() {
  // MESSAGE=sciezka puszcza te same scenariusze na starej wersji, jak STRONA.
  const gdzie = (plik) => (plik === 'message.js' && process.env.MESSAGE) ||
    path.join(__dirname, '..', 'shared', plik)
  const czytaj = (plik) => fs.readFileSync(gdzie(plik), 'utf8')
    .replace(/^import.*$/gm, '').replace(/^export /gm, '')
  const zegary = []
  class Szyna {
    constructor() { this.map = new Map() }
    on(t, cb) { this.map.has(t) ? this.map.get(t).push(cb) : this.map.set(t, [cb]) }
    off(t, cb) {
      if (!cb) { this.map.delete(t); return }
      const i = (this.map.get(t) || []).indexOf(cb)
      if (i >= 0) this.map.get(t).splice(i, 1)
    }
    emit(t, ...a) { for (const cb of this.map.get(t) || []) cb(...a) }
  }
  const cicho = () => {}
  const Logger = { getLogger: () => ({ debug: cicho, warn: cicho, error: cicho, log: cicho }) }
  const body = czytaj('data.js') + czytaj('defer.js') + czytaj('message.js') + '\n;return { MessageBuilder, json2buf }'
  // eslint-disable-next-line no-new-func
  const m = new Function('EventBus', 'Logger', 'Buffer', 'setTimeout', 'clearTimeout', '__ZEPPOS__', body)(
    Szyna, Logger, Buffer,
    (fn, ms) => zegary.push({ fn: fn, ms: ms, zywy: true }),
    (id) => { if (zegary[id - 1]) zegary[id - 1].zywy = false },
    true
  )
  // Tryby: 'ok', 'glucha' (wita sie, ale na zadania milczy), 'milczy' (Zepp nie
  // dziala: nie ma nawet powitania), 'zerwany' (Bluetooth wylaczony).
  const most = { tryb: 'ok', port: 77, wDrodze: [], powitania: 0, zadania: 0, odpowiedz: () => ({ ok: true }) }
  let odbierz = null
  const ramka = (type, payload) => most.builder.buildBin({
    flag: 1, version: 1, type: type, port1: 20, port2: most.port, appId: 1, extra: 0, payload: payload
  })
  const ble = {
    createConnect(cb) { odbierz = cb },
    disConnect() {},
    send(buf) {
      if (most.tryb === 'zerwany') return false
      const b = Buffer.from(buf)
      if (b.readUInt16LE(2) === 1) {
        most.powitania++
        if (most.tryb === 'milczy' || most.bezDrugiego) return true
        setImmediate(() => odbierz(0, ramka(1, Buffer.from([1]))))
        return true
      }
      most.zadania++
      // Ramka na port uslugi, ktorej juz nie ma, nie trafia do nikogo.
      if (b.readUInt16LE(6) !== most.port) return true
      const p = most.builder.readPayload(b.subarray(16))
      const tresc = m.json2buf(most.odpowiedz(JSON.parse(Buffer.from(p.payload).toString('utf8'))))
      const odp = most.builder.buildPayload({
        traceId: p.traceId, spanId: 1, seqId: 1, totalLength: tresc.length,
        type: 2, opCode: 1, payload: tresc, contentType: 2, dataType: 2
      })
      const oddaj = () => odbierz(0, ramka(4, odp))
      // Odpowiedz policzona, ale nie doszla - scenariusz moze ja puscic pozniej.
      if (most.tryb !== 'ok') most.wDrodze.push(oddaj)
      else setImmediate(oddaj)
      return true
    }
  }
  most.builder = new m.MessageBuilder({ appId: 1, appDevicePort: 20, appSidePort: 0, ble: ble })
  most.nasluchy = () => ['response', 'error'].reduce((n, t) => n + (most.builder.map.get(t) || []).length, 0)
  most.budziki = (ms) => zegary.filter((z) => z.zywy && (!ms || z.ms === ms))
    .forEach((z) => { z.zywy = false; z.fn() })
  return most
}

/**
 * Usługa towarzysząca z `app-side/index.js`, z zaślepkami pod Zepp OS.
 *
 * Reszta harnessu zaczyna udawać telefon dopiero za mostem: `messageBuilder`
 * w [loadPage] odpowiada od razu, więc ten plik nie wykonywał się nigdy.
 * A to przez niego przechodzi każde polecenie z zegarka i to tutaj łatwo
 * o literówkę, której nic nie widzi aż do siłowni.
 */
function loadSide(odpowiedz) {
  const file = path.join(__dirname, '..', 'app-side', 'index.js')
  const body = fs.readFileSync(file, 'utf8')
    .replace(/^import[\s\S]*?from '[^']+'\s*$/gm, '')

  const wyslane = []
  const fetchStub = async (options) => {
    wyslane.push(options)
    if (odpowiedz) return odpowiedz(options)
    return { status: 200, body: JSON.stringify({ active: true }) }
  }

  let naZadanie = null
  const builder = {
    listen() {},
    on(nazwa, cb) { if (nazwa === 'request') naZadanie = cb },
    // Harness podaje ładunek już jako obiekt, więc nie ma czego rozpakowywać.
    buf2Json(payload) { return payload }
  }
  const MessageBuilder = function () { return builder }
  let service = null
  const AppSideService = (o) => { service = o }

  const names = ['MessageBuilder', 'PHONE_URL', 'TOKEN', 'AppSideService', 'fetch']
  const values = [
    MessageBuilder, 'http://127.0.0.1:48627', 'token-testowy', AppSideService, fetchStub
  ]
  // eslint-disable-next-line no-new-func
  new Function(names.join(','), body).apply(null, values)
  service.onInit()

  return {
    wyslane,
    async zadaj(method, params) {
      const odpowiedzi = []
      await naZadanie({
        request: { payload: { method: method, params: params } },
        response: (r) => odpowiedzi.push(r)
      })
      return odpowiedzi[0]
    }
  }
}

function loadPage(phone) {
  // STRONA=sciezka pozwala puscic te same scenariusze na starej wersji
  // strony - tak sprawdzamy, ze nowy test naprawde lapie stary blad.
  const file = process.env.STRONA || path.join(__dirname, '..', 'page', 'index.js')
  const source = fs.readFileSync(file, 'utf8')
  const body = source
    .replace(/^import[\s\S]*?from '[^']+'\s*$/gm, '')
    .replace(/^const \{ messageBuilder \} = getApp\(\)\._options\.globalData\s*$/m, '')

  let captured = null
  const handlers = {}
  const Page = (object) => { captured = object }

  const messageBuilder = {
    request(req, opts) {
      handlers.zadania = (handlers.zadania || 0) + 1
      // Prawdziwy message.js na zaslepce Bluetooth - patrz [loadMessage].
      if (phone.most) return phone.most.builder.request(req, opts)
      // Glucha strona nie odpowiada ani bledem - obietnica wisi.
      if (phone.glucha) return new Promise(() => {})
      // Zepp dziala, ale GymBro na telefonie nie slucha: usluga towarzyszaca
      // odpowiada bledem, niczego nie wykonawszy.
      if (phone.mostPadl) {
        return Promise.resolve({
          data: { error: phone.mostBlad || 'Otwórz GymBro na telefonie', retry: true }
        })
      }
      const wynik = phone.request(req)
      // Wykonane, ale odpowiedz nie wraca.
      if (phone.gubiOdpowiedz) return new Promise(() => {})
      // Odpowiedz juz policzona, ale jeszcze w drodze.
      if (phone.wstrzymane) {
        return new Promise((resolve) => {
          phone.zatrzymane.push(() => resolve({ data: wynik }))
        })
      }
      return Promise.resolve({ data: wynik })
    }
  }

  // Zegary nie mają tu tykać: scenariusz steruje czasem sam, a tykający
  // zegar serii trzymałby proces przy życiu po ostatnim sprawdzeniu.
  const zegary = []
  const setTimeout_ = (fn, ms) => {
    const wpis = { fn: fn, ms: ms, zywy: true }
    const id = zegary.push(wpis)
    // Zero znaczy "jak tylko watek sie zwolni". Takie zlecenie odpalamy
    // naprawde, zeby flush() je zlapal - na zegarku lapie je petla zdarzen.
    // Zegary z prawdziwym odstepem zostaja do odpalenia przez scenariusz.
    if (!ms) {
      setImmediate(() => {
        if (!wpis.zywy) return
        wpis.zywy = false
        fn()
      })
    }
    return id
  }
  const clearTimeout_ = (id) => { if (zegary[id - 1]) zegary[id - 1].zywy = false }
  handlers.zegary = zegary
  KLIKI.listy.push(zegary)
  handlers.puscKliki = KLIKI.pusc
  KLIKI.odczekaj = () => jump(300)
  Object.defineProperty(handlers, 'wolneAnimacje', {
    get: () => ANIMACJE.wolne,
    set: (v) => { ANIMACJE.wolne = !!v; if (!v) ANIMACJE.czeka.length = 0 },
    configurable: true
  })
  // Pojedyncze wywolanie zwrotne, w kolejnosci zlecania. Tak przychodza
  // na zegarku: animacja wyprzedzona przez nastepna i tak sie konczy,
  // tylko juz w trakcie tej nastepnej.
  handlers.jednaAnimacja = () => {
    const fn = ANIMACJE.czeka.shift()
    if (fn) fn()
    return !!fn
  }
  // Ile bezpiecznikow przejscia jeszcze czuwa.
  handlers.bezpieczniki = () => zegary.filter((z) => z.zywy && z.ms > 200 && z.ms < 400).length
  // Dokonczenie wszystkiego, co wisi: najpierw animacje, potem bezpieczniki.
  handlers.dokoncz = () => {
    ANIMACJE.czeka.splice(0).forEach((fn) => fn())
    zegary.filter((z) => z.zywy && z.ms <= 400).forEach((z) => { z.zywy = false; z.fn() })
  }

  const names = [
    'hmUI', 'px', 'Page', 'messageBuilder',
    'GESTURE_LEFT', 'GESTURE_RIGHT', 'GESTURE_UP', 'GESTURE_DOWN',
    'onGesture', 'offGesture', 'onKey', 'offKey',
    'KEY_HOME', 'KEY_BACK', 'KEY_SELECT', 'KEY_EVENT_CLICK',
    'setPageBrightTime', 'resetPageBrightTime',
    'setWakeUpRelaunch', 'pauseDropWristScreenOff', 'resetDropWristScreenOff',
    'LocalStorage', 'connectStatus',
    'HeartRate', 'Calorie', 'Vibrator',
    'VIBRATOR_SCENE_SHORT_LIGHT', 'VIBRATOR_SCENE_SHORT_MIDDLE',
    'VIBRATOR_SCENE_SHORT_STRONG', 'VIBRATOR_SCENE_DURATION',
    'VIBRATOR_SCENE_DURATION_LONG', 'VIBRATOR_SCENE_NOTIFICATION',
    'VIBRATOR_SCENE_STRONG_REMINDER',
    'DEVICE_WIDTH', 'DEVICE_HEIGHT', 'setTimeout', 'clearTimeout'
  ]

  const values = [
    hmUI, (v) => v, Page, messageBuilder,
    GESTURE_LEFT, GESTURE_RIGHT, GESTURE_UP, GESTURE_DOWN,
    (o) => { handlers.gesture = o.callback }, () => {},
    (o) => { handlers.key = o.callback }, () => {},
    KEY_HOME, KEY_BACK, KEY_SELECT, KEY_EVENT_CLICK,
    () => {}, () => {},
    (o) => { handlers.relaunch = o }, (o) => { handlers.dropWrist = o }, () => {},
    LocalStorage, () => {
      handlers.pytaniaBt = (handlers.pytaniaBt || 0) + 1
      return phone.bt !== false
    },
    HeartRate, Calorie, Vibrator,
    VIBRATOR_SCENE_SHORT_LIGHT, VIBRATOR_SCENE_SHORT_MIDDLE,
    VIBRATOR_SCENE_SHORT_STRONG, VIBRATOR_SCENE_DURATION,
    VIBRATOR_SCENE_DURATION_LONG, VIBRATOR_SCENE_NOTIFICATION,
    VIBRATOR_SCENE_STRONG_REMINDER,
    DEVICE_WIDTH, DEVICE_HEIGHT, setTimeout_, clearTimeout_
  ]

  // eslint-disable-next-line no-new-func
  const run = new Function(names.join(','), body)
  run.apply(null, values)

  if (!captured) throw new Error('Page() nie zostało wywołane')
  // Strona lapie wyjatki, zeby trening szedl dalej ([pilnuj]). Scenariusz ma
  // je widziec jak dotad - inaczej prawdziwy blad przeszedlby tu po cichu.
  if (captured.zanotujBlad) {
    handlers.prawdziwyBlad = captured.zanotujBlad
    captured.zanotujBlad = (gdzie, e) => { throw e }
  }
  captured.onInit()
  return { page: captured, handlers: handlers }
}

// ---- Narzędzia scenariusza ------------------------------------------------

const flush = () => new Promise((resolve) => setImmediate(resolve))

let failures = 0
let checks = 0

function ok(label, condition, detail) {
  checks += 1
  if (condition) {
    console.log('  OK   ' + label)
  } else {
    failures += 1
    console.log('  BLAD ' + label + (detail ? '  (' + detail + ')' : ''))
  }
}

function section(name) {
  console.log('\n' + name)
}

// Czas przesuwamy sami: blokada sekundy po zapisie inaczej zjadłaby
// naciśnięcia scenariusza, a przerwy trwają po trzy minuty.
const realNow = Date.now
let offset = 0
Date.now = () => realNow.call(Date) + offset
const jump = (ms) => { offset += ms }

/**
 * Jedna zapisana seria, niezależnie od tego, w której fazie zastaliśmy ekran.
 *
 * Przycisk działa naprzemiennie, więc w trakcie przerwy pierwsze naciśnięcie
 * ją tylko kończy. Scenariusz, który o tym zapomniał, sprawdzał potem serię
 * sprzed swojego naciśnięcia i pokazywał cudzy wynik.
 */
async function zapiszSerie(page) {
  jump(2000)
  if (page.state.phase === 'rest') page.press()
  jump(2000)
  page.press()
  await flush(); await flush()
}

const BUZZ_GUARD = 1200

// Cisza po dotyku, na ktora czeka wysylka (WYSYLKA_MS w index.js).
const WYSYLKA = 2500

/**
 * Wysylka czekajaca na cisze po dotyku - puszczona tak, jakby palec
 * odpoczal. Czas przesuwa tylko wtedy, gdy wysylka faktycznie czeka;
 * scenariusze bez dotyku zostaja z zegarem tam, gdzie byly.
 */
async function puscWysylke(page, h) {
  for (let i = 0; i < 4; i++) {
    const id = page.drainTimer
    const z = id ? h.zegary[id - 1] : null
    if (!z || !z.zywy || !z.ms || z.ms > WYSYLKA) break
    jump(z.ms)
    z.zywy = false
    z.fn()
    await flush(); await flush()
  }
}

/**
 * Widgety każdego widoku, żeby dało się sprawdzić, że sąsiedzi są schowani.
 *
 * Bez tego "rozwala ekran" jest nie do złapania z poziomu testu: kod nie
 * rzuca wyjątkiem, tylko zostawia na wierzchu dwa widoki naraz albo zasłonę
 * przejścia.
 */
const GRUPY = {
  0: ['hr', 'hrIcon', 'name', 'phase', 'prev', 'next'],
  1: ['editName', 'editCardW', 'wLabel', 'wMinus', 'wValue', 'wPlus',
    'editCardR', 'rLabel', 'rMinus', 'rValue', 'rPlus', 'editHint'],
  2: ['doneTitle', 'doneTime', 'doneSets', 'doneSetsL', 'doneSplit', 'doneKcal', 'doneKcalL',
    'doneSkip', 'doneBtn', 'doneBack', 'doneHint', 'doneHandle'],
  3: ['ctrlTime', 'ctrlState', 'ctrlPause', 'ctrlEnd', 'ctrlHint'],
  4: ['startTitle'],
  5: ['statTime', 'statTimeLabel', 'statSets', 'statSetsLabel', 'statKcal',
    'statKcalLabel', 'statVolume', 'statVolumeLabel', 'statLine'],
  6: ['heartLabel', 'heartValue', 'heartIcon', 'heartUnit', 'heartAxis',
    'heartAxisL', 'heartAxisR', 'heartRange'],
  8: ['logTitle', 'logSub', 'logHint'],
  10: ['tonTitle', 'tonSub', 'tonBack'],
  11: ['wagaTytul', 'wagaTlo', 'wagaPrzecinek', 'wagaOk']
}

// Poprawka serii i pytanie o jej skasowanie - nigdy razem.
const POPRAWKA = ['fixName', 'fixTitleBg', 'fixDivider', 'fixTitle', 'fixWLabel', 'fixWValue', 'fixRLabel',
  'fixRValue', 'fixWMinus', 'fixWPlus', 'fixRMinus', 'fixRPlus', 'fixRirLabel', 'fixSave', 'fixDelete']
const PYTANIE_USUN = ['delTitle', 'delSub', 'delNo', 'delYes']

/** Czy na ekranie stoi dokładnie jeden widok i nic z niego nie zostało. */
function ekranCzysty(page) {
  const w = page.w
  const widok = page.state.view
  const bledy = []
  // Komunikat i pytanie o wznowienie zaslaniaja kazdy ekran - pod nimi nie
  // stoi nic z zadnego widoku. Samo `message` przepuszczalo pytanie i taki
  // ekran wygladal na rozjechany, choc wszystko stalo tak, jak ma stac.
  const zaslona = !!page.state.message || !!page.state.pauseAsk
  // Zaslony przejscia juz nie ma - zmiana ekranu jest natychmiastowa.
  if (w.slide) bledy.push('wrocila zaslona przejscia')
  if (w.flash) bledy.push('wrocil pelnoekranowy blysk')
  // Ekran serii ma czesci zalezne od fazy: licznik i czas serii na serii,
  // odliczanie w przerwie, pigulka ciezaru i kropki bez pytania o zapas.
  // Ktora z nich stoi, sprawdza osobna sekcja - tu wystarczy, ze poza
  // ekranem serii nie stoi zadna, a na nim stoi to, co przystoi fazie.
  const serie = widok === 0 && !zaslona
  const przerwa = serie && page.state.phase === 'rest'
  const pytanie = przerwa && !!page.state.rirFor
  const fazy = {
    count: serie && !przerwa, timer: serie && !przerwa,
    restTime: przerwa, restNext: przerwa,
    loadBg: serie && !pytanie, exPos: serie && !pytanie,
    load: serie && !pytanie, rirAsk: pytanie
  }
  Object.keys(fazy).forEach((klucz) => {
    const widget = w[klucz]
    if (!widget) { bledy.push('brak widgetu ' + klucz); return }
    if (widget.visible !== fazy[klucz]) {
      bledy.push(klucz + (fazy[klucz] ? ' schowany' : ' widoczny') + ' na ' + nazwa(widok))
    }
  })
  // Pytanie o skasowanie serii zaslania cala poprawke.
  if (w.fixSave || (widok === 9 && !zaslona)) {
    const poprawka = widok === 9 && !zaslona
    const pytamyOKasowanie = poprawka && !!page.state.fixConfirm
    const rzad = {}
    POPRAWKA.forEach((k) => { rzad[k] = poprawka && !pytamyOKasowanie })
    PYTANIE_USUN.forEach((k) => { rzad[k] = pytamyOKasowanie })
    ;(w.fixRirRow || []).forEach((b, i) => {
      if (b.visible !== (poprawka && !pytamyOKasowanie)) bledy.push('zapas poprawki ' + i + ' rozjechany na ' + nazwa(widok))
    })
    Object.keys(rzad).forEach((klucz) => {
      const widget = w[klucz]
      if (!widget) { bledy.push('brak widgetu ' + klucz); return }
      if (widget.visible !== rzad[klucz]) {
        bledy.push(klucz + (rzad[klucz] ? ' schowany' : ' widoczny') + ' na ' + nazwa(widok))
      }
    })
  }
  ;(w.ring || []).forEach((arc, i) => {
    if (!serie && arc.visible) bledy.push('luk ' + i + ' widoczny na ' + nazwa(widok))
  })
  // Ikony czasu i luk stref tetna to tablice - poza GRUPAMI, wiec osobno.
  const tylkoNa = (lista, nr, opis) => {
    // Ekrany powstaja przy pierwszym uzyciu - niezbudowany nie stoi, i dobrze,
    // chyba ze to wlasnie on ma stac.
    if (!lista && widok === nr && !zaslona) bledy.push('brak: ' + opis + ' na swoim ekranie')
    ;(lista || []).forEach((x, i) => {
      const chciane = widok === nr && !zaslona
      if (x.visible !== chciane) bledy.push(opis + ' ' + i + (chciane ? ' schowany' : ' widoczny') + ' na ' + nazwa(widok))
    })
  }
  tylkoNa(w.statIcons, 5, 'ikona czasu')
  // Pytanie o wznowienie stoi tylko wtedy, gdy o nie zapytano.
  ;[w.pauseTitle, w.pauseSub, w.pauseGo, w.pauseBack].forEach((x, i) => {
    if (x && x.visible !== !!page.state.pauseAsk) bledy.push('pytanie o wznowienie ' + i + ' rozjechane')
  })
  // Wiersze cwiczen stoja tylko na swoim ekranie - ile, zalezy od planu.
  if (widok !== 10) {
    ;(w.tonVals || []).concat(w.tonHits || []).concat(...(w.tonDots || [])).forEach((x, i) => {
      if (x.visible) bledy.push('wiersz cwiczen ' + i + ' widoczny na ' + nazwa(widok))
    })
  }
  tylkoNa(w.wagaKolka, 11, 'kolko ciezaru')
  tylkoNa(w.heartZones, 6, 'strefa tetna')
  tylkoNa(w.logHead, 8, 'naglowek dziennika')
  // Komorki i kreski wierszy stoja razem ze swoim wierszem, nigdy bez niego.
  ;(w.logRows || []).forEach((row, i) => {
    const zRzedu = [w.logLines[i]].concat(w.logCells[i])
    zRzedu.forEach((x) => {
      if (x.visible !== row.visible) bledy.push('wiersz ' + i + ' dziennika rozjechany na ' + nazwa(widok))
    })
    if (row.visible && widok !== 8) bledy.push('wiersz ' + i + ' dziennika widoczny na ' + nazwa(widok))
  })
  // Stan wysylki na ekranie czasu tylko wtedy, gdy cos czeka.
  if (w.statSync && w.statSync.visible && !(widok === 5 && page.czeka() > 0)) {
    bledy.push('stan wysylki widoczny bez potrzeby na ' + nazwa(widok))
  }
  Object.keys(GRUPY).forEach((v) => {
    const chciane = Number(v) === widok && !zaslona
    GRUPY[v].forEach((klucz) => {
      const widget = w[klucz]
      // Ekran niezbudowany nie stoi - brak widgetu to blad tylko na ekranie,
      // ktory wlasnie ma stac (patrz [zbuduj] w stronie).
      if (!widget) { if (chciane) bledy.push('brak widgetu ' + klucz + ' na swoim ekranie'); return }
      if (widget.visible !== chciane) {
        bledy.push(klucz + (chciane ? ' schowany' : ' widoczny') + ' na ' + nazwa(widok))
      }
    })
  })
  return bledy
}

/**
 * Komorki wiersza dziennika: numer, ciezar, powtorzenia, zapas. Dziennik
 * jest tabela, wiec tekst wiersza nie siedzi juz w jednym przycisku.
 */
function komorki(page, row) {
  const i = page.w.logRows.indexOf(row)
  return (page.w.logCells[i] || []).map((c) => c.attrs.text)
}

const VIEW = {
  SETS: 0, EDIT: 1, DONE: 2, CONTROL: 3, START: 4, STATS: 5, HEART: 6,
  LOG: 8, FIX: 9, TONS: 10, WEIGHT: 11
}
const NAZWA = ['serie', 'edycja', 'podsumowanie', 'sterowanie', 'wybor', 'czas',
  'tetno', 'braki', 'dziennik', 'poprawka', 'tonaz', 'ciezar']
const nazwa = (v) => NAZWA[v] || ('?' + v)

// ---- Scenariusze ----------------------------------------------------------

async function main() {
  const phone = makePhone()
  const { page, handlers } = loadPage(phone)
  // Odpalenie budzikow zadan, ktore nie doczekaly sie odpowiedzi.
  // Gluchy telefon nie odrzuca obietnicy sam - robi to dopiero zegar.
  const cisza = async () => {
    // Kilka obrotow: wysylka jest teraz odroczona, wiec budzik zadania
    // powstaje dopiero po tym, jak petla zdarzen ja odpali.
    for (let i = 0; i < 4; i++) {
      await puscWysylke(page, handlers)
      handlers.zegary.filter((z) => z.zywy && z.ms >= 5000)
        .forEach((z) => { z.zywy = false; z.fn() })
      await flush(); await flush()
    }
  }

  // Zapis stanu jest odlozony i czeka, az nic sie nie animuje - scenariusz
  // musi dac mu dojsc do skutku, tak jak zrobi to prawdziwa petla zdarzen.
  const zapis = async () => {
    for (let i = 0; i < 4; i++) {
      // Zapis czeka na cisze po ostatnim dotyku - tu ja odczekujemy.
      jump(1500)
      // Dokladnie zegar odlozonego zapisu (ZAPIS_MS). Szerszy zakres lapal
      // tez bezpieczniki animacji i scenariusz konczyl przejscie sam,
      // zamiast sprawdzic, co sie dzieje w jego trakcie.
      handlers.zegary.filter((z) => z.zywy && z.ms === 350)
        .forEach((z) => { z.zywy = false; z.fn() })
      await flush(); await flush()
    }
  }

  // Kilka sekund bez odpowiedzi na pytanie o zapas po ostatniej serii planu -
  // wtedy zegarek sam przechodzi do podsumowania.
  const poKoncu = async () => {
    handlers.zegary.filter((z) => z.zywy && z.ms === 4000).forEach((z) => { z.zywy = false; z.fn() })
    await flush(); await flush()
  }

  // Oproznienie kolejki. Wysylka nie dzieje sie w uchwycie klikniecia,
  // tylko za chwile - wiec potrzeba kilku obrotow petli zdarzen.
  const osusz = async () => {
    for (let i = 0; i < 12; i++) {
      await puscWysylke(page, handlers)
      // Zadanie, ktore wisi po gluchym telefonie, trzyma wysylke zajeta -
      // dopiero jego budzik ja zwalnia.
      handlers.zegary.filter((z) => z.zywy && z.ms >= 5000)
        .forEach((z) => { z.zywy = false; z.fn() })
      await flush(); await flush()
      page.drain()
      await flush(); await flush()
      if (!(page.state.outbox || []).length) break
    }
  }

  section('Start bez trwajacego treningu')
  page.build()
  await flush(); await flush()
  ok('pokazuje wybor jednostki', page.state.view === VIEW.START, nazwa(page.state.view))
  ok('widzi trzy jednostki', (page.state.units || []).length === 3)
  ok('nazwa programu z telefonu', page.state.program === 'FBW')

  section('Start jednostki z zegarka')
  page.startUnit(0)
  await flush(); await flush()
  ok('wchodzi w serie', page.state.view === VIEW.SETS, nazwa(page.state.view))
  ok('stoi na pierwszym cwiczeniu', page.state.index === 0)
  ok('telefon ma trening', phone.active)

  section('Seria i przerwa na zmiane')
  jump(2000)
  page.press()
  await flush(); await flush()
  ok('zapisana jedna seria', phone.log.length === 1, 'jest ' + phone.log.length)
  ok('weszla przerwa', page.state.phase === 'rest')
  jump(2000)
  page.press()
  ok('koniec przerwy nie zapisuje', phone.log.length === 1, 'jest ' + phone.log.length)
  ok('wrocila seria', page.state.phase === 'set')

  section('Szybkie klikanie bez blokady')
  // Stala tu sekunda przerwy na wypadek przycisniecia przycisku dwa razy
  // przy odkladaniu sztangi. Drugie nacisniecie po prostu znikalo i to
  // wlasnie czulo sie jak zacinanie - a serie zapisana przez pomylke widac
  // w dzienniku i cofa sie ja jednym nacisnieciem.
  const before = phone.log.length
  page.state.phase = 'set'
  page.press()
  await osusz()
  page.state.phase = 'set'
  page.press()
  await osusz()
  ok('dwa nacisniecia pod rzad to dwie serie', phone.log.length === before + 2,
    'przybylo ' + (phone.log.length - before))

  section('Przejscie przez caly plan')
  let guard = 0
  while (!page.sumy().complete && guard < 40) {
    guard += 1
    jump(1500)
    if (page.state.phase === 'rest') { page.press(); continue }
    page.press()
    await flush(); await flush()
  }
  ok('plan wykonany', page.sumy().complete === true)
  ok('szesc serii w dzienniku', phone.log.length === 6, 'jest ' + phone.log.length)
  // Po ostatniej serii pada jeszcze pytanie o zapas - podsumowanie czeka.
  ok('po ostatniej serii najpierw pytanie o zapas', page.state.view === VIEW.SETS &&
    page.askingRir() === true, nazwa(page.state.view))
  await poKoncu()
  ok('a po chwili bez odpowiedzi podsumowanie', page.state.view === VIEW.DONE, nazwa(page.state.view))

  section('Dodatkowa seria po ukonczeniu planu')
  page.sideButton()
  await flush(); await flush()
  ok('z podsumowania wraca na serie', page.state.view === VIEW.SETS, nazwa(page.state.view))

  page.state.index = 2
  page.move(-1)
  ok('mozna cofnac sie na cwiczenie 2', page.state.index === 1, 'index ' + page.state.index)

  await zapiszSerie(page)
  const dodana = phone.log[phone.log.length - 1]
  ok('seria trafila na cwiczenie 2', dodana && dodana.id === 2, dodana && ('id ' + dodana.id))
  ok('NIE przeskoczylo na inne cwiczenie', page.state.index === 1, 'index ' + page.state.index)

  await zapiszSerie(page)
  const druga = phone.log[phone.log.length - 1]
  ok('kolejna dodatkowa tez na cwiczeniu 2', druga && druga.id === 2, druga && ('id ' + druga.id))
  ok('kolejna dodatkowa tez zostaje', page.state.index === 1, 'index ' + page.state.index)
  ok('podsumowanie nie wraca samo', page.state.view === VIEW.SETS, nazwa(page.state.view))

  section('Pomijanie cwiczenia')
  // Pomijanie z ekranu sterowania zostalo usuniete razem z funkcja. Cwiczenie
  // zostawia sie strzalka z boku tarczy i to ta droga ma dzialac tak samo:
  // bez cofania na zostawione i z podsumowaniem po ostatniej serii planu.
  phone.reset()
  page.startUnit(0)
  await flush(); await flush()
  ok('zegarek nie ma juz pomijania', typeof page.skipExercise === 'undefined' &&
    page.state.skipped === undefined)

  // Drugie cwiczenie zostawiamy na potem i robimy trzecie do konca.
  page.move(1)
  page.move(1)
  ok('strzalkami na trzecie cwiczenie', page.state.index === 2, 'index ' + page.state.index)

  await zapiszSerie(page)
  await zapiszSerie(page)
  ok('trzecie cwiczenie zrobione', (phone.done[3] || 0) === 2, 'serii ' + (phone.done[3] || 0))
  ok('NIE wrocilo na zostawione', page.state.index === 2, 'index ' + page.state.index)
  ok('zostawione nie dostalo serii', (phone.done[2] || 0) === 0)

  section('Zostawione cwiczenie a podsumowanie')
  ok('ostatnia seria planu konczy trening mimo zostawionego', page.localComplete() === true)
  // Wybor zapasu do ostatniej serii prowadzi do podsumowania od razu.
  page.setRir(2)
  ok('pokazalo podsumowanie zaraz po zapasie', page.state.view === VIEW.DONE, nazwa(page.state.view))

  section('Powrot do zostawionego cwiczenia')
  page.sideButton()
  await flush()
  page.state.index = 1
  page.paintSets()
  ok('licznik pokazuje pierwsza serie', page.w.count.attrs.text === '1 / 2', page.w.count.attrs.text)
  await zapiszSerie(page)
  ok('seria trafila na drugie cwiczenie', (phone.done[2] || 0) === 1, 'serii ' + (phone.done[2] || 0))
  ok('zostalo na drugim cwiczeniu', page.state.index === 1, 'index ' + page.state.index)

  section('Wracanie do planu z przeskoku, bez pominiecia')
  phone.reset()
  page.startUnit(0)
  await flush(); await flush()
  // Pierwsze cwiczenie zostawiamy nietkniete i przechodzimy strzalka na drugie.
  page.move(1)
  ok('strzalka przenosi na drugie', page.state.index === 1, 'index ' + page.state.index)
  await zapiszSerie(page)
  await zapiszSerie(page)
  ok('po domknieciu drugiego idzie na trzecie, nie wstecz',
    page.state.index === 2, 'index ' + page.state.index)

  section('Sterowanie: tylko wstrzymaj i zakoncz')
  // Pomijanie zniknelo ze sterowania - do nastepnego cwiczenia prowadzi
  // strzalka z boku tarczy, a niezrobione serie widac w podsumowaniu.
  phone.reset()
  page.startUnit(0)
  await flush(); await flush()
  handlers.gesture(GESTURE_RIGHT)
  ok('w prawo wchodzi sterowanie', page.state.view === VIEW.CONTROL, nazwa(page.state.view))
  ok('ekran sterowania czysty', ekranCzysty(page).length === 0, ekranCzysty(page).join('; '))
  ok('nie ma przycisku pominiecia', !page.w.ctrlSkip)
  ok('dwa przyciski', page.visibleButtons().length === 2, page.visibleButtons().length + ' przyciskow')
  // Gest w prawo na sterowaniu szedl do systemu, a ten zamykal aplikacje
  // w srodku treningu. Wraca sie w obie strony.
  ok('w prawo ze sterowania wraca na serie', handlers.gesture(GESTURE_RIGHT) === true &&
    page.state.view === VIEW.SETS, nazwa(page.state.view))
  handlers.gesture(GESTURE_RIGHT)
  ok('w lewo tez', handlers.gesture(GESTURE_LEFT) === true &&
    page.state.view === VIEW.SETS, nazwa(page.state.view))
  // Zaden gest na zadnym ekranie treningu nie trafia do systemu.
  {
    const oddane = []
    const widoki = Object.keys(VIEW).filter((k) => k !== 'START')
    for (const k of widoki) {
      for (const g of [GESTURE_LEFT, GESTURE_RIGHT, GESTURE_UP, GESTURE_DOWN]) {
        page.state.view = VIEW[k]
        page.applyVisibility()
        if (handlers.gesture(g) !== true) oddane.push(k + ' ' + g)
      }
    }
    ok('w trakcie treningu zaden gest nie idzie do systemu', oddane.length === 0, oddane.join(', '))
    page.state.view = VIEW.SETS
    page.applyVisibility()
  }
  handlers.gesture(GESTURE_RIGHT)
  page.w.ctrlEnd.onClick()
  ok('zakoncz prowadzi do podsumowania', page.state.view === VIEW.DONE, nazwa(page.state.view))
  handlers.gesture(GESTURE_RIGHT)

  section('Gest zaczety na przycisku tez zmienia ekran')
  // Przesuniecie zaczete na przycisku nie dochodzilo do systemu jako gest -
  // dotyk nalezal do przycisku. Na ekranie serii przyciski zajmuja wiekszosc
  // tarczy, wiec zmiana ekranu "czasami nie chciala przejsc".
  {
    // Palec: nacisniecie w `od`, ruch do `do_`, podniesienie.
    const palec = (widget, od, do_) => {
      const sl = widget.sluchacze || {}
      if (sl.CLICK_DOWN) sl.CLICK_DOWN({ x: od[0], y: od[1] })
      if (sl.MOVE) sl.MOVE({ x: do_[0], y: do_[1] })
      if (sl.CLICK_UP) sl.CLICK_UP({ x: do_[0], y: do_[1] })
      else if (widget.onClick) widget.onClick()
    }
    phone.reset()
    page.startUnit(0)
    await flush(); await flush()
    jump(1000)
    const nr = page.state.index

    palec(page.w.next, [410, 240], [410, 150])
    ok('w gore ze strzalki: ekran czasu', page.state.view === VIEW.STATS, nazwa(page.state.view))
    ok('strzalka sie nie wykonala', page.state.index === nr, 'index ' + page.state.index)
    // System zglasza ten sam ruch chwile pozniej - nie moze przewinac drugi raz.
    ok('ten sam ruch od systemu polkniety', handlers.gesture(GESTURE_UP) === true &&
      page.state.view === VIEW.STATS, nazwa(page.state.view))
    jump(1000)
    handlers.gesture(GESTURE_DOWN)
    ok('pozniejszy gest systemowy dziala', page.state.view === VIEW.SETS, nazwa(page.state.view))

    jump(1000)
    palec(page.w.prev, [60, 240], [140, 244])
    ok('w prawo ze strzalki: sterowanie', page.state.view === VIEW.CONTROL, nazwa(page.state.view))
    jump(1000)
    handlers.gesture(GESTURE_LEFT)

    jump(1000)
    palec(page.w.next, [410, 240], [414, 246])
    ok('drgniecie palca to nadal nacisniecie', page.state.index === nr + 1,
      'index ' + page.state.index)
    page.move(-1)

    jump(1000)
    const serie = page.shownDone(page.current())
    palec(page.w.count, [240, 230], [248, 236])
    ok('licznik przyjmuje serie mimo drgniecia', page.shownDone(page.current()) === serie + 1,
      serie + ' -> ' + page.shownDone(page.current()))
    ok('jest przerwa', page.state.phase === 'rest', page.state.phase)

    jump(1000)
    palec(page.w.restTime, [240, 220], [240, 320])
    ok('w dol z odliczania: dziennik', page.state.view === VIEW.LOG, nazwa(page.state.view))
    ok('odliczanie nie zaczelo serii', page.state.phase === 'rest', page.state.phase)

    jump(1000)
    palec(page.w.logCells[0][1], [180, 160], [300, 166])
    ok('w prawo z tabeli dziennika: serie', page.state.view === VIEW.SETS, nazwa(page.state.view))
    ok('poprawka sie nie otworzyla', !page.state.fix || page.state.view !== VIEW.FIX)
    jump(1000)

    // Na zegarku wiersz nie zawsze dostaje ruch palca: system oddaje gest
    // dopiero po podniesieniu, a wiersz widzi samo dotkniecie. Poprawka
    // migala wtedy na chwile, zanim gest zabral na ekran glowny.
    const pokazane = []
    const showView = page.showView
    page.showView = function (v) { pokazane.push(v); return showView.call(this, v) }
    const kom = page.w.logCells[0][2]
    const doDziennika = () => {
      page.state.logAt = 0
      page.showView(VIEW.LOG)
      jump(1000)
      pokazane.length = 0
    }
    doDziennika()
    kom.sluchacze.CLICK_DOWN({ x: 300, y: 160 })
    kom.sluchacze.CLICK_UP({})
    handlers.gesture(GESTURE_UP)
    handlers.puscKliki()
    ok('gest od systemu po dotknieciu wiersza nie pokazuje poprawki',
      pokazane.indexOf(VIEW.FIX) < 0 && page.state.view === VIEW.SETS,
      pokazane.map(nazwa).join(' > '))

    doDziennika()
    kom.sluchacze.CLICK_DOWN({ x: 300, y: 160 })
    handlers.gesture(GESTURE_RIGHT)
    kom.sluchacze.CLICK_UP({})
    handlers.puscKliki()
    ok('gest przed podniesieniem palca tez nie',
      pokazane.indexOf(VIEW.FIX) < 0 && page.state.view === VIEW.SETS,
      pokazane.map(nazwa).join(' > '))

    doDziennika()
    kom.sluchacze.CLICK_DOWN({ x: 300, y: 160 })
    kom.sluchacze.CLICK_UP({ x: 300, y: 160 })
    handlers.puscKliki()
    ok('zwykle dotkniecie wiersza dalej otwiera poprawke', page.state.view === VIEW.FIX,
      nazwa(page.state.view))
    page.showView = showView
    handlers.gesture(GESTURE_RIGHT)
    jump(1000)
  }

  section('Ekran serii: pierscien, strzalki na bokach, odliczanie przerwy')
  phone.reset()
  page.startUnit(0)
  await flush(); await flush()
  {
    const ex = page.current()
    ok('na serii licznik to sama liczba', page.w.count.attrs.text === '1 / ' + ex.sets,
      page.w.count.attrs.text)
    ok('nad liczba slowo SERIA', page.w.phase.attrs.text === 'SERIA', page.w.phase.attrs.text)
    const luki = page.w.ring.filter((a) => a.visible).length
    ok('luk na kazda serie', luki === Math.min(10, ex.sets), luki + ' lukow, serii ' + ex.sets)
    ok('strzalki na bokach tarczy', page.w.prev.attrs.x < 100 && page.w.next.attrs.x > 380,
      page.w.prev.attrs.x + ', ' + page.w.next.attrs.x)
    ok('strzalki bez nazw cwiczen', page.w.prev.attrs.text === '‹' && page.w.next.attrs.text === '›')

    page.press()
    await flush()
    ok('po serii przerwa', page.state.phase === 'rest', page.state.phase)
    ok('w przerwie licznik ustepuje odliczaniu',
      page.w.count.visible === false && page.w.restTime.visible === true)
    ok('w przerwie strzalki zostaja', page.w.prev.visible && page.w.next.visible)
    ok('w przerwie pytanie o zapas', page.w.rirRow.every((b) => b.visible))
    ok('w przerwie dwa luki', page.w.ring.filter((a) => a.visible).length === 2,
      page.w.ring.filter((a) => a.visible).length + ' lukow')
    ok('ekran przerwy czysty', ekranCzysty(page).length === 0, ekranCzysty(page).join('; '))

    const przedPrzyciskami = page.visibleButtons().map((b) => b.writes)
    page.paintClock()
    ok('tyk przerwy nie rusza przyciskow',
      page.visibleButtons().every((b, i) => b.writes === przedPrzyciskami[i]))

    // Luk przerwy ubywa zgodnie ze wskazowkami: koniec stoi na dwunastej,
    // poczatek idzie za czasem.
    {
      const lukPrzerwy = page.w.ring[1].attrs
      const przed = lukPrzerwy.start_angle
      jump(30000)
      page.paintClock()
      ok('luk przerwy konczy sie na dwunastej', page.w.ring[1].attrs.end_angle === 270,
        String(page.w.ring[1].attrs.end_angle))
      ok('luk przerwy ubywa od poczatku, w prawo', page.w.ring[1].attrs.start_angle > przed,
        przed + ' -> ' + page.w.ring[1].attrs.start_angle)
      // Co sekunde, nie skokami co piec - cięcia po 15 stopni wygladaly
      // jak szarpanie zamiast plynnie ubywajacego czasu.
      const poSekundzie = page.w.ring[1].attrs.start_angle
      jump(1000)
      page.paintClock()
      ok('luk przerwy rusza sie co sekunde', page.w.ring[1].attrs.start_angle > poSekundzie,
        poSekundzie + ' -> ' + page.w.ring[1].attrs.start_angle)
      // Miedzy tyknieciami luk ubywa sam, po pol stopnia - co sekunde
      // bylo widac ucinanie o 3 stopnie, a co stopien wciaz skoki. Cwierc
      // stopnia to bylo 26 tysiecy zapisow na godzine treningu.
      {
        const ex = page.current()
        const krokMs = Math.max(66, Math.min(1000, Math.round(ex.restSec * 1000 * 0.5 / 360)))
        const zegar = handlers.zegary.filter((z) => z.zywy && z.ms === krokMs)
        ok('luk ma wlasny zegar na pol stopnia', zegar.length === 1,
          'krok ' + krokMs + ' ms, zegarow ' + zegar.length)
        page.ostatniDotyk = 0
        const przedKrokiem = page.w.ring[1].attrs.start_angle
        const zapisy0 = page.w.ring[1].writes || 0
        jump(krokMs)
        zegar.forEach((z) => { z.zywy = false; z.fn() })
        const o = page.w.ring[1].attrs.start_angle - przedKrokiem
        ok('krok luku to pol stopnia', o > 0 && o <= 1, przedKrokiem + ' -> ' + page.w.ring[1].attrs.start_angle)
        ok('jeden krok - jeden zapis', (page.w.ring[1].writes || 0) - zapisy0 === 1,
          String((page.w.ring[1].writes || 0) - zapisy0))
        // Pod palcem krok przepada, a zegar czeka na nastepny.
        page.dotyk()
        const pod = handlers.zegary.filter((z) => z.zywy && z.ms === krokMs)
        const zapisy1 = page.w.ring[1].writes || 0
        jump(krokMs)
        pod.forEach((z) => { z.zywy = false; z.fn() })
        ok('pod palcem luk nie pisze', (page.w.ring[1].writes || 0) === zapisy1)
        ok('i czeka na nastepny krok', handlers.zegary.some((z) => z.zywy && z.ms === krokMs))
        page.ostatniDotyk = 0
      }
      ok('napis pod odliczaniem bez "dalej"', /^seria \d+ z \d+$/.test(page.w.restNext.attrs.text),
        String(page.w.restNext.attrs.text))
    }

    // Dotkniecie odliczania zaczyna nastepna serie, jak dotkniecie licznika.
    page.w.restTime.onClick()
    ok('dotkniecie odliczania konczy przerwe', page.state.phase === 'set', page.state.phase)
    ok('licznik wrocil', page.w.count.visible === true && page.w.restTime.visible === false)
    ok('ekran serii czysty', ekranCzysty(page).length === 0, ekranCzysty(page).join('; '))
  }

  section('Tykanie zegara nie przerysowuje przyciskow')
  // setBtn wysyla komplet wlasciwosci, zeby przycisk wrocil po zaslonie.
  // Wolane co sekunde z zegara odbudowywaloby przyciski w kolko.
  for (const widok of [VIEW.SETS, VIEW.CONTROL, VIEW.STATS]) {
    page.state.view = widok
    page.applyVisibility()
    const przyciski = page.visibleButtons()
    const przed = przyciski.map((b) => b.writes)
    if (widok === VIEW.SETS) page.paintClock()
    else if (widok === VIEW.CONTROL) page.paintControlClock()
    else page.paintStats()
    const ruszone = przyciski.filter((b, i) => b.writes !== przed[i]).length
    ok('tyk na ' + nazwa(widok) + ' nie rusza przyciskow', ruszone === 0,
      ruszone + ' przerysowanych')
  }

  section('Ostatnia seria przy niezrobionym cwiczeniu')
  phone.reset()
  page.startUnit(0)
  await flush(); await flush()
  // Drugie zostawiamy nietkniete, idziemy strzalka na ostatnie i domykamy je.
  page.state.index = 2
  await zapiszSerie(page)
  await zapiszSerie(page)
  await poKoncu()
  ok('po ostatniej serii ostatniego cwiczenia jest podsumowanie',
    page.state.view === VIEW.DONE, nazwa(page.state.view))
  ok('NIE cofnelo na niezrobione', page.state.index === 2, 'index ' + page.state.index)
  ok('ekran podsumowania czysty', ekranCzysty(page).length === 0, ekranCzysty(page).join('; '))

  section('Podsumowanie wymienia braki')
  ok('mowi o niezrobionym cwiczeniu',
    /Pomini|Brak|brak/.test(page.w.doneSkip.attrs.text), page.w.doneSkip.attrs.text)
  // Trzy zawiniete linijki weszly kiedys w tonaz i w przycisk. Ta linijka
  // musi zostac jedna, krotka i bez zawijania - stad limit znakow.
  ok('linijka o brakach jest krotka',
    page.w.doneSkip.attrs.text.length <= 34, page.w.doneSkip.attrs.text)
  ok('linijka o brakach sie nie zawija',
    page.w.doneSkip.attrs.text_style === 'NONE', page.w.doneSkip.attrs.text_style)
  // Pominiete stoja na liscie cwiczen - pod przyciskami nie ma juz
  // podpowiedzi, tylko odmowy telefonu.
  ok('pod przyciskami pusto, gdy telefon niczego nie odrzucil',
    (page.w.doneHint.attrs.text || '') === '', page.w.doneHint.attrs.text)

  section('Podsumowanie: czas, serie i kalorie, bez tonazu')
  ok('duzy czas', /^[0-9]+:[0-9]{2}$/.test(page.w.doneTime.attrs.text || '') &&
    page.w.doneTime.attrs.text_size >= 60, page.w.doneTime.attrs.text)
  ok('serie liczba, a pod nia plan', /^[0-9]+$/.test(page.w.doneSets.attrs.text) &&
    /^z [0-9]+ serii$/.test(page.w.doneSetsL.attrs.text || ''),
  page.w.doneSets.attrs.text + ' / ' + page.w.doneSetsL.attrs.text)
  ok('kalorie obok serii', page.w.doneKcalL.attrs.text === 'kcal')
  ok('tonazu na podsumowaniu nie ma', !page.w.doneTon && !page.w.doneTiles)
  ok('naglowek niesie nazwe', (page.w.doneTitle.attrs.text || '').length > 0, page.w.doneTitle.attrs.text)
  ok('przycisk powrotu na podsumowaniu', page.w.doneBack.visible === true &&
    page.visibleButtons().indexOf(page.w.doneBack) >= 0)
  // Pod przyciskami stala nazwa nastepnej jednostki i "w dół: ćwiczenia" -
  // gest, ktory pod przyciskami prawie nie trafial i czytal sie jak powrot.
  // Zostaly dwa duze przyciski, pod nimi najwyzej jedna linijka.
  ok('bez nazwy nastepnej jednostki i bez gestu w dol',
    !/następny|w dół/.test(page.w.doneHint.attrs.text || ''), page.w.doneHint.attrs.text)
  ok('duze przyciski', page.w.doneBtn.props.h >= 70 && page.w.doneBack.props.h >= 60 &&
    page.w.doneBack.props.w >= 260,
  page.w.doneBtn.props.h + ' / ' + page.w.doneBack.props.w + 'x' + page.w.doneBack.props.h)
  // Lista cwiczen w obie strony w pionie - w jedna trafialo sie raz na kilka.
  jump(1000)
  handlers.gesture(GESTURE_DOWN)
  ok('w dol z podsumowania: lista cwiczen', page.state.view === VIEW.TONS, nazwa(page.state.view))
  jump(1000)
  handlers.gesture(GESTURE_DOWN)
  ok('i tym samym gestem z powrotem', page.state.view === VIEW.DONE, nazwa(page.state.view))
  jump(1000)
  handlers.gesture(GESTURE_UP)
  ok('w gore z podsumowania tez lista', page.state.view === VIEW.TONS, nazwa(page.state.view))
  jump(1000)
  handlers.gesture(GESTURE_UP)
  ok('i z powrotem', page.state.view === VIEW.DONE, nazwa(page.state.view))
  page.w.doneBack.onClick()
  ok('powrot prowadzi na serie', page.state.view === VIEW.SETS, nazwa(page.state.view))
  ok('ekran serii po powrocie czysty', ekranCzysty(page).length === 0, ekranCzysty(page).join('; '))
  page.showView(VIEW.DONE)

  section('Z listy cwiczen wprost do pominietego')
  // Ekran pominietych wszedl do listy cwiczen: pominiete stoja tam na
  // bursztynowo, a dotkniecie wiersza prowadzi do cwiczenia.
  jump(1000)
  handlers.gesture(GESTURE_UP)
  ok('w gore z podsumowania wchodzi lista', page.state.view === VIEW.TONS, nazwa(page.state.view))
  ok('ekran listy czysty', ekranCzysty(page).length === 0, ekranCzysty(page).join('; '))
  {
    const wiersze = page.tonShown()
    const pomin = wiersze.findIndex((r) => !r.more && r.sets === 0)
    ok('pominiete jest na liscie', pomin >= 0, JSON.stringify(wiersze.map((r) => r.sets)))
    ok('wiersz jest polem dla palca', page.visibleButtons().indexOf(page.w.tonHits[pomin]) >= 0)
    page.w.tonHits[pomin].onClick()
    await flush()
    ok('dotkniecie przenosi na cwiczenie', page.state.index === wiersze[pomin].idx,
      'index ' + page.state.index + ', oczekiwany ' + wiersze[pomin].idx)
    ok('po skoku jest na seriach', page.state.view === VIEW.SETS, nazwa(page.state.view))
    ok('i trening idzie', page.paused() === false)
  }
  page.showView(VIEW.DONE)
  ok('podsumowanie po powrocie czyste', ekranCzysty(page).length === 0,
    ekranCzysty(page).join('; '))

  section('Lista cwiczen nie przelewa sie przez ekran')
  phone.setDuzoCwiczen(true)
  await page.send('STATE', {}, false)
  await flush(); await flush()
  page.state.view = VIEW.TONS
  page.applyVisibility()
  page.paintTons()
  {
    const duzo = page.w.tonRows.filter((r) => r.visible)
    ok('nie wiecej wierszy niz miejsca', duzo.length <= page.w.tonRows.length, duzo.length + ' wierszy')
    ok('ostatni wiersz mowi ile jeszcze',
      /i jeszcze/.test(duzo[duzo.length - 1].attrs.text), duzo[duzo.length - 1].attrs.text)
    ok('ogon nie prowadzi nigdzie', page.w.tonHits[duzo.length - 1].visible === false)
  }
  phone.setDuzoCwiczen(false)
  await page.send('STATE', {}, false)
  await flush(); await flush()
  page.showView(VIEW.SETS)

  section('Dluga nazwa cwiczenia')
  phone.setDlugaNazwa(true)
  await page.send('STATE', {}, false)
  await flush(); await flush()
  page.state.view = VIEW.SETS
  page.state.index = 0
  page.paintSets()
  ok('nazwa z telefonu doszla w calosci',
    page.w.name.attrs.text === phone.DLUGA, page.w.name.attrs.text)
  const szerokosc = page.w.name.attrs.w
  ok('pole nazwy rozciagniete pod dlugi tekst', szerokosc > 360, 'szerokosc ' + szerokosc)
  const anim = page.w.name.anim
  ok('dluga nazwa dostala przewijanie', !!anim, anim ? 'jest' : 'brak animacji')
  const kroki = (anim && anim.anim_steps) || []
  // Jeden krok naraz: dwa w jednym zleceniu z nieskonczonym powtarzaniem
  // dawaly skoki, odbicia i dwojacy sie napis.
  ok('jeden krok naraz', kroki.length === 1, kroki.length + ' krokow')
  ok('animacja sprzata po sobie', anim && anim.anim_auto_destroy === 1)
  ok('nie powtarza sie sama', anim && anim.anim_repeat === 0)
  ok('ma zawrotke', anim && typeof anim.anim_complete_func === 'function')
  ok('pierwszy przejazd idzie w lewo',
    kroki.length === 1 && kroki[0].anim_to < kroki[0].anim_from,
    kroki.length ? kroki[0].anim_from + ' -> ' + kroki[0].anim_to : '')

  phone.setDlugaNazwa(false)
  await page.send('STATE', {}, false)
  await flush(); await flush()
  page.state.view = VIEW.SETS
  page.state.index = 0
  page.paintSets()
  ok('krotka nazwa bez przewijania', page.w.name.attrs.w <= 360, 'szerokosc ' + page.w.name.attrs.w)

  section('Powtorzenia na glownym ekranie')
  ok('widac podpisane powtorzenia', /\d+ pow\./.test(page.w.load.attrs.text),
    page.w.rirAsk.attrs.text)
  page.stepReps(3)
  page.paintSets()
  ok('pokazuje liczbe ustawiona w edycji',
    page.w.load.attrs.text.indexOf(page.state.reps + ' pow.') >= 0,
    page.w.load.attrs.text + ' przy reps ' + page.state.reps)
  ok('nie ma juz surowego x ani celu',
    !/ x /.test(page.w.load.attrs.text) && !/cel/.test(page.w.load.attrs.text),
    page.w.rirAsk.attrs.text)

  section('Zapis z ekranu ciezaru')
  phone.reset()
  page.startUnit(0)
  await flush(); await flush()
  handlers.gesture(GESTURE_LEFT)
  ok('w lewo wchodzi edycja', page.state.view === VIEW.EDIT, nazwa(page.state.view))
  page.stepWeight(1)
  page.stepReps(1)
  const ciezar = page.state.weight
  const powt = page.state.reps
  jump(2000)
  const przed = phone.log.length
  const przejete = handlers.key(KEY_SHORTCUT, KEY_EVENT_CLICK)
  await flush(); await flush()
  ok('klawisz nie wypada do systemu', przejete === true)
  await puscWysylke(page, handlers)
  ok('zapisalo serie', phone.log.length === przed + 1, 'przybylo ' + (phone.log.length - przed))
  const ostatnia = phone.log[phone.log.length - 1]
  ok('z ustawionym ciezarem', ostatnia && ostatnia.weight === ciezar,
    ostatnia && (ostatnia.weight + ' zamiast ' + ciezar))
  ok('z ustawionymi powtorzeniami', ostatnia && ostatnia.reps === powt,
    ostatnia && (ostatnia.reps + ' zamiast ' + powt))
  ok('wrocilo na glowny ekran', page.state.view === VIEW.SETS, nazwa(page.state.view))

  section('Klawisz boczny na kazdym ekranie')
  const widoki = [VIEW.SETS, VIEW.EDIT, VIEW.DONE, VIEW.CONTROL, VIEW.START, VIEW.STATS, VIEW.HEART]
  let wszystkie = true
  for (const v of widoki) {
    page.state.view = v
    jump(2000)
    const r = handlers.key(KEY_SHORTCUT, KEY_EVENT_CLICK)
    await flush()
    if (r !== true) { wszystkie = false; console.log('       wypada na: ' + nazwa(v)) }
  }
  ok('zaden ekran nie oddaje klawisza systemowi', wszystkie)
  // Klawisz na ekranie serii zapisal serie, ktore czekaja na cisze po dotyku.
  await puscWysylke(page, handlers)
  ok('klawisz domowy zostaje systemowi', handlers.key(KEY_HOME, KEY_EVENT_CLICK) === false)
  ok('wstecz zostaje systemowi', handlers.key(KEY_BACK, KEY_EVENT_CLICK) === false)

  section('Pionowa karuzela')
  page.state.view = VIEW.SETS
  handlers.gesture(GESTURE_UP)
  ok('w gore: czas treningu', page.state.view === VIEW.STATS, nazwa(page.state.view))
  handlers.gesture(GESTURE_UP)
  ok('w gore: tetno', page.state.view === VIEW.HEART, nazwa(page.state.view))
  ok('wyzej juz nic - gest zostaje u nas', handlers.gesture(GESTURE_UP) === true &&
    page.state.view === VIEW.HEART, nazwa(page.state.view))
  handlers.gesture(GESTURE_DOWN)
  handlers.gesture(GESTURE_DOWN)
  ok('w dol wraca na serie', page.state.view === VIEW.SETS, nazwa(page.state.view))

  section('Zakonczenie treningu')
  page.state.view = VIEW.DONE
  await page.send('FINISH')
  await flush(); await flush(); await flush()
  ok('telefon zamknal trening', phone.active === false)
  ok('zegarek wrocil do wyboru jednostki', page.state.view === VIEW.START, nazwa(page.state.view))

  section('Ekran gasnie i aplikacja wraca')
  phone.reset()
  page.startUnit(0)
  await flush(); await flush()
  ok('prosi system o powrot po obudzeniu',
    handlers.relaunch && handlers.relaunch.relaunch === true,
    JSON.stringify(handlers.relaunch))
  ok('wylacza gaszenie przy opuszczeniu nadgarstka',
    handlers.dropWrist && handlers.dropWrist.duration === 0,
    JSON.stringify(handlers.dropWrist))

  // Zostawiamy pierwsze cwiczenie, idziemy na trzecie i tam cos robimy.
  // Zostawiamy pierwsze i drugie cwiczenie, idziemy strzalkami na trzecie.
  page.state.view = VIEW.SETS
  page.move(1)
  page.move(1)
  await zapiszSerie(page)
  const gdzieBylem = page.state.index
  page.onDestroy()

  // Tak wyglada ponowne uruchomienie: nowy obiekt strony, ta sama pamiec.
  const drugi = loadPage(phone)
  drugi.page.onInit()
  LICZNIK.odczyty = {}
  drugi.page.build()
  // Powrot czyta zapis sesji i plan po razie. Dotad oba po dwa razy -
  // a plan z drabinkami to kilkanascie kilobajtow do rozlozenia.
  ok('zapis sesji czytany raz', LICZNIK.odczyty['session'] === 1,
    String(LICZNIK.odczyty['session']))
  ok('plan i tetno czytane raz', LICZNIK.odczyty['gymbro-session-big'] === 1,
    String(LICZNIK.odczyty['gymbro-session-big']))
  await flush(); await flush(); await flush()
  ok('po powrocie ten sam trening',
    drugi.page.state.sessionId === page.state.sessionId,
    drugi.page.state.sessionId + ' vs ' + page.state.sessionId)
  ok('wraca na to cwiczenie, na ktorym bylem',
    drugi.page.state.index === gdzieBylem,
    'index ' + drugi.page.state.index + ', bylo ' + gdzieBylem)
  ok('nie wita podsumowaniem', drugi.page.state.view === VIEW.SETS,
    nazwa(drugi.page.state.view))

  section('Drabinka ciezarow')
  page.state.view = VIEW.SETS
  page.state.index = 0
  page.state.editedFor = null
  await page.send('STATE', {}, true)
  await flush(); await flush()
  const ex0 = page.current()
  ok('telefon przyslal osiagalne ciezary',
    Array.isArray(ex0.ladder) && ex0.ladder.length > 1, JSON.stringify(ex0.ladder))
  const start = page.state.weight
  page.stepWeight(1)
  ok('w gore laduje na progu', ex0.ladder.indexOf(page.state.weight) >= 0,
    page.state.weight + ' w ' + JSON.stringify(ex0.ladder))
  ok('w gore to wiecej', page.state.weight > start, start + ' -> ' + page.state.weight)
  page.stepWeight(-1)
  ok('w dol wraca tam, gdzie bylo', page.state.weight === start,
    page.state.weight + ' vs ' + start)

  section('Koniec drabinki to nie koniec silowni')
  // Miekki kraniec: lista sie skonczyla, ale sprzet pozwala isc nizej.
  phone.setTwardyDol(false)
  await page.send('STATE', {}, false)
  await flush(); await flush()
  page.state.editedFor = null
  let poprzednia = page.state.weight
  let ruchow = 0
  for (let i = 0; i < 40; i++) {
    page.stepWeight(-1)
    if (page.state.weight === poprzednia) break
    poprzednia = page.state.weight
    ruchow += 1
  }
  const najnizszy = phone.ladderOf(page.current())[0]
  ok('schodzi ponizej przyslanej listy', page.state.weight < najnizszy,
    page.state.weight + ' przy liscie od ' + najnizszy)
  ok('nie zatrzymuje sie po kilku krokach', ruchow > 10, ruchow + ' krokow')
  ok('nie schodzi ponizej zera', page.state.weight > 0, String(page.state.weight))

  // Powrot do gory nie moze przeskoczyc na dno listy jednym susem.
  const nisko = page.state.weight
  const odstep = Math.abs(phone.ladderOf(page.current())[1] - najnizszy)
  page.stepWeight(1)
  ok('powrot w gore idzie krokiem, nie susem',
    Math.abs(page.state.weight - (nisko + odstep)) < 0.01,
    nisko + ' -> ' + page.state.weight + ', krok ' + odstep)
  ok('nadal ponizej listy', page.state.weight < najnizszy,
    page.state.weight + ' vs ' + najnizszy)

  // Twardy kraniec: sam gryf, nizej nie ma czego zdjac.
  phone.setTwardyDol(true)
  page.state.editedFor = null
  await page.send('STATE', {}, false)
  await flush(); await flush()
  for (let i = 0; i < 40; i++) page.stepWeight(-1)
  const dol = phone.ladderOf(page.current())[0]
  ok('na prawdziwej granicy staje', page.state.weight === dol,
    page.state.weight + ' vs granica ' + dol)
  phone.setTwardyDol(false)

  section('Pusta drabinka: plus o krok z planu')
  // Tak odpowiada telefon od SPEC-013: progow nie ma, jest sam skok
  // ustawiony przy cwiczeniu.
  phone.setDrabinka([])
  phone.setKrok(1.15)
  page.state.editedFor = null
  await page.send('STATE', {}, false)
  await flush(); await flush()
  page.state.weight = 35
  page.stepWeight(1)
  ok('plus dodaje dokladnie skok', page.state.weight === 36.15, String(page.state.weight))
  page.stepWeight(1)
  ok('i nastepny tez, bez ogona po przecinku', page.state.weight === 37.3, String(page.state.weight))
  page.stepWeight(-1)
  page.stepWeight(-1)
  ok('minus wraca do poczatku', page.state.weight === 35, String(page.state.weight))
  phone.setKrok(2.5)
  page.state.editedFor = null
  await page.send('STATE', {}, false)
  await flush(); await flush()
  page.state.weight = 5
  page.stepWeight(-1)
  page.stepWeight(-1)
  ok('minus nie schodzi do zera kilogramow', page.state.weight === 2.5, String(page.state.weight))

  section('Reczny wybor ciezaru')
  // Palec na kolku: polozenie, ruch i podniesienie, z prawdziwymi zdarzeniami.
  const ciagnij = (widget, dy, dx, bezRuchu) => {
    const e = widget.sluchacze
    e.CLICK_DOWN({ x: 160, y: 200 })
    if (!bezRuchu) {
      e.MOVE({ x: 160 + (dx || 0) / 2, y: 200 + dy / 2 })
      e.MOVE({ x: 160 + (dx || 0), y: 200 + dy })
      e.CLICK_UP({ x: 160 + (dx || 0), y: 200 + dy })
    }
    jump(1000)
  }
  const ustaw = (kg, ul) => {
    page.state.wybor.kg = kg
    page.state.wybor.ul = ul
    page.state.wybor.ruszone = true
    page.paintCiezar()
  }
  page.state.weight = 35
  // Bez sladu po plusie z poprzedniej sekcji - inaczej to on trzymalby ciezar.
  page.state.editedFor = null
  page.showView(VIEW.EDIT)
  jump(1000)
  page.w.wValue.onClick({})
  ok('dotkniecie liczby otwiera wybor na biezacym ciezarze', page.state.view === VIEW.WEIGHT &&
    page.w.wagaKg.teraz.attrs.text === '35' && page.w.wagaUl.teraz.attrs.text === '00',
    page.w.wagaKg && page.w.wagaKg.teraz.attrs.text + ',' + page.w.wagaUl.teraz.attrs.text)
  ok('ekran wyboru czysty', ekranCzysty(page).length === 0, ekranCzysty(page).join('; '))
  jump(1000)
  page.w.wagaKg.wyzej.onClick({})
  ciagnij(page.w.wagaUl.teraz, 24 * 3)
  ok('sasiednia liczba i ruch palca', page.w.wagaKg.teraz.attrs.text === '36' &&
    page.w.wagaUl.teraz.attrs.text === '15',
    page.w.wagaKg.teraz.attrs.text + ',' + page.w.wagaUl.teraz.attrs.text)
  handlers.gesture(GESTURE_LEFT)
  ok('gest w lewo nic nie robi', page.state.view === VIEW.WEIGHT, nazwa(page.state.view))
  page.w.wagaOk.onClick()
  ok('OK wraca do edycji z nowym ciezarem', page.state.view === VIEW.EDIT && page.state.weight === 36.15 &&
    page.w.wValue.attrs.text === '36.15', nazwa(page.state.view) + ' ' + page.state.weight)
  phone.setKrok(2.5)
  await page.send('STATE', {}, false)
  await flush(); await flush()
  ok('stan od telefonu nie cofa recznego ciezaru', page.state.weight === 36.15, String(page.state.weight))
  page.stepWeight(1)
  ok('plus po recznym ciezarze idzie o skok', page.state.weight === 38.65, String(page.state.weight))
  page.state.weight = 36.15
  {
    const idTeraz = page.current().id
    const ileBylo = page.logRows().length
    page.state.phase = 'set'
    phone.setGlucha(true)
    page.saveSet()
    await flush(); await flush()
    const set = page.state.outbox.filter((x) => x.m === 'SET').slice(-1)[0]
    ok('reczny ciezar: 36,15 idzie do serii', !!set && set.p.weight === 36.15, JSON.stringify(set && set.p))
    ok('reczny ciezar czeka w kolejce', page.czeka() > 0 &&
      page.nakladka().ex[idTeraz].entries.slice(-1)[0].weight === 36.15)
    phone.setGlucha(false)
    for (let i = 0; i < 6 && page.czeka() > 0; i++) await cisza()
    ok('i dojezdza po powrocie telefonu', page.czeka() === 0 &&
      page.nakladka().ex[idTeraz].entries.slice(-1)[0].weight === 36.15, 'czeka ' + page.czeka())
    ok('jedna seria, nie dwie', page.nakladka().ex[idTeraz].entries.length === ileBylo + 1)
    // Poprawka tej samej serii.
    page.state.index = page.state.data.exercises.findIndex((e) => e.id === idTeraz)
    page.showView(VIEW.LOG)
    page.state.logAt = 0
    page.openFix(0)
    const nastepna = page.state.weight
    const trzymana = page.state.editedFor
    page.w.fixWValue.onClick({})
    ok('w poprawce liczba otwiera ten sam wybor', page.state.view === VIEW.WEIGHT, nazwa(page.state.view))
    ustaw(41, 1)
    page.w.wagaOk.onClick()
    ok('reczny ciezar w poprawce nie rusza nastepnej serii', page.state.view === VIEW.FIX &&
      page.state.fix.weight === 41.05 && page.state.weight === nastepna && page.state.editedFor === trzymana,
      JSON.stringify(page.state.fix) + ' ' + page.state.weight)
    const inne = JSON.stringify(page.logRows().slice(1).map((x) => x.weight))
    page.saveFix()
    ok('ZAPISZ zmienia tylko te serie', page.logRows()[0].weight === 41.05 &&
      JSON.stringify(page.logRows().slice(1).map((x) => x.weight)) === inne, JSON.stringify(page.logRows()))
    for (let i = 0; i < 6 && page.czeka() > 0; i++) await cisza()
  }
  const otworz = (kg) => {
    page.state.weight = kg
    page.showView(VIEW.EDIT)
    jump(1000)
    page.w.wValue.onClick({})
    jump(1000)
  }
  otworz(35)
  ustaw(50, 0)
  handlers.gesture(GESTURE_RIGHT)
  ok('wyjscie gestem zostawia ciezar', page.state.view === VIEW.EDIT && page.state.weight === 35,
    nazwa(page.state.view) + ' ' + page.state.weight)
  otworz(35)
  ciagnij(page.w.wagaKg.teraz, 4, 80)
  ok('ruch w bok zaczety na liczbie tez wychodzi', page.state.view === VIEW.EDIT && page.state.weight === 35,
    nazwa(page.state.view) + ' ' + page.state.weight)
  otworz(35)
  ciagnij(page.w.wagaKg.teraz, 240)
  ok('dlugi ruch idzie szybciej', page.state.wybor.kg === 35 + 22, String(page.state.wybor.kg))
  {
    const e = page.w.wagaKg.teraz.sluchacze
    e.CLICK_DOWN({ x: 160, y: 200 }); e.MOVE({ x: 160, y: 152 }); e.CLICK_UP({ x: 160, y: 152 })
    handlers.gesture(GESTURE_UP)
    ok('gest systemu po ruchu nie liczy sie drugi raz', page.state.wybor.kg === 55, String(page.state.wybor.kg))
    jump(1000)
  }
  ciagnij(page.w.wagaKg.teraz, 0, 0, true)
  handlers.gesture(GESTURE_DOWN)
  ok('gdy ruch nie dochodzi, dziala sam gest', page.state.wybor.kg === 60, String(page.state.wybor.kg))
  jump(1000)
  // Dotkniecie z podniesieniem palca, ale bez ruchu: tak wyglada przesuniecie,
  // ktorego system nie pokazal kolku. Za nim idzie gest.
  const stuk = (widget) => {
    widget.sluchacze.CLICK_DOWN({ x: 160, y: 120 })
    widget.sluchacze.CLICK_UP({})
  }
  ustaw(35, 0)
  stuk(page.w.wagaKg.wyzej)
  ok('dotkniecie sasiedniej liczby dziala od razu', page.state.wybor.kg === 36, String(page.state.wybor.kg))
  handlers.gesture(GESTURE_DOWN)
  ok('gest po dotknieciu nie dolicza go drugi raz', page.state.wybor.kg === 40, String(page.state.wybor.kg))
  jump(1000)
  ustaw(35, 0)
  stuk(page.w.wagaKg.nizej)
  handlers.gesture(GESTURE_UP)
  ok('w dol tak samo', page.state.wybor.kg === 30, String(page.state.wybor.kg))
  jump(1000)
  ustaw(35, 0)
  stuk(page.w.wagaKg.wyzej)
  jump(5000)
  handlers.gesture(GESTURE_UP)
  ok('gest obok kolka niczego nie rusza', page.state.wybor.kg === 36, String(page.state.wybor.kg))
  ciagnij(page.w.wagaKg.teraz, 0, 0, true)
  jump(5000)
  handlers.gesture(GESTURE_UP)
  ok('stare polozenie palca tez nie', page.state.wybor.kg === 36, String(page.state.wybor.kg))
  jump(1000)
  {
    const e = page.w.wagaKg.wyzej.sluchacze
    ustaw(35, 0)
    e.CLICK_DOWN({ x: 160, y: 120 })
    e.MOVE({ x: 160, y: 150 })
    e.MOVE_OUT({ x: 160, y: 156 })
    e.MOVE({ x: 160, y: 192 })
    e.CLICK_UP({ x: 160, y: 192 })
    ok('ruch z sasiedniej liczby nie urywa sie na jej brzegu', page.state.wybor.kg === 38, String(page.state.wybor.kg))
    jump(1000)
  }
  ustaw(0, 0)
  page.w.wagaOk.onClick()
  ok('zera nie da sie zatwierdzic', page.state.view === VIEW.WEIGHT, nazwa(page.state.view))
  ciagnij(page.w.wagaKg.teraz, -200)
  ok('ponizej zera kolko nie schodzi', page.state.wybor.kg === 0, String(page.state.wybor.kg))
  ustaw(0, 0)
  page.w.wagaUl.nizej.onClick({})
  ok('koncowka chodzi w kolo i nie rusza kilogramow', page.state.wybor.kg === 0 && page.state.wybor.ul === 19,
    JSON.stringify(page.state.wybor))
  ustaw(42, 0)
  {
    const kolejka = page.czeka()
    handlers.key(KEY_SHORTCUT, KEY_EVENT_CLICK)
    ok('przycisk z boku to OK, a nie zapis serii', page.state.view === VIEW.EDIT &&
      page.state.weight === 42 && page.czeka() === kolejka, nazwa(page.state.view) + ' ' + page.state.weight)
  }
  otworz(36.12)
  page.w.wagaOk.onClick()
  ok('nieruszony ciezar zostaje co do grama', page.state.weight === 36.12, String(page.state.weight))
  {
    const ex = page.current()
    ex.hasWeight = false
    otworz(20)
    ok('cwiczenie bez ciezaru nie otwiera wyboru', page.state.view === VIEW.EDIT, nazwa(page.state.view))
    ex.hasWeight = true
  }
  page.state.editedFor = null
  page.showView(VIEW.SETS)
  phone.setKrok(null)
  phone.setDrabinka(null)

  section('Stos z talerzykiem: za koncem listy ciezar zostaje na plytach')
  // Tak liste skladal telefon sprzed SPEC-013: talerzyk 1,15 w srodku, a na obu
  // koncach dwa sasiednie progi samego stosu. Z talerzykiem na koncu zegarek
  // szedlby dalej po 1,35 kg i kazdy nastepny ciezar wypadal obok plyty.
  const naListe = async (progi, twarda) => {
    phone.setDrabinka(progi, twarda)
    phone.setTwardyDol(!!twarda)
    page.state.editedFor = null
    await page.send('STATE', {}, false)
    await flush(); await flush()
    page.state.weight = progi[Math.floor(progi.length / 2)]
  }
  const droga = (dir, ile) => {
    const w = []
    for (let i = 0; i < ile; i++) { page.stepWeight(dir); w.push(page.state.weight) }
    return w.join(' ')
  }
  await naListe([30, 32.5, 33.65, 35, 36.15, 37.5, 40], false)
  ok('plus: talerzyk, plyta i dalej same plyty', droga(1, 6) === '36.15 37.5 40 42.5 45 47.5',
    String(page.state.weight))
  page.state.weight = 35
  ok('minus tak samo', droga(-1, 5) === '33.65 32.5 30 27.5 25', String(page.state.weight))

  section('Koniec stosu zatrzymuje w obie strony')
  await naListe([5, 10, 15, 20], true)
  ok('na najciezszym staje', droga(1, 3) === '20 20 20', String(page.state.weight))
  ok('na najlzejszym staje', droga(-1, 5) === '15 10 5 5 5', String(page.state.weight))
  await naListe([35, 40, 50, 60], true)
  page.state.weight = 35
  ok('dwa zakresy: co 5, potem co 10', droga(1, 3) === '40 50 60', String(page.state.weight))
  phone.setDrabinka(null, false)
  phone.setTwardyDol(false)
  page.state.editedFor = null
  await page.send('STATE', {}, false)
  await flush(); await flush()

  section('Odpowiedz telefonu nie kasuje recznego ciezaru')
  page.stepWeight(1)
  const recznie = page.state.weight
  ok('edycja zapamietana dla cwiczenia', page.state.editedFor === ex0.id)
  await page.send('STATE', {}, false)
  await flush(); await flush()
  ok('ciezar po odswiezeniu stanu nie zmieniony', page.state.weight === recznie,
    page.state.weight + ' zamiast ' + recznie)
  await zapiszSerie(page)
  const zapisana = phone.log[phone.log.length - 1]
  ok('zapisalo recznie ustawiony ciezar', zapisana && zapisana.weight === recznie,
    zapisana && (zapisana.weight + ' zamiast ' + recznie))
  ok('po zapisie edycja wygasa', page.state.editedFor === null)

  section('Ekran ciezaru bez przyciskow od serii')
  // Byly tu "-1 seria" i "+1 seria". Kasowanie przenioslo sie do poprawki
  // konkretnej serii, gdzie widac, ktora sie rusza, a dokladanie robi sie
  // na ekranie cwiczenia. Tutaj ustawia sie ciezar i powtorzenia, i tyle.
  page.state.view = VIEW.EDIT
  page.applyVisibility()
  ok('nie ma juz przyciskow od serii', page.w.undo === undefined &&
    page.w.addSet === undefined,
    'undo: ' + page.w.undo + ', addSet: ' + page.w.addSet)
  ok('ekran ciezaru czysty', ekranCzysty(page).length === 0, ekranCzysty(page).join('; '))
  page.state.view = VIEW.SETS
  page.applyVisibility()

  section('Strefy tetna')
  ok('telefon przysyla progi', !!page.state.zones, JSON.stringify(page.state.zones))
  const z = page.state.zones
  ok('progi rosna',
    z && z.easy < z.aerobic && z.aerobic < z.tempo && z.tempo < z.anaerobic &&
    z.anaerobic < z.max, JSON.stringify(z))
  const kolory = [40, z.easy + 1, z.aerobic + 1, z.tempo + 1, z.anaerobic + 1]
    .map((v) => page.hrColor(v))
  ok('kazda strefa ma swoj kolor', new Set(kolory).size === 5,
    kolory.map((c) => c.toString(16)).join(' '))
  ok('bez progow tetno zostaje biale', (function () {
    const zap = page.state.zones
    page.state.zones = null
    const c = page.hrColor(130)
    page.state.zones = zap
    return c === 0xffffff
  })())

  section('Zakres tetna z calej sesji')
  page.state.hrLog = []
  page.state.hrMin = 0
  page.state.hrMax = 0
  page.lastHrLog = 0
  const przebieg = [70, 150, 95, 140, 120]
  przebieg.forEach((v, i) => { page.lastHrLog = 0; page.noteHeart(v) })
  ok('minimum z calej sesji', page.state.hrMin === 70, 'jest ' + page.state.hrMin)
  ok('maksimum z calej sesji', page.state.hrMax === 150, 'jest ' + page.state.hrMax)
  // Okno wykresu krotsze niz sesja - podpis nie moze podawac go jako minimum.
  page.state.hrLog = [130, 140]
  page.state.view = VIEW.HEART
  page.paintHeart()
  ok('podpis mowi o sesji, nie o oknie',
    /min 70 .*max 150/.test(page.w.heartRange.attrs.text), page.w.heartRange.attrs.text)
  // Srednia tez z sesji: 70, 150, 95, 140, 120 to 115, a okno 130-140 dawaloby 135.
  ok('srednia z calej sesji', /śr 115/.test(page.w.heartRange.attrs.text), page.w.heartRange.attrs.text)
  ok('os wykresu podaje dlugosc okna', page.w.heartAxisL.attrs.text === '-10 s',
    page.w.heartAxisL.attrs.text)

  section('Kalorie trafiaja na ekran')
  // Gole `NaN` zamiast wypisania liczby przeszlo przez build bez slowa,
  // bo to poprawne wyrazenie. Tylko odczyt tego, co widac, to wykrywa.
  // Czujnik rzadzi tylko wtedy, gdy nie znamy wspolczynnikow spalania -
  // a te przychodza teraz razem z jednostkami, wiec tu trzeba je zdjac.
  page.state.burn = null
  Calorie.wartosc = 1000
  page.state.kcalBase = null
  page.state.kcal = 0
  page.state.kcalSeen = false
  page.state.kcalFail = false
  page.readCalorie()
  Calorie.wartosc = 1120
  page.readCalorie()
  page.state.view = VIEW.STATS
  page.applyVisibility()
  page.paintStats()
  ok('spalone liczone od startu treningu', page.state.kcal === 120,
    'jest ' + page.state.kcal)
  ok('liczba jest na ekranie', page.w.statKcal.attrs.text === '120',
    JSON.stringify(page.w.statKcal.attrs.text))
  ok('podpis zwyczajny', page.w.statKcalLabel.attrs.text === 'kcal',
    page.w.statKcalLabel.attrs.text)
  // Podpis dosuniety do liczby, nie stoi w stalym miejscu.
  ok('podpis kalorii za liczba', page.w.statKcalLabel.attrs.x > page.w.statKcal.attrs.x,
    page.w.statKcalLabel.attrs.x + ' vs ' + page.w.statKcal.attrs.x)
  // Wiersz jako calosc na srodku tarczy: od lewej krawedzi ikony do prawej
  // krawedzi podpisu tyle samo z obu stron.
  {
    const r = page.w.statRows[0]
    const lewo = r.ikona.attrs.x
    const prawo = r.podpis.attrs.x + r.podpis.attrs.w - 6
    ok('wiersz kalorii na srodku tarczy', Math.abs((lewo + prawo) / 2 - 240) <= 2,
      lewo + '..' + prawo)
    ok('ikona to obrazek', r.ikona.typ === 'IMG' || /stat-kcal/.test(r.ikona.attrs.src || ''),
      String(r.ikona.attrs.src))
  }
  ok('bez kolejki nie ma napisu o wysylce', page.czeka() > 0 || page.w.statSync.visible === false,
    'czeka ' + page.czeka())

  section('Luk stref tetna pisze tylko przy zmianie strefy')
  page.state.zones = { easy: 100, aerobic: 120, tempo: 140, anaerobic: 160 }
  page.state.view = VIEW.HEART
  page.applyVisibility()
  page.state.hr = 145
  page.paintHeart()
  ok('nazwa strefy wersalikami w jej kolorze', page.w.heartLabel.attrs.text === 'BEZTLENOWA',
    page.w.heartLabel.attrs.text)
  ok('biezaca strefa jasna', page.w.heartZones[3].attrs.color === 0xffa23a,
    String(page.w.heartZones[3].attrs.color))
  ok('pozostale przygaszone', page.w.heartZones[0].attrs.color !== 0x8ab4f8)
  const zapisyStref = () => page.w.heartZones.reduce((n, a) => n + (a.writes || 0), 0)
  const przedStrefa = zapisyStref()
  page.state.hr = 150
  page.paintHeartValue()
  page.state.hr = 152
  page.paintHeartValue()
  ok('tetno w tej samej strefie nie rusza luku', zapisyStref() === przedStrefa,
    (zapisyStref() - przedStrefa) + ' zapisow')
  page.state.hr = 165
  page.paintHeartValue()
  ok('nowa strefa przemalowuje luk', zapisyStref() > przedStrefa)
  ok('ekran tetna czysty', ekranCzysty(page).length === 0, ekranCzysty(page).join('; '))
  page.state.zones = null
  page.state.view = VIEW.STATS
  page.applyVisibility()

  section('Kalorie liczone z tetna')
  // Czujnik dzienny napedzaja kroki i przy sztandze pokazuje prawie zero.
  // Liczymy wiec z tetna i to ma rzadzic nad czujnikiem.
  page.state.burn = { k0: -6.1, k1: 0.116 }
  page.state.burnKcal = 0
  page.state.burnAt = 0
  // Dwa odstepy po 30 s, bo pojedyncza dziura dluzsza niz to jest przycinana.
  page.addBurn(120)
  jump(30000)
  page.addBurn(120)
  jump(30000)
  page.addBurn(120)
  const spodziewane = (-6.1 + 0.116 * 120) * 1
  ok('minuta przy tetnie 120 to okolo 8 kcal',
    Math.abs(page.state.burnKcal - spodziewane) < 0.2,
    page.state.burnKcal.toFixed(2) + ' vs ' + spodziewane.toFixed(2))
  page.paintStats()
  ok('wyliczenie z tetna bije czujnik',
    page.w.statKcal.attrs.text === String(Math.round(page.state.burnKcal)),
    page.w.statKcal.attrs.text)

  // Dziura po zgaszonym ekranie nie moze dolozyc kalorii z martwego czasu.
  const przedDziura = page.state.burnKcal
  jump(20 * 60000)
  page.addBurn(120)
  ok('dluga dziura doliczona tylko czesciowo',
    page.state.burnKcal - przedDziura < 5,
    (page.state.burnKcal - przedDziura).toFixed(2) + ' kcal')

  // Godzina przy tetnie roboczym ma dac wynik rzedu tego, co zegarek sam liczy.
  page.state.burnKcal = 0
  page.state.burnAt = 0
  page.addBurn(118)
  for (let i = 0; i < 120; i++) { jump(30000); page.addBurn(118) }
  ok('godzina przy 118 to kilkaset kcal',
    page.state.burnKcal > 350 && page.state.burnKcal < 600,
    Math.round(page.state.burnKcal) + ' kcal')
  page.state.burn = null

  section('Kalorie, gdy czujnik milczy')
  page.state.kcalFail = true
  page.paintStats()
  ok('nie udaje zera', page.w.statKcal.attrs.text !== '0',
    page.w.statKcal.attrs.text)
  ok('podpis mowi o braku zgody', /brak zgody/.test(page.w.statKcalLabel.attrs.text),
    page.w.statKcalLabel.attrs.text)
  page.state.kcalFail = false

  section('Kalorie odpytywane z zegara, nie tylko z nasluchu')
  // Czujnik bez dzialajacego onChange ma dalej liczyc.
  Calorie.bezNasluchu = true
  const trzeci = loadPage(phone)
  trzeci.page.onInit()
  Calorie.wartosc = 2000
  trzeci.page.startCalorie()
  ok('brak nasluchu nie zabija czujnika', trzeci.page.calorie !== null)
  Calorie.wartosc = 2075
  trzeci.page.readCalorie()
  ok('liczy mimo braku nasluchu', trzeci.page.state.kcal === 75,
    'jest ' + trzeci.page.state.kcal)
  Calorie.bezNasluchu = false

  section('Dziennik serii i poprawianie')
  phone.reset()
  page.startUnit(0)
  await flush(); await flush()
  await zapiszSerie(page)
  await zapiszSerie(page)
  // Dwie serie domykaja pierwsze cwiczenie i advance przenosi dalej.
  // Wracamy, bo dziennik dotyczy cwiczenia, na ktore patrzysz.
  page.state.index = 0
  ok('telefon oddaje zapisane serie z numerami',
    page.logRows().length === 2 && page.logRows().every((e) => e.id > 0),
    JSON.stringify(page.logRows()))

  page.state.view = VIEW.SETS
  handlers.gesture(GESTURE_DOWN)
  ok('w dol z serii wchodzi dziennik', page.state.view === VIEW.LOG,
    nazwa(page.state.view))
  ok('ekran dziennika czysty', ekranCzysty(page).length === 0, ekranCzysty(page).join('; '))
  const wiersze = page.w.logRows.filter((r) => r.visible)
  ok('kazda seria ma swoj wiersz', wiersze.length === 2, wiersze.length + ' wierszy')
  ok('wiersz pokazuje numer, ciezar i powtorzenia',
    komorki(page, wiersze[0])[0] === '1' && /^\d+$/.test(komorki(page, wiersze[0])[2]),
    komorki(page, wiersze[0]).join(' | '))

  section('Poprawka trafia w te wlasciwa serie')
  // Mylka w pierwszej serii: bylo wiecej powtorzen niz zapisalem.
  const pierwsza = page.logRows()[0]
  const drugaSeria = page.logRows()[1]
  wiersze[0].onClick()
  ok('otwiera poprawke', page.state.view === VIEW.FIX, nazwa(page.state.view))
  ok('ekran poprawki czysty', ekranCzysty(page).length === 0, ekranCzysty(page).join('; '))
  ok('poprawka dotyczy pierwszej serii', page.state.fix.id === pierwsza.id,
    page.state.fix.id + ' vs ' + pierwsza.id)

  page.fixStep('r', 1)
  page.fixStep('r', 1)
  const noweRepsy = page.state.fix.reps
  ok('powtorzenia rosna', noweRepsy === pierwsza.reps + 2,
    noweRepsy + ' z ' + pierwsza.reps)
  page.w.fixSave.onClick()
  await flush(); await flush()
  await puscWysylke(page, handlers)
  ok('po zapisie wraca do dziennika', page.state.view === VIEW.LOG,
    nazwa(page.state.view))

  const poPoprawce = phone.log.find((e) => e.setId === pierwsza.id)
  ok('telefon dostal poprawke tej serii', !!poPoprawce, JSON.stringify(poPoprawce))
  ok('z nowa liczba powtorzen', poPoprawce && poPoprawce.reps === noweRepsy,
    poPoprawce && poPoprawce.reps)
  ok('druga seria nietknieta',
    page.logRows()[1] && page.logRows()[1].reps === drugaSeria.reps,
    page.logRows()[1] && page.logRows()[1].reps)
  ok('liczba serii bez zmian', page.logRows().length === 2, page.logRows().length)

  section('Ciezar w poprawce chodzi po drabince')
  wiersze[0].onClick()
  const przedW = page.state.fix.weight
  const biezacy = page.state.weight
  page.fixStep('w', 1)
  ok('ciezar poprawki rosnie', page.state.fix.weight > przedW,
    przedW + ' -> ' + page.state.fix.weight)
  ok('laduje na progu', page.current().ladder.indexOf(page.state.fix.weight) >= 0,
    String(page.state.fix.weight))
  ok('nie rusza ciezaru biezacej serii', page.state.weight === biezacy,
    page.state.weight + ' vs ' + biezacy)
  // Przycisk anuluj zniknal - z poprawki wychodzi sie gestem, tak jak
  // z kazdego innego ekranu doraznego.
  const przedWyjsciem = phone.log.length
  handlers.gesture(GESTURE_DOWN)
  ok('gest wraca do dziennika', page.state.view === VIEW.LOG, nazwa(page.state.view))
  ok('wyjscie nic nie zapisalo', phone.log.length === przedWyjsciem,
    przedWyjsciem + ' -> ' + phone.log.length)

  section('Dlugi dziennik przewija sie w dol')
  // Zgloszone 02.11: lista serii byla mala i konczyla sie tam, gdzie
  // konczyly sie wiersze. Przy osmiu seriach dwoch ostatnich nie dalo sie
  // ani zobaczyc, ani poprawic - nie istnialy na tym ekranie.
  phone.reset()
  page.startUnit(0)
  await flush(); await flush()
  for (let i = 0; i < 7; i++) {
    page.state.index = 0
    await zapiszSerie(page)
  }
  page.state.index = 0
  page.state.logAt = 0
  page.state.view = VIEW.SETS
  handlers.gesture(GESTURE_DOWN)
  ok('dziennik ma wszystkie siedem serii', page.logRows().length === 7,
    page.logRows().length + ' serii')

  // Liczone z liczby wierszy, a nie wpisane na sztywno: ile ich jest,
  // to decyzja o wielkosci pisma i moze sie jeszcze zmienic. Scenariusz
  // ma pilnowac przewijania, a nie konkretnej liczby.
  const ile = page.w.logRows.length
  const ogon = 7 - ile
  const okno1 = page.w.logRows.filter((r) => r.visible)
  ok('widac pelne okno', okno1.length === ile, okno1.length + ' z ' + ile)
  ok('numery od pierwszego', komorki(page, okno1[0])[0] === '1', komorki(page, okno1[0]).join(' | '))
  ok('podpis mowi, ile zostalo',
    page.w.logHint.attrs.text.indexOf('1-' + ile + ' z 7') === 0,
    page.w.logHint.attrs.text)

  handlers.gesture(GESTURE_DOWN)
  ok('gest w dol zostaje w dzienniku', page.state.view === VIEW.LOG,
    nazwa(page.state.view))
  const okno2 = page.w.logRows.filter((r) => r.visible)
  // Okno dosuwa sie do konca listy zamiast wyjechac poza nia: widac
  // pelen komplet wierszy, a nie dwa wiersze i reszta pustych miejsc.
  ok('widac ogon listy, bez dziur', okno2.length === ile, okno2.length + ' wierszy')
  ok('i numery sie zgadzaja',
    komorki(page, okno2[0])[0] === String(ogon + 1), komorki(page, okno2[0]).join(' | '))
  ok('podpis tez',
    page.w.logHint.attrs.text.indexOf((ogon + 1) + '-7 z 7') === 0,
    page.w.logHint.attrs.text)
  ok('ostatnia seria wreszcie widoczna',
    komorki(page, okno2[ile - 1])[0] === '7', komorki(page, okno2[ile - 1]).join(' | '))

  // Numer serii w poprawce musi byc prawdziwy, nie numerem wiersza:
  // po przewinieciu pierwszy wiersz nie jest pierwsza seria.
  const przewinieta = page.logRows()[ogon]
  okno2[0].onClick()
  ok('poprawka otwiera te serie, w ktora trafil palec',
    page.state.fix.id === przewinieta.id,
    page.state.fix.id + ' vs ' + przewinieta.id)
  ok('i tak sie podpisuje', page.state.fix.nr === ogon + 1,
    'Seria ' + page.state.fix.nr)
  handlers.gesture(GESTURE_DOWN)

  handlers.gesture(GESTURE_DOWN)
  ok('na koncu listy zawija do poczatku',
    page.w.logHint.attrs.text.indexOf('1-' + ile + ' z 7') === 0,
    page.w.logHint.attrs.text)
  handlers.gesture(GESTURE_UP)
  ok('w gore nadal wychodzi z dziennika', page.state.view === VIEW.SETS,
    nazwa(page.state.view))

  section('Dziennik jako tabela')
  page.state.view = VIEW.LOG
  // Okno na koncu listy - tam stoi najnowsza seria.
  page.state.logAt = 99
  page.applyVisibility()
  page.paintLog()
  {
    const widoczne = page.w.logRows.filter((r) => r.visible)
    const ostatni = widoczne[widoczne.length - 1]
    ok('naglowek kolumn', page.w.logHead.map((h) => h.attrs.text).join(' ').indexOf('POW.') > 0,
      page.w.logHead.map((h) => h.attrs.text).join(' '))
    ok('podsumowanie pod nazwa', /seri/.test(page.w.logSub.attrs.text || ''), page.w.logSub.attrs.text)
    ok('najnowsza seria podswietlona', ostatni.tlo !== 0x000000 &&
      widoczne.slice(0, -1).every((r) => r.tlo === 0x000000 || r.tlo === undefined),
      widoczne.map((r) => r.tlo).join(','))
    const pierwsza = page.logRows()[page.logFrom()]
    page.w.logCells[0][1].onClick()
    ok('dotkniecie liczby otwiera poprawke', page.state.view === VIEW.FIX &&
      page.state.fix && page.state.fix.id === pierwsza.id, nazwa(page.state.view))
    ok('poprawka podpisana numerem i liczba serii',
      /^SERIA [0-9]+ Z \d+$/.test(page.w.fixTitle.attrs.text), page.w.fixTitle.attrs.text)
    ok('ekran poprawki czysty', ekranCzysty(page).length === 0, ekranCzysty(page).join('; '))
    handlers.gesture(GESTURE_RIGHT)
  }

  section('Wszystko, w co sie celuje palcem, jest duze')
  // Zegarek jest maly, a palec nie: przyciski 56 na 40 i wiersze po 42
  // trafialo sie obok. Kazde pole dotyku ma co najmniej 50 w kazda strone.
  {
    const male = []
    const przed = page.state.view
    for (const k of Object.keys(VIEW)) {
      page.state.view = VIEW[k]
      page.applyVisibility()
      const pola = page.visibleButtons().concat(page.state.view === VIEW.LOG
        ? page.w.logRows.filter((r) => r.visible) : [])
        .concat(page.state.view === VIEW.WEIGHT ? page.w.wagaKolka : [])
        .concat(page.state.view === VIEW.EDIT ? [page.w.wValue] : [])
        .concat(page.state.view === VIEW.FIX ? [page.w.fixWValue] : [])
      pola.forEach((b) => {
        const a = b.attrs
        if (Math.min(a.w, a.h) < 50) male.push(k + ' ' + (a.text || '') + ' ' + a.w + 'x' + a.h)
      })
    }
    ok('zadne pole dotyku ponizej 50 pikseli', male.length === 0, male.join(', '))
    page.state.view = przed
    page.applyVisibility()
  }

  section('Wiersze dziennika mieszcza sie w tarczy')
  // Okragly ekran: wiersz na 50 i szerokosci 380 wychodzil rogami poza
  // okrag i wygladal na przyciety, bo byl. Sprawdzamy kazdy rog.
  const poza = page.w.logRows.filter((r) => {
    const a = r.attrs
    return [[a.x, a.y], [a.x + a.w, a.y], [a.x, a.y + a.h], [a.x + a.w, a.y + a.h]]
      .some(([x, y]) => Math.hypot(x - 240, y - 240) > 240)
  })
  ok('zaden wiersz nie wystaje poza okrag', poza.length === 0,
    poza.length + ' wierszy poza tarcza')

  section('Ciezar i powtorzenia stoja na srodku tarczy')
  // Blok zaczynal sie na 56 i konczyl na 316: 56 pikseli nad nim, 164 pod.
  // Na okraglej tarczy widac to od razu, bo dol swieci pustka.
  // Blokiem sa teraz dwie karty - ich krawedzie, nie napisy w srodku.
  const blokGora = page.w.editCardW.attrs.y
  const blokDol = page.w.editCardR.attrs.y + page.w.editCardR.attrs.h
  ok('tyle samo miejsca nad blokiem co pod nim', blokGora === 480 - blokDol,
    blokGora + ' nad, ' + (480 - blokDol) + ' pod')
  // Liczba w pionie na srodku swoich przyciskow, nie dwa piksele nizej.
  const srodek = (widget) => widget.attrs.y + widget.attrs.h / 2
  ok('ciezar na srodku swoich przyciskow',
    srodek(page.w.wValue) === srodek(page.w.wMinus),
    srodek(page.w.wValue) + ' vs ' + srodek(page.w.wMinus))
  ok('powtorzenia tak samo',
    srodek(page.w.rValue) === srodek(page.w.rMinus),
    srodek(page.w.rValue) + ' vs ' + srodek(page.w.rMinus))

  section('Nastepna jednostka po treningu')
  page.state.view = VIEW.DONE
  await page.send('FINISH')
  await flush(); await flush(); await flush()
  ok('zegarek wie, co nastepnym razem', !!page.state.nextUnit, page.state.nextUnit)
  const oznaczona = (page.state.units || []).filter((u) => u.next)
  ok('wybor jednostki wyroznia kolejna', oznaczona.length === 1,
    oznaczona.map((u) => u.name).join(','))

  section('Zapas powtorzen w przerwie')
  phone.reset()
  page.startUnit(0)
  await flush(); await flush()
  page.state.view = VIEW.SETS
  page.applyVisibility()
  ok('przed seria pytamy o nic', page.askingRir() === false)
  ok('strzalki widoczne', page.w.prev.visible === true)

  await zapiszSerie(page)
  page.state.index = 0
  page.state.phase = 'rest'
  ok('po serii, w przerwie, pytamy o zapas', page.askingRir() === true)
  // Strzalki stoja na bokach tarczy, a zapas zajmuje dol - nie wypiera ich.
  ok('strzalki zostaja na bokach', page.w.prev.visible === true && page.w.next.visible === true)
  ok('cztery przyciski zapasu', page.w.rirRow.filter((b) => b.visible).length === 4)
  ok('podpis pyta wprost, nad przyciskami', page.w.rirAsk.visible === true &&
    /zosta/.test(page.w.rirAsk.attrs.text) && page.w.rirAsk.attrs.y + page.w.rirAsk.attrs.h <= page.w.rirRow[0].attrs.y,
    page.w.rirAsk.attrs.text + ' y' + page.w.rirAsk.attrs.y)

  page.w.rirRow[2].onClick()
  await osusz()
  ok('zapas trafil do telefonu',
    phone.wpisy[1] && phone.wpisy[1][0].rir === 2,
    JSON.stringify(phone.wpisy[1]))
  ok('po wyborze przestajemy pytac', page.askingRir() === false)
  ok('strzalki wracaja', page.w.prev.visible === true)
  ok('rzad zapasu znika', page.w.rirRow.every((b) => !b.visible))

  section('Zapas widac w dzienniku serii')
  page.state.view = VIEW.LOG
  page.applyVisibility()
  page.paintLog()
  ok('wiersz pokazuje zapas w swojej kolumnie', komorki(page, page.w.logRows[0])[3] === '2',
    komorki(page, page.w.logRows[0]).join(' | '))

  section('Pominiecie zapasu niczego nie psuje')
  await zapiszSerie(page)
  page.state.index = 0
  page.state.phase = 'set'
  page.applyVisibility()
  ok('w trakcie serii nie pytamy', page.askingRir() === false)
  ok('seria bez zapasu zapisana i tak', (phone.wpisy[1] || []).length >= 1)

  section('Zapas pokazuje sie bez odpowiedzi telefonu')
  // Zgloszone po treningu 02.11: rzad zapasu nie pojawial sie po serii.
  // Widocznosc zmieniala wylacznie odpowiedz telefonu, wiec z Bluetoothem
  // w kieszeni przychodzila z opoznieniem, a z telefonem w szatni nie
  // przychodzila wcale. Ten scenariusz celowo nie wola zadnego
  // przemalowania recznie - sprawdza to, co widzi palec po odlozeniu sztangi.
  phone.reset()
  page.startUnit(0)
  await flush(); await flush()
  phone.setGlucha(true)
  jump(2000)
  if (page.state.phase === 'rest') page.press()
  jump(2000)
  page.press()
  ok('pytamy o zapas od razu', page.askingRir() === true)
  ok('cztery przyciski zapasu na ekranie',
    page.w.rirRow.filter((b) => b.visible).length === 4,
    page.w.rirRow.filter((b) => b.visible).length + ' widocznych')
  ok('strzalki zostaja od razu', page.w.prev.visible === true)
  ok('podpis pyta wprost, bez telefonu', page.w.rirAsk.visible === true && /zosta/.test(page.w.rirAsk.attrs.text),
    page.w.rirAsk.attrs.text)
  phone.setGlucha(false)

  section('Bledy zgloszone po treningu 21.10')
  phone.reset()
  page.startUnit(0)
  await flush(); await flush()
  page.state.view = VIEW.SETS

  // 1. Szybkie klikniecie: rzad zapasu nie moze zostac na ekranie serii.
  await zapiszSerie(page)
  page.state.index = 0
  page.applyVisibility()
  ok('po serii pytamy o zapas', page.askingRir() === true)
  jump(2000)
  page.press()
  ok('po wznowieniu serii nie pytamy', page.askingRir() === false)
  ok('rzad zapasu zniknal z ekranu',
    page.w.rirRow.every((b) => !b.visible),
    page.w.rirRow.filter((b) => b.visible).length + ' widocznych')
  ok('strzalki wrocily', page.w.prev.visible === true)

  // 2. Ostatnia seria cwiczenia tez musi zapytac o zapas.
  phone.reset()
  page.startUnit(0)
  await flush(); await flush()
  await zapiszSerie(page)
  await zapiszSerie(page)
  ok('po domknieciu cwiczenia przeszlismy dalej', page.state.index === 1,
    'index ' + page.state.index)
  ok('nadal pytamy o zapas ostatniej serii', page.askingRir() === true)
  // Pytanie dotyczy cwiczenia, na ktorym zapisalismy serie - a nie tego,
  // na ktore ekran wlasnie przeskoczyl po domknieciu poprzedniego.
  ok('i dotyczy cwiczenia z poprzedniej serii',
    !!page.state.rirFor && page.state.rirFor.ex === 1,
    'rirFor ' + JSON.stringify(page.state.rirFor) + ', index ' + page.state.index)
  ok('i tej konkretnej serii, po znaczniku jej polecenia',
    !!page.state.rirFor && (!!page.state.acked[page.state.rirFor.ref] ||
      (page.state.outbox || []).some((x) => x.m === 'SET' && x.cid === page.state.rirFor.ref)),
    JSON.stringify(page.state.rirFor))

  // 3. Ostatnia seria ostatniego cwiczenia ma dac podsumowanie.
  phone.reset()
  page.startUnit(0)
  await flush(); await flush()
  for (let i = 0; i < 3; i++) {
    page.state.index = i
    await zapiszSerie(page)
    await zapiszSerie(page)
  }
  ok('caly plan zrobiony', phone.log.length === 6, phone.log.length + ' serii')
  ok('ostatnia seria tez pyta o zapas, zanim przyjdzie podsumowanie',
    page.state.view === VIEW.SETS && page.askingRir() === true, nazwa(page.state.view))
  // Klawisz glowny w tej chwili nie zaczyna nowej serii - pokazuje koniec.
  page.press()
  ok('po ostatniej serii jest podsumowanie', page.state.view === VIEW.DONE,
    nazwa(page.state.view))
  ok('przycisk niczego nie dopisal', phone.log.length === 6, phone.log.length + ' serii')

  section('Koniec planu bez telefonu')
  // Zgloszone 09.11: "zakonczenie ostatniego cwiczenia nie konczy treningu".
  // Podsumowanie pokazywala tylko odpowiedz telefonu, a z telefonem
  // w szatni ta nie przychodzila wcale.
  const naKoniec = async (zZapasem) => {
    phone.reset()
    phone.setGlucha(false)
    page.state.outbox = []
    page.askUnits()
    await flush(); await flush()
    phone.setGlucha(true)
    page.startUnit(0)
    await flush()
    let straz = 0
    while (!page.localComplete() && straz < 12) {
      straz += 1
      await zapiszSerie(page)
    }
    ok((zZapasem ? 'z zapasem' : 'bez zapasu') + ': plan zrobiony bez telefonu', page.localComplete(),
      straz + ' serii')
    if (zZapasem) page.setRir(1)
    else await poKoncu()
    ok((zZapasem ? 'z zapasem' : 'bez zapasu') + ': podsumowanie bez odpowiedzi telefonu',
      page.state.view === VIEW.DONE, nazwa(page.state.view))
    ok((zZapasem ? 'z zapasem' : 'bez zapasu') + ': podsumowanie liczy wszystkie serie',
      (page.sumy().sets || 0) === 6, JSON.stringify(page.sumy()))
    await cisza()
    phone.setGlucha(false)
    await osusz()
  }
  await naKoniec(true)
  await naKoniec(false)
  page.state.view = VIEW.SETS
  page.applyVisibility()

  section('Powroty z ekranow bocznych i dolnych')
  phone.reset()
  page.startUnit(0)
  await flush(); await flush()
  await zapiszSerie(page)
  page.state.index = 0
  page.state.view = VIEW.SETS
  page.applyVisibility()

  handlers.gesture(GESTURE_DOWN)
  ok('w dol wchodzi dziennik', page.state.view === VIEW.LOG, nazwa(page.state.view))
  handlers.gesture(GESTURE_UP)
  ok('w gore wraca na serie', page.state.view === VIEW.SETS, nazwa(page.state.view))

  handlers.gesture(GESTURE_DOWN)
  page.w.logRows[0].onClick()
  ok('wchodzi poprawka', page.state.view === VIEW.FIX, nazwa(page.state.view))
  // Z poprawki ma byc wyjscie kazdym rozsadnym gestem.
  ok('w dol wraca z poprawki', (function () {
    handlers.gesture(GESTURE_DOWN)
    return page.state.view === VIEW.LOG
  })(), nazwa(page.state.view))
  page.w.logRows[0].onClick()
  ok('w gore tez wraca z poprawki', (function () {
    handlers.gesture(GESTURE_UP)
    return page.state.view === VIEW.LOG
  })(), nazwa(page.state.view))
  page.w.logRows[0].onClick()
  ok('w prawo wychodzi na serie', (function () {
    handlers.gesture(GESTURE_RIGHT)
    return page.state.view === VIEW.SETS
  })(), nazwa(page.state.view))

  section('Nic nie pisze do pamieci pod palcem')
  // Zapis do pamieci trwalej to zapis do pliku. Odlozony o 350 ms trafial
  // akurat w nastepne klikniecie - drugi plus, zapas zaraz po serii - i to
  // ono czekalo, az plik sie zapisze. Ma poczekac, az palec da spokoj.
  page.state.message = null
  page.state.rirFor = null
  page.state.view = VIEW.SETS
  page.applyVisibility()
  await zapis()

  page.dotyk()
  ok('zaraz po dotyku jest zajete', page.zajeteRysowaniem() === true)
  LICZNIK.ile = 0
  page.remember()
  page.rememberOutbox()
  for (let i = 0; i < 3; i++) {
    jump(300)
    handlers.zegary.filter((z) => z.zywy && z.ms === 350).forEach((z) => { z.zywy = false; z.fn() })
    await flush()
    page.dotyk()
  }
  ok('przy klikaniu co 300 ms nie zapisano nic', LICZNIK.ile === 0, LICZNIK.ile + ' zapisow')
  await zapis()
  ok('po chwili ciszy zapis wreszcie doszedl', LICZNIK.ile > 0, LICZNIK.ile + ' zapisow')

  // Blysk to teraz kolor tla licznika na chwile, nie animacja na caly ekran.
  page.state.view = VIEW.SETS
  page.applyVisibility()
  const zapisyLicznika = page.w.count.writes
  page.flash(0x1f6a46, 200)
  ok('blysk zmienia kolor licznika', page.w.count.attrs.normal_color === 0x1f6a46,
    String(page.w.count.attrs.normal_color))
  ok('blysk bez animacji', !page.w.count.anim)
  handlers.zegary.filter((z) => z.zywy && z.ms === 200).forEach((z) => { z.zywy = false; z.fn() })
  ok('i wraca do czerni sam', page.w.count.attrs.normal_color === 0x000000,
    String(page.w.count.attrs.normal_color))
  ok('blysk nie zostawia po sobie zegara', !page.flashTimer, String(page.flashTimer))
  ok('kosztuje dwa zapisy licznika', page.w.count.writes - zapisyLicznika === 2,
    (page.w.count.writes - zapisyLicznika) + ' zapisow')

  section('Przejscie miedzy ekranami ma byc tanie')
  // Kazdy zapis idzie do warstwy natywnej. Jedno przejscie robilo ich ponad
  // sto, z czego prawie wszystkie ustawialy to, co juz bylo - a przesuniecie
  // palcem zlozone w ich trakcie przepadalo, bo watek byl zajety.
  const zapisyWidgetow = () => Object.keys(page.w).reduce((n, k) => {
    const x = page.w[k]
    if (x && typeof x.writes === 'number') return n + x.writes
    if (Array.isArray(x)) return n + x.reduce((m, y) => m + ((y && y.writes) || 0), 0)
    return n
  }, 0)
  page.state.message = null
  page.state.view = VIEW.SETS
  page.applyVisibility()
  let wPrzed = zapisyWidgetow()
  page.showView(VIEW.STATS, -1, 'y')
  const kosztPrzejscia = zapisyWidgetow() - wPrzed
  ok('przejscie miesci sie w budzecie', kosztPrzejscia <= 40,
    kosztPrzejscia + ' zapisow do widgetow')

  wPrzed = zapisyWidgetow()
  page.applyVisibility()
  page.applyVisibility()
  ok('powtorzona widocznosc nie kosztuje nic', zapisyWidgetow() === wPrzed,
    (zapisyWidgetow() - wPrzed) + ' zapisow')

  wPrzed = zapisyWidgetow()
  page.setText(page.w.statVolume, 'to samo')
  page.setText(page.w.statVolume, 'to samo')
  ok('ten sam napis pisze sie raz', zapisyWidgetow() - wPrzed === 1,
    (zapisyWidgetow() - wPrzed) + ' zapisow')

  // W prawo z ekranu czasu ma wrocic na serie, a nie wyjsc z aplikacji.
  page.state.view = VIEW.STATS
  page.applyVisibility()
  ok('w prawo z czasu wraca na serie', handlers.gesture(GESTURE_RIGHT) === true &&
    page.state.view === VIEW.SETS, nazwa(page.state.view))
  page.state.view = VIEW.HEART
  page.applyVisibility()
  ok('w prawo z tetna tez', handlers.gesture(GESTURE_RIGHT) === true &&
    page.state.view === VIEW.SETS, nazwa(page.state.view))

  section('Klikniecie nie rozmawia z telefonem')
  // Rozmowa z telefonem idzie przez Bluetooth i przy nieosiagalnym telefonie
  // potrafi zajac watek na sekundy. Zrobiona wprost w uchwycie przycisku
  // trzymala go wcisnietym, dopoki nie wrocila - przycisk zostawal niebieski,
  // a klikanie wygladalo, jakby zegarek sie kleil. Wysylka ma byc odroczona
  // zawsze, nawet gdy telefon odpowiada od reki.
  page.state.view = VIEW.SETS
  page.applyVisibility()
  page.state.outbox = []
  page.drainWait = 0
  jump(3000)
  page.state.phase = 'set'
  handlers.zadania = 0
  page.press()
  ok('uchwyt klikniecia nie wysyla niczego na miejscu', handlers.zadania === 0,
    handlers.zadania + ' zadan')
  ok('ale polecenie juz czeka w kolejce', (page.state.outbox || []).length === 1,
    JSON.stringify((page.state.outbox || []).map((x) => x.m)))
  await flush(); await flush()
  ok('wysylka rusza zaraz potem', handlers.zadania > 0, handlers.zadania + ' zadan')
  await osusz()

  section('Milczacy telefon pyta sie coraz rzadziej')
  // Dobijanie sie co piec sekund przez caly trening obciaza zegarek, a telefon
  // i tak nie wroci szybciej, niz go wlaczysz.
  phone.setGlucha(true)
  page.state.outbox = []
  page.drainWait = 0
  jump(3000)
  page.state.phase = 'set'
  page.press()
  await cisza()
  const odstep1 = page.drainWait
  ok('po pierwszej nieudanej probie jest odstep', odstep1 >= 5000, String(odstep1))
  await cisza()
  const odstep2 = page.drainWait
  ok('kolejna nieudana proba wydluza odstep', odstep2 > odstep1,
    odstep1 + ' -> ' + odstep2)
  ok('odstep nie rosnie w nieskonczonosc', odstep2 <= 15000, String(odstep2))
  // W trakcie treningu sufit 15 s: pilot na telefonie wstaje po kilku
  // sekundach, a dwie minuty czekania trzymaly serie dlugo po jego powrocie.
  const trwa = !!(page.state.data && page.state.data.active)
  for (let i = 0; i < 6; i++) await cisza()
  ok('w treningu ponawianie najwyzej co 15 s', trwa && page.drainWait === 15000,
    (trwa ? 'trening' : 'bez treningu') + ', odstep ' + page.drainWait)
  // Poza treningiem tak samo: do dwoch minut zaleglosc po treningu stala,
  // choc telefon juz sluchal, i wygladala na zacieta.
  const dane = page.state.data
  page.state.data = null
  for (let i = 0; i < 6; i++) page.niePoszlo()
  ok('bez treningu tez najwyzej co 15 s', page.drainWait === 15000, String(page.drainWait))
  page.state.data = dane
  if (page.drainTimer) {
    handlers.zegary[page.drainTimer - 1].zywy = false
    page.drainTimer = null
  }
  phone.setGlucha(false)
  page.drainWait = 0
  await osusz()
  ok('po powrocie lacznosci odstep znika', page.drainWait === 0, String(page.drainWait))

  section('Jedno nacisniecie nie moze kosztowac zapisu calego planu')
  // Zapis do pamieci trwalej to na zegarku zapis do pliku. Gdy stan treningu
  // trzymal w jednym kawalku wykres tetna i plan z drabinkami ciezarow,
  // kazde nacisniecie przycisku zapisywalo kilka kilobajtow - i wszystkie
  // przyciski zaczynaly sie kleic. Ciezkie rzeczy maja wlasny klucz
  // i wlasny, rzadszy rytm.
  const kosztem = (fn) => {
    LICZNIK.ile = 0
    LICZNIK.bajtow = 0
    LICZNIK.klucze = {}
    fn()
    return { ile: LICZNIK.ile, bajtow: LICZNIK.bajtow }
  }
  page.state.view = VIEW.SETS
  page.applyVisibility()

  const kNastepne = kosztem(() => page.move(1))
  page.move(-1)
  ok('przejscie na kolejne cwiczenie nie dotyka pamieci na miejscu', kNastepne.ile === 0,
    kNastepne.ile + ' zapisow, ' + kNastepne.bajtow + ' bajtow')
  await zapis()
  ok('zapis przychodzi dopiero po oddaniu watku', LICZNIK.ile > 0, String(LICZNIK.ile))

  page.state.view = VIEW.EDIT
  page.applyVisibility()
  const kCiezar = kosztem(() => page.stepWeight(1))
  page.stepWeight(-1)
  ok('zmiana ciezaru nie dotyka pamieci wcale', kCiezar.ile === 0,
    kCiezar.ile + ' zapisow')

  page.state.view = VIEW.SETS
  page.applyVisibility()
  jump(3000)
  page.state.phase = 'set'
  const kSeria = kosztem(() => page.press())
  await cisza()
  ok('zapis serii tez nie dotyka pamieci na miejscu', kSeria.ile === 0,
    kSeria.ile + ' zapisow, ' + kSeria.bajtow + ' bajtow')
  await zapis()
  ok('ale dojezdza chwile pozniej', LICZNIK.bajtow > 0, LICZNIK.bajtow + ' bajtow')

  section('Telefon, ktory nie odpowiada wcale')
  // Tak zachowuje sie zegarek, gdy aplikacja Zepp na telefonie nie dziala:
  // wiadomosc nie dociera nigdzie i nie wraca ani odpowiedz, ani blad.
  phone.setGlucha(true)
  page.state.message = null
  page.send('STATE', {}, true)
  await flush(); await flush()
  ok('najpierw nie zglasza niczego', page.state.message === null, page.state.message)

  const budziki = handlers.zegary.filter((z) => z.zywy && z.ms >= 5000)
  ok('zadanie ma wlasny budzik', budziki.length === 1, budziki.length + ' budzikow')
  budziki.forEach((z) => z.fn())
  await flush(); await flush()
  // Przy trwajacym treningu cisza telefonu nie moze zabrac ekranu.
  // Zegarek wie, na ktorym cwiczeniu stoi, i ma na nim zostac - wczesniej
  // jedna nieudana odpowiedz gasila wszystko w srodku serii.
  ok('zywy trening zostaje na ekranie', page.state.message === null, page.state.message)
  ok('zamiast tego znacznik niezsynchronizowania', page.state.offline === true)

  // Komunikat zostal juz tylko na jedna sytuacje: nie ma ani treningu,
  // ani zapamietanego planu, wiec nie ma czego pokazac. Z planem w pamieci
  // zegarek idzie na wybor jednostki, bo trening da sie zaczac bez telefonu.
  const zywy = page.state.data
  page.state.data = null
  page.state.message = null
  delete LocalStorage.dane['gymbro-units']
  page.state.units = null
  page.send('STATE', {}, true)
  await flush(); await flush()
  handlers.zegary.filter((z) => z.zywy && z.ms >= 5000).forEach((z) => { z.zywy = false; z.fn() })
  await flush(); await flush()
  ok('bez treningu mowi co otworzyc',
    page.state.message === 'Otwórz Zepp na telefonie', page.state.message)
  ok('ekran nie zostaje na Lacze',
    !/Łączę/.test(page.state.message || ''), page.state.message)
  page.state.data = zywy
  page.state.message = null
  phone.setGlucha(false)
  page.setOffline(false)

  section('Wibracje')
  ok('cos zawibrowalo przy zapisie', buzzes.length > 0, buzzes.length + ' razy')
  // Dwa tryby i ani jednego wiecej: ciagly uciety (para przy zapisie serii)
  // i jeden dlugi na reszte zdarzen. Lekkie impulsy pod kazdym przyciskiem
  // zlewaly sie kiedys w szum.
  const inne = buzzes.filter((b) => b !== VIBRATOR_SCENE_DURATION_LONG && b !== VIBRATOR_SCENE_DURATION)
  ok('w calej sesji tylko para impulsow i jeden dlugi', inne.length === 0,
    'obce tryby: ' + inne.join(','))

  section('Blokada wibracji')
  buzzes.length = 0
  jump(BUZZ_GUARD + 100)
  page.buzz()
  page.buzz()
  page.buzz()
  ok('trzy wywolania pod rzad to jedno szarpniecie', buzzes.length === 1,
    buzzes.length + ' razy')
  jump(BUZZ_GUARD + 100)
  page.buzz()
  ok('po blokadzie znowu mozna', buzzes.length === 2, buzzes.length + ' razy')

  section('Zapis serii to dwa wyrazne impulsy, a dojechanie zwyklej serii jest ciche')
  {
    page.state.message = null
    page.state.pausedLocal = null
    page.state.pauseAsk = false
    page.state.view = VIEW.SETS
    page.state.phase = 'set'
    page.state.index = 0
    page.applyVisibility()
    page.setOffline(false)
    page.state.outbox = []
    page.state.syncWas = 0
    buzzes.length = 0
    jump(BUZZ_GUARD + 100)
    page.press()
    ok('pierwszy impuls od razu, ciagly', buzzes.length === 1 && buzzes[0] === VIBRATOR_SCENE_DURATION,
      buzzes.join(','))
    // Kroki pary: 300 ms drgania, 180 ms ciszy, 300 ms drgania, koniec.
    const odstepy = []
    for (let i = 0; i < 5 && page.paraTimer; i++) {
      const z = handlers.zegary[page.paraTimer - 1]
      odstepy.push(z.ms)
      z.zywy = false
      z.fn()
    }
    ok('drugi impuls po krotkiej ciszy', buzzes.length === 2 && buzzes[1] === VIBRATOR_SCENE_DURATION,
      buzzes.join(','))
    ok('impulsy po 300 ms z cisza 180 ms', odstepy.join(',') === '300,180,300', odstepy.join(','))
    ok('cala para krotsza niz blokada wibracji', 300 + 180 + 300 < BUZZ_GUARD)
    // Start serii z przerwy - ta sama para.
    page.state.phase = 'rest'
    page.applyVisibility()
    jump(BUZZ_GUARD + 100)
    const przedStartem = buzzes.length
    page.press()
    for (let i = 0; i < 5 && page.paraTimer; i++) {
      const z = handlers.zegary[page.paraTimer - 1]
      z.zywy = false
      z.fn()
    }
    ok('start serii to ta sama para', page.state.phase === 'set' &&
      buzzes.slice(przedStartem).join(',') === [VIBRATOR_SCENE_DURATION, VIBRATOR_SCENE_DURATION].join(','),
      buzzes.slice(przedStartem).join(','))
    page.state.phase = 'set'
    // Seria idzie do telefonu po ciszy i wraca potwierdzona - w srodku
    // przerwy nie ma za co wibrowac. Zegar za blokade wibracji, zeby
    // cisze dalo sie przypisac regule, a nie blokadzie.
    const przedWysylka = buzzes.length
    jump(WYSYLKA)
    await puscWysylke(page, handlers)
    await flush(); await flush()
    ok('seria dojechala', page.czeka() === 0, String(page.czeka()))
    ok('jej dojechanie nie wibruje', buzzes.length === przedWysylka, buzzes.join(','))
    page.state.phase = 'set'
  }

  section('Koniec zaplanowanej przerwy')
  // Po zakonczeniu nie ma planu, a przerwa bierze swoj czas z cwiczenia.
  page.startUnit(0)
  await flush(); await flush()
  buzzes.length = 0
  page.state.view = VIEW.SETS
  page.state.index = 0
  page.state.phase = 'rest'
  page.state.phaseSince = Date.now()
  page.restRang = false
  page.paintClock()
  ok('w trakcie przerwy cicho', buzzes.length === 0, buzzes.join(','))
  jump(200 * 1000)
  page.paintClock()
  ok('po uplywie przerwy jedna ciagla wibracja',
    buzzes.length === 1 && buzzes[0] === VIBRATOR_SCENE_DURATION_LONG, buzzes.join(','))
  page.paintClock()
  ok('nie powtarza sie co sekunde', buzzes.length === 1, buzzes.length + ' razy')

  section('Tetno na srodku')
  page.state.hr = 72
  page.paintHeartValue()
  const dwie = page.w.hrIcon.attrs.x + page.w.hrIcon.attrs.w
  page.state.hr = 148
  page.paintHeartValue()
  const trzy = page.w.hrIcon.attrs.x + page.w.hrIcon.attrs.w
  ok('liczba zajmuje cala szerokosc i jest wysrodkowana',
    page.w.hr.attrs.x === 0 && page.w.hr.attrs.w === 480)
  ok('serce odsuwa sie przy trzech cyfrach', trzy < dwie, dwie + ' -> ' + trzy)
  ok('serce nie wychodzi poza ekran', page.w.hrIcon.attrs.x > 0, 'x ' + page.w.hrIcon.attrs.x)
  ok('nie ma juz podpisu bpm', page.w.hrLabel === undefined)

  section('Zgubiona odpowiedz nie dubluje serii')
  // Najgrozniejszy przypadek kolejki: telefon zapisal serie, ale odpowiedz
  // nie wrocila. Zegarek nie wie, czy doszlo, wiec ponawia - i bez znacznika
  // polecenia ta sama seria wpadlaby do historii drugi raz. Odtworzyc tego
  // nie da sie recznie, bo nie widac roznicy miedzy zgubiona odpowiedzia
  // a zgubionym poleceniem.
  page.state.message = null
  page.state.offline = false
  page.state.outbox = []
  page.state.view = VIEW.SETS
  page.state.index = 0
  page.applyVisibility()
  const cwDubel = page.current()
  const przedDubel = phone.done[cwDubel.id] || 0

  phone.setGubiOdpowiedz(true)
  page.state.phase = 'set'
  page.press()
  await flush(); await flush()
  ok('telefon zapisal serie', (phone.done[cwDubel.id] || 0) === przedDubel + 1,
    przedDubel + ' -> ' + (phone.done[cwDubel.id] || 0))
  await cisza()
  ok('zegarek nie dostal potwierdzenia, wiec trzyma w kolejce',
    (page.state.outbox || []).length === 1, JSON.stringify((page.state.outbox || []).map((x) => x.m)))

  phone.setGubiOdpowiedz(false)
  await osusz()
  ok('po ponowieniu seria nadal jedna', (phone.done[cwDubel.id] || 0) === przedDubel + 1,
    przedDubel + ' -> ' + (phone.done[cwDubel.id] || 0))
  ok('kolejka opruzniona', (page.state.outbox || []).length === 0)
  ok('zegarek liczy te serie raz, nie dwa', page.shownDone(cwDubel) === przedDubel + 1,
    przedDubel + ' -> ' + page.shownDone(cwDubel))
  ok('i nic nie czeka', page.pendingCount() === 0, String(page.pendingCount()))

  section('Zapas pytany od razu po serii')
  // Pytanie o zapas wisialo na danych od telefonu: zegarek szukal zapisanej
  // serii w jego odpowiedzi. Odpowiedz przychodzi z opoznieniem, a bez
  // lacznosci nie przychodzi wcale - wiec rzad pojawial sie pozno albo nigdy.
  phone.setGlucha(true)
  page.state.message = null
  page.state.view = VIEW.SETS
  page.state.index = 0
  page.state.rirFor = null
  // Czyscimy zapisane serie tego cwiczenia w danych od telefonu. Bez tego
  // stara droga - szukanie serii w jego odpowiedzi - trafialaby na wpis
  // z wczesniejszej sekcji i test przechodzilby przypadkiem.
  const cwZapas = page.current()
  cwZapas.entries = []
  page.applyVisibility()
  jump(3000)
  page.state.phase = 'set'
  page.press()
  ok('pytanie o zapas jest natychmiast, bez odpowiedzi telefonu',
    page.askingRir() === true, String(page.askingRir()))
  page.applyVisibility()
  ok('rzad zapasu juz na ekranie', page.w.rirRow.filter((b) => b.visible).length === 4,
    String(page.w.rirRow.filter((b) => b.visible).length))
  ok('strzalki zostaja', page.w.prev.visible === true)

  // Odpowiedz tez idzie bez telefonu - laduje w kolejce.
  page.w.rirRow[1].onClick()
  ok('po wyborze przestajemy pytac', page.askingRir() === false)
  // Seria jeszcze nie wyszla, wiec zapas jedzie razem z nia - bez osobnego
  // polecenia, ktore telefon musialby dopasowac do "ostatniej serii".
  const seriaZZapasem = (page.state.outbox || []).filter((x) => x.m === 'SET').pop()
  ok('zapas doklejony do czekajacej serii', seriaZZapasem && seriaZZapasem.p.rir === 1,
    JSON.stringify((page.state.outbox || []).map((x) => x.m + ':' + x.p.rir)))
  const wDzienniku = page.nakladka().ex[seriaZZapasem.p.exerciseId].entries
  ok('i od razu widac go w dzienniku', wDzienniku.some((w) => w.rir === 1),
    JSON.stringify(wDzienniku))
  await cisza()
  phone.setGlucha(false)
  await osusz()
  const naTelefonie = (phone.wpisy[seriaZZapasem.p.exerciseId] || []).slice(-1)[0]
  ok('telefon dostal serie razem z zapasem', naTelefonie && naTelefonie.rir === 1,
    JSON.stringify(naTelefonie))

  section('Zapas powtorzen na ekranie poprawki')
  // Ten sam rzad co po serii: cztery przyciski, jedno nacisniecie.
  // Wczesniej byl tu jeden przycisk krecacy sie w kolko, czyli ta sama
  // rzecz wygladala inaczej zaleznie od tego, kiedy sie ja podaje.
  page.state.message = null
  page.state.view = VIEW.SETS
  page.state.index = 0
  page.applyVisibility()
  page.showView(VIEW.LOG, 1)
  const doPoprawki = page.logRows()[0]
  page.openFix(0)
  ok('otwarta poprawka serii', page.state.view === VIEW.FIX, nazwa(page.state.view))
  ok('rzad zapasu ma cztery przyciski', page.w.fixRirRow.length === 4,
    String(page.w.fixRirRow.length))
  ok('wszystkie widoczne', page.w.fixRirRow.every((b) => b.visible))
  ok('ekran poprawki czysty', ekranCzysty(page).length === 0, ekranCzysty(page).join('; '))

  // Przy serii bez zapasu podpis mowi to wprost. Sam kolor przyciskow
  // nie odroznial "nie podano" od zapasu zerowego - cztery szare pola
  // wygladaja tak samo, gdy nie wybrano nic i gdy wybrano zero.
  ok('podpis mowi, ze zapasu nie podano',
    /nie podano/.test(page.w.fixRirLabel.attrs.text), page.w.fixRirLabel.attrs.text)

  // Jedno nacisniecie ustawia, drugie to samo - zdejmuje.
  page.w.fixRirRow[1].onClick()
  ok('nacisniecie ustawia zapas', page.state.fix.rir === 1, String(page.state.fix.rir))
  ok('wybrany jest podswietlony', page.w.fixRirRow[1].props.normal_color !==
    page.w.fixRirRow[0].props.normal_color)
  ok('i podpis podaje liczbe', /zapas: 1/.test(page.w.fixRirLabel.attrs.text),
    page.w.fixRirLabel.attrs.text)
  page.w.fixRirRow[1].onClick()
  ok('to samo nacisniecie zdejmuje zapas', page.state.fix.rir === -1,
    String(page.state.fix.rir))
  page.w.fixRirRow[2].onClick()

  // Zapis niesie zapas razem z ciezarem i powtorzeniami.
  page.w.fixSave.onClick()
  await osusz()
  const wpis = phone.log.filter((e) => e.setId === doPoprawki.id).pop()
  ok('telefon dostal poprawke z zapasem', wpis && wpis.rir === 2,
    JSON.stringify(wpis))
  ok('po zapisie wraca do dziennika', page.state.view === VIEW.LOG, nazwa(page.state.view))

  section('Kasowanie serii: okno z pytaniem, X wycofuje, OK kasuje')
  // Jedno przypadkowe dotkniecie nie moze zabrac serii - ani dwa w to samo
  // miejsce: tam, gdzie stalo USUŃ, w oknie stoi X.
  page.openFix(0)
  const doKasacji = page.state.fix.id
  const serieNaStarcie = page.logRows().length
  page.w.fixDelete.onClick()
  ok('pierwsze nacisniecie tylko pyta', page.state.fixConfirm === true)
  ok('pytanie mowi, ktora seria', /Usunąć serię 1\?/.test(page.w.delTitle.attrs.text || '') &&
    /powt\./.test(page.w.delSub.attrs.text || ''),
  page.w.delTitle.attrs.text + ' / ' + page.w.delSub.attrs.text)
  ok('w oknie tylko X i OK', page.visibleButtons().length === 2 &&
    page.visibleButtons()[0] === page.w.delNo && page.visibleButtons()[1] === page.w.delYes,
  page.visibleButtons().map((x) => x.props.text).join(', '))
  ok('przyciski w oknie wieksze niz w rzedzie', page.w.delNo.props.h >= 100 && page.w.delYes.props.w >= 140,
    page.w.delYes.props.w + 'x' + page.w.delYes.props.h)
  ok('X po lewej, tam gdzie USUŃ', page.w.delNo.props.x < page.w.delYes.props.x)
  ok('okno zaslania poprawke', ekranCzysty(page).length === 0, ekranCzysty(page).join('; '))
  ok('nic jeszcze nie skasowane', page.state.view === VIEW.FIX, nazwa(page.state.view))
  // Okno czeka na odpowiedz - nie znika samo.
  ok('zadnego odliczania do zamkniecia', !handlers.zegary.some((z) => z.zywy && z.ms === 4000))
  jump(60000)
  ok('po minucie dalej pyta', page.state.fixConfirm === true && page.w.delYes.visible === true)
  page.w.delNo.onClick()
  ok('X wycofuje pytanie', page.state.fixConfirm === false && page.state.view === VIEW.FIX,
    nazwa(page.state.view))
  ok('seria zostala', page.logRows().length === serieNaStarcie, String(page.logRows().length))
  ok('wraca poprawka z USUŃ i ZAPISZ', page.visibleButtons().indexOf(page.w.fixDelete) >= 0 &&
    page.visibleButtons().indexOf(page.w.delNo) < 0)
  ok('ekran poprawki czysty', ekranCzysty(page).length === 0, ekranCzysty(page).join('; '))

  // Gest i przycisk z boku znacza "nie" - kasuje tylko OK.
  page.w.fixDelete.onClick()
  jump(1000)
  handlers.gesture(GESTURE_LEFT)
  ok('gest wycofuje pytanie, zostaje na poprawce', page.state.fixConfirm === false &&
    page.state.view === VIEW.FIX, nazwa(page.state.view))
  page.w.fixDelete.onClick()
  jump(1000)
  ok('klawisz zostaje w aplikacji', handlers.key(KEY_SHORTCUT, KEY_EVENT_CLICK) === true)
  ok('klawisz z boku tez nie kasuje', page.state.fixConfirm === false &&
    page.state.view === VIEW.FIX && page.logRows().length === serieNaStarcie, nazwa(page.state.view))

  page.w.fixDelete.onClick()
  page.w.delYes.onClick()
  await osusz()
  ok('OK kasuje', page.state.view === VIEW.LOG, nazwa(page.state.view))
  ok('serii ubylo', page.logRows().length === serieNaStarcie - 1,
    serieNaStarcie + ' -> ' + page.logRows().length)
  ok('telefon tez jej nie ma', !phone.wpisy[page.current().id] ||
    !phone.wpisy[page.current().id].some((w) => w.id === doKasacji),
    String(doKasacji))
  page.state.view = VIEW.SETS
  page.applyVisibility()

  section('Wstrzymany trening nie przyjmuje serii, tylko pyta o wznowienie')
  {
    page.state.message = null
    page.state.pausedLocal = true
    page.state.phase = 'set'
    page.state.view = VIEW.SETS
    page.applyVisibility()
    const ex = page.current()
    const serie0 = page.shownDone(ex)
    const kolejka0 = (page.state.outbox || []).length
    page.press()
    ok('licznik serii pyta, zamiast zapisac', page.state.pauseAsk === true &&
      page.shownDone(ex) === serie0 && (page.state.outbox || []).length === kolejka0,
      'pytanie ' + page.state.pauseAsk + ', serie ' + serie0 + ' -> ' + page.shownDone(ex))
    ok('pytanie zaslania ekran serii', page.w.pauseGo.visible === true && page.w.count.visible === false)
    ok('przyciski to WZNOW i Wroc', page.visibleButtons().length === 2 &&
      page.visibleButtons()[0] === page.w.pauseGo && page.visibleButtons()[1] === page.w.pauseBack)
    ok('pytanie wprost o wznowienie', page.w.pauseSub.attrs.text === 'Czy chcesz wznowić trening?',
      page.w.pauseSub.attrs.text)
    ok('Wroc drugorzedny, nie zielony', page.w.pauseBack.props.normal_color !== page.w.pauseGo.props.normal_color)
    page.w.pauseBack.onClick()
    ok('Wroc chowa pytanie bez wznawiania', page.state.pauseAsk === false && page.paused() === true)
    page.press()
    handlers.gesture(GESTURE_LEFT)
    ok('gest chowa pytanie bez wznawiania', page.state.pauseAsk === false && page.paused() === true &&
      page.state.view === VIEW.SETS, 'widok ' + nazwa(page.state.view))
    ok('po schowaniu ekran czysty', ekranCzysty(page).length === 0, ekranCzysty(page).join('; '))

    // Przycisk z boku: pierwsze naciśnięcie pyta, drugie wznawia.
    handlers.key(KEY_SHORTCUT, KEY_EVENT_CLICK)
    ok('przycisk z boku tez pyta', page.state.pauseAsk === true && page.shownDone(ex) === serie0)
    handlers.key(KEY_SHORTCUT, KEY_EVENT_CLICK)
    ok('drugie nacisniecie wznawia', page.paused() === false && page.state.pauseAsk === false)
    ok('wznowienie nie zapisuje serii samo', page.shownDone(ex) === serie0,
      serie0 + ' -> ' + page.shownDone(ex))
    ok('po wznowieniu ekran czysty', ekranCzysty(page).length === 0, ekranCzysty(page).join('; '))

    // W przerwie start serii tez pyta; WZNOW na ekranie wznawia.
    page.state.pausedLocal = true
    page.state.phase = 'rest'
    page.applyVisibility()
    page.press()
    ok('start serii z przerwy tez pyta', page.state.pauseAsk === true && page.state.phase === 'rest',
      page.state.phase)
    page.w.pauseGo.onClick()
    ok('WZNOW wznawia', page.paused() === false && page.state.pauseAsk === false)
    page.state.phase = 'set'
    page.state.pausedLocal = null
    page.state.outbox = []
    page.applyVisibility()
  }

  section('Wstrzymanie dziala od razu i bez telefonu')
  page.state.message = null
  page.state.offline = false
  page.state.outbox = []
  page.state.pausedLocal = null
  phone.paused = false
  phone.polecenia.length = 0
  page.state.view = VIEW.CONTROL
  page.applyVisibility()

  // Bez czekania na telefon: przycisk ma zareagowac w tej samej chwili.
  phone.setGlucha(true)
  page.togglePause()
  ok('wstrzymane natychmiast, bez odpowiedzi telefonu', page.paused() === true)
  ok('napis na przycisku juz zmieniony', page.w.ctrlPause.props.text === 'WZNÓW',
    page.w.ctrlPause.props.text)
  ok('stan mowi wstrzymany', page.w.ctrlState.attrs.text === 'wstrzymany',
    page.w.ctrlState.attrs.text)

  // Czas stoi, dopoki wstrzymane.
  const czas0 = page.sessionSeconds()
  jump(30 * 1000)
  ok('czas nie leci na wstrzymaniu', page.sessionSeconds() === czas0,
    czas0 + ' -> ' + page.sessionSeconds())

  // Wznowienie tez bez telefonu - to bylo zepsute najbardziej: klikalo sie
  // i nic, a trening zostawal wstrzymany mimo cwiczenia dalej.
  page.togglePause()
  ok('wznowione mimo braku lacznosci', page.paused() === false)
  ok('stan mowi trwa', page.w.ctrlState.attrs.text === 'trwa', page.w.ctrlState.attrs.text)
  const czas1 = page.sessionSeconds()
  jump(10 * 1000)
  ok('po wznowieniu czas znowu leci', page.sessionSeconds() > czas1 + 9,
    czas1 + ' -> ' + page.sessionSeconds())

  await cisza()
  ok('ekran nie zostal zabrany przez komunikat', page.state.message === null, page.state.message)
  ok('oba polecenia czekaja w kolejce', (page.state.outbox || []).length === 2,
    JSON.stringify((page.state.outbox || []).map((x) => x.m)))
  ok('zegarek wie, ze cos nie dojechalo', page.state.offline === true)

  section('Kolejka dojezdza, gdy wraca lacznosc')
  phone.setGlucha(false)
  await osusz()
  ok('kolejka pusta', (page.state.outbox || []).length === 0,
    JSON.stringify((page.state.outbox || []).map((x) => x.m)))
  ok('telefon dostal oba polecenia w kolejnosci',
    phone.polecenia.join(',') === 'PAUSE,RESUME', phone.polecenia.join(','))
  ok('telefon nie jest wstrzymany', phone.paused === false)
  ok('zegarek oddal stery telefonowi', page.state.pausedLocal === null,
    String(page.state.pausedLocal))
  ok('znacznik niezsynchronizowania zdjety', page.state.offline === false)

  // Seria zapisana bez lacznosci tez ma dojechac.
  phone.setGlucha(true)
  page.state.view = VIEW.SETS
  page.state.index = 0
  page.applyVisibility()
  const zrobionePrzed = phone.log.length
  // press() w przerwie tylko zaczyna serie - zapis idzie z fazy cwiczenia.
  page.state.phase = 'set'
  page.press()
  await cisza()
  ok('seria czeka w kolejce', (page.state.outbox || []).length === 1,
    JSON.stringify((page.state.outbox || []).map((x) => x.m)))
  ok('ekran serii nadal stoi', page.state.message === null, page.state.message)
  phone.setGlucha(false)
  await osusz()
  ok('seria dojechala do telefonu', phone.log.length === zrobionePrzed + 1,
    zrobionePrzed + ' -> ' + phone.log.length)
  ok('kolejka znowu pusta', (page.state.outbox || []).length === 0)
  page.state.view = VIEW.SETS
  page.applyVisibility()

  section('Godzina zamiast kropek')
  page.state.message = null
  page.state.view = VIEW.SETS
  page.applyVisibility()
  ok('zegar widoczny na ekranie serii', page.w.clock.visible)
  const teraz = page.w.clock.attrs.text
  ok('pokazuje godzine w formacie HH:MM', /^[0-2][0-9]:[0-5][0-9]$/.test(teraz || ''), teraz)

  page.state.view = VIEW.STATS
  page.applyVisibility()
  ok('zegar widoczny takze na ekranie czasu', page.w.clock.visible)
  page.state.view = VIEW.HEART
  page.applyVisibility()
  ok('zegar widoczny takze na tetnie', page.w.clock.visible)

  page.state.view = VIEW.CONTROL
  page.applyVisibility()
  ok('poza karuzela zegara nie ma', !page.w.clock.visible)
  page.state.view = VIEW.SETS
  page.applyVisibility()

  // Minuta sie nie zmienila - nie ma po co pisac do widgetu co sekunde.
  const zapisyZegara = page.w.clock.writes
  page.paintWallClock(); page.paintWallClock(); page.paintWallClock()
  ok('nie przepisuje tej samej minuty', page.w.clock.writes === zapisyZegara,
    zapisyZegara + ' -> ' + page.w.clock.writes)
  jump(60 * 1000)
  page.paintWallClock()
  ok('po minucie godzina sie zmienia', page.w.clock.attrs.text !== teraz,
    teraz + ' -> ' + page.w.clock.attrs.text)
  ok('nie ma juz kropek', page.w.dots === undefined)

  section('Szybkie gesty bez animacji')
  // Przejscie bylo czarna zaslona animowana w 60 klatkach na sekunde, a po
  // niej odbudowa przyciskow. Cwierc sekundy bez reakcji na palec przy
  // kazdej zmianie ekranu - i to bylo czuc jako lag. Ekran zmienia sie
  // teraz od razu i nic po zmianie nie zostaje do posprzatania.
  page.state.message = null
  page.state.rirFor = null
  page.state.view = VIEW.SETS
  page.applyVisibility()
  const animacjePrzed = ANIMACJE.czeka.length
  handlers.wolneAnimacje = true
  handlers.gesture(GESTURE_UP)
  handlers.gesture(GESTURE_UP)
  ok('dwa szybkie gesty to dwa ekrany dalej', page.state.view === VIEW.HEART, nazwa(page.state.view))
  ok('zmiana ekranu niczego nie animuje', ANIMACJE.czeka.length === animacjePrzed,
    (ANIMACJE.czeka.length - animacjePrzed) + ' animacji')
  ok('ekran tetna czysty od razu', ekranCzysty(page).length === 0, ekranCzysty(page).join('; '))
  handlers.gesture(GESTURE_DOWN)
  handlers.gesture(GESTURE_DOWN)
  ok('wrocilismy na serie', page.state.view === VIEW.SETS, nazwa(page.state.view))
  ok('ekran serii czysty od razu', ekranCzysty(page).length === 0, ekranCzysty(page).join('; '))
  handlers.wolneAnimacje = false
  page.state.view = VIEW.SETS
  page.applyVisibility()

  section('Tonaz po cwiczeniach')
  // Podsumowanie pokazywalo tylko sume calego treningu. To nie mowi, czy
  // ciezka byla pierwsza czy ostatnia polowa - a przy porownaniu z poprzednim
  // razem liczy sie wlasnie rozbicie.
  page.state.message = null
  page.state.view = VIEW.DONE
  page.applyVisibility()

  const tonWiersze = page.tonRows()
  ok('wiersz na kazde cwiczenie planu, tez pominiete',
    tonWiersze.length === ((page.state.data && page.state.data.exercises) || []).length,
    String(tonWiersze.length))
  ok('cwiczenie z seriami ma tonaz',
    tonWiersze.filter((r) => r.sets > 0 && r.hasWeight).every((r) => r.ton > 0), JSON.stringify(tonWiersze))

  // Suma z wierszy musi sie zgadzac z tonazem policzonym recznie z dziennika.
  const tonRecznie = ((page.state.data && page.state.data.exercises) || []).reduce(
    (n, ex) => n + (ex.entries || []).filter((e) => !e.warmup)
      .reduce((m, e) => m + e.weight * e.reps, 0), 0)
  const zWierszy = tonWiersze.reduce((n, r) => n + r.ton, 0)
  ok('suma wierszy zgadza sie z dziennikiem', Math.abs(zWierszy - tonRecznie) <= tonWiersze.length,
    zWierszy + ' vs ' + Math.round(tonRecznie))

  jump(1000)
  handlers.gesture(GESTURE_UP)
  ok('gest otwiera liste cwiczen', page.state.view === VIEW.TONS, nazwa(page.state.view))
  ok('ekran tonazu czysty', ekranCzysty(page).length === 0, ekranCzysty(page).join('; '))
  ok('naglowek i suma na miejscu', page.w.tonTitle.attrs.text === 'Ćwiczenia' &&
    /razem \d+ kg/.test(page.w.tonSub.attrs.text || ''),
    page.w.tonTitle.attrs.text + ' / ' + page.w.tonSub.attrs.text)
  ok('tonaz stoi po prawej, osobno od nazwy',
    /^[0-9]+ kg$|^[0-9]+ powt\.$|^-$/.test(page.w.tonVals[0].attrs.text || ''), page.w.tonVals[0].attrs.text)
  ok('nazwa bez liczby', !/ kg$/.test(page.w.tonRows[0].attrs.text || ''), page.w.tonRows[0].attrs.text)
  {
    // Kropka na kazda serie z planu; zrobione turkusowe, brakujace czerwone.
    const wiersze = page.tonShown()
    const zle = []
    wiersze.forEach((r, i) => {
      if (r.more) return
      const widac = page.w.tonDots[i].filter((d) => d.visible)
      const ile = Math.min(10, Math.max(r.planned, r.sets))
      if (widac.length !== ile) zle.push(r.name + ': ' + widac.length + ' kropek, ma byc ' + ile)
      const turkus = widac.filter((d) => d.attrs.color === 0x37d6c0).length
      if (turkus !== Math.min(ile, r.sets)) zle.push(r.name + ': ' + turkus + ' zrobionych, serii ' + r.sets)
      const czerwone = widac.filter((d) => d.attrs.color === 0xff7a7a).length
      if (czerwone !== ile - Math.min(ile, r.sets)) zle.push(r.name + ': ' + czerwone + ' czerwonych, brakuje ' + (ile - r.sets))
    })
    ok('brakujaca seria jest na liscie', wiersze.some((r) => !r.more && r.sets < r.planned))
    ok('kropki zgadzaja sie z seriami', zle.length === 0, zle.join('; '))
    const pominiete = wiersze.findIndex((r) => !r.more && r.sets === 0)
    ok('pominiete cwiczenie na bursztynowo, z kreska', pominiete >= 0 &&
      page.w.tonVals[pominiete].attrs.text === '-' && page.w.tonRows[pominiete].attrs.color === 0xffb357,
      pominiete >= 0 ? page.w.tonVals[pominiete].attrs.text : 'brak pominietego w scenariuszu')
  }
  ok('na liscie przycisk Wróć', page.w.tonBack.visible === true &&
    page.visibleButtons()[page.visibleButtons().length - 1] === page.w.tonBack)
  // Nazwa i liczba tez sa polem - dotyk w napis nie przepada.
  ok('napisy wiersza tez prowadza do cwiczenia', typeof page.w.tonRows[0].onClick === 'function' &&
    typeof page.w.tonVals[0].onClick === 'function')
  page.w.tonBack.onClick()
  ok('Wróć prowadzi na podsumowanie', page.state.view === VIEW.DONE, nazwa(page.state.view))
  jump(1000)
  handlers.gesture(GESTURE_UP)
  jump(1000)
  handlers.gesture(GESTURE_RIGHT)
  ok('w prawo z listy tez wraca do podsumowania', page.state.view === VIEW.DONE, nazwa(page.state.view))
  page.showView(VIEW.SETS)

  section('Nazwa cwiczenia jezdzi tylko wtedy, gdy musi')
  // Szerokosc liczona po znakach zawsze wypadala w gore, wiec nazwy, ktore
  // spokojnie miesza sie na ekranie, i tak jezdzily na boki - a jezdzaca
  // nazwa nie jest wysrodkowana. Do tego animacja chodzila w kolko przez
  // caly trening i zjadala klatki wszystkim pozostalym.
  // 1100 ms to przerwa miedzy przejazdami nazwy (NAME_HOLD_MS w stronie).
  const petleNazwy = () => handlers.zegary.filter(
    (z) => z.zywy && z.ms === 1100
  ).length

  page.state.view = VIEW.SETS
  page.applyVisibility()
  page.lastName = null
  page.paintName('Przysiad')
  ok('krotka nazwa wysrodkowana', page.w.name.attrs.align_h === 'CH',
    String(page.w.name.attrs.align_h))
  ok('krotka nazwa w pudelku na cala szerokosc pola', page.w.name.attrs.w === 280,
    String(page.w.name.attrs.w))
  ok('krotka nazwa bez zadnej petli', petleNazwy() === 0, petleNazwy() + ' petli')

  // Nazwa, ktora po staremu by jezdzila: 26 znakow razy 11 to 286, czyli
  // ponad pudelko 280 - a naprawde zajmuje mniej i miesci sie z zapasem.
  const mieszczaca = 'Uginanie supinowane hantli'
  ok('po staremu uznana za za dluga', mieszczaca.length * 11 > 280,
    String(mieszczaca.length * 11))
  page.paintName(mieszczaca)
  ok('zmierzona naprawde - miesci sie', page.w.name.attrs.align_h === 'CH',
    String(page.w.name.attrs.align_h))
  ok('i nie jezdzi', petleNazwy() === 0, petleNazwy() + ' petli')

  // Nazwa naprawde za dluga nadal ma jezdzic - inaczej konca nie da sie przeczytac.
  const zaDluga = 'Wyciskanie sztangi leżąc waskim chwytem na lawce skosnej'
  page.paintName(zaDluga)
  ok('bardzo dluga nazwa jednak jezdzi', page.w.name.attrs.align_h === 'L',
    String(page.w.name.attrs.align_h))
  ok('i ma swoja petle', petleNazwy() === 1, petleNazwy() + ' petli')

  // To jest ten blad: powrot na krotka nazwe musi te petle zatrzymac.
  page.paintName('OHP')
  ok('po powrocie na krotka nazwe petla stoi', petleNazwy() === 0,
    petleNazwy() + ' petli')
  ok('i nazwa znowu wysrodkowana', page.w.name.attrs.align_h === 'CH',
    String(page.w.name.attrs.align_h))

  // Gdyby system nie umial zmierzyc napisu, zostaje stara arytmetyka.
  hmUI.brakPomiaru = true
  page.lastName = null
  page.paintName('Przysiad')
  ok('bez pomiaru krotka nazwa dalej wysrodkowana',
    page.w.name.attrs.align_h === 'CH', String(page.w.name.attrs.align_h))
  hmUI.brakPomiaru = false
  page.lastName = null

  section('Trening zaczyna sie bez telefonu')
  // Najwazniejsza obietnica pilota: telefon moze zostac w szatni.
  // Dotad sesje zakladal telefon i to on nadawal jej numer, wiec bez
  // lacznosci trening nie zaczynal sie wcale.
  page.state.message = null
  page.state.offline = false
  page.state.outbox = []
  page.state.data = null
  page.state.sessionId = null
  page.state.localId = null
  phone.active = false
  phone.starty.length = 0
  phone.localIds = {}
  phone.seen = {}
  phone.log.length = 0

  // Plan trafil do pamieci przy ktoryms wczesniejszym polaczeniu.
  page.askUnits()
  await flush(); await flush()
  ok('jednostki pobrane, gdy telefon slychac', (page.state.units || []).length === 3,
    String((page.state.units || []).length))

  // Od tej chwili telefon milczy.
  phone.setGlucha(true)
  page.state.units = null
  page.askUnits()
  await cisza()
  ok('jednostki wzielo z pamieci', (page.state.units || []).length === 3,
    String((page.state.units || []).length))
  ok('ekran wyboru, a nie komunikat', page.state.view === VIEW.START && page.state.message === null,
    nazwa(page.state.view) + ' / ' + page.state.message)
  ok('widac, ze telefon nie odpowiada', page.state.offline === true)

  // Start jednostki bez telefonu.
  page.startUnit(0)
  ok('trening ruszyl', page.state.view === VIEW.SETS, nazwa(page.state.view))
  ok('sesja ma wlasny znacznik', typeof page.state.localId === 'string' && page.state.localId.length > 1,
    String(page.state.localId))
  ok('jednostka zbudowana z pamieci', (page.current() || {}).name !== undefined,
    JSON.stringify(page.current() && page.current().name))
  ok('zero serii na starcie', page.shownDone(page.current()) === 0,
    String(page.shownDone(page.current())))
  ok('start czeka w kolejce', (page.state.outbox || []).length === 1,
    JSON.stringify((page.state.outbox || []).map((x) => x.m)))

  // Cwiczenie, na ktorym zaczynamy: po domknieciu go ekran sam przeskakuje
  // na kolejne, wiec current() juz go nie pokaze.
  const cwOffline = page.current()
  // press() w przerwie tylko zaczyna serie, wiec przed kazdym zapisem
  // ustawiamy faze robocza. Do tego sekunda przerwy: zapis ma blokade
  // przed podwojnym nacisnieciem i dwie serie w tej samej milisekundzie
  // liczylyby sie jako jedna.
  page.state.phase = 'set'
  page.press()
  await cisza()
  jump(2000)
  page.state.phase = 'set'
  page.press()
  await cisza()
  ok('serie policzone u siebie', page.shownDone(cwOffline) === 2,
    String(page.shownDone(cwOffline)))
  ok('wszystko czeka w kolejce', (page.state.outbox || []).length === 3,
    JSON.stringify((page.state.outbox || []).map((x) => x.m)))
  ok('telefon o niczym nie wie', phone.starty.length === 0 && phone.log.length === 0,
    phone.starty.length + ' startow, ' + phone.log.length + ' serii')

  section('Synchronizacja po odzyskaniu lacznosci')
  const stojacyNa = page.state.index
  phone.setGlucha(false)
  await osusz()
  ok('kolejka pusta', (page.state.outbox || []).length === 0,
    JSON.stringify((page.state.outbox || []).map((x) => x.m)))
  ok('telefon zalozyl dokladnie jedna sesje', phone.starty.length === 1,
    JSON.stringify(phone.starty))
  ok('z naszym znacznikiem i nasza godzina startu',
    phone.starty[0] && phone.starty[0].localId && phone.starty[0].startedAt > 0,
    JSON.stringify(phone.starty[0]))
  ok('obie serie doszly', phone.log.length === 2, String(phone.log.length))
  ok('kazda ze swoja godzina wykonania', phone.log.every((w) => w.doneAt > 0),
    JSON.stringify(phone.log.map((w) => w.doneAt)))
  ok('zegarek przyjal numer od telefonu', page.state.sessionId === 101,
    String(page.state.sessionId))
  ok('znacznik juz niepotrzebny', page.state.localId === null, String(page.state.localId))
  ok('nie cofnelo nas na poczatek planu', page.state.index === stojacyNa,
    stojacyNa + ' -> ' + page.state.index)
  ok('ekran serii, bez komunikatu', page.state.view === VIEW.SETS && page.state.message === null,
    nazwa(page.state.view) + ' / ' + page.state.message)

  // Ponowione zgloszenie startu nie zaklada drugiej sesji.
  page.queue('START', { planId: 1, localId: phone.starty[0].localId, startedAt: Date.now() })
  await flush(); await flush(); await flush()
  ok('powtorzony start nie zalozyl drugiej sesji', phone.starty.length === 1,
    JSON.stringify(phone.starty))

  section('Koniec treningu tez bez telefonu')
  phone.setGlucha(true)
  phone.endedAt = null
  page.finishWorkout()
  await cisza()
  ok('zegarek wrocil do wyboru jednostki', page.state.view === VIEW.START,
    nazwa(page.state.view))
  ok('koniec czeka w kolejce', (page.state.outbox || []).some((x) => x.m === 'FINISH'),
    JSON.stringify((page.state.outbox || []).map((x) => x.m)))
  phone.setGlucha(false)
  await osusz()
  ok('telefon zamknal trening', phone.active === false)
  ok('z godzina z zegarka, nie z chwili synchronizacji', phone.endedAt > 0,
    String(phone.endedAt))
  page.state.view = VIEW.SETS
  page.applyVisibility()

  section('Zgasniecie ekranu w treningu bez telefonu')
  // Zgasniecie ekranu ubija mini-aplikacje - to dzieje sie co chwile, przy
  // kazdym opuszczeniu nadgarstka. Trening zalozony na zegarku nie ma go
  // skad odtworzyc poza wlasna pamiecia, bo telefon jeszcze o nim nie wie.
  phone.setGlucha(false)
  phone.active = false
  phone.starty.length = 0
  phone.localIds = {}
  phone.seen = {}
  phone.log.length = 0
  page.state.message = null
  page.state.outbox = []
  page.state.data = null
  page.state.sessionId = null
  page.state.localId = null
  page.askUnits()
  await flush(); await flush()

  phone.setGlucha(true)
  page.startUnit(0)
  await cisza()
  jump(2000)
  page.state.phase = 'set'
  page.press()
  await cisza()
  const znacznikPrzed = page.state.localId
  const indeksPrzed = page.state.index
  const kolejkaPrzed = (page.state.outbox || []).map((x) => x.cid)
  const seriiPrzed = page.shownDone(page.current())
  ok('trening stoi przed zgasnieciem', page.state.view === VIEW.SETS,
    nazwa(page.state.view))

  // Wspolczynniki spalania przychodza wylacznie z telefonu, a ten milczy.
  // Zapisane raz, musza przezyc zgasniecie ekranu - inaczej po pierwszym
  // opuszczeniu nadgarstka licznik kalorii staje na reszte treningu.
  page.state.burn = { k0: -6.1, k1: 0.116 }
  page.state.burnKcal = 42
  page.remember()

  // Stan zapisuje sie z opoznieniem - przed zgasnieciem musi zdazyc.
  await zapis()
  // Zgasniecie ekranu: aplikacja startuje od zera, pamiec trwala zostaje.
  const drugie = loadPage(phone)
  const page2 = drugie.page
  page2.build()
  await flush(); await flush()
  await cisza()
  ok('po restarcie wracamy do treningu, a nie do komunikatu',
    page2.state.view === VIEW.SETS && page2.state.message === null,
    nazwa(page2.state.view) + ' / ' + page2.state.message)
  ok('to ta sama sesja', page2.state.localId === znacznikPrzed,
    znacznikPrzed + ' -> ' + page2.state.localId)
  ok('stoimy na tym samym cwiczeniu', page2.state.index === indeksPrzed,
    indeksPrzed + ' -> ' + page2.state.index)
  ok('plan jednostki odtworzony', ((page2.state.data || {}).exercises || []).length > 0,
    String(((page2.state.data || {}).exercises || []).length))
  ok('zapisana seria nie przepadla', page2.shownDone(page2.current()) === seriiPrzed,
    seriiPrzed + ' -> ' + page2.shownDone(page2.current()))
  // Dokladnie ta sama kolejka, nie "co najmniej". Luzne sprawdzenie
  // przepuszczalo podwajanie kolejki przy kazdym restarcie.
  ok('kolejka przezyla restart co do polecenia',
    JSON.stringify((page2.state.outbox || []).map((x) => x.cid)) === JSON.stringify(kolejkaPrzed),
    JSON.stringify((page2.state.outbox || []).map((x) => x.m)))
  ok('spalone kalorie przezyly restart', page2.state.burnKcal === 42,
    String(page2.state.burnKcal))
  ok('i wspolczynniki, z ktorych rosna',
    !!(page2.state.burn && page2.state.burn.k1), JSON.stringify(page2.state.burn))
  const kcalPrzed = page2.state.burnKcal
  page2.noteHeart(140)
  jump(60000)
  page2.noteHeart(140)
  ok('wiec licznik idzie dalej, bez telefonu', page2.state.burnKcal > kcalPrzed,
    kcalPrzed.toFixed(1) + ' -> ' + page2.state.burnKcal.toFixed(1))

  section('Pierwsze otwarcie bez telefonu')
  // Z zapamietanym planem da sie zaczac trening nawet wtedy, gdy telefon
  // milczy od samego poczatku - inaczej caly tryb offline jest nieosiagalny.
  const trzecie = loadPage(phone)
  const page3 = trzecie.page
  page3.state.message = null
  page3.forget()
  page3.build()
  await flush(); await flush()
  trzecie.handlers.zegary.filter((z) => z.zywy && z.ms >= 5000)
    .forEach((z) => { z.zywy = false; z.fn() })
  await flush(); await flush()
  ok('wyborem jednostki, nie komunikatem',
    page3.state.view === VIEW.START && page3.state.message === null,
    nazwa(page3.state.view) + ' / ' + page3.state.message)
  ok('jednostki z pamieci', (page3.state.units || []).length === 3,
    String((page3.state.units || []).length))
  phone.setGlucha(false)

  section('Spozniona odpowiedz nie wskrzesza skonczonego treningu')
  // Po zakonczeniu treningu ekran na chwile wracal do cwiczen i dopiero
  // potem na wybor jednostki. Odpowiedz telefonu wyslana PRZED zakonczeniem
  // wracala juz po nim, niosla "trening trwa" i przestawiala ekran z powrotem.
  phone.setGlucha(false)
  phone.active = true
  page.state.message = null
  page.state.outbox = []
  await osusz()
  page.state.view = VIEW.SETS
  page.applyVisibility()

  // Pytanie o stan rusza, ale odpowiedz zatrzymujemy w drodze.
  phone.wstrzymajOdpowiedzi(true)
  page.send('STATE', {}, true)
  await flush(); await flush()

  // W tym czasie konczymy trening na zegarku.
  page.finishWorkout()
  await flush(); await flush()
  ok('po zakonczeniu jestesmy na wyborze jednostki',
    page.state.view === VIEW.START, nazwa(page.state.view))

  // Dopiero teraz wraca tamta stara odpowiedz.
  phone.puscJedna()
  await flush(); await flush(); await flush()
  ok('spozniona odpowiedz nie przerzuca na cwiczenia',
    page.state.view === VIEW.START, nazwa(page.state.view))
  ok('i nie wskrzesza danych treningu', !page.state.data || !page.state.data.active,
    JSON.stringify(page.state.data && page.state.data.active))

  // Lista jednostek ma sie odswiezac, gdy stoimy na ekranie wyboru:
  // skasowany na telefonie trening przestawia kolejnosc, a zegarek
  // pokazywal to, co zapamietal przy ostatnim polaczeniu.
  phone.wstrzymajOdpowiedzi(false)
  phone.puscOdpowiedzi()
  await flush(); await flush()
  page.state.view = VIEW.START
  page.state.message = null
  page.applyVisibility()
  // Lancuch zegara dawno wygasl w tym scenariuszu - uruchamiamy go na nowo,
  // zeby bylo co tykac.
  page.startClock()
  page.tickCount = 0
  handlers.zadania = 0
  // Co dwie minuty, nie co pol: odpowiedz to plany wszystkich jednostek.
  for (let i = 0; i < 60; i++) {
    const t = handlers.zegary.filter((z) => z.zywy && z.ms === 1000).pop()
    if (!t) break
    t.zywy = false
    t.fn()
    await flush()
  }
  ok('po minucie jeszcze nie pyta', handlers.zadania === 0, handlers.zadania + ' zapytan')
  for (let i = 0; i < 61; i++) {
    const t = handlers.zegary.filter((z) => z.zywy && z.ms === 1000).pop()
    if (!t) break
    t.zywy = false
    t.fn()
    await flush()
  }
  ok('na ekranie wyboru zegarek sam dopytuje o liste', handlers.zadania > 0,
    handlers.zadania + ' zapytan')
  await osusz()

  // Te same trzy pomocniki, ale dla dowolnej strony - nowa strona ma wlasne
  // zegary i budziki, a sterowanie zegarami pierwszej strony tylko wygladalo
  // jak uplyw czasu.
  const ciszaNa = async (h, strona) => {
    for (let i = 0; i < 4; i++) {
      if (strona) await puscWysylke(strona, h)
      h.zegary.filter((z) => z.zywy && z.ms >= 5000)
        .forEach((z) => { z.zywy = false; z.fn() })
      await flush(); await flush()
    }
  }
  const zapisNa = async (h) => {
    for (let i = 0; i < 4; i++) {
      h.zegary.filter((z) => z.zywy && z.ms === 350)
        .forEach((z) => { z.zywy = false; z.fn() })
      await flush(); await flush()
    }
  }
  const osuszNa = async (h, strona) => {
    for (let i = 0; i < 12; i++) {
      await puscWysylke(strona, h)
      h.zegary.filter((z) => z.zywy && z.ms >= 5000)
        .forEach((z) => { z.zywy = false; z.fn() })
      await flush(); await flush()
      strona.drain()
      await flush(); await flush()
      if (!strona.czeka()) break
    }
  }

  section('Trening bez telefonu liczy wszystko u siebie')
  // Zgloszenie z 7.11: "kalorie zepsute - nie liczy w ogole tak samo jak
  // i serii". Oba liczniki stały, bo oba czekały na telefon: serie
  // niepotwierdzone nie przeżywały zgaśnięcia ekranu, a współczynniki
  // spalania ginęły razem z zapisem poprzedniej sesji.
  phone.setGlucha(false)
  phone.active = false
  phone.starty.length = 0
  phone.localIds = {}
  phone.seen = {}
  phone.log.length = 0
  phone.endedAt = null
  LocalStorage.dane['gymbro-outbox'] = '[]'
  const czwarte = loadPage(phone)
  const p4 = czwarte.page
  p4.state.message = null
  p4.forget()
  p4.build()
  await flush(); await flush()
  ok('wspolczynniki spalania przychodza z jednostkami',
    !!(p4.state.burn && p4.state.burn.k1), JSON.stringify(p4.state.burn))
  ok('i progi tetna razem z nimi', !!(p4.state.zones && p4.state.zones.max))

  // Koniec treningu czysci zapis sesji - wspolczynniki musza to przezyc,
  // bo nastepny trening moze zaczac sie juz bez telefonu.
  p4.finishWorkout()
  await ciszaNa(czwarte.handlers)
  phone.setGlucha(true)
  p4.state.outbox = []
  p4.state.burn = null
  p4.state.zones = null
  p4.state.units = null
  p4.askUnits()
  await ciszaNa(czwarte.handlers)
  ok('po treningu wspolczynniki wracaja z pamieci',
    !!(p4.state.burn && p4.state.burn.k1), JSON.stringify(p4.state.burn))

  p4.startUnit(0)
  await ciszaNa(czwarte.handlers)
  const cw1 = (p4.state.data || {}).exercises[0]
  const kcal0 = p4.state.burnKcal
  p4.noteHeart(140)
  jump(60000)
  p4.noteHeart(140)
  ok('kalorie rosna od pierwszej minuty, bez telefonu', p4.state.burnKcal > kcal0,
    kcal0 + ' -> ' + p4.state.burnKcal)
  ok('i pokazuja liczbe, nie kreske', /^[0-9]+$/.test(p4.kcalText()), p4.kcalText())

  p4.state.phase = 'set'
  p4.press()
  await ciszaNa(czwarte.handlers)
  jump(2000)
  p4.state.phase = 'set'
  p4.press()
  await ciszaNa(czwarte.handlers)
  ok('dwie serie policzone u siebie', p4.shownDone(cw1) === 2, String(p4.shownDone(cw1)))
  const sumy = p4.sumy()
  ok('podsumowanie zna serie bez telefonu', sumy.sets === 2, JSON.stringify(sumy))
  ok('i powtorzenia z tonazem', sumy.reps > 0 && sumy.tonnage > 0, JSON.stringify(sumy))
  ok('tonaz po cwiczeniach tez cos pokazuje', p4.tonRows().filter((r) => r.sets > 0).length === 1,
    JSON.stringify(p4.tonRows()))
  ok('widac, ile czeka na wyslanie', /Czeka|Wysyłam/.test(p4.syncText()), p4.syncText())
  {
    // Na podsumowaniu stanu wysylki nie ma - "Wysyłam" stalo tam na koncu
    // prawie kazdego treningu. Zaleglosc widac na ekranie czasu i na wyborze.
    const widok = p4.state.view
    p4.showView(VIEW.DONE)
    ok('podsumowanie nie mowi o wysylce', !/Czeka|Wysyłam|Wysył/.test(p4.w.doneHint.attrs.text || ''),
      p4.w.doneHint.attrs.text)
    p4.showView(widok)
  }

  // Zgasniecie ekranu w srodku treningu bez lacznosci.
  await zapisNa(czwarte.handlers)
  const piate = loadPage(phone)
  const p5 = piate.page
  p5.build()
  await flush(); await flush()
  await ciszaNa(czwarte.handlers)
  const cw1po = ((p5.state.data || {}).exercises || [])[0] || {}
  ok('licznik serii przezyl zgasniecie ekranu', p5.shownDone(cw1po) === 2,
    String(p5.shownDone(cw1po)))
  ok('i sumy do podsumowania', p5.sumy().sets === 2, JSON.stringify(p5.sumy()))

  section('Zalegla kolejka nie wyrzuca treningu')
  // Tak wlasnie przepadl caly trening: telefon byl nieosiagalny, a nad ranem
  // zegarek wyrzucil z kolejki wszystko starsze niz osiem godzin. Baza na
  // telefonie jest jedyna kopia historii - zaleglosc musi dojechac.
  phone.setGlucha(false)
  phone.active = false
  phone.starty.length = 0
  phone.localIds = {}
  phone.seen = {}
  phone.log.length = 0
  phone.endedAt = null
  const dawno = Date.now() - 9 * 3600000
  LocalStorage.dane['gymbro-outbox'] = JSON.stringify([
    {
      m: 'START', cid: 'z1', at: dawno,
      p: { planId: 1, localId: 'w-stary', startedAt: dawno, sid: 'w-stary', cid: 'z1' }
    },
    {
      m: 'SET', cid: 'z2', at: dawno + 60000,
      p: { exerciseId: 1, weight: 80, reps: 8, doneAt: dawno + 60000, sid: 'w-stary', cid: 'z2' }
    }
  ])
  const szoste = loadPage(phone)
  const p6 = szoste.page
  p6.state.outbox = []
  p6.restoreOutbox()
  ok('zaleglosc zostaje w kolejce', p6.czeka() >= 2, String(p6.czeka()))
  const koniec = (p6.state.outbox || []).filter((x) => x.m === 'FINISH')[0]
  ok('porzuconemu treningowi dopisano koniec', !!koniec,
    JSON.stringify((p6.state.outbox || []).map((x) => x.m)))
  ok('na godzinie ostatniego polecenia', koniec && koniec.p.endedAt === dawno + 60000,
    JSON.stringify(koniec && koniec.p))

  jump(2000)
  const buzzPrzed = buzzes.length
  for (let i = 0; i < 12; i++) {
    szoste.handlers.zegary.filter((z) => z.zywy && z.ms >= 5000)
      .forEach((z) => { z.zywy = false; z.fn() })
    await flush(); await flush()
    p6.drain()
    await flush(); await flush()
    if (!p6.czeka()) break
  }
  ok('kolejka dojechala', p6.czeka() === 0, String(p6.czeka()))
  ok('telefon dostal wczorajszy trening', phone.starty.length === 1,
    JSON.stringify(phone.starty))
  ok('razem z jego seria', phone.log.length === 1, String(phone.log.length))
  ok('i z godzina zakonczenia', phone.endedAt === dawno + 60000, String(phone.endedAt))
  // Wysylka do telefonu nigdy nie wibruje - nawet po dojechaniu zaleglosci.
  ok('dojechanie zaleglosci nie wibruje', buzzes.length === buzzPrzed,
    buzzPrzed + ' -> ' + buzzes.length)

  // ---- Bledy zgloszone po treningu 09.11 ---------------------------------
  //
  // Lagujace przyciski, ubita aplikacja przy koncu treningu, a po powrocie
  // nowy trening i za chwile stary. Dziennik z dwiema seriami zamiast trzech,
  // zapas podany do drugiej, ktorego nie bylo, poprawka serii wracajaca do
  // starych liczb. Kazdy scenariusz nizej zaczyna od czystej pamieci zegarka.
  const swieza = async () => {
    Object.keys(LocalStorage.dane).forEach((k) => delete LocalStorage.dane[k])
    phone.setGlucha(false)
    phone.mostPadl = false
    phone.setGubiOdpowiedz(false)
    phone.wstrzymajOdpowiedzi(false)
    phone.puscOdpowiedzi()
    phone.reset()
    phone.active = false
    phone.seen = {}
    phone.localIds = {}
    phone.starty.length = 0
    phone.lokalny = ''
    phone.serieZnacznikow = {}
    phone.setDuzoCwiczen(false)
    phone.setDlugaNazwa(false)
    phone.bezPotwierdzen = false
    phone.bezGodzin = false
    // Wstrzymanie zostawione przez poprzedni scenariusz przechodzilo na nowy
    // trening - telefon odsylal "paused" i zamiast serii padalo pytanie.
    phone.paused = false
    phone.stany = 0
    phone.lastDone = { 1: 3000, 2: 1000, 3: 2000 }
    phone.kolejnosc = null
    phone.planId = null
    const r = loadPage(phone)
    r.page.build()
    await flush(); await flush(); await flush()
    return r
  }
  const cichoW = async (h, strona) => {
    for (let i = 0; i < 4; i++) {
      if (strona) await puscWysylke(strona, h)
      h.zegary.filter((z) => z.zywy && z.ms >= 5000).forEach((z) => { z.zywy = false; z.fn() })
      await flush(); await flush()
    }
  }
  const suszW = async (q, h) => {
    for (let i = 0; i < 15; i++) {
      await puscWysylke(q, h)
      h.zegary.filter((z) => z.zywy && z.ms >= 5000).forEach((z) => { z.zywy = false; z.fn() })
      await flush(); await flush()
      q.drain()
      await flush(); await flush()
      if (!(q.state.outbox || []).length) break
    }
  }
  const zapisW = async (h) => {
    for (let i = 0; i < 4; i++) {
      jump(1500)
      h.zegary.filter((z) => z.zywy && z.ms === 350).forEach((z) => { z.zywy = false; z.fn() })
      await flush(); await flush()
    }
  }
  const seriaW = async (q) => {
    jump(2000)
    if (q.state.phase === 'rest') q.press()
    jump(2000)
    q.press()
    await flush(); await flush()
  }
  const kolejka = (q) => JSON.stringify((q.state.outbox || []).map((x) => x.m))
  // Strona po scenariuszu ginie jak na zegarku. Zywa wysylala swoja kolejke
  // juz w nastepnym scenariuszu - wstrzymanie stamtad wstrzymywalo nowy trening.
  const zgas = (q, h) => {
    h.zegary.forEach((z) => { z.zywy = false })
    q.drain = () => {}
    q.scheduleDrain = () => {}
  }
  const wpisyEx = (q, id) => {
    const lista = ((q.state.data && q.state.data.exercises) || []).filter((e) => e.id === id)[0]
    const stareWpisy = (lista && lista.entries) || []
    // Stara strona nie ma nakladki - tam dziennik to wpisy z odpowiedzi telefonu.
    if (typeof q.nakladka !== 'function') return stareWpisy
    const e = q.nakladka().ex[id]
    return (e && e.entries) || []
  }

  section('Restart bez telefonu nie podwaja kolejki')
  // Kolejka lezala w dwoch miejscach pamieci, a po restarcie obie kopie sie
  // sumowaly. Bez lacznosci kazde zgasniecie ekranu podwajalo ja: po kilku
  // opuszczeniach nadgarstka tysiac polecen, zapis pliku na kazdym kroku,
  // lagi coraz wieksze - i ubita aplikacja przy zakonczeniu.
  let r1 = await swieza()
  let q = r1.page
  let h = r1.handlers
  q.startUnit(0)
  await flush(); await flush(); await flush()
  ok('trening ma numer od telefonu', q.state.sessionId === 101, String(q.state.sessionId))
  phone.setGlucha(true)
  await seriaW(q)
  await seriaW(q)
  await cichoW(h)
  await zapisW(h)
  const kolejkaPrzedRestartami = (q.state.outbox || []).map((x) => x.cid)
  ok('serie czekaja w kolejce', kolejkaPrzedRestartami.length === 2, kolejka(q))
  for (let i = 0; i < 3; i++) {
    q.onDestroy()
    const r = loadPage(phone)
    r.page.build()
    await flush(); await flush()
    await cichoW(r.handlers)
    q = r.page
    h = r.handlers
  }
  ok('po trzech restartach dokladnie ta sama kolejka',
    JSON.stringify((q.state.outbox || []).map((x) => x.cid)) === JSON.stringify(kolejkaPrzedRestartami),
    kolejkaPrzedRestartami.length + ' -> ' + (q.state.outbox || []).length)
  ok('w pamieci zegarka tez',
    JSON.parse(LocalStorage.dane['gymbro-outbox'] || '[]').length === kolejkaPrzedRestartami.length,
    String(JSON.parse(LocalStorage.dane['gymbro-outbox'] || '[]').length))

  // To samo dla treningu zalozonego na zegarku - tam kolejka lezala tez
  // w zapisie sesji i stamtad sie dublowala.
  {
    const rL = await swieza()
    let qL = rL.page
    let hL = rL.handlers
    phone.setGlucha(true)
    qL.startUnit(0)
    await seriaW(qL)
    await seriaW(qL)
    await cichoW(hL)
    await zapisW(hL)
    const przedL = (qL.state.outbox || []).map((x) => x.cid)
    for (let i = 0; i < 3; i++) {
      qL.onDestroy()
      const r = loadPage(phone)
      r.page.build()
      await flush(); await flush()
      await cichoW(r.handlers)
      await zapisW(r.handlers)
      qL = r.page
      hL = r.handlers
    }
    ok('trening z zegarka: po trzech restartach ta sama kolejka',
      JSON.stringify((qL.state.outbox || []).map((x) => x.cid)) === JSON.stringify(przedL),
      przedL.length + ' -> ' + (qL.state.outbox || []).length)
    ok('trening z zegarka: w pamieci tez',
      JSON.parse(LocalStorage.dane['gymbro-outbox'] || '[]').length === przedL.length,
      przedL.length + ' -> ' + JSON.parse(LocalStorage.dane['gymbro-outbox'] || '[]').length)
  }
  phone.setGlucha(false)
  // Wracamy do treningu z numerem od telefonu z poczatku scenariusza.
  Object.keys(LocalStorage.dane).forEach((k) => delete LocalStorage.dane[k])
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  q.startUnit(0)
  await flush(); await flush(); await flush()
  phone.setGlucha(true)
  await seriaW(q)
  await seriaW(q)
  await cichoW(h)
  await zapisW(h)
  q.onDestroy()
  {
    const r = loadPage(phone)
    r.page.build()
    await flush(); await flush()
    await cichoW(r.handlers)
    q = r.page
    h = r.handlers
  }

  section('Trening z numerem od telefonu wraca bez telefonu')
  // Odtwarzal sie tylko trening zalozony na zegarku. Ten, ktory dostal juz
  // numer od telefonu, po restarcie bez lacznosci konczyl na wyborze
  // jednostki - a start z tego ekranu zakladal drugi trening obok.
  ok('po restarcie bez telefonu trening, nie wybor jednostki',
    q.state.view === VIEW.SETS && !q.state.message,
    nazwa(q.state.view) + ' / ' + q.state.message)
  ok('ten sam trening', q.state.sessionId === 101, String(q.state.sessionId))
  ok('zrobione serie widac', q.state.data && q.shownDone(q.state.data.exercises[0]) === 2,
    q.state.data ? String(q.shownDone(q.state.data.exercises[0])) : 'brak planu')
  phone.setGlucha(false)
  await suszW(q, h)
  ok('obie serie doszly do telefonu, bez dubli', (phone.wpisy[1] || []).length === 2,
    String((phone.wpisy[1] || []).length))

  section('Awaria mostu nie kasuje serii')
  // Zepp dziala, a GymBro na telefonie akurat nie slucha. Usluga towarzyszaca
  // odpowiadala bledem, a zegarek wyrzucal za to polecenie z kolejki -
  // seria po serii, choc na ekranie wszystkie byly "zrobione".
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  q.startUnit(0)
  await flush(); await flush(); await flush()
  phone.mostPadl = true
  await seriaW(q)
  await cichoW(h)
  ok('seria zostaje w kolejce', (q.state.outbox || []).some((x) => x.m === 'SET'), kolejka(q))
  phone.mostPadl = false
  await suszW(q, h)
  ok('gdy GymBro wroci, seria dojezdza', (phone.wpisy[1] || []).length === 1,
    String((phone.wpisy[1] || []).length))

  section('Odmowa jednego polecenia nie kasuje reszty')
  // "Brak trwajacego treningu" dla jednego polecenia czyscil cala kolejke.
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  q.startUnit(0)
  await flush(); await flush(); await flush()
  phone.setGlucha(true)
  q.state.outbox = [{
    m: 'RIR', cid: 'obcy-1', at: Date.now(),
    p: { exerciseId: 1, rir: 1, sid: 'w-obcy', cid: 'obcy-1' }
  }].concat(q.state.outbox || [])
  await seriaW(q)
  await cichoW(h)
  phone.setGlucha(false)
  await suszW(q, h)
  ok('seria za odrzuconym poleceniem dojechala', (phone.wpisy[1] || []).length === 1,
    String((phone.wpisy[1] || []).length))

  section('Poprawka serii bez telefonu')
  // Zgloszone: "nie da sie edytowac serii, wraca do poprzedniego stanu".
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  q.startUnit(0)
  await flush(); await flush(); await flush()
  phone.setGlucha(true)
  await seriaW(q)
  q.state.index = 0
  q.showView(VIEW.LOG)
  ok('seria w dzienniku od razu, bez telefonu', q.logRows().length === 1, String(q.logRows().length))
  q.openFix(0)
  q.fixStep('r', 1)
  q.fixStep('r', 1)
  q.saveFix()
  ok('dziennik pokazuje poprawke od razu', (q.logRows()[0] || {}).reps === 10,
    JSON.stringify(q.logRows()[0]))
  ok('wiersz dziennika tez', komorki(q, q.w.logRows[0])[2] === '10', komorki(q, q.w.logRows[0]).join(' | '))
  await cichoW(h)
  phone.setGlucha(false)
  await suszW(q, h)
  ok('telefon dostal poprawione powtorzenia', ((phone.wpisy[1] || [])[0] || {}).reps === 10,
    JSON.stringify(phone.wpisy[1]))
  ok('dziennik nie wrocil do starych liczb', (q.logRows()[0] || {}).reps === 10,
    JSON.stringify(q.logRows()[0]))

  section('Poprawka serii, ktora juz doszla')
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  q.startUnit(0)
  await flush(); await flush(); await flush()
  await seriaW(q)
  await suszW(q, h)
  q.state.index = 0
  q.showView(VIEW.LOG)
  q.openFix(0)
  q.fixStep('r', -1)
  q.saveFix()
  ok('nowe powtorzenia na ekranie, zanim odpowie telefon', (q.logRows()[0] || {}).reps === 7,
    JSON.stringify(q.logRows()[0]))
  await suszW(q, h)
  ok('i na telefonie', ((phone.wpisy[1] || [])[0] || {}).reps === 7, JSON.stringify(phone.wpisy[1]))

  section('Poprawka ostatniej serii nie przestawia ekranu serii')
  // Zgloszone 16.11: po poprawce ostatniej serii ekran glowny bral jej
  // ciezar i powtorzenia. Telefon podstawia na nastepna serie to, co stoi
  // w ostatniej zapisanej - poprawiona seria wracala wiec jako nowy cel.
  phone.setJakOstatnia(true)
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  q.startUnit(0)
  await flush(); await flush(); await flush()
  await seriaW(q)
  await suszW(q, h)
  const celW = q.state.weight
  const celR = q.state.reps
  q.showView(VIEW.LOG)
  q.openFix(0)
  q.fixStep('r', -1)
  q.fixStep('r', -1)
  q.fixStep('w', -1)
  q.saveFix()
  await suszW(q, h)
  const poprawiona = (phone.wpisy[1] || [])[0] || {}
  ok('telefon ma poprawiona serie', poprawiona.reps === celR - 2 && poprawiona.weight < celW,
    JSON.stringify(poprawiona))
  // Propozycja na nastepna serie bierze sie z ostatniej serii - liczy ja
  // zegarek (ustawPropozycje), tak jak telefon. Po poprawce to juz poprawione
  // liczby, wiec bez trzymania ekranu wrocilyby jako nowy cel.
  const wpisyPo = q.nakladka().ex[q.current().id].entries
  ok('propozycja z ostatniej serii to juz poprawione liczby',
    (wpisyPo[wpisyPo.length - 1] || {}).reps === celR - 2,
    JSON.stringify(wpisyPo[wpisyPo.length - 1]))
  ok('powtorzenia na ekranie serii bez zmian', q.state.reps === celR,
    q.state.reps + ' zamiast ' + celR)
  ok('ciezar na ekranie serii bez zmian', q.state.weight === celW,
    q.state.weight + ' zamiast ' + celW)

  // Restart strony tez nie moze oddac ekranu telefonowi.
  await zapisW(h)
  q.onDestroy()
  {
    const r = loadPage(phone)
    r.page.build()
    await flush(); await flush(); await flush()
    q = r.page
    h = r.handlers
  }
  ok('po restarcie te same powtorzenia', q.state.reps === celR, q.state.reps + ' zamiast ' + celR)
  ok('po restarcie ten sam ciezar', q.state.weight === celW, q.state.weight + ' zamiast ' + celW)

  // Nastepna seria idzie z tym, co stalo na ekranie, i dopiero ona zwalnia
  // ekran: po zwyklym zapisie telefon znowu jest zrodlem.
  q.showView(VIEW.SETS)
  await seriaW(q)
  await suszW(q, h)
  const kolejna = (phone.wpisy[1] || [])[1] || {}
  ok('kolejna seria zapisana z ekranu, nie z poprawki',
    kolejna.reps === celR && kolejna.weight === celW, JSON.stringify(kolejna))
  ok('po zapisie ekran znowu slucha telefonu', q.state.editedFor === null,
    String(q.state.editedFor))

  // Skasowanie ostatniej serii: telefon cofa propozycje do serii sprzed niej.
  q.state.index = 0
  q.state.weight = celW
  q.state.reps = celR
  q.showView(VIEW.LOG)
  q.openFix(1)
  q.fixDelete()
  q.usunSerie()
  await suszW(q, h)
  ok('seria skasowana na telefonie', (phone.wpisy[1] || []).length === 1,
    String((phone.wpisy[1] || []).length))
  ok('kasowanie tez nie przestawia ekranu serii',
    q.state.reps === celR && q.state.weight === celW, q.state.weight + ' x ' + q.state.reps)
  phone.setJakOstatnia(false)

  section('Tytul poprawki liczy serie z planu')
  // Zgloszone 23.12: po usunieciu jednej z trzech serii poprawka pokazywala
  // "SERIA 2 Z 2" i wygladalo to jak skrocone cwiczenie.
  for (const gluchy of [false, true]) {
    for (const ktora of [0, 1, 2]) {
      const opis = 'usunieta ' + (ktora + 1) + (gluchy ? ', bez telefonu' : ', z telefonem')
      r1 = await swieza()
      q = r1.page
      h = r1.handlers
      q.startUnit(0)
      await flush(); await flush(); await flush()
      phone.setGlucha(gluchy)
      q.state.data.exercises[0].sets = 3
      q.zmienione()
      await seriaW(q); await seriaW(q); await seriaW(q)
      if (!gluchy) await suszW(q, h)
      q.state.index = 0
      q.showView(VIEW.LOG)
      q.openFix(ktora)
      q.fixDelete()
      q.usunSerie()
      if (!gluchy) await suszW(q, h)
      q.state.index = 0
      q.openFix(1)
      ok(opis + ': tytul z planu', q.w.fixTitle.attrs.text === 'SERIA 2 Z 3', q.w.fixTitle.attrs.text)
      const cw = q.state.data.exercises[0]
      ok(opis + ': jedna do zrobienia', cw.sets === 3 && q.shownDone(cw) === 2,
        q.shownDone(cw) + ' z ' + cw.sets)
      q.state.phase = 'set'
      q.showView(VIEW.SETS)
      ok(opis + ': ekran serii 3 / 3', q.w.count.attrs.text === '3 / 3', q.w.count.attrs.text)
      phone.setGlucha(false)
      zgas(q, h)
    }
  }
  // Seria ponad plan: "SERIA 4 Z 3" byloby bez sensu.
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  q.startUnit(0)
  await flush(); await flush(); await flush()
  q.state.data.exercises[0].sets = 3
  q.zmienione()
  for (let i = 0; i < 4; i++) {
    q.state.index = 0
    await seriaW(q)
  }
  q.state.index = 0
  q.showView(VIEW.LOG)
  q.openFix(3)
  ok('czwarta seria przy trzech w planie', q.w.fixTitle.attrs.text === 'SERIA 4 Z 4',
    q.w.fixTitle.attrs.text)
  zgas(q, h)

  section('Serie i zapas bez telefonu, wszystkie w dzienniku')
  // Zgloszone: trzy serie zrobione, w dzienniku dwie, zapasu do drugiej
  // nie ma, a przy innych cwiczeniach dziennik pusty, choc licznik mowi
  // "zrobione". Dziennik czekal na telefon, licznik nie.
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  q.startUnit(0)
  await flush(); await flush(); await flush()
  phone.setGlucha(true)
  await seriaW(q)
  await seriaW(q)
  q.setRir(2)
  await seriaW(q)
  const pierwsze = wpisyEx(q, 1)
  ok('dwie serie pierwszego cwiczenia w dzienniku', pierwsze.length === 2, JSON.stringify(pierwsze))
  ok('zapas przy drugiej', pierwsze[1] && pierwsze[1].rir === 2, JSON.stringify(pierwsze[1]))
  ok('seria drugiego cwiczenia tez', wpisyEx(q, 2).length === 1, JSON.stringify(wpisyEx(q, 2)))
  const sumyW = typeof q.sumy === 'function' ? q.sumy() : ((q.state.data && q.state.data.totals) || {})
  ok('podsumowanie liczy wszystkie trzy', (sumyW.sets || 0) === 3, JSON.stringify(sumyW))
  await cichoW(h)
  phone.setGlucha(false)
  await suszW(q, h)
  ok('telefon ma trzy serie', (phone.wpisy[1] || []).length + (phone.wpisy[2] || []).length === 3,
    JSON.stringify(phone.wpisy))
  ok('zapas trafil w druga serie, nie w ostatnia',
    ((phone.wpisy[1] || [])[1] || {}).rir === 2 && ((phone.wpisy[2] || [])[0] || {}).rir === undefined,
    JSON.stringify(phone.wpisy))

  section('Koniec treningu od razu w pamieci')
  // Aplikacja ginela przy zakonczeniu. Odlozony zapis kolejki nie zdazal,
  // zapis sesji byl juz skasowany - telefon nie dostawal zakonczenia.
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  q.startUnit(0)
  await flush(); await flush(); await flush()
  phone.setGlucha(true)
  await seriaW(q)
  q.finishWorkout()
  const wPamieci = JSON.parse(LocalStorage.dane['gymbro-outbox'] || '[]')
  ok('zakonczenie w pamieci zaraz po nacisnieciu', wPamieci.some((x) => x.m === 'FINISH'),
    JSON.stringify(wPamieci.map((x) => x.m)))
  ok('razem z niewyslana seria', wPamieci.some((x) => x.m === 'SET'),
    JSON.stringify(wPamieci.map((x) => x.m)))

  section('Cudzy trening na telefonie nie przejmuje treningu z zegarka')
  // "Nowy trening, a za chwile ten stary": zegarek przyjmowal za swoj
  // kazdy trening, ktory akurat trwal na telefonie.
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  phone.setGlucha(true)
  q.startUnit(0)
  await seriaW(q)
  const mojZnacznik = q.state.localId
  phone.setGlucha(false)
  phone.active = true
  phone.lokalny = 'w-inny'
  q.send('STATE', {}, false)
  await flush(); await flush()
  ok('zegarek zostal przy swoim treningu', !!mojZnacznik && q.state.sessionId === mojZnacznik,
    mojZnacznik + ' -> ' + q.state.sessionId)
  ok('seria nie zniknela', q.state.data && q.shownDone(q.state.data.exercises[0]) === 1,
    q.state.data ? String(q.shownDone(q.state.data.exercises[0])) : 'brak')

  section('Inna kolejnosc cwiczen w odpowiedzi telefonu')
  // Zegarek trzymal sie miejsca na liscie, nie cwiczenia. Gdy lista
  // przychodzila w innej kolejnosci, ekran pokazywal inne cwiczenie,
  // a kolejne serie szly pod cudza nazwa.
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  q.startUnit(0)
  await flush(); await flush(); await flush()
  q.state.index = 0
  const odwrotnie = phone.state()
  odwrotnie.exercises = odwrotnie.exercises.slice().reverse()
  q.apply(odwrotnie, false)
  ok('stoimy na tym samym cwiczeniu', (q.current() || {}).id === 1, JSON.stringify((q.current() || {}).id))

  section('Odpowiedz bez drabinki nie gubi drabinki')
  const lekka = phone.state()
  lekka.exercises.forEach((e) => { delete e.ladder; delete e.atMin; delete e.atMax; delete e.step })
  q.apply(lekka, false)
  ok('drabinka zostala z poprzedniego stanu', Array.isArray((q.current() || {}).ladder),
    JSON.stringify((q.current() || {}).ladder))

  section('Zaleglosc leci paczkami')
  // Po treningu bez lacznosci kazde polecenie to byla osobna runda przez
  // Bluetooth z pelnym stanem w odpowiedzi - przez minute zegarek mielil
  // odpowiedzi, zamiast reagowac na palec.
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  q.startUnit(0)
  await flush(); await flush(); await flush()
  phone.setGlucha(true)
  for (let i = 0; i < 6; i++) {
    await seriaW(q)
    if (q.askingRir()) q.setRir(1)
  }
  await cichoW(h)
  const doWyslania = (q.state.outbox || []).length
  phone.setGlucha(false)
  h.zadania = 0
  await suszW(q, h)
  ok('cala zaleglosc doszla', (q.state.outbox || []).length === 0, kolejka(q))
  ok('w najwyzej dwoch rundach', h.zadania <= 2, doWyslania + ' polecen, ' + h.zadania + ' rund')
  const wszystkieSerie = Object.keys(phone.wpisy).reduce((n, k) => n + phone.wpisy[k].length, 0)
  ok('szesc serii na telefonie', wszystkieSerie === 6, String(wszystkieSerie))

  section('Telefon bez paczek dostaje po jednym')
  phone.starePaczki = true
  phone.setGlucha(true)
  await seriaW(q)
  await seriaW(q)
  await cichoW(h)
  phone.setGlucha(false)
  await suszW(q, h)
  phone.starePaczki = false
  ok('kolejka doszla i tak', (q.state.outbox || []).length === 0, kolejka(q))

  section('Ekran serii nie pisze na prozno')
  // Tetno przychodzi co sekunde przez caly trening. Kolor i polozenie
  // serca, kolor zegara - kazdy odczyt pisal je od nowa, choc sie nie
  // zmienialy. Tyle pracy co sekunde na watku, ktorego potrzebuje palec.
  q.state.view = VIEW.SETS
  q.state.message = null
  q.applyVisibility()
  q.onHeart()
  q.paintClock()
  const wszystkieZapisy = () => Object.keys(q.w).reduce((n, k) => {
    const x = q.w[k]
    if (x && typeof x.writes === 'number') return n + x.writes
    if (Array.isArray(x)) return n + x.reduce((m, y) => m + ((y && y.writes) || 0), 0)
    return n
  }, 0)
  let przedTetnem = wszystkieZapisy()
  for (let i = 0; i < 5; i++) q.onHeart()
  ok('piec odczytow tego samego tetna - zero zapisow', wszystkieZapisy() === przedTetnem,
    (wszystkieZapisy() - przedTetnem) + ' zapisow')
  // Na przerwie dochodzi luk pierscienia: ubywa plynnie, wiec pisze raz na
  // tyk - ale tylko on, jeden. Wiecej znaczy, ze szary okrag pod nim albo
  // odcinki serii przepisuja sie przy kazdym tyknieciu.
  const lukiZapisy = () => q.w.ring.reduce((m, y) => m + (y.writes || 0), 0)
  const lukiPrzed = lukiZapisy()
  const naPrzerwie = q.resting()
  przedTetnem = wszystkieZapisy()
  for (let i = 0; i < 5; i++) {
    jump(1000)
    q.paintClock()
  }
  const luki = lukiZapisy() - lukiPrzed
  ok('piec sekund zegara - po jednym zapisie na sekunde',
    wszystkieZapisy() - przedTetnem - luki <= 5,
    (wszystkieZapisy() - przedTetnem - luki) + ' zapisow poza pierscieniem')
  ok('pierscien w pieciu sekundach najwyzej piec zapisow', luki <= (naPrzerwie ? 5 : 0),
    luki + ' zapisow, przerwa: ' + naPrzerwie)

  section('Dluga nazwa przejezdza raz')
  // Animacja nazwy chodzila w kolko przez caly czas cwiczenia - a dluga
  // nazwa to kazde cwiczenie z hantlami na lawce.
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  phone.setDlugaNazwa(true)
  q.startUnit(0)
  await flush(); await flush(); await flush()
  q.state.view = VIEW.SETS
  q.lastName = null
  q.paintSets()
  const animacjeNazwy = () => q.w.name.writes
  for (let i = 0; i < 6; i++) {
    h.zegary.filter((z) => z.zywy && z.ms === 1100).forEach((z) => { z.zywy = false; z.fn() })
    await flush()
  }
  const poPrzejazdach = animacjeNazwy()
  for (let i = 0; i < 6; i++) {
    h.zegary.filter((z) => z.zywy && z.ms === 1100).forEach((z) => { z.zywy = false; z.fn() })
    await flush()
  }
  ok('po przejezdzie tam i z powrotem nazwa stoi', animacjeNazwy() === poPrzejazdach,
    poPrzejazdach + ' -> ' + animacjeNazwy())
  phone.setDlugaNazwa(false)

  section('Telefon odpowiada samym potwierdzeniem')
  // Pelny stan po kazdej serii to byl kilobajt lub dwa przez Bluetooth,
  // rozkladany na zegarku w watku, ktory obsluguje palec - a potem
  // przemalowanie ekranu, ktory juz to wszystko pokazywal.
  const zapisyW = (strona) => Object.keys(strona.w).reduce((n, k) => {
    const x = strona.w[k]
    if (x && typeof x.writes === 'number') return n + x.writes
    if (Array.isArray(x)) return n + x.reduce((m, y) => m + ((y && y.writes) || 0), 0)
    return n
  }, 0)
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  q.startUnit(0)
  await flush(); await flush(); await flush()
  await suszW(q, h)
  phone.stany = 0
  await seriaW(q)
  await suszW(q, h)
  ok('seria doszla do telefonu', (phone.wpisy[1] || []).length === 1,
    JSON.stringify(phone.wpisy[1]))
  ok('telefon nie liczyl stanu treningu', phone.stany === 0, phone.stany + ' stanow')
  const potwierdzona = (q.state.data.exercises[0].entries || [])[0] || {}
  ok('seria ma numer od telefonu', potwierdzona.id > 0, JSON.stringify(potwierdzona))
  ok('licznik nie zgubil serii', q.shownDone(q.state.data.exercises[0]) === 1,
    String(q.shownDone(q.state.data.exercises[0])))
  ok('licznik w kolorze "w bazie"', q.w.count.props.color === 0x6aa9ff,
    (q.w.count.props.color || 0).toString(16))

  // Koszt samej odpowiedzi: zmienia sie tylko kolor licznika.
  phone.wstrzymajOdpowiedzi(true)
  await seriaW(q)
  await puscWysylke(q, h)
  ok('seria czeka - licznik turkusowy', q.w.count.props.color === 0x37d6c0,
    (q.w.count.props.color || 0).toString(16))
  const przedOdp = zapisyW(q)
  phone.wstrzymajOdpowiedzi(false)
  phone.puscOdpowiedzi()
  await flush(); await flush()
  ok('odpowiedz kosztuje jeden zapis do widgetow', zapisyW(q) - przedOdp <= 1,
    (zapisyW(q) - przedOdp) + ' zapisow')
  ok('licznik wrocil do koloru "w bazie"', q.w.count.props.color === 0x6aa9ff,
    (q.w.count.props.color || 0).toString(16))

  section('Telefon sprzed potwierdzen dalej dziala')
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  phone.bezPotwierdzen = true
  q.startUnit(0)
  await flush(); await flush(); await flush()
  await seriaW(q)
  await suszW(q, h)
  ok('seria doszla', (phone.wpisy[1] || []).length === 1, JSON.stringify(phone.wpisy[1]))
  ok('licznik jak trzeba', q.shownDone(q.state.data.exercises[0]) === 1,
    String(q.shownDone(q.state.data.exercises[0])))
  phone.bezPotwierdzen = false

  section('Wysylka czeka, az palec odpocznie')
  // Bluetooth pracuje w tym samym watku co dotyk. Zadanie puszczone zaraz
  // po serii trafialo w nastepne nacisniecie - zapas, plus przy ciezarze.
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  q.startUnit(0)
  await flush(); await flush(); await flush()
  await suszW(q, h)
  h.zadania = 0
  jump(3000)
  q.state.phase = 'set'
  q.dotyk()
  q.press()
  await flush(); await flush()
  ok('zaraz po dotyku nic nie leci', h.zadania === 0, h.zadania + ' zadan')
  q.w.rirRow[2].onClick()
  // Sprawdzane przed obrotem petli: wysylka po zapasie rusza zaraz po nim.
  const seriaWKolejce = (q.state.outbox || []).filter((x) => x.m === 'SET')[0]
  ok('zapas doklejony do serii, ktora jeszcze nie wyszla',
    seriaWKolejce && seriaWKolejce.p.rir === 2 &&
    !(q.state.outbox || []).some((x) => x.m === 'RIR'), kolejka(q))
  await flush(); await flush()
  // Zapas zamyka serie, a po nim palec odpoczywa do konca przerwy - seria
  // czekala dotad jeszcze 2,5 s ciszy, ktora niczego juz nie chronila.
  ok('zapas wysyla serie od razu, bez czekania na cisze', h.zadania === 1, h.zadania + ' zadan')
  ok('telefon ma serie z zapasem', ((phone.wpisy[1] || [])[0] || {}).rir === 2,
    JSON.stringify(phone.wpisy[1]))
  ok('seria i zapas jednym poleceniem', (q.state.outbox || []).length === 0 && h.zadania === 1, kolejka(q))
  h.zadania = 0
  q.dotyk()
  q.finishWorkout()
  await flush(); await flush()
  ok('koniec treningu nie czeka na cisze', phone.active === false && h.zadania >= 1,
    h.zadania + ' zadan, aktywny: ' + phone.active)

  // Seria bez zapasu dalej czeka na cisze po dotyku - ale nie bez konca.
  // Kazdy dotyk zaczynal cisze od nowa, wiec klikanie plusa przy ciezarze
  // trzymalo serie na zegarku tak dlugo, jak dlugo trwalo klikanie.
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  q.startUnit(0)
  await flush(); await flush(); await flush()
  await suszW(q, h)
  h.zadania = 0
  jump(3000)
  q.state.phase = 'set'
  q.dotyk()
  q.press()
  await flush(); await flush()
  jump(1000)
  q.dotyk()
  q.drain()
  await flush(); await flush()
  ok('sekunde po dotyku dalej cisza', h.zadania === 0, h.zadania + ' zadan')
  let wyszlaPo = -1
  for (let s = 2; s <= 9 && wyszlaPo < 0; s++) {
    jump(1000)
    q.dotyk()
    // Budzik wysylki - drain() sam sprawdza cisze i granice.
    q.drain()
    await flush(); await flush()
    if (h.zadania > 0) wyszlaPo = s
  }
  ok('ciagle klikanie nie trzyma serii dluzej niz 5 s', wyszlaPo > 0 && wyszlaPo <= 5,
    'wyszla po ' + wyszlaPo + ' s')
  ok('a pierwsze sekundy klikania sa ciche', wyszlaPo >= 4, 'wyszla po ' + wyszlaPo + ' s')
  ok('seria doszla do telefonu', (q.state.outbox || []).length === 0, kolejka(q))
  // Po wysylce granica liczy sie od nowa - nastepna seria znowu czeka na cisze.
  h.zadania = 0
  jump(3000)
  q.state.phase = 'set'
  q.dotyk()
  q.press()
  await flush(); await flush()
  jump(1000)
  q.dotyk()
  q.drain()
  await flush(); await flush()
  ok('nastepna seria znowu czeka na cisze', h.zadania === 0, h.zadania + ' zadan')

  section('Nastepna jednostka zaraz po zakonczeniu')
  // Zgloszone 18.11: po treningu B zegarek jeszcze przez minute proponowal B.
  // Pytanie o jednostki szlo przed samym zakonczeniem i wracalo ze stara
  // kolejnoscia, a odpowiedz na zakonczenie byla odrzucana.
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  ok('przed treningiem wypada B', q.state.nextUnit === 'B - hantle', q.state.nextUnit)
  q.startUnit(1)
  await flush(); await flush(); await flush()
  await seriaW(q)
  await suszW(q, h)
  phone.setGlucha(true)
  q.finishWorkout()
  await flush(); await flush()
  ok('od razu C, bez telefonu', q.state.nextUnit === 'C - wyciągi', q.state.nextUnit)
  ok('C zaznaczone na wyborze',
    (q.state.units || []).filter((u) => u.next).map((u) => u.name).join() === 'C - wyciągi',
    JSON.stringify((q.state.units || []).map((u) => u.name + ':' + u.next)))
  // Telefon wraca, ale zakonczenie jeszcze nie wyszlo - jego lista jest stara.
  phone.setGlucha(false)
  q.askUnits()
  await flush(); await flush()
  ok('stara lista od telefonu nie cofa na B', q.state.nextUnit === 'C - wyciągi',
    q.state.nextUnit)
  await suszW(q, h)
  ok('telefon zamknal trening', phone.active === false)
  ok('po potwierdzeniu dalej C', q.state.nextUnit === 'C - wyciągi', q.state.nextUnit)
  ok('i telefon mowi to samo', phone.kolejna().name === 'C - wyciągi', phone.kolejna().name)
  await zapisW(h)
  const poRestarcie = loadPage(phone)
  phone.setGlucha(true)
  poRestarcie.page.build()
  await flush(); await flush()
  await ciszaNa(poRestarcie.handlers, poRestarcie.page)
  ok('po restarcie bez telefonu dalej C', poRestarcie.page.state.nextUnit === 'C - wyciągi',
    poRestarcie.page.state.nextUnit)
  phone.setGlucha(false)

  section('Restart nie gubi serii potwierdzonych bez stanu')
  // Seria potwierdzona samym "zrobione" schodzi z kolejki i zostaje tylko
  // w planie zapisanym na zegarku. Restart bez telefonu musi ja widziec.
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  q.startUnit(0)
  await flush(); await flush(); await flush()
  // Plan zapisany od startu - dalej liczy sie tylko to, co zrobi potwierdzenie.
  await zapisW(h)
  await seriaW(q)
  await seriaW(q)
  await suszW(q, h)
  ok('kolejka pusta', !q.czeka(), kolejka(q))
  // Zegarek ubija aplikacje bez onDestroy - zostaje to, co zdazylo sie
  // zapisac w chwili ciszy.
  await zapisW(h)
  phone.setGlucha(true)
  const poZgasnieciu = loadPage(phone)
  poZgasnieciu.page.build()
  await flush(); await flush()
  const pierwszeCw = poZgasnieciu.page.state.data && poZgasnieciu.page.state.data.exercises[0]
  ok('obie serie sa po restarcie', pierwszeCw && poZgasnieciu.page.shownDone(pierwszeCw) === 2,
    pierwszeCw ? String(poZgasnieciu.page.shownDone(pierwszeCw)) : 'brak planu')
  phone.setGlucha(false)

  section('Seria zmieniona na telefonie dociera na zegarek')
  // Odpowiedz bez stanu niesie sume kontrolna. Seria dopisana na telefonie
  // w trakcie treningu nie dotarlaby inaczej na nadgarstek do samego konca.
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  q.startUnit(0)
  await flush(); await flush(); await flush()
  await seriaW(q)
  await suszW(q, h)
  phone.wpisy[1].push({ id: 99, weight: 80, reps: 8 })
  phone.done[1] = (phone.done[1] || 0) + 1
  phone.stany = 0
  await seriaW(q)
  await suszW(q, h)
  ok('rozjazd sumy - jeden pelny stan', phone.stany === 1, phone.stany + ' stanow')
  ok('seria z telefonu widoczna na zegarku', q.shownDone(q.state.data.exercises[0]) === 3,
    String(q.shownDone(q.state.data.exercises[0])))
  phone.stany = 0
  jump(15000)
  await seriaW(q)
  await suszW(q, h)
  ok('zgodna suma - znowu bez stanu', phone.stany === 0, phone.stany + ' stanow')

  section('Powrot do cwiczenia bierze liczby z ostatniej serii')
  // Dotad przychodzily z odpowiedzia telefonu. Teraz liczy je zegarek -
  // ta sama regula co LiveSession.nextWeight.
  r1 = await swieza()
  q = r1.page
  h = r1.handlers
  q.startUnit(0)
  await flush(); await flush(); await flush()
  q.state.view = VIEW.EDIT
  q.applyVisibility()
  q.stepWeight(-1)
  q.stepReps(-1)
  const zmienionyW = q.state.weight
  const zmienioneR = q.state.reps
  q.state.view = VIEW.SETS
  await seriaW(q)
  await suszW(q, h)
  q.state.phase = 'set'
  q.move(1)
  q.move(-1)
  ok('ciezar z ostatniej serii', q.state.weight === zmienionyW,
    q.state.weight + ' zamiast ' + zmienionyW)
  ok('powtorzenia z ostatniej serii', q.state.reps === zmienioneR,
    q.state.reps + ' zamiast ' + zmienioneR)

  // ---- Bledy z audytu 23.11 ----------------------------------------------

  section('Wstrzymanie potwierdzone przez telefon zostaje wstrzymaniem')
  // Potwierdzenie zdejmowalo decyzje zegarka, a ten wracal do stanu sprzed
  // niej: wstrzymany trening wygladal na wznowiony, czas lecial, a przycisk
  // wysylal drugie wstrzymanie zamiast wznowienia. Telefon zostawal
  // wstrzymany do konca treningu. Scenariusz wyzej robil PAUSE i od razu
  // RESUME, wiec tego nie widzial.
  const ra = await swieza()
  const qa = ra.page
  qa.startUnit(0)
  // Zaraz po starcie, zanim odpowiedz telefonu podmieni cwiczenia na swoje.
  // Przy zaleglym starcie (backfill) ta odpowiedz nie przychodzi wcale.
  ok('trening ma wlasna kopie planu jednostki',
    qa.state.data.exercises[0] !== qa.state.units[0].plan[0] &&
    qa.state.data.exercises[0].entries !== qa.state.units[0].plan[0].entries)
  await flush(); await flush()
  await suszW(qa, ra.handlers)
  phone.paused = false
  phone.polecenia.length = 0
  qa.state.view = VIEW.CONTROL
  qa.applyVisibility()
  qa.paint()
  qa.togglePause()
  await suszW(qa, ra.handlers)
  ok('telefon wstrzymany', phone.paused === true)
  ok('decyzja zegarka oddana telefonowi', qa.state.pausedLocal === null, String(qa.state.pausedLocal))
  ok('po potwierdzeniu dalej wstrzymany', qa.paused() === true)
  ok('przycisk mowi WZNOW', qa.w.ctrlPause.props.text === 'WZNÓW', qa.w.ctrlPause.props.text)
  qa.paintControlClock()
  ok('stan mowi wstrzymany', qa.w.ctrlState.attrs.text === 'wstrzymany', qa.w.ctrlState.attrs.text)
  const czasWstrz = qa.sessionSeconds()
  jump(60000)
  ok('czas stoi po potwierdzeniu', qa.sessionSeconds() === czasWstrz,
    czasWstrz + ' -> ' + qa.sessionSeconds())
  qa.state.view = VIEW.STATS
  qa.applyVisibility()
  qa.paint()
  ok('ekran czasu mowi WSTRZYMANY', qa.w.statTimeLabel.attrs.text === 'WSTRZYMANY',
    qa.w.statTimeLabel.attrs.text)
  qa.state.view = VIEW.CONTROL
  qa.applyVisibility()
  qa.paint()
  qa.togglePause()
  await suszW(qa, ra.handlers)
  ok('drugie nacisniecie wznawia', phone.polecenia.join(',') === 'PAUSE,RESUME',
    phone.polecenia.join(','))
  ok('telefon i zegarek zgodnie: trwa', phone.paused === false && qa.paused() === false)
  // Wstrzymanie zrobione na telefonie dociera z samym potwierdzeniem serii.
  phone.paused = true
  qa.state.view = VIEW.SETS
  qa.applyVisibility()
  await seriaW(qa)
  await suszW(qa, ra.handlers)
  ok('wstrzymanie z telefonu widac z potwierdzenia', qa.paused() === true)
  phone.paused = false

  section('Ekran czasu i tetna nie przemalowuje tego, co stoi')
  qa.state.view = VIEW.STATS
  qa.applyVisibility()
  qa.paint()
  let pomiary = 0
  const pomiar = hmUI.getTextLayout
  hmUI.getTextLayout = function (t, o) { pomiary += 1; return pomiar.call(hmUI, t, o) }
  for (let i = 0; i < 10; i++) { jump(1000); qa.paintStats() }
  hmUI.getTextLayout = pomiar
  ok('10 s ekranu czasu bez nowych napisow - zero pomiarow', pomiary === 0, pomiary + ' pomiarow')
  qa.state.hrLog = []
  qa.state.view = VIEW.HEART
  qa.applyVisibility()
  qa.paint()
  const zapisySlupkow = () => qa.w.bars.reduce((n, b) => n + (b.writes || 0), 0)
  const slupkiPrzed = zapisySlupkow()
  for (let i = 0; i < 6; i++) { jump(5000); qa.noteHeart(120) }
  ok('nowa probka rysuje jeden slupek, nie wszystkie',
    zapisySlupkow() - slupkiPrzed <= 12, (zapisySlupkow() - slupkiPrzed) + ' zapisow na 6 probek')

  section('Komunikat mowi, czego naprawde brakuje')
  // Kazda awaria z odpowiedzi uslugi towarzyszacej konczyla sie "Otworz Zepp" -
  // takze zly token po przeinstalowaniu GymBro i GymBro, ktory nie slucha.
  qa.finishWorkout()
  await suszW(qa, ra.handlers)
  delete LocalStorage.dane['gymbro-units']
  qa.state.units = null
  qa.state.unitsV = null
  phone.mostPadl = true
  phone.mostBlad = 'Zły token - sprawdź go w Profilu GymBro'
  qa.send('STATE', {}, true)
  await flush(); await flush()
  ok('zly token mowi o tokenie', qa.state.message === 'Zły token - sprawdź go w Profilu GymBro',
    qa.state.message)
  phone.mostBlad = null
  qa.state.message = null
  qa.send('STATE', {}, true)
  await flush(); await flush()
  ok('GymBro, ktory nie slucha, to GymBro, nie Zepp',
    qa.state.message === 'Otwórz GymBro na telefonie', qa.state.message)
  phone.mostPadl = false
  qa.state.message = null

  section('Odmowy telefonu widac na zegarku')
  // Odmowa wyrzuca polecenie z kolejki - i dotad nic wiecej. Po oproznieniu
  // kolejki zegarek wibrowal "wszystko dojechalo", choc czesc nie weszla.
  const rc = await swieza()
  const qc = rc.page
  qc.startUnit(0)
  await flush(); await flush()
  await suszW(qc, rc.handlers)
  qc.queue('EDIT', { setId: 987654, reps: 5 })
  await suszW(qc, rc.handlers)
  ok('odrzucone wypada z kolejki', qc.czeka() === 0, kolejka(qc))
  ok('ale zegarek je liczy', qc.state.odrzucone === 1, String(qc.state.odrzucone))
  qc.finishWorkout()
  await suszW(qc, rc.handlers)
  await cichoW(rc.handlers, qc)
  ok('licznik lezy w pamieci', LocalStorage.dane['gymbro-rejected'] === '1',
    String(LocalStorage.dane['gymbro-rejected']))
  ok('ekran wyboru mowi o odmowie', qc.w.startTitle.attrs.text === 'Telefon odrzucił: 1',
    qc.w.startTitle.attrs.text)
  const rc2 = loadPage(phone)
  rc2.page.build()
  await flush(); await flush(); await flush()
  ok('i po restarcie strony', rc2.page.state.odrzucone === 1, String(rc2.page.state.odrzucone))
  rc2.page.startUnit(0)
  ok('nowy trening liczy od zera', rc2.page.state.odrzucone === 0)
  rc2.page.rememberOutboxNow()
  ok('zero trafia do pamieci', LocalStorage.dane['gymbro-rejected'] === '0',
    String(LocalStorage.dane['gymbro-rejected']))

  section('Lista jednostek: bez zmian to bez zmian')
  // Zegarek pytal o liste co dwie minuty na ekranie wyboru, a telefon za
  // kazdym razem odsylal kilkanascie kilobajtow, choc nic sie nie zmienilo.
  const rf = await swieza()
  const qf = rf.page
  ok('pierwsza lista przyszla w calosci', (qf.state.units || []).length === 3 && !!qf.state.unitsV,
    String(qf.state.unitsV))
  const pelnePrzed = phone.unitsPelne || 0
  const bezZmianPrzed = phone.unitsBezZmian || 0
  const zapisyListy = LICZNIK.klucze['gymbro-units'] || 0
  qf.askUnits()
  await flush(); await flush()
  ok('ta sama lista - samo "bez zmian"', (phone.unitsBezZmian || 0) === bezZmianPrzed + 1 &&
    (phone.unitsPelne || 0) === pelnePrzed)
  ok('lista zostaje i ekran wyboru tez', (qf.state.units || []).length === 3 &&
    qf.state.view === VIEW.START, nazwa(qf.state.view))
  ok('bez zapisu do pamieci', (LICZNIK.klucze['gymbro-units'] || 0) === zapisyListy)
  phone.lastDone[3] = 9000
  qf.askUnits()
  await flush(); await flush()
  ok('zmieniona lista przychodzi w calosci', (phone.unitsPelne || 0) === pelnePrzed + 1)
  ok('i zmienia zegarek', qf.state.units.filter((u) => u.id === 3)[0].lastDone === 9000)
  phone.bezSkrotu = true
  qf.askUnits()
  await flush(); await flush()
  ok('telefon bez skrotu dalej dziala', (qf.state.units || []).length === 3 &&
    qf.state.view === VIEW.START)
  phone.bezSkrotu = false

  section('Kolejnosc treningow')
  // SPEC-003: telefon podaje kolejnosc z powtorkami i miejsce w niej,
  // a zegarek dolicza swoje zakonczenia, ktorych telefon jeszcze nie zna.
  {
    const nazwy = (p) => p.state.units.map((u) => u.name.slice(0, 1)).join('')
    const zKolejnoscia = async (order, pos) => {
      const r = await swieza()
      phone.kolejnosc = { order: order, pos: pos || 0, from: Date.now() - 1000, counted: [] }
      r.page.askUnits()
      await flush(); await flush()
      return r
    }
    const trening = async (r, i, zSeria) => {
      r.page.startUnit(i)
      await flush(); await flush(); await flush()
      if (zSeria !== false) await seriaW(r.page)
      r.page.finishWorkout()
      await flush(); await flush(); await flush()
    }

    // K17: cztery jednostki, szesc pozycji - od nastepnej i bez powtorek.
    phone.jednostki.push({ id: 4, name: 'Push' })
    let rk = await zKolejnoscia([1, 1, 2, 3, 3, 4], 3)
    let p = rk.page
    ok('jednostki od nastepnej, bez powtorek', nazwy(p) === 'CPAB', nazwy(p))
    ok('nastepna na zielono i tylko ona',
      p.state.units.map((u) => !!u.next).join() === 'true,false,false,false')
    phone.jednostki.pop()

    // K18: A, A bez lacznosci. Sama data ostatniego treningu tu nie wystarcza.
    rk = await zKolejnoscia([1, 1, 2, 3])
    p = rk.page
    phone.setGlucha(true)
    await trening(rk, 0)
    ok('po pierwszym A dalej A', p.state.units[0].id === 1, nazwy(p))
    jump(60000)
    await trening(rk, 0)
    ok('po drugim A jest B', p.state.units[0].id === 2 && nazwy(p) === 'BCA', nazwy(p))
    // Ekran zgasl i wrocil bez telefonu - liczone z pamieci.
    rk = loadPage(phone)
    p = rk.page
    p.build()
    await flush(); await flush(); await flush()
    // Budzik pytania: dopiero po ciszy telefonu zegarek siega do pamieci.
    await cichoW(rk.handlers)
    ok('po restarcie bez telefonu dalej B', !!p.state.units && p.state.units[0].id === 2,
      JSON.stringify(p.state.konce))
    phone.setGlucha(false)
    await suszW(p, rk.handlers)
    p.askUnits()
    await flush(); await flush()
    ok('telefon policzyl to samo', phone.kolejnosc.pos === 2 && p.state.units[0].id === 2,
      phone.kolejnosc.pos + ' ' + nazwy(p))
    ok('i zegarek nie trzyma juz swoich zakonczen', p.state.konce.length === 0,
      JSON.stringify(p.state.konce))

    // Przeskoczona przepada: kolej na A, zrobione B.
    rk = await zKolejnoscia([1, 2, 3])
    phone.setGlucha(true)
    await trening(rk, 1)
    ok('B zamiast A - nastepne C', rk.page.state.units[0].id === 3, nazwy(rk.page))
    phone.setGlucha(false)

    // Trening bez serii nie przesuwa niczego (K3).
    rk = await zKolejnoscia([1, 2, 3])
    phone.setGlucha(true)
    await trening(rk, 0, false)
    ok('pusty trening nie przesuwa', rk.page.state.units[0].id === 1, nazwy(rk.page))
    phone.setGlucha(false)

    // Telefon policzyl zakonczenie, ale odpowiedz zginela: FINISH czeka dalej,
    // a lista juz go uwzglednia. Policzone dwa razy dawalo B zamiast A.
    rk = await zKolejnoscia([1, 1, 2, 3])
    p = rk.page
    p.startUnit(0)
    await flush(); await flush(); await flush()
    await seriaW(p)
    await suszW(p, rk.handlers)
    phone.setGubiOdpowiedz(true)
    p.finishWorkout()
    await flush(); await flush(); await flush()
    phone.setGubiOdpowiedz(false)
    ok('telefon policzyl, FINISH dalej w kolejce',
      phone.kolejnosc.pos === 1 && p.state.outbox.some((x) => x.m === 'FINISH'), kolejka(p))
    p.askUnits()
    await flush(); await flush()
    ok('zgubiona odpowiedz nie liczy A dwa razy', p.state.units[0].id === 1 && p.state.kolejnosc.pos === 1,
      nazwy(p))

    // Nastepna ustawiona recznie na telefonie po treningu: wybor telefonu wygrywa.
    rk = await zKolejnoscia([1, 2, 3])
    p = rk.page
    await trening(rk, 0)
    await suszW(p, rk.handlers)
    phone.kolejnosc = { order: [1, 2, 3], pos: 2, from: Date.now(), counted: [] }
    p.askUnits()
    await flush(); await flush()
    ok('reczne ustawienie z telefonu', p.state.units[0].id === 3, nazwy(p))

    // Telefon sprzed kolejnosci: pole znika, wraca stara regula.
    phone.kolejnosc = null
    phone.lastDone = { 1: 3000, 2: 1000, 3: 2000 }
    p.askUnits()
    await flush(); await flush()
    ok('stary telefon - najdawniej robiona', p.state.kolejnosc === null && p.state.nextUnit === 'B - hantle',
      p.state.nextUnit)
  }

  section('Dwa zalegle treningi: koniec dostaje ten porzucony')
  // Wystarczal jakikolwiek FINISH w kolejce, zeby uznac ja za zamknieta.
  // Drugi trening, porzucony, dojezdzal wtedy jako START bez konca - na
  // telefonie trening trwajacy zero minut.
  Object.keys(LocalStorage.dane).forEach((k) => delete LocalStorage.dane[k])
  const t0 = Date.now() - 12 * 3600000
  const tB = t0 + 3 * 3600000
  LocalStorage.dane['gymbro-outbox'] = JSON.stringify([
    { m: 'START', cid: 'a1', at: t0, p: { planId: 1, localId: 'w-a', startedAt: t0, sid: 'w-a', cid: 'a1' } },
    { m: 'SET', cid: 'a2', at: t0 + 60000, p: { exerciseId: 1, weight: 80, reps: 8, doneAt: t0 + 60000, sid: 'w-a', cid: 'a2' } },
    { m: 'FINISH', cid: 'a3', at: t0 + 3600000, p: { endedAt: t0 + 3600000, planId: 1, sid: 'w-a', cid: 'a3' } },
    { m: 'START', cid: 'b1', at: tB, p: { planId: 2, localId: 'w-b', startedAt: tB, sid: 'w-b', cid: 'b1' } },
    { m: 'SET', cid: 'b2', at: tB + 60000, p: { exerciseId: 1, weight: 60, reps: 10, doneAt: tB + 60000, sid: 'w-b', cid: 'b2' } }
  ])
  const rd = loadPage(phone)
  rd.page.state.outbox = []
  rd.page.restoreOutbox()
  const ostatniKoniec = (rd.page.state.outbox || []).slice(-1)[0] || {}
  ok('porzucony drugi trening dostal koniec', ostatniKoniec.m === 'FINISH' &&
    ostatniKoniec.p.sid === 'w-b', JSON.stringify(ostatniKoniec))
  ok('na godzinie jego ostatniego polecenia', ostatniKoniec.p && ostatniKoniec.p.endedAt === tB + 60000,
    JSON.stringify(ostatniKoniec.p))
  ok('z jego jednostka', ostatniKoniec.p && ostatniKoniec.p.planId === 2,
    JSON.stringify(ostatniKoniec.p))
  ok('pierwszy zostal, jak byl', (rd.page.state.outbox || []).filter((x) => x.m === 'FINISH').length === 2)
  LocalStorage.dane['gymbro-outbox'] = JSON.stringify(JSON.parse(LocalStorage.dane['gymbro-outbox']).slice(0, 3))
  const re = loadPage(phone)
  re.page.state.outbox = []
  re.page.restoreOutbox()
  ok('zamkniety trening nie dostaje drugiego konca',
    (re.page.state.outbox || []).filter((x) => x.m === 'FINISH').length === 1,
    kolejka(re.page))

  section('Zapas do serii bez numeru niesie jej godzine')
  // Telefon pamieta znaczniki polecen tylko w pamieci. Zrestartowany miedzy
  // seria a zapasem nie wiedzial, o ktora serie chodzi, i wpisywal zapas
  // ostatniej serii cwiczenia. Po godzinie zapisu znajdzie te wlasciwa.
  const rg = await swieza()
  const qg = rg.page
  qg.startUnit(0)
  await flush(); await flush()
  await suszW(qg, rg.handlers)
  phone.setGubiOdpowiedz(true)
  await seriaW(qg)
  await puscWysylke(qg, rg.handlers)
  const seria = (qg.state.outbox || []).filter((x) => x.m === 'SET')[0]
  ok('seria wyszla, ale bez odpowiedzi', !!seria && seria.s === 1, JSON.stringify(seria))
  qg.setRir(2)
  const zapas = (qg.state.outbox || []).filter((x) => x.m === 'RIR')[0]
  ok('zapas wskazuje serie znacznikiem', zapas && zapas.p.ref === seria.cid, JSON.stringify(zapas))
  ok('i godzina zapisu', zapas && zapas.p.doneAt === seria.p.doneAt, JSON.stringify(zapas && zapas.p))
  phone.setGubiOdpowiedz(false)

  // ---- Znalezione losowymi scenariuszami (fuzzer) i przegladem, 30.11 ----

  section('Seria, ktora telefon juz ma, nie liczy sie podwojnie')
  // Telefon wykonal SET, odpowiedz zginela, a pelny stan od telefonu -
  // podsumowanie, sterowanie, restart - juz te serie niosl. Zegarek liczyl ja
  // wtedy dwa razy: licznik przeskakiwal na nastepne cwiczenie przed ostatnia
  // seria, podsumowanie zamykalo trening z seria, ktorej nie bylo, a spoznione
  // potwierdzenie dopisywalo ja do stanu na stale.
  for (const stary of [false, true]) {
    const rd = await swieza()
    phone.bezGodzin = stary
    const q = rd.page
    const h = rd.handlers
    const opis = stary ? ' (telefon bez godziny zapisu)' : ''
    q.startUnit(0)
    await flush(); await flush(); await flush()
    await suszW(q, h)
    jump(3000)
    q.state.phase = 'set'
    q.dotyk()
    q.press()
    await flush(); await flush()
    phone.setGubiOdpowiedz(true)
    await puscWysylke(q, h)
    phone.setGubiOdpowiedz(false)
    ok('telefon zapisal serie, odpowiedz przepadla' + opis, (phone.wpisy[1] || []).length === 1 &&
      (q.state.outbox || []).some((x) => x.m === 'SET'), kolejka(q))
    // Pelny stan - tak jak przy wejsciu w sterowanie albo podsumowanie.
    q.send('STATE', {}, false)
    await flush(); await flush()
    const cw = q.state.data.exercises[0]
    // Bez godziny od telefonu nie da sie poznac, ze to ta sama - to zostaje
    // do czasu potwierdzenia; reszta ma dzialac i tak.
    if (!stary) ok('pelny stan z ta seria: dalej jedna', q.shownDone(cw) === 1, String(q.shownDone(cw)))
    await suszW(q, h)
    ok('po spoznionym potwierdzeniu dalej jedna' + opis, q.shownDone(q.state.data.exercises[0]) === 1 &&
      q.state.data.exercises[0].entries.length === 1,
    q.shownDone(q.state.data.exercises[0]) + ' / ' + q.state.data.exercises[0].entries.length)
    ok('telefon ma jedna' + opis, (phone.wpisy[1] || []).length === 1, JSON.stringify(phone.wpisy[1]))
    zgas(q, h)
  }
  phone.bezGodzin = false

  section('Ponowiona seria po restarcie uslugi pilota nie zapisuje sie drugi raz')
  // Pamiec powtorek ginie razem z usluga pilota, a te HyperOS ubija przy
  // czyszczeniu pamieci. Telefon poznaje serie po godzinie zapisu.
  {
    const rd = await swieza()
    const q = rd.page
    const h = rd.handlers
    q.startUnit(0)
    await flush(); await flush(); await flush()
    await suszW(q, h)
    jump(3000)
    q.state.phase = 'set'
    q.dotyk()
    q.press()
    await flush(); await flush()
    phone.setGubiOdpowiedz(true)
    await puscWysylke(q, h)
    phone.setGubiOdpowiedz(false)
    // Usluga wstala od nowa - znaczniki polecen przepadly.
    phone.seen = {}
    phone.serieZnacznikow = {}
    await suszW(q, h)
    ok('na telefonie jedna seria', (phone.wpisy[1] || []).length === 1, JSON.stringify(phone.wpisy[1]))
    ok('na zegarku jedna, z numerem od telefonu', q.state.data.exercises[0].entries.length === 1 &&
      q.state.data.exercises[0].entries[0].id === phone.wpisy[1][0].id,
    JSON.stringify(q.state.data.exercises[0].entries))
    zgas(q, h)
  }

  section('Klawisz boczny na ekranie cwiczen wraca do podsumowania')
  // Tonazu brakowalo w obsludze klawisza i ten spadal na zwykle nacisniecie:
  // z listy cwiczen po treningu przerzucal na serie i zapisywal albo zaczynal serie.
  {
    const re = await swieza()
    const q = re.page
    const h = re.handlers
    q.startUnit(0)
    await flush(); await flush()
    await seriaW(q)
    await seriaW(q)
    q.showView(VIEW.DONE)
    jump(1000)
    h.gesture(GESTURE_UP)
    ok('gest z podsumowania: cwiczenia', q.state.view === VIEW.TONS, nazwa(q.state.view))
    const serie = q.sumy().sets
    const faza = q.state.phase
    jump(1000)
    ok('klawisz zostaje w aplikacji', h.key(KEY_SHORTCUT, KEY_EVENT_CLICK) === true)
    ok('klawisz na cwiczeniach wraca do podsumowania', q.state.view === VIEW.DONE, nazwa(q.state.view))
    ok('i nie zapisuje ani nie zaczyna serii', q.sumy().sets === serie && q.state.phase === faza,
      serie + ' -> ' + q.sumy().sets + ', ' + faza + ' -> ' + q.state.phase)
    zgas(q, h)
  }

  section('Podsumowanie wstrzymuje trening jak Wstrzymaj')
  // Na podsumowaniu czas lecial dalej, a po powrocie do cwiczen przerwa
  // stala na kilku minutach. Przycisk Wstrzymaj tez nie zatrzymywal przerwy.
  {
    const re = await swieza()
    const q = re.page
    const h = re.handlers
    q.startUnit(0)
    await flush(); await flush()
    await suszW(q, h)
    await seriaW(q)
    await suszW(q, h)
    ok('po serii przerwa', q.state.phase === 'rest', q.state.phase)
    phone.polecenia.length = 0
    jump(5000)
    const przerwa = q.fazaSek()
    const czas = q.sessionSeconds()
    q.showView(VIEW.DONE)
    ok('wejscie na podsumowanie wstrzymuje', q.paused() === true)
    jump(10 * 60 * 1000)
    q.paint()
    ok('czas treningu stoi', Math.abs(q.sessionSeconds() - czas) < 1, czas + ' -> ' + q.sessionSeconds())
    ok('na ekranie tez', q.w.doneTime.attrs.text === q.clock(czas), q.w.doneTime.attrs.text)
    ok('przerwa stoi', Math.abs(q.fazaSek() - przerwa) < 1, przerwa + ' -> ' + q.fazaSek())
    q.state.burn = { k0: 1, k1: 0.05 }
    q.state.burnAt = Date.now() - 60000
    const kcal = q.state.burnKcal
    q.addBurn(150)
    ok('kalorie stoja', q.state.burnKcal === kcal, kcal + ' -> ' + q.state.burnKcal)
    jump(1000)
    h.gesture(GESTURE_UP)
    ok('lista cwiczen nie wznawia', q.state.view === VIEW.TONS && q.paused() === true)
    jump(1000)
    h.gesture(GESTURE_DOWN)
    ok('z listy na podsumowanie, dalej wstrzymany', q.state.view === VIEW.DONE && q.paused() === true)
    q.w.doneBack.onClick()
    ok('powrot do cwiczen wznawia', q.paused() === false && q.state.view === VIEW.SETS)
    ok('przerwa idzie od tego, na czym stanela', Math.abs(q.fazaSek() - przerwa) < 1,
      przerwa + ' -> ' + q.fazaSek())
    jump(3000)
    ok('i znowu leci', q.fazaSek() > przerwa + 2, String(q.fazaSek()))
    ok('ekran nie mowi WSTRZYMANY', (q.paint(), q.w.phase.attrs.text === 'PRZERWA'), q.w.phase.attrs.text)
    await suszW(q, h)
    ok('telefon dostal wstrzymanie i wznowienie', phone.polecenia.join(',') === 'PAUSE,RESUME',
      phone.polecenia.join(','))

    // Wstrzymal recznie - podsumowanie go nie wznawia.
    q.togglePause()
    q.showView(VIEW.DONE)
    q.w.doneBack.onClick()
    ok('recznie wstrzymany zostaje wstrzymany', q.paused() === true)
    q.togglePause()
    ok('Wstrzymaj tez zatrzymuje przerwe', (() => {
      q.togglePause()
      const a = q.fazaSek()
      jump(60000)
      const b = q.fazaSek()
      q.togglePause()
      return Math.abs(b - a) < 1
    })())

    // Zgasniecie ekranu na podsumowaniu - wraca podsumowanie, nie seria
    // pod wstrzymaniem, ktora pytalaby o wznowienie.
    q.showView(VIEW.DONE)
    const od = q.state.pauzaOd
    q.rememberNow()
    zgas(q, h)
    const r2 = loadPage(phone)
    r2.page.build()
    await flush(); await flush(); await flush()
    const q2 = r2.page
    ok('po restarcie dalej podsumowanie', q2.state.view === VIEW.DONE, nazwa(q2.state.view))
    ok('i dalej wstrzymany', q2.paused() === true)

    // Koniec z podsumowania: o godzinie wstrzymania, nie po kwadransie stania.
    jump(15 * 60 * 1000)
    const polecenia = []
    const queue = q2.queue
    q2.queue = function (m, par) { polecenia.push([m, par]); return queue.apply(this, arguments) }
    q2.w.doneBtn.onClick()
    const fin = polecenia.filter((x) => x[0] === 'FINISH')[0]
    ok('koniec o godzinie wstrzymania', !!fin && !!od && fin[1].endedAt === od,
      fin ? fin[1].endedAt + ' vs ' + od : 'brak FINISH')
    zgas(q2, r2.handlers)
  }

  section('Pod pytaniem o wznowienie nic nie przeswituje')
  // Tykniecie zegara w przerwie malowalo luk przerwy, a odczyt kalorii stan
  // wysylki - jedno i drugie wychodzilo na pytanie "Czy chcesz wznowic trening?".
  {
    const rf2 = await swieza()
    const q = rf2.page
    const h = rf2.handlers
    q.startUnit(0)
    await flush(); await flush()
    await suszW(q, h)
    await seriaW(q)
    ok('trwa przerwa', q.state.phase === 'rest')
    q.togglePause()
    jump(1000)
    q.press()
    ok('pada pytanie', !!q.state.pauseAsk)
    for (let i = 0; i < 3; i++) {
      jump(1000)
      h.zegary.filter((z) => z.zywy && (z.ms === 1000 || (z.ms > 50 && z.ms < 200)))
        .forEach((z) => { z.zywy = false; z.fn() })
    }
    ok('luk przerwy nie wychodzi na pytanie', q.w.ring.every((a) => !a.visible),
      q.w.ring.map((a) => a.visible ? 1 : 0).join(''))
    ok('ekran czysty pod pytaniem w przerwie', ekranCzysty(q).length === 0, ekranCzysty(q).join('; '))
    // Ekran czasu z czekajaca kolejka: pytanie i odczyt kalorii.
    q.zapytajOWznowienie(false)
    phone.setGlucha(true)
    q.showView(VIEW.STATS)
    q.queue('RIR', { exerciseId: 1, rir: 1 })
    jump(1000)
    q.press()
    ok('pytanie na ekranie czasu', !!q.state.pauseAsk && q.state.view === VIEW.STATS, nazwa(q.state.view))
    q.readCalorie()
    ok('stan wysylki nie wychodzi na pytanie', !q.w.statSync.visible)
    ok('ekran czysty pod pytaniem na ekranie czasu', ekranCzysty(q).length === 0, ekranCzysty(q).join('; '))
    q.zapytajOWznowienie(false)
    ok('po "nie" stan wysylki wraca', q.w.statSync.visible && ekranCzysty(q).length === 0, ekranCzysty(q).join('; '))
    phone.setGlucha(false)
    zgas(q, h)
  }

  section('Trening z telefonu przejety bez restartu zaczyna od zera')
  // Kazda droga do nowego treningu zerowala swoj kawalek stanu. Trening zaczety
  // na telefonie i przejety przy otwartej aplikacji startowal w "przerwie"
  // liczonej od ostatniej serii poprzedniego, z jego kaloriami i godzina startu.
  {
    const rh = await swieza()
    const q = rh.page
    const h = rh.handlers
    q.startUnit(0)
    await flush(); await flush()
    await suszW(q, h)
    await seriaW(q)
    ok('seria zapisana, trwa przerwa', q.state.phase === 'rest' && !q.state.pauseAsk && q.sumy().sets === 1,
      q.state.phase + ' ' + q.state.pauseAsk + ' ' + q.sumy().sets)
    q.state.burnKcal = 123
    await suszW(q, h)
    q.finishWorkout()
    await suszW(q, h)
    ok('po zakonczeniu wybor jednostki', q.state.view === VIEW.START, nazwa(q.state.view))
    phone.active = true
    phone.lokalny = ''
    phone.done = {}
    phone.wpisy = {}
    jump(60000)
    q.send('STATE', {}, true)
    await flush(); await flush(); await flush()
    ok('przejety trening na serii, nie w przerwie', q.state.view === VIEW.SETS && q.state.phase === 'set',
      nazwa(q.state.view) + ' ' + q.state.phase)
    ok('bez pytania o zapas z poprzedniego', !q.state.rirFor)
    ok('kalorie od zera', q.state.burnKcal === 0, String(q.state.burnKcal))
    ok('godzina startu z czasu treningu na telefonie',
      Math.abs(q.state.startedAt - (Date.now() - 600000)) < 5000, String(Date.now() - q.state.startedAt))
    ok('ekran czysty', ekranCzysty(q).length === 0, ekranCzysty(q).join('; '))
    zgas(q, h)
  }

  section('Trening zakonczony bez lacznosci nie wraca po restarcie')
  // Koniec z telefonem w szatni: FINISH czeka w kolejce. Po podniesieniu
  // nadgarstka pytanie o stan wyprzedzalo kolejke, telefon mowil "trwa" i
  // zegarek wskrzeszal zakonczony trening - serie szly do zamknietej sesji.
  {
    const ri = await swieza()
    let q = ri.page
    let h = ri.handlers
    q.startUnit(0)
    await flush(); await flush()
    await suszW(q, h)
    phone.setGlucha(true)
    await seriaW(q)
    q.finishWorkout()
    await flush(); await flush()
    ok('zakonczenie czeka w kolejce', (q.state.outbox || []).some((x) => x.m === 'FINISH'), kolejka(q))
    ok('telefon dalej mysli, ze trening trwa', phone.active === true)
    q.onDestroy()
    h.zegary.forEach((z) => { z.zywy = false })
    phone.setGlucha(false)
    const r2 = loadPage(phone)
    r2.page.build()
    await flush(); await flush(); await flush()
    q = r2.page
    h = r2.handlers
    ok('zakonczony trening nie wraca na ekran', q.state.view === VIEW.START && !q.state.sessionId,
      nazwa(q.state.view) + ' ' + q.state.sessionId)
    await suszW(q, h)
    ok('telefon dostal zakonczenie', phone.active === false)
    ok('a seria z czasu bez lacznosci jest na telefonie', (phone.wpisy[1] || []).length === 1,
      JSON.stringify(phone.wpisy[1]))
    h.zegary.forEach((z) => { z.zywy = false })
  }

  section('Zapis serii nie maluje schowanego licznika')
  // Po zapisie srodek tarczy zajmuje odliczanie przerwy, a licznik jest
  // schowany. Blysk malowal go dwa razy na serie - zapis przycisku to jego
  // przerysowanie od nowa - drugi raz akurat wtedy, gdy kciuk szuka zapasu.
  {
    const rj = await swieza()
    const q = rj.page
    q.startUnit(0)
    await flush(); await flush()
    jump(3000)
    q.state.phase = 'set'
    const przed = q.w.count.writes
    q.press()
    ok('po zapisie licznik schowany', !q.w.count.visible)
    ok('bez blysku na schowanym liczniku', q.w.count.attrs.normal_color === 0x000000 && !q.flashTimer,
      q.w.count.attrs.normal_color + ' ' + q.flashTimer)
    // Nowy napis z kolorem jednym zapisem i schowanie - blysk byl trzecim.
    ok('licznik dostaje tylko nowy napis i schowanie', q.w.count.writes - przed <= 2, (q.w.count.writes - przed) + ' zapisow')
    jump(2000)
    q.press()
    ok('start serii z przerwy dalej blyska - licznik wlasnie wraca', q.w.count.visible &&
      q.w.count.attrs.normal_color === 0x1d3a66, String(q.w.count.attrs.normal_color))
    zgas(q, rj.handlers)
  }

  section('Start po podniesieniu nadgarstka buduje tylko pierwszy ekran')
  // Zgaszenie ekranu ubija aplikacje, wiec budowa szla przy kazdym podniesieniu
  // nadgarstka - i stawiala wszystkie jedenascie ekranow naraz: 257 widgetow
  // i 338 zapisow do nich, zanim pokazal sie pierwszy.
  {
    const rk = await swieza()
    let q = rk.page
    let h = rk.handlers
    q.startUnit(0)
    await flush(); await flush()
    await suszW(q, h)
    await seriaW(q)
    await seriaW(q)
    q.onDestroy()
    h.zegary.forEach((z) => { z.zywy = false })
    let stworzone = 0
    let zapisy = 0
    const tworz = hmUI.createWidget
    hmUI.createWidget = (t, o) => {
      stworzone++
      const w = tworz(t, o)
      const sp = w.setProperty
      w.setProperty = function (p, v) { zapisy++; return sp.call(this, p, v) }
      return w
    }
    const r2 = loadPage(phone)
    r2.page.build()
    await flush(); await flush()
    hmUI.createWidget = tworz
    q = r2.page
    h = r2.handlers
    ok('trening wraca na ekran serii', q.state.view === VIEW.SETS && !!q.state.data, nazwa(q.state.view))
    ok('do pierwszego ekranu najwyzej 40 widgetow', stworzone <= 40, stworzone + ' widgetow')
    ok('i najwyzej 60 zapisow do nich', zapisy <= 60, zapisy + ' zapisow')
    ok('ekran czysty po starcie', ekranCzysty(q).length === 0, ekranCzysty(q).join('; '))
    // Gest, zanim sasiedzi zdazyli powstac w ciszy: ekran staje na miejscu, caly.
    jump(500)
    h.gesture(GESTURE_UP)
    ok('ekran czasu powstaje na gest', q.state.view === VIEW.STATS && !!q.w.statTime && q.w.statTime.visible,
      nazwa(q.state.view))
    ok('ekran czysty po gescie', ekranCzysty(q).length === 0, ekranCzysty(q).join('; '))
    jump(500)
    h.gesture(GESTURE_DOWN)
    for (let i = 0; i < 6; i++) {
      jump(1500)
      h.zegary.filter((z) => z.zywy && z.ms === 450).forEach((z) => { z.zywy = false; z.fn() })
      await flush()
    }
    ok('w ciszy powstaly ekran tetna i dziennik', !!q.w.heartValue && !!q.w.logTitle)
    ok('i stoja schowane', q.w.heartValue && !q.w.heartValue.visible && q.w.logTitle && !q.w.logTitle.visible)
    ok('ekran czysty po budowie w ciszy', ekranCzysty(q).length === 0, ekranCzysty(q).join('; '))
    // Kazdy ekran da sie zbudowac i kazdy stoi sam.
    if (typeof q.zbudujWszystko === 'function') q.zbudujWszystko()
    let wszystkieCzyste = true
    for (const k of Object.keys(VIEW)) {
      q.state.view = VIEW[k]
      q.applyVisibility()
      if (ekranCzysty(q).length) { wszystkieCzyste = false; console.log('       ' + k + ': ' + ekranCzysty(q).join('; ')) }
    }
    ok('po zbudowaniu wszystkich kazdy ekran stoi sam', wszystkieCzyste)
    q.state.view = VIEW.SETS
    q.applyVisibility()
    h.zegary.forEach((z) => { z.zywy = false })
  }

  section('Zapas i ciezar poprawione na telefonie docieraja na zegarek')
  // Suma kontrolna w potwierdzeniu liczyla tylko serie i powtorzenia. Zapas
  // wpisany w panelu przerwy na telefonie i poprawka ciezaru nie docieraly na
  // zegarek do konca treningu.
  {
    const rl = await swieza()
    const q = rl.page
    const h = rl.handlers
    q.startUnit(0)
    await flush(); await flush()
    await suszW(q, h)
    await seriaW(q)
    await suszW(q, h)
    phone.wpisy[1][0].rir = 2
    phone.wpisy[1][0].weight = 77.5
    jump(11000)
    await seriaW(q)
    await suszW(q, h)
    const pierwsza = wpisyEx(q, 1)[0] || {}
    ok('zapas z telefonu na zegarku', pierwsza.rir === 2, JSON.stringify(pierwsza))
    ok('ciezar z telefonu na zegarku', pierwsza.weight === 77.5, JSON.stringify(pierwsza))
    zgas(q, h)
  }

  section('Jednostka bez hantla i napis, ktory stoi')
  // Zgloszone 10.12: napis "26.8 kg / hantel · 8 pow." jezdzil w prawo
  // i w lewo. text_style.NONE znaczy na zegarku "przewijaj za dlugi tekst".
  {
    const r = await swieza()
    const q = r.page
    const h = r.handlers
    q.startUnit(0)
    await flush(); await flush()
    await suszW(q, h)
    q.state.data.exercises.forEach((e) => { e.unit = 'kg / hantel' })
    q.state.weight = 26.8
    q.state.reps = 8
    await seriaW(q)
    q.setRir(1)
    jump(3000)
    q.press()
    const napis = () => q.w.load.attrs.text
    ok('ekran serii: samo kg', /^26\.8 kg · \d+ pow\.$/.test(napis()), napis())
    ok('pole sie nie przewija', q.w.load.attrs.text_style === hmUI.text_style.ELLIPSIS, q.w.load.attrs.text_style)
    ok('zwykly napis duzym pismem', q.w.load.attrs.text_size === 21, String(q.w.load.attrs.text_size))
    q.showView(VIEW.EDIT)
    ok('edycja: samo KG', q.w.wLabel.attrs.text === 'CIĘŻAR · KG', q.w.wLabel.attrs.text)
    q.showView(VIEW.LOG)
    ok('dziennik: samo KG w naglowku', q.w.logHead[1].attrs.text === 'KG', q.w.logHead[1].attrs.text)
    ok('dziennik: samo kg w sumie', !/hantel/.test(q.w.logSub.attrs.text), q.w.logSub.attrs.text)
    q.w.logRows[0].onClick({})
    ok('poprawka: samo KG', q.state.view === VIEW.FIX && q.w.fixWLabel.attrs.text === 'KG', q.w.fixWLabel.attrs.text)
    ok('pytanie o skasowanie: samo kg', /^26\.8 kg x 8 powt\.$/.test(q.w.delSub.attrs.text), q.w.delSub.attrs.text)
    // Najdluzszy napis, z miara i bez niej: mniejsze pismo zamiast ucinania.
    q.showView(VIEW.SETS)
    const mierz = hmUI.getTextLayout
    hmUI.getTextLayout = (t, o) => ({ width: Math.ceil(String(t).length * o.text_size * 0.55), height: 30 })
    q.state.weight = 999.75
    q.state.reps = 99
    q.paintSets()
    ok('najdluzszy napis w calosci', napis() === '999.75 kg · 99 pow.' &&
      q.textWidth(napis(), q.w.load.attrs.text_size) <= 200, napis() + ' pismo ' + q.w.load.attrs.text_size)
    ok('mniejszym pismem', q.w.load.attrs.text_size === 18, String(q.w.load.attrs.text_size))
    const pisane = q.w.load.writes
    q.paintSets()
    ok('ten sam napis nie pisze drugi raz', q.w.load.writes === pisane)
    q.state.weight = 80
    q.state.reps = 8
    q.paintSets()
    ok('krotki wraca do duzego pisma', q.w.load.attrs.text_size === 21, String(q.w.load.attrs.text_size))
    hmUI.getTextLayout = mierz
    hmUI.brakPomiaru = true
    q.state.weight = 999.75
    q.state.reps = 99
    q.paintSets()
    ok('bez pomiaru tez sie miesci', q.textWidth(napis(), q.w.load.attrs.text_size) <= 200)
    hmUI.brakPomiaru = false
    zgas(q, h)
  }

  section('Luk przerwy: pol stopnia, polowa krokow')
  {
    const r = await swieza()
    const q = r.page
    const h = r.handlers
    q.startUnit(0)
    await flush(); await flush()
    q.current().restSec = 180
    jump(3000)
    q.state.phase = 'set'
    q.press()
    q.setRir(1)
    q.ostatniDotyk = 0
    let kroki = 0
    for (let i = 0; i < 2000; i++) {
      const z = q.lukTimer ? h.zegary[q.lukTimer - 1] : null
      if (!z || !z.zywy) break
      jump(z.ms)
      z.zywy = false
      z.fn()
      kroki++
    }
    ok('przerwa 180 s to najwyzej 720 krokow', kroki > 600 && kroki <= 720, kroki + ' krokow')
    ok('luk konczy na dwunastej', q.w.ring[1].attrs.end_angle === 270 && !q.w.ring[1].visible,
      JSON.stringify(q.w.ring[1].luk))
    zgas(q, h)
  }

  section('Nasluchy po zadaniu')
  // Zmierzone 10.12: 50 zadan bez odpowiedzi zostawialo 50 nasluchow,
  // a 50 nieudanych wyslan - 100.
  {
    const m = loadMessage()
    m.builder.connect()
    await flush(); await flush()
    const odp = await m.builder.request({ method: 'SET' })
    ok('udane zadanie dostaje odpowiedz', !!odp && odp.ok === true, JSON.stringify(odp))
    ok('i nie zostawia nasluchow', m.nasluchy() === 0, String(m.nasluchy()))
    m.budziki()
    m.tryb = 'glucha'
    let odrzucone = 0
    for (let i = 0; i < 50; i++) m.builder.request({ i: i }).catch(() => { odrzucone++ })
    await flush()
    m.budziki()
    await flush()
    ok('50 bez odpowiedzi - wszystkie odrzucone', odrzucone === 50, String(odrzucone))
    ok('i zero nasluchow', m.nasluchy() === 0, String(m.nasluchy()))
    m.tryb = 'zerwany'
    odrzucone = 0
    for (let i = 0; i < 50; i++) await m.builder.request({ i: i }).catch(() => { odrzucone++ })
    ok('50 nieudanych wyslan - wszystkie odrzucone', odrzucone === 50, String(odrzucone))
    ok('tez zero nasluchow', m.nasluchy() === 0, String(m.nasluchy()))
    // Blad polaczenia odrzuca wszystkie czekajace, nie co drugie.
    m.tryb = 'glucha'
    odrzucone = 0
    for (let i = 0; i < 4; i++) m.builder.request({ i: i }).catch(() => { odrzucone++ })
    await flush(); await flush()
    m.builder.emit('error', new Error('zerwane'))
    await flush()
    ok('blad odrzuca kazde czekajace zadanie', odrzucone === 4, String(odrzucone))
    m.budziki()
    ok('i po nim zero nasluchow', m.nasluchy() === 0, String(m.nasluchy()))
  }

  // 16.12 zegarek wstal, gdy Zepp nie dzialal, i 26 polecen czekalo, dopoki
  // ktos nie otworzyl aplikacji od nowa.
  const mija = async (n) => { for (let i = 0; i < (n || 4); i++) await flush() }
  // Jedna proba, ktora nie dostaje odpowiedzi i wygasa po osmiu sekundach.
  const nieudana = async (m) => {
    let blad = null
    m.builder.request({ method: 'SET' }, { timeout: 8000 }).catch((e) => { blad = e || true })
    await mija()
    m.budziki(1500)
    await mija()
    jump(8000)
    m.budziki(8000)
    await mija()
    return blad
  }
  const udana = async (m) => {
    let odp = null
    m.builder.request({ method: 'SET' }, { timeout: 8000 }).then((o) => { odp = o }, () => {})
    await mija()
    return !!odp && odp.ok === true
  }
  const polacz = (m) => {
    try { m.builder.connect(); return true } catch (e) { return false }
  }

  section('Powitanie po starcie bez Bluetooth')
  {
    const m = loadMessage()
    m.tryb = 'zerwany'
    ok('start bez Bluetooth nie rzuca wyjatku', polacz(m))
    ok('proba bez Bluetooth konczy sie bledem', !!(await nieudana(m)))
    m.tryb = 'ok'
    jump(5000)
    ok('po powrocie Bluetooth nastepna proba przechodzi', await udana(m))
    ok('wystarczylo jedno powitanie', m.powitania === 1, String(m.powitania))
  }
  {
    const m = loadMessage()
    m.tryb = 'milczy'
    polacz(m)
    ok('proba przy niedzialajacym Zepp wygasa', !!(await nieudana(m)))
    m.tryb = 'ok'
    jump(5000)
    ok('Zepp wstaje i nastepna proba przechodzi', await udana(m))
  }

  {
    const m = loadMessage()
    polacz(m)
    let przeszlo = 0
    for (let i = 0; i < 20; i++) {
      if (await udana(m)) przeszlo++
      jump(120000)
    }
    ok('zwykly trening: wszystko przechodzi na jednym powitaniu',
      przeszlo === 20 && m.powitania === 1 && m.zadania === 20,
      przeszlo + ' / ' + m.powitania + ' / ' + m.zadania)
  }

  section('Stare proby nie leca po powitaniu')
  {
    const m = loadMessage()
    m.tryb = 'milczy'
    polacz(m)
    let wygasle = 0
    for (let i = 0; i < 10; i++) {
      if (await nieudana(m)) wygasle++
      jump(15000)
    }
    ok('dziesiec prob wygasa, choc powitania nie bylo', wygasle === 10, String(wygasle))
    m.tryb = 'ok'
    m.zadania = 0
    ok('biezaca proba przechodzi', await udana(m))
    ok('i tylko ona idzie w eter', m.zadania === 1, m.zadania + ' ramek')
    m.budziki()
    await mija()
    ok('po starych nie zostaje zaden nasluch', m.nasluchy() === 0, String(m.nasluchy()))
  }

  section('Zepp wstaje z innym portem')
  {
    const m = loadMessage()
    polacz(m)
    await mija()
    ok('najpierw dziala', await udana(m))
    m.port = 78
    ok('zadanie na stary port wygasa', !!(await nieudana(m)))
    jump(5000)
    ok('nastepne trafia na nowy', await udana(m))
    // Zepp, ktory na drugie powitanie nie odpowiada, ale slucha dalej.
    m.tryb = 'glucha'
    await nieudana(m)
    m.tryb = 'ok'
    m.bezDrugiego = true
    jump(5000)
    let odp = null
    m.builder.request({ method: 'SET' }, { timeout: 8000 }).then((o) => { odp = o }, () => {})
    await mija()
    m.budziki(1500)
    await mija()
    ok('bez odpowiedzi na powitanie proba idzie starym portem', !!odp && odp.ok === true)
    const powitania = m.powitania
    ok('i polaczenie znow jest pewne', await udana(m) && m.powitania === powitania)
  }
  {
    // Odpowiedz na zadanie w drodze, gdy inne wlasnie wygaslo.
    const m = loadMessage()
    polacz(m)
    await mija()
    m.tryb = 'glucha'
    let odp = null
    m.builder.request({ method: 'STATE' }, { timeout: 60000 }).then((o) => { odp = o }, () => {})
    await mija()
    ok('zadanie czeka na odpowiedz', m.wDrodze.length === 1)
    await nieudana(m)
    m.wDrodze[0]()
    await mija()
    ok('odpowiedz w drodze dochodzi mimo zerwanego uscisku', !!odp && odp.ok === true)
  }

  section('Powrot Bluetooth nie czeka na odstep')
  {
    const { page: q, handlers: h } = await swieza()
    q.startUnit(0)
    await mija()
    await suszW(q, h)
    phone.setGlucha(true)
    await seriaW(q)
    q.ostatniDotyk = 0
    for (let i = 0; i < 4; i++) { q.draining = false; q.niePoszlo() }
    ok('odstep urosl do 15 s', q.drainWait === 15000, String(q.drainWait))
    const przed = h.zadania
    phone.bt = false
    q.pilnujPowrotu()
    await mija()
    ok('bez Bluetooth nic nie rusza', h.zadania === przed, (h.zadania - przed) + ' zadan')
    phone.setGlucha(false)
    phone.bt = true
    // Przez zegar sekundowy strony, nie wprost - to on ma zauwazyc powrot.
    const zegar = h.zegary[q.clockTimer - 1]
    jump(1000)
    zegar.zywy = false
    zegar.fn()
    await mija()
    ok('powrot Bluetooth wysyla od razu', h.zadania > przed && !(q.state.outbox || []).length, kolejka(q))
    const pytania = h.pytaniaBt
    for (let i = 0; i < 20; i++) q.pilnujPowrotu()
    ok('przy pustej kolejce o Bluetooth nikt nie pyta', h.pytaniaBt === pytania)
    ok('i zadna proba nie jest umowiona', !q.drainTimer)
    zgas(q, h)
  }

  section('Zaleglosc po powrocie')
  // Caly trening bez Zepp, na prawdziwym message.js.
  {
    const m = loadMessage()
    m.builder.chunkSize = 1e6
    m.odpowiedz = (req) => ({ data: phone.request(req) })
    const zapisane = () => Object.keys(phone.wpisy).reduce((n, k) => n + phone.wpisy[k].length, 0)
    m.tryb = 'milczy'
    const r0 = await swieza()
    const q = r0.page
    const h = r0.handlers
    polacz(m)
    phone.most = m
    q.startUnit(0)
    await mija()
    const wKolejce = () => (q.state.outbox || []).length
    // Plan z palca (trzy cwiczenia po dwie serie), potem dodatkowe do 26 polecen.
    for (let i = 0; i < 6; i++) await seriaW(q)
    const wzor = (q.state.outbox || []).filter((x) => x.m === 'SET').pop().p
    for (let i = 0; i < 18; i++) {
      jump(60000)
      q.queue('SET', {
        exerciseId: wzor.exerciseId, weight: wzor.weight, reps: wzor.reps, doneAt: Date.now()
      })
    }
    q.finishWorkout()
    await mija()
    const sety = (q.state.outbox || []).filter((x) => x.m === 'SET').length
    ok('zaleglosc stoi w kolejce', wKolejce() === 26 && sety === 24, wKolejce() + ': ' + kolejka(q))
    for (let i = 0; i < 4; i++) {
      jump(8000)
      m.budziki()
      h.zegary.filter((z) => z.zywy && z.ms >= 5000).forEach((z) => { z.zywy = false; z.fn() })
      await mija()
    }
    ok('bez Zepp nic nie ginie', wKolejce() === 26, kolejka(q))
    m.tryb = 'ok'
    for (let i = 0; i < 4 && wKolejce(); i++) {
      jump(15000)
      m.budziki()
      h.zegary.filter((z) => z.zywy && z.ms >= 5000).forEach((z) => { z.zywy = false; z.fn() })
      await mija(12)
    }
    ok('po powrocie Zepp kolejka pusta, bez restartu aplikacji', !wKolejce(), kolejka(q))
    ok('telefon ma kazda serie raz', zapisane() === 24, String(zapisane()))
    phone.most = null
    zgas(q, h)
  }

  section('Slad po awarii')
  // 9.12 aplikacja zniknela w srodku przysiadow i nie zostalo po tym nic.
  {
    // Chwila ciszy: zapis stanu i wysylka sladu, kazde na swoim zegarze.
    const cisza2 = async (q, h) => {
      for (let i = 0; i < 6; i++) {
        jump(1600)
        h.zegary.filter((z) => z.zywy && (z.ms === 350 || z.ms === 1500)).forEach((z) => { z.zywy = false; z.fn() })
        await flush(); await flush()
        await suszW(q, h)
      }
    }
    const wTreningu = async () => {
      const r = await swieza()
      phone.slady = []
      r.page.startUnit(0)
      await flush(); await flush()
      await suszW(r.page, r.handlers)
      await seriaW(r.page)
      await cisza2(r.page, r.handlers)
      return r
    }
    const wstan = async () => {
      const r = loadPage(phone)
      r.page.build()
      await flush(); await flush(); await flush()
      return r
    }

    let r = await wTreningu()
    ok('zwykly start nie zostawia sladu', phone.slady.length === 0, phone.slady.join(' / '))
    jump(67 * 60000)
    r.page.rememberNow()
    zgas(r.page, r.handlers)
    jump(4000)
    r = await wstan()
    await cisza2(r.page, r.handlers)
    ok('ubicie bez pozegnania to jeden wpis', phone.slady.length === 1, phone.slady.join(' / '))
    const wpis = phone.slady[0] || ''
    ok('wpis mowi: awaria', /^awaria, /.test(wpis), wpis)
    ok('z czasem pracy', /chodziła 6[78] min/.test(wpis), wpis)
    ok('z ekranem, faza i cwiczeniem', /ekran serie, przerwa, ćwiczenie 1 z 3/.test(wpis), wpis)
    ok('i bez klawisza', /bez klawisza$/.test(wpis), wpis)
    ok('wpis znika z zegarka po dotarciu', JSON.parse(LocalStorage.dane['gymbro-trace']).lista.length === 0)
    ok('trening trwa dalej', r.page.state.view === VIEW.SETS && wpisyEx(r.page, 1).length === 1)

    // Druga awaria pod rzad to drugi wpis, nie powtorka pierwszego.
    zgas(r.page, r.handlers)
    jump(5000)
    r = await wstan()
    await cisza2(r.page, r.handlers)
    ok('druga awaria to drugi wpis', phone.slady.length === 2 && phone.slady[0] !== phone.slady[1],
      phone.slady.join(' / '))

    // Pozegnanie ([onDestroy]) to wyjscie.
    r.page.onDestroy()
    zgas(r.page, r.handlers)
    r = await wstan()
    await cisza2(r.page, r.handlers)
    ok('zamkniecie strony to wyjscie', /^wyjście, /.test(phone.slady[2] || ''), phone.slady[2])
    zgas(r.page, r.handlers)

    section('Wyjscie klawiszem domowym')
    r = await wTreningu()
    LICZNIK.klucze = {}
    const oddany = r.handlers.key(KEY_HOME, 'press')
    r.handlers.key(KEY_HOME, KEY_EVENT_CLICK)
    ok('klawisz domowy dalej idzie do systemu', oddany === false)
    ok('i zapisuje sie od razu, raz', LICZNIK.klucze['session'] === 1, JSON.stringify(LICZNIK.klucze))
    // System ubija bez onDestroy - zostaje tylko zapis z klawisza.
    zgas(r.page, r.handlers)
    jump(20000)
    r = await wstan()
    await cisza2(r.page, r.handlers)
    ok('to wyjscie, nie awaria', phone.slady.length === 1 && /^wyjście, .*klawisz domowy$/.test(phone.slady[0]),
      phone.slady.join(' / '))
    // Klawisz domowy sprzed pol godziny nie tlumaczy awarii.
    r.handlers.key(KEY_HOME, KEY_EVENT_CLICK)
    jump(30 * 60000)
    r.page.rememberNow()
    zgas(r.page, r.handlers)
    r = await wstan()
    await cisza2(r.page, r.handlers)
    ok('dawny klawisz domowy nie tlumaczy awarii', /^awaria, /.test(phone.slady[1] || ''), phone.slady[1])
    zgas(r.page, r.handlers)

    section('Bez treningu nie ma sladu')
    r = await wTreningu()
    r.page.finishWorkout()
    await flush(); await flush()
    await suszW(r.page, r.handlers)
    zgas(r.page, r.handlers)
    r = await wstan()
    await cisza2(r.page, r.handlers)
    ok('po zakonczonym treningu cisza', phone.slady.length === 0, phone.slady.join(' / '))
    zgas(r.page, r.handlers)
    r = await wstan()
    await cisza2(r.page, r.handlers)
    ok('na wyborze jednostki cisza', phone.slady.length === 0 && r.page.state.view === VIEW.START,
      phone.slady.join(' / '))
    zgas(r.page, r.handlers)

    section('Slad bez lacznosci i na starym telefonie')
    r = await wTreningu()
    zgas(r.page, r.handlers)
    phone.mostPadl = true
    r = await wstan()
    await cisza2(r.page, r.handlers)
    await seriaW(r.page)
    ok('bez lacznosci wpis czeka w zegarku', phone.slady.length === 0 &&
      JSON.parse(LocalStorage.dane['gymbro-trace']).lista.length === 1)
    ok('i nie siedzi w kolejce treningu', !(r.page.state.outbox || []).some((x) => x.m === 'TRACE'), kolejka(r.page))
    phone.mostPadl = false
    for (let i = 0; i < 4; i++) {
      r.handlers.zegary.filter((z) => z.zywy && z.ms >= 5000).forEach((z) => { z.zywy = false; z.fn() })
      await flush(); await flush()
      await cisza2(r.page, r.handlers)
    }
    ok('po powrocie dojezdza raz', phone.slady.length === 1, phone.slady.join(' / '))
    ok('serie bez zmian', wpisyEx(r.page, 1).length === 2 && (phone.wpisy[1] || []).length === 2,
      wpisyEx(r.page, 1).length + ' / ' + (phone.wpisy[1] || []).length)
    phone.bezSladow = true
    zgas(r.page, r.handlers)
    r = await wstan()
    await cisza2(r.page, r.handlers)
    ok('stary telefon: wpis znika, a nie wraca w kolko', JSON.parse(LocalStorage.dane['gymbro-trace']).lista.length === 0)
    ok('i nie jest odmowa treningu', !r.page.state.odrzucone, String(r.page.state.odrzucone))
    phone.bezSladow = false
    zgas(r.page, r.handlers)

    section('Wyjatek nie przerywa treningu')
    r = await wTreningu()
    const q = r.page
    const h = r.handlers
    q.zanotujBlad = h.prawdziwyBlad
    const wybuch = (co) => () => { throw new Error('proba ' + co) }
    const bezWyjatku = (fn) => { try { return [true, fn()] } catch (e) { return [false, e.message] } }
    const podmien = (nazwaM, co, fn) => {
      const stara = q[nazwaM]
      q[nazwaM] = wybuch(co)
      const w = bezWyjatku(fn)
      q[nazwaM] = stara
      return w
    }
    jump(1000)
    let w = podmien('paintWallClock', 'zegar', () => {
      for (let i = 0; i < 3; i++) {
        const z = h.zegary[q.clockTimer - 1]
        z.zywy = false
        z.fn()
      }
    })
    ok('zegar przezywa i tyka dalej', w[0] && h.zegary[q.clockTimer - 1].zywy, String(w[1]))
    w = podmien('showView', 'gest', () => h.gesture(GESTURE_LEFT))
    ok('gest po bledzie nie idzie do systemu', w[0] && w[1] === true, String(w[1]))
    w = podmien('sideButton', 'klawisz', () => h.key(KEY_SHORTCUT, KEY_EVENT_CLICK))
    ok('klawisz po bledzie nie idzie do systemu', w[0] && w[1] === true, String(w[1]))
    jump(1000)
    w = podmien('move', 'przycisk', () => q.w.next.onClick())
    ok('przycisk przezywa', w[0], String(w[1]))
    const bledy = JSON.parse(LocalStorage.dane['gymbro-trace']).lista
    ok('kazdy blad zapisany raz, z miejscem i trescia', bledy.length === 4 &&
      ['zegar: proba zegar', 'gest: proba gest', 'klawisz: proba klawisz', 'przycisk ›: proba przycisk']
        .every((t) => bledy.some((b) => b.indexOf(t) > 0)), bledy.join(' / '))
    ok('wpis miesci sie w limicie', bledy.every((b) => b.length <= 500))
    await seriaW(q)
    await cisza2(q, h)
    ok('trening idzie dalej', (phone.wpisy[1] || []).length === 2, JSON.stringify(phone.wpisy[1]))
    ok('bledy dojechaly na telefon', phone.slady.length === 4, String(phone.slady.length))
    zgas(q, h)
  }

  section('Most do telefonu przekazuje parametry')
  // Zgloszone 02.11: podany zapas wracal jako "nie podano". Dwa polecenia
  // siegaly w usludze towarzyszacej po gola nazwe `params` zamiast
  // `request.params`. Modul chodzi w trybie scislym, wiec bylo to odwolanie
  // do nieistniejacej zmiennej - wyjatek leciał prosto w `catch`, zegarek
  // dostawal "Otworz GymBro na telefonie" i kasowal polecenie z kolejki.
  // Reszta scenariuszy tego nie lapie, bo udaje telefon od razu za mostem.
  const most = loadSide()
  const polecenia = [
    ['SET', { exerciseId: 1, weight: 60, reps: 8, cid: 'c1' }],
    ['RIR', { exerciseId: 1, rir: 2, cid: 'c2' }],
    ['DELETE', { setId: 7, cid: 'c3' }],
    ['UNDO', { exerciseId: 1, cid: 'c4' }],
    ['EDIT', { setId: 7, reps: 9, cid: 'c5' }],
    ['START', { planId: 1, localId: 'w1', cid: 'c6' }],
    // Te trzy szly z pustym cialem: bez sesji, znacznika i godziny konca.
    ['PAUSE', { sid: '101', cid: 'c7' }],
    ['RESUME', { sid: '101', cid: 'c8' }],
    ['FINISH', { endedAt: 123456, sid: '101', cid: 'c9' }],
    ['BATCH', { lite: 1, items: [{ m: 'SET', p: { exerciseId: 1, cid: 'c10' } }] }],
    ['TRACE', { text: 'awaria, chodziła 67 min' }]
  ]
  for (let i = 0; i < polecenia.length; i++) {
    const metoda = polecenia[i][0]
    const parametry = polecenia[i][1]
    most.wyslane.length = 0
    const odpowiedz = await most.zadaj(metoda, parametry)
    const zadanie = most.wyslane[0]
    ok(metoda + ': parametry docieraja do telefonu',
      !!zadanie && zadanie.body === JSON.stringify(parametry),
      JSON.stringify((odpowiedz || {}).data) + ' / ' + (zadanie && zadanie.body))
  }

  section('Most odroznia odmowe od awarii')
  // Odmowa telefonu dotyczy jednego polecenia; awaria po drodze - nie,
  // i wtedy polecenie musi zostac w kolejce zegarka.
  const zeStatusem = (status, cialo) => loadSide(() => ({ status: status, body: JSON.stringify(cialo) }))
  let odp = await zeStatusem(404, { error: 'nie ma takiej serii' }).zadaj('EDIT', { setId: 9 })
  ok('404 to odmowa', odp && odp.data && odp.data.reject === true && !odp.data.retry, JSON.stringify(odp))
  odp = await zeStatusem(500, { error: 'blad wewnetrzny' }).zadaj('SET', { exerciseId: 1 })
  ok('500 to awaria - ponowic', odp && odp.data && odp.data.retry === true, JSON.stringify(odp))
  odp = await zeStatusem(401, {}).zadaj('SET', { exerciseId: 1 })
  ok('zly token - ponowic, nie wyrzucac', odp && odp.data && odp.data.retry === true, JSON.stringify(odp))
  odp = await loadSide(() => { throw new Error('ECONNREFUSED') }).zadaj('SET', { exerciseId: 1 })
  ok('nikt nie slucha - ponowic', odp && odp.data && odp.data.retry === true, JSON.stringify(odp))
  odp = await zeStatusem(200, { active: true }).zadaj('SET', { exerciseId: 1 })
  ok('udane bez zadnej flagi', odp && odp.data && !odp.data.retry && !odp.data.reject, JSON.stringify(odp))
  // Odpowiedz bez kodu szla dalej jako sukces z pustym cialem - zegarek
  // skreslal wtedy polecenie z kolejki, choc nie wiadomo, czy cos sie wykonalo.
  odp = await loadSide(() => ({ body: '{}' })).zadaj('SET', { exerciseId: 1 })
  ok('odpowiedz bez kodu - ponowic', odp && odp.data && odp.data.retry === true, JSON.stringify(odp))
  odp = await loadSide(() => undefined).zadaj('SET', { exerciseId: 1 })
  ok('brak odpowiedzi - ponowic', odp && odp.data && odp.data.retry === true, JSON.stringify(odp))
  odp = await zeStatusem(401, {}).zadaj('STATE', {})
  ok('zly token mowi o tokenie', odp && odp.data && /token/i.test(odp.data.error || ''),
    JSON.stringify(odp))

  section('Most: skrot listy jednostek')
  const mostJ = loadSide()
  mostJ.wyslane.length = 0
  await mostJ.zadaj('UNITS', { v: 'ab12' })
  ok('skrot jedzie w adresie', mostJ.wyslane[0] && /\/units\?v=ab12$/.test(mostJ.wyslane[0].url),
    mostJ.wyslane[0] && mostJ.wyslane[0].url)
  ok('pytanie o jednostki bez ciala', mostJ.wyslane[0] && mostJ.wyslane[0].body === undefined)
  mostJ.wyslane.length = 0
  await mostJ.zadaj('UNITS', { v: 'ab12', order: 1 })
  ok('i prosba o kolejnosc tez', mostJ.wyslane[0] && /\/units\?v=ab12&order=1$/.test(mostJ.wyslane[0].url),
    mostJ.wyslane[0] && mostJ.wyslane[0].url)
  mostJ.wyslane.length = 0
  await mostJ.zadaj('UNITS', {})
  ok('bez skrotu goly adres', mostJ.wyslane[0] && /\/units$/.test(mostJ.wyslane[0].url),
    mostJ.wyslane[0] && mostJ.wyslane[0].url)
  odp = await mostJ.zadaj('WEIGHT', { exerciseId: 1, from: 60, dir: 1 })
  ok('martwe WEIGHT juz nie istnieje', odp && odp.data && odp.data.error === 'nieznane zadanie',
    JSON.stringify(odp))

  console.log('\n' + (failures === 0
    ? 'Wszystko przeszlo: ' + checks + ' sprawdzen.'
    : failures + ' z ' + checks + ' sprawdzen nie przeszlo.'))
  process.exit(failures === 0 ? 0 : 1)
}

// Wczytany przez require (tools/zrzuty.js) oddaje zaslepki zamiast puszczac
// scenariusze - obrazki do README rysuja sie z tej samej strony co testy.
if (require.main === module) {
  main().catch((e) => {
    console.error('\nHarness wywalil sie: ' + (e && e.stack ? e.stack : e))
    process.exit(2)
  })
}

module.exports = { hmUI, makePhone, loadPage, flush, jump, puscWysylke, VIEW, LocalStorage, ekranCzysty, KLIKI }
