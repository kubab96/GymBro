/*
 * Losowe scenariusze dla zegarka - tysiące treningów, których nikt nie
 * wymyślił.
 *
 * check.js przechodzi scenariusze, które ktoś przewidział. Ten skrypt bierze
 * prawdziwy `page/index.js` na tych samych zaślepkach i każe mu przeżyć
 * losowy ciąg zdarzeń: palec (przycisk, pole, gest, klawisz), czas (od ułamka
 * sekundy do kilku godzin), restart strony po zgaszeniu ekranu, twarde ubicie
 * bez onDestroy, telefon głuchy, most bez GymBro, zgubiona odpowiedź, restart
 * usługi pilota (pamięć powtórek ginie), trening zakończony albo zaczęty na
 * telefonie. Telefon jest tu wierną kopią WatchApi - z sesjami, znacznikami
 * zegarka, pamięcią powtórek, szukaniem serii po godzinie zapisu,
 * porzucaniem po ośmiu godzinach i domykaniem porzuconych przy nowym starcie.
 *
 * Po każdym kroku pilnuje tego, co musi być zawsze prawdą: na ekranie stoi
 * dokładnie jeden widok, licznik zgadza się z dziennikiem, kolejka nie ma
 * powtórek i nie puchnie, nic nie rzuca wyjątkiem. Na koniec telefon wraca,
 * kolejka dojeżdża i telefon ma mieć dokładnie to, co pokazywał zegarek -
 * w chwili zakończenia albo na końcu przebiegu.
 *
 * Tak wyszły 30.11 serie liczone podwójnie, trening wskrzeszany po
 * zakończeniu bez łączności, łuk przerwy na pytaniu o wznowienie i duble
 * na telefonie po restarcie usługi pilota.
 *
 * Uruchomienie: node tools/fuzz.js [pierwszy] [ile] [kroków]
 *   domyślnie 200 przebiegów po 140 kroków od ziarna 1, około minuty.
 *   STARY_TEL=1 - telefon sprzed godziny zapisu w seriach (WatchApi przed
 *   30.11): wychodzą wtedy z definicji serie liczone podwójnie po zgubionej
 *   odpowiedzi i duble na telefonie po restarcie usługi pilota - to one
 *   wymagają nowej wersji telefonu, zegarek sam ich nie usunie.
 *   SLAD=plik - pełny ślad pierwszego przebiegu z każdym rodzajem błędu.
 *
 * Przebieg jest powtarzalny po ziarnie tylko w obrębie jednego uruchomienia:
 * zegar zaślepek płynie dalej między przebiegami. Błąd znaleziony w serii
 * odtwarza się więc tą samą serią, nie samym ziarnem.
 */

const fs = require('fs')
const path = require('path')
// Ścieżka składana - patrz komentarz w tools/zrzuty.js (rollup w zeus build).
const h = require(path.join(__dirname, 'check.js'))
const { loadPage, flush, jump, LocalStorage, ekranCzysty } = h

// Ta sama granica co STALE_AFTER_MS na zegarku i StaleSession na telefonie.
const STALE = 8 * 3600000
const STARY_TEL = process.env.STARY_TEL === '1'

function rng(seed) {
  let a = seed >>> 0
  return () => {
    a |= 0
    a = a + 0x6D2B79F5 | 0
    let t = Math.imul(a ^ a >>> 15, 1 | a)
    t = t + Math.imul(t ^ t >>> 7, 61 | t) ^ t
    return ((t ^ t >>> 14) >>> 0) / 4294967296
  }
}

// ---- Telefon jak WatchApi -------------------------------------------------

/**
 * Kopia WatchApi z SessionRepository: tyle, ile zegarek może zobaczyć.
 *
 * Zaślepka z check.js ma jedną sesję o stałym numerze i nie zna porzucania
 * treningów - na niej wielu błędów z kilkoma treningami po kolei nie dało się
 * odtworzyć.
 */
function makePhone() {
  const CW = {
    1: { name: 'Przysiad ze sztanga', weight: 80, reps: 8, restSec: 120 },
    2: { name: 'Wyciskanie sztangi lezac', weight: 70, reps: 10, restSec: 90 },
    3: { name: 'Wyciskanie hantli nad glowa w siadzie z oparciem', weight: 20, reps: 10, restSec: 60 },
    4: { name: 'Martwy ciag', weight: 120, reps: 5, restSec: 180 },
    5: { name: 'Wioslowanie', weight: 60, reps: 10, restSec: 90 },
    6: { name: 'Podciaganie', weight: 0, reps: 8, restSec: 90, bezCiezaru: true }
  }
  const PLANY = {
    1: { name: 'A - sztanga', items: [[1, 3], [2, 2], [3, 2]] },
    2: { name: 'B - hantle', items: [[4, 2], [5, 3]] },
    3: { name: 'C - wyciagi', items: [[1, 2], [6, 2]] }
  }
  const P = {
    sessions: [], nextId: 101, nextSet: 1, seen: new Map(), odmowy: [], slady: [],
    // Sesje skasowane jako puste - patrz [run], znany przypadek.
    skasowane: {},
    glucha: false, mostPadl: false, gubiOdpowiedz: false, wstrzymane: false, zatrzymane: []
  }
  const now = () => Date.now()
  // Kolejnosc z powtorka pod rzad: przy A, A sama data ostatniego treningu
  // nie mowi, ktore A wlasnie zrobiono.
  P.order = [1, 1, 2, 3]
  P.orderFrom = now()
  P.orderStart = 0
  const lastSetAt = (s) => s.sets.length ? Math.max(...s.sets.map((x) => x.doneAt)) : null
  const skasuj = (s) => {
    P.skasowane[s.id] = true
    P.sessions.splice(P.sessions.indexOf(s), 1)
  }
  // SessionRepository.active z StaleSession.verdict.
  P.active = () => {
    const s = P.sessions.filter((x) => x.endedAt == null).sort((a, b) => b.startedAt - a.startedAt)[0]
    if (!s) return null
    if (now() - s.startedAt < STALE) return s
    const last = lastSetAt(s)
    if (last == null) {
      if (s.localId) s.endedAt = s.startedAt
      else skasuj(s)
    } else s.endedAt = Math.max(last, s.startedAt)
    return null
  }
  P.byLocalId = (lid) => P.sessions.find((s) => s.localId === lid) || null
  P.byId = (id) => P.sessions.find((s) => s.id === id) || null
  P.sesja = (p) => {
    const sid = p.sid !== undefined && p.sid !== null ? String(p.sid) : ''
    if (!sid) return P.active()
    const l = P.byLocalId(sid)
    if (l) return l
    if (/^\d+$/.test(sid)) return P.byId(Number(sid))
    return null
  }
  P.setIdOf = (p, s) => {
    if (p.setId > 0) return p.setId
    if (!p.ref) return 0
    const z = P.seen.get(p.ref)
    if (z > 0) return z
    if (!(p.doneAt > 0)) return 0
    const t = s.sets.find((x) => x.doneAt === p.doneAt && (!(p.exerciseId > 0) || x.exerciseId === p.exerciseId))
    return t ? t.id : 0
  }
  const finishedAll = () => {
    const out = {}
    P.sessions.forEach((s) => {
      if (s.endedAt != null && s.planId) out[s.planId] = Math.max(out[s.planId] || 0, s.startedAt)
    })
    return out
  }
  // UnitOrder.place razem z zapytaniem z ProgramRepository.order.
  P.place = () => {
    const n = P.order.length
    let at = P.orderStart
    const counted = []
    P.sessions.filter((s) => s.endedAt != null && s.startedAt >= P.orderFrom && s.sets.length)
      .sort((a, b) => a.startedAt - b.startedAt)
      .forEach((s) => {
        if (P.order.indexOf(s.planId) < 0) return
        counted.push(s.localId || String(s.id))
        for (let i = 0; i < n; i++) {
          if (P.order[(at + i) % n] === s.planId) { at = (at + i + 1) % n; return }
        }
      })
    return { pos: at, counted: counted.slice(-30) }
  }
  P.nextPlanId = () => {
    if (!STARY_TEL) return P.order[P.place().pos]
    const last = finishedAll()
    let best = null
    Object.keys(PLANY).map(Number).forEach((id) => {
      const v = last[id] === undefined ? -Infinity : last[id]
      if (best === null || v < best.v) best = { id, v }
    })
    return best ? best.id : null
  }
  P.nextUnit = () => { const id = P.nextPlanId(); return id ? { id, name: PLANY[id].name } : {} }
  const ladder = (w) => {
    const o = []
    for (let i = -6; i <= 6; i++) {
      const v = Math.round((w + i * 2.5) * 100) / 100
      if (v >= 0) o.push(v)
    }
    return o
  }
  const states = (s) => {
    const plan = PLANY[s.planId]
    if (!plan) return null
    return plan.items.map(([exId, sets]) => {
      const c = CW[exId]
      const done = s.sets.filter((x) => x.exerciseId === exId)
      const last = done[done.length - 1]
      return {
        exId, sets, c, done,
        nextWeight: c.bezCiezaru ? 0 : (last ? last.weight : c.weight),
        nextReps: last ? last.reps : c.reps
      }
    })
  }
  const entries = (st) => st.done.map((x) => {
    const e = { id: x.id, weight: x.weight, reps: x.reps, rir: x.rir == null ? -1 : x.rir, warmup: false }
    if (!STARY_TEL) e.doneAt = x.doneAt
    return e
  })
  const exJson = (sts, lite) => sts.map((st) => {
    const base = {
      id: st.exId, name: st.c.name, done: st.done.length, sets: st.sets,
      weight: st.nextWeight, reps: st.nextReps, entries: entries(st),
      restSec: st.c.restSec, hasWeight: !st.c.bezCiezaru, unit: 'kg'
    }
    if (lite) return base
    return Object.assign(base, {
      repsFrom: st.c.reps, repsTo: st.c.reps + 2, step: 2.5,
      ladder: st.c.bezCiezaru ? [] : ladder(st.nextWeight),
      atMin: !!st.c.bezCiezaru, atMax: !!st.c.bezCiezaru
    })
  })
  const ZONES = { max: 187, easy: 112, aerobic: 131, tempo: 150, anaerobic: 168 }
  const BURN = { k0: -6.1, k1: 0.116 }
  P.state = (lite) => {
    const s = P.active()
    if (!s) return { active: false, next: P.nextUnit() }
    const sts = states(s)
    if (!sts) return { active: true, plan: '', exercises: [] }
    let current = sts.findIndex((x) => x.done.length < x.sets)
    if (current < 0) current = sts.length - 1
    const done = s.sets
    const out = {
      active: true, sessionId: s.id, localId: s.localId || '', plan: PLANY[s.planId].name,
      planId: s.planId || 0, next: P.nextUnit(),
      elapsedMin: Math.floor((now() - s.startedAt) / 60000),
      elapsedSec: Math.floor((now() - s.startedAt) / 1000),
      paused: !!s.paused, current,
      totals: {
        sets: done.length, reps: done.reduce((n, x) => n + x.reps, 0),
        tonnage: done.reduce((n, x) => n + x.weight * x.reps, 0),
        complete: sts.every((x) => x.done.length >= x.sets)
      },
      exercises: exJson(sts, lite)
    }
    if (!lite) { out.hrZones = ZONES; out.burn = BURN }
    return out
  }
  P.ack = () => {
    const s = P.active()
    if (!s) return { ok: true, active: false, next: P.nextUnit() }
    const a = {
      ok: true, ack: true, active: true, sessionId: s.id, localId: s.localId || '',
      sets: s.sets.length, reps: s.sets.reduce((n, x) => n + x.reps, 0), paused: !!s.paused
    }
    if (!STARY_TEL) {
      a.kg = s.sets.reduce((n, x) => n + Math.round(x.weight * 100), 0)
      a.rirs = s.sets.reduce((n, x) => n + (x.rir == null ? -1 : x.rir), 0)
    }
    return a
  }
  let lekki = false
  let cichy = false
  let potw = false
  let nowaSeria = 0
  const stan = () => cichy ? { ok: true } : potw ? P.ack() : P.state(lekki)
  const err = (status, error) => ({ status, body: { error } })
  const ok = (body) => ({ status: 200, body })
  const unitsJson = (zKolejnoscia) => {
    const last = finishedAll()
    const next = P.nextPlanId()
    const m = P.place()
    const ids = STARY_TEL ? Object.keys(PLANY).map(Number)
      : P.order.map((_, i) => P.order[(m.pos + i) % P.order.length]).filter((id, i, a) => a.indexOf(id) === i)
    const out = {
      program: 'FBW', hrZones: ZONES, burn: BURN,
      units: ids.map((id) => {
        const u = {
          id, name: PLANY[id].name, exercises: PLANY[id].items.length, next: id === next,
          plan: exJson(states({ planId: id, sets: [] }), false)
        }
        if (STARY_TEL) u.lastDone = last[id] || 0
        return u
      })
    }
    if (zKolejnoscia && !STARY_TEL) {
      Object.assign(out, { order: P.order, pos: m.pos, orderFrom: P.orderFrom, counted: m.counted })
    }
    return out
  }
  const skrot = (t) => {
    let x = 0
    for (let i = 0; i < t.length; i++) x = (x * 31 + t.charCodeAt(i)) | 0
    return 'v' + (x >>> 0).toString(16)
  }
  const route = (m, p) => {
    switch (m) {
      case 'STATE': return ok(P.state(false))
      case 'START': {
        const localId = p.localId || null
        const startedAt = p.startedAt > 0 ? p.startedAt : now()
        const juz = localId ? P.byLocalId(localId) : null
        const zaleglosc = localId != null && now() - startedAt >= STALE
        const trwa = P.active()
        const starszy = localId != null && trwa != null && trwa.startedAt > startedAt
        if (juz) return ok(stan())
        if (zaleglosc || starszy) {
          P.sessions.push({ id: P.nextId++, localId, planId: p.planId || null, startedAt, endedAt: startedAt, paused: false, sets: [] })
          return ok({ backfill: true })
        }
        if (trwa && !localId) return err(409, 'trening juz trwa')
        if (trwa) {
          // closeAbandoned: pusty znika, z seriami konczy sie na ostatniej.
          const last = lastSetAt(trwa)
          if (last == null) skasuj(trwa)
          else trwa.endedAt = Math.min(last, now())
        }
        P.sessions.push({ id: P.nextId++, localId, planId: p.planId || null, startedAt, endedAt: null, paused: false, sets: [] })
        return ok(stan())
      }
      case 'PAUSE': case 'RESUME': {
        const s = P.sesja(p)
        if (!s) return err(404, 'brak trwajacego treningu')
        s.paused = m === 'PAUSE'
        return ok(stan())
      }
      case 'FINISH': {
        const s = P.sesja(p)
        if (!s) return err(404, 'brak trwajacego treningu')
        s.endedAt = p.endedAt > 0 ? p.endedAt : now()
        return ok({ active: false, next: P.nextUnit() })
      }
      case 'SET': {
        const s = P.sesja(p)
        if (!s) return err(404, 'brak trwajacego treningu')
        if (!(p.exerciseId > 0)) return err(400, 'brak exerciseId')
        const sts = states(s)
        if (!sts) return err(404, 'plan pusty')
        const st = sts.find((x) => x.exId === p.exerciseId)
        if (!st) return err(404, 'cwiczenia nie ma w tej jednostce')
        // addSet: ta sama godzina zapisu w tym cwiczeniu i treningu to ta sama seria.
        if (!STARY_TEL && p.doneAt > 0) {
          const juz = st.done.find((x) => x.doneAt === p.doneAt)
          if (juz) {
            nowaSeria = juz.id
            return ok(Object.assign(stan(), { setId: juz.id }))
          }
        }
        const weight = st.c.bezCiezaru ? 0 : (p.weight !== undefined ? p.weight : st.nextWeight)
        const reps = Math.max(1, p.reps !== undefined ? p.reps : st.nextReps)
        const rir = p.rir !== undefined && p.rir !== null && p.rir >= 0 ? Math.min(10, p.rir) : null
        const id = P.nextSet++
        s.sets.push({ id, exerciseId: p.exerciseId, weight, reps, rir, doneAt: p.doneAt > 0 ? p.doneAt : now() })
        nowaSeria = id
        return ok(Object.assign(stan(), { setId: id }))
      }
      case 'EDIT': {
        const s = P.sesja(p)
        if (!s) return err(404, 'brak trwajacego treningu')
        const id = P.setIdOf(p, s)
        if (!(id > 0)) return err(404, 'nie ma takiej serii')
        const set = s.sets.find((x) => x.id === id)
        if (!set) return err(404, 'nie ma takiej serii w tym treningu')
        if (p.reps !== undefined) set.reps = Math.max(1, p.reps)
        if (p.weight !== undefined && !CW[set.exerciseId].bezCiezaru) set.weight = p.weight
        if (p.rir !== undefined) set.rir = p.rir < 0 ? null : Math.min(10, p.rir)
        return ok(stan())
      }
      case 'RIR': {
        const s = P.sesja(p)
        if (!s) return err(404, 'brak trwajacego treningu')
        let last
        if (p.setId > 0 || p.ref) {
          const id = P.setIdOf(p, s)
          if (!(id > 0)) return err(404, 'nie ma takiej serii')
          last = s.sets.find((x) => x.id === id)
          if (!last) return err(404, 'nie ma takiej serii w tym treningu')
        } else {
          const l = s.sets.filter((x) => x.exerciseId === p.exerciseId)
          last = l[l.length - 1]
          if (!last) return err(404, 'nie ma takiej serii')
        }
        last.rir = p.rir !== undefined && p.rir >= 0 ? Math.min(10, p.rir) : null
        return ok(stan())
      }
      case 'DELETE': {
        const s = P.sesja(p)
        if (!s) return err(404, 'brak trwajacego treningu')
        const i = s.sets.findIndex((x) => x.id === P.setIdOf(p, s))
        if (i < 0) return err(404, 'nie ma takiej serii')
        s.sets.splice(i, 1)
        return ok(stan())
      }
      case 'UNDO': {
        const s = P.sesja(p)
        if (!s) return err(404, 'brak trwajacego treningu')
        const l = s.sets.filter((x) => x.exerciseId === p.exerciseId)
        if (!l.length) return err(404, 'nie ma czego cofnac')
        s.sets.splice(s.sets.indexOf(l[l.length - 1]), 1)
        return ok(stan())
      }
      default: return err(404, 'nieznana sciezka')
    }
  }
  // WatchApi.wykonaj: znacznik pamietany dopiero po udanym wykonaniu.
  const wykonaj = (m, p) => {
    const cid = p.cid
    const zmienia = m !== 'STATE'
    if (cid && zmienia && P.seen.has(cid)) {
      const st = stan()
      const seria = P.seen.get(cid)
      if (seria > 0) st.setId = seria
      return ok(st)
    }
    nowaSeria = 0
    const r = route(m, p)
    if (cid && zmienia && r.status === 200) {
      P.seen.set(cid, nowaSeria)
      while (P.seen.size > 200) P.seen.delete(P.seen.keys().next().value)
    }
    if (r.status >= 400 && r.status < 500) {
      P.odmowy.push({ m, p: JSON.parse(JSON.stringify(p)), error: r.body.error, at: now() })
    }
    return r
  }
  // WatchApi.handle razem z usluga towarzyszaca: 4xx z bledem to odmowa.
  P.request = (req) => {
    const m = req.method
    const p = req.params || {}
    // WatchApi.slad: plik awarii, zadnej sesji nie dotyka.
    if (m === 'TRACE') {
      if (STARY_TEL) return { error: 'nieznana sciezka', reject: true }
      if (P.slady[P.slady.length - 1] !== p.text) P.slady.push(p.text)
      return { ok: true }
    }
    if (m === 'UNITS') {
      const lista = unitsJson(!!p.order)
      const v = skrot(JSON.stringify(lista))
      if (p.v === v) return { same: true, v }
      return Object.assign(lista, { v })
    }
    if (m === 'BATCH') {
      lekki = true
      cichy = true
      potw = false
      const results = (p.items || []).map((it) => {
        const r = wykonaj(it.m, it.p || {})
        if (r.status !== 200) return { error: r.body.error || 'odmowa' }
        const w = { ok: true }
        if (r.body.setId > 0) w.setId = r.body.setId
        return w
      })
      cichy = false
      lekki = p.lite >= 1
      return { results, state: p.lite === 2 ? P.ack() : P.state(lekki) }
    }
    lekki = p.lite >= 1
    potw = p.lite === 2
    cichy = false
    const r = wykonaj(m, p)
    if (r.status >= 400 && r.body && r.body.error) return Object.assign({}, r.body, { reject: true })
    return r.body
  }
  return P
}

// ---- Przebieg ---------------------------------------------------------------

// Akcje z wagami: palec najczęściej, czas często, awarie rzadko.
const WAGI = [
  [30, 'glowny'], [22, 'dotyk'], [10, 'gest'], [5, 'klawisz'],
  [18, 'chwila'], [8, 'pol-minuty'], [3, 'minuty'], [1, 'godziny'],
  [3, 'restart'], [1, 'ubicie'], [4, 'lacznosc'], [1, 'restart-pilota'],
  [1, 'zgubiona-odpowiedz'], [3, 'tetno'], [2, 'koniec-na-telefonie'], [2, 'start-na-telefonie'],
  [1, 'ustaw-nastepny']
]
const SUMA = WAGI.reduce((n, w) => n + w[0], 0)

function widgety(w) {
  const out = []
  const zbierz = (x) => {
    if (!x) return
    if (Array.isArray(x)) { x.forEach(zbierz); return }
    if (typeof x === 'object' && typeof x.setProperty === 'function') out.push(x)
  }
  Object.keys(w || {}).forEach((k) => zbierz(w[k]))
  return out
}

/** To, co pokazuje zegarek: serie każdego ćwiczenia, z tymi w kolejce. */
function naEkranie(page) {
  const n = page.nakladka()
  const out = {}
  ;((page.state.data && page.state.data.exercises) || []).forEach((e) => {
    const x = n.ex[e.id]
    out[e.id] = ((x && x.entries) || []).map((w) => ({
      weight: w.weight, reps: w.reps, rir: w.rir === undefined || w.rir === null ? -1 : w.rir
    }))
  })
  return out
}

async function run(seed, krokow) {
  const R = rng(seed)
  const los = (a, b) => a + Math.floor(R() * (b - a + 1))
  LocalStorage.dane = {}
  const phone = makePhone()
  const bledy = []
  const slad = []
  const fail = (co, detal) => { bledy.push(co + (detal ? ': ' + detal : '')) }
  let page
  let hs
  // Co zegarek pokazał w chwili zakończenia - to ma leżeć na telefonie.
  const oczekiwane = []
  // Sesje, w trakcie których aplikację ubito twardo.
  const twarde = new Set()

  // Zegary zaślepek nie znają godziny - nadajemy ją przy pierwszym spojrzeniu.
  const stamp = () => { hs.zegary.forEach((z) => { if (z.due === undefined) z.due = Date.now() + (z.ms || 0) }) }
  const bezpiecznie = (fn, co) => {
    try { return fn() } catch (e) {
      fail('wyjatek w ' + co, ((e && e.stack) || String(e)).split('\n').slice(0, 3).join(' | '))
    }
  }

  const zaladuj = async () => {
    const p = loadPage(phone)
    page = p.page
    hs = p.handlers
    const koniec = page.finishWorkout
    page.finishWorkout = function () {
      oczekiwane.push({ sid: this.state.sessionId, localId: this.state.localId, wpisy: naEkranie(this), krok: slad.length })
      return koniec.apply(this, arguments)
    }
    bezpiecznie(() => page.build(), 'build')
    await flush(); await flush()
    stamp()
  }

  // Czas płynie, a zegary strony odpalają po kolei, każdy o swojej godzinie.
  const uplyw = async (ms) => {
    const cel = Date.now() + ms
    let n = 0
    for (;;) {
      stamp()
      let z = null
      for (const x of hs.zegary) if (x.zywy && x.ms > 0 && x.due <= cel && (!z || x.due < z.due)) z = x
      if (!z) break
      if (z.due > Date.now()) jump(z.due - Date.now())
      z.zywy = false
      bezpiecznie(() => z.fn(), 'zegar ' + z.ms)
      n++
      // Tykniecie i krok luku nie rozmawiaja z telefonem - obrot petli co jakis czas.
      const lekki = z.ms === 1000 || (z.ms > 50 && z.ms < 200)
      if (!lekki || n % 25 === 0) { await flush(); await flush() }
    }
    if (cel > Date.now()) jump(cel - Date.now())
    await flush(); await flush()
    stamp()
  }

  // Zabita strona nie pisze i nie wysyła - jak na zegarku. Jej obietnice
  // potrafią się jeszcze rozstrzygnąć, ale nie mają już skąd działać.
  const zabij = (miekko) => {
    if (miekko) bezpiecznie(() => page.onDestroy(), 'onDestroy')
    hs.zegary.forEach((z) => { z.zywy = false })
    page.store = null
    page.ask = () => new Promise(() => {})
    page.drain = () => {}
    page.scheduleDrain = () => {}
  }

  await zaladuj()

  for (let k = 0; k < krokow; k++) {
    let r = R() * SUMA
    let akcja = WAGI[0][1]
    for (const [wg, nm] of WAGI) { if (r < wg) { akcja = nm; break } r -= wg }
    let opis = akcja
    // Palec nie działa szybciej niż co ~150 ms. Dwa naciśnięcia w tej samej
    // milisekundzie dawały dwie serie o tej samej godzinie - czego żaden
    // człowiek nie zrobi, a co psuło porównanie po godzinie zapisu.
    if (['glowny', 'dotyk', 'gest', 'klawisz', 'tetno'].indexOf(akcja) >= 0) await uplyw(los(150, 450))
    switch (akcja) {
      case 'glowny': {
        // Najczęstsze: licznik, odliczanie przerwy albo klawisz z boku.
        const w = page.w
        if (w.count && w.count.visible) { opis += ' licznik'; bezpiecznie(() => w.count.onClick(), 'licznik') } else if (w.restTime && w.restTime.visible && w.restTime.onClick) {
          opis += ' odliczanie'
          bezpiecznie(() => w.restTime.onClick({}), 'odliczanie')
        } else { opis += ' klawisz'; bezpiecznie(() => hs.key('shortcut', 'click'), 'klawisz') }
        break
      }
      case 'dotyk': {
        const cele = widgety(page.w).filter((x) => x.visible && typeof x.onClick === 'function')
        if (!cele.length) { opis += ' (nic)'; break }
        const c = cele[Math.floor(R() * cele.length)]
        const nazwa = Object.keys(page.w).find((x) => page.w[x] === c ||
          (Array.isArray(page.w[x]) && page.w[x].flat().indexOf(c) >= 0)) || '?'
        opis += ' ' + nazwa + (c.attrs && c.attrs.text ? '[' + c.attrs.text + ']' : '')
        bezpiecznie(() => c.onClick({}), 'dotyk ' + nazwa)
        break
      }
      case 'gest': {
        const g = ['up', 'down', 'left', 'right'][los(0, 3)]
        opis += ' ' + g
        bezpiecznie(() => hs.gesture(g), 'gest')
        break
      }
      case 'klawisz': bezpiecznie(() => hs.key('shortcut', 'click'), 'klawisz'); break
      case 'chwila': { const ms = los(200, 3000); opis += ' ' + ms; await uplyw(ms); break }
      case 'pol-minuty': { const ms = los(5000, 40000); opis += ' ' + ms; await uplyw(ms); break }
      case 'minuty': { const ms = los(60000, 300000); opis += ' ' + ms; await uplyw(ms); break }
      case 'godziny': {
        // Zegarek zgasł na kilka godzin - bez tykania każdej sekundy.
        const ms = los(1, 10) * 3600000
        opis += ' ' + (ms / 3600000) + ' h'
        zabij(true)
        jump(ms)
        await zaladuj()
        break
      }
      case 'restart': {
        // Ekran zgasł i wrócił: ten sam trening, te same serie - chyba że
        // wcześniejsze twarde ubicie zostawiło zegarek w tyle za telefonem.
        const sid = page.state.sessionId
        const przed = page.state.data && page.state.data.active ? JSON.stringify(naEkranie(page)) : null
        zabij(true)
        await zaladuj()
        if (przed && page.state.data && page.state.data.active && !twarde.has(String(sid))) {
          const po = JSON.stringify(naEkranie(page))
          if (po !== przed && String(page.state.sessionId) === String(sid)) fail('restart zmienil serie', przed + ' -> ' + po)
        }
        break
      }
      case 'ubicie': {
        if (page.state.sessionId) twarde.add(String(page.state.sessionId))
        if (page.state.localId) twarde.add(String(page.state.localId))
        zabij(false)
        await zaladuj()
        break
      }
      case 'lacznosc': {
        const co = los(0, 2)
        if (co === 0) { phone.glucha = !phone.glucha; opis += ' glucha=' + phone.glucha } else if (co === 1) {
          phone.mostPadl = !phone.mostPadl
          opis += ' mostPadl=' + phone.mostPadl
        } else { phone.glucha = false; phone.mostPadl = false; opis += ' zdrowy' }
        break
      }
      // Usługę pilota ubija HyperOS - pamięć powtórek ginie razem z nią.
      case 'restart-pilota': phone.seen.clear(); break
      case 'zgubiona-odpowiedz': {
        // Następne polecenie wykona się, a odpowiedź przepadnie po drodze.
        const zwykle = phone.request
        phone.request = (req) => {
          phone.request = zwykle
          const wynik = zwykle(req)
          phone.gubiOdpowiedz = true
          setImmediate(() => { phone.gubiOdpowiedz = false })
          return wynik
        }
        break
      }
      case 'tetno': bezpiecznie(() => page.onHeart && page.onHeart(), 'tetno'); break
      case 'koniec-na-telefonie': {
        const s = phone.active()
        if (s) { s.endedAt = Date.now(); opis += ' ' + s.id }
        break
      }
      case 'start-na-telefonie': {
        if (phone.active()) break
        const plan = los(1, 3)
        phone.sessions.push({ id: phone.nextId++, localId: null, planId: plan, startedAt: Date.now(), endedAt: null, paused: false, sets: [] })
        opis += ' plan ' + plan
        break
      }
      case 'ustaw-nastepny': {
        phone.orderFrom = Date.now()
        phone.orderStart = los(0, phone.order.length - 1)
        opis += ' ' + phone.orderStart
        break
      }
    }
    await flush(); await flush()
    stamp()
    slad.push(k + ' ' + opis + '  -> widok ' + page.state.view + ' kolejka ' + (page.state.outbox || []).length +
      (page.state.message ? ' komunikat=' + page.state.message : '') + (page.state.pauseAsk ? ' pyta' : ''))

    // Po każdym kroku.
    const ekran = bezpiecznie(() => ekranCzysty(page), 'ekranCzysty') || []
    if (ekran.length) fail('ekran rozjechany po ' + opis, ekran.slice(0, 4).join('; '))
    const cids = {}
    ;(page.state.outbox || []).forEach((x) => {
      if (x.cid && cids[x.cid]) fail('powtorzony znacznik w kolejce', x.cid)
      cids[x.cid] = true
    })
    if ((page.state.outbox || []).length > 400) fail('kolejka puchnie', String(page.state.outbox.length))
    const n = bezpiecznie(() => page.nakladka(), 'nakladka')
    if (n) {
      Object.keys(n.ex).forEach((id) => {
        const e = n.ex[id]
        if (e.done !== e.entries.length) fail('licznik rozjechany z dziennikiem', 'cw ' + id + ': ' + e.done + ' vs ' + e.entries.length)
      })
    }
    if (bledy.length) break
  }

  // ---- Na koniec: telefon wraca, kolejka dojeżdża ----------------------
  if (!bledy.length) {
    phone.glucha = false
    phone.mostPadl = false
    const trwa = page.state.data && page.state.data.active
      ? { sid: page.state.sessionId, localId: page.state.localId, wpisy: naEkranie(page), krok: slad.length }
      : null
    for (let i = 0; i < 200 && (page.state.outbox || []).length; i++) await uplyw(5000)
    if ((page.state.outbox || []).length) fail('kolejka nie dojechala', JSON.stringify(page.state.outbox.slice(0, 3)))
    if (trwa) oczekiwane.push(trwa)
    // Kolejnosc treningow: po synchronizacji zegarek wskazuje to samo co telefon.
    if (!trwa && !bledy.length && !phone.active()) {
      const przed = page.state.nextUnit
      page.askUnits()
      await flush(); await flush(); await flush()
      const next = phone.nextUnit().name
      if (page.state.nextUnit !== next) {
        fail('inna nastepna jednostka niz na telefonie', page.state.nextUnit + ' vs ' + next +
          ' (przed pytaniem ' + przed + ') ' + JSON.stringify(page.state.konce))
      }
      if (!STARY_TEL && (page.state.konce || []).length) {
        fail('zegarek trzyma policzone zakonczenia', JSON.stringify(page.state.konce))
      }
    }
    const sesjaTel = (o) => {
      if (o.localId) return phone.byLocalId(o.localId)
      if (typeof o.sid === 'string' && o.sid[0] === 'w') return phone.byLocalId(o.sid)
      return phone.byId(Number(o.sid))
    }
    oczekiwane.forEach((o) => {
      const s = sesjaTel(o)
      const serii = Object.keys(o.wpisy).reduce((x, k) => x + o.wpisy[k].length, 0)
      if (!s) {
        if (serii) fail('trening z zegarka nie dotarl na telefon', JSON.stringify(o).slice(0, 300))
        return
      }
      const twardo = twarde.has(String(s.id)) || (s.localId && twarde.has(s.localId)) || twarde.has(String(o.sid))
      Object.keys(o.wpisy).forEach((exId) => {
        const tel = s.sets.filter((x) => x.exerciseId === Number(exId))
          .map((x) => ({ weight: x.weight, reps: x.reps, rir: x.rir == null ? -1 : x.rir }))
        const zeg = o.wpisy[exId]
        if (twardo) {
          // Po twardym ubiciu zegarek może być w tyle za telefonem - polecenie
          // poszło, a jego ślad w pamięci zegarka nie zdążył się zapisać. Nigdy
          // na odwrót: każda seria pokazana na zegarku musi być na telefonie.
          let j = 0
          tel.forEach((t) => { if (j < zeg.length && t.weight === zeg[j].weight && t.reps === zeg[j].reps) j++ })
          if (j < zeg.length) {
            fail('po twardym ubiciu zegarek pokazal serie, ktorej telefon nie ma',
              'sesja ' + s.id + ' cw ' + exId + ': zegarek ' + JSON.stringify(zeg) + ' telefon ' + JSON.stringify(tel))
          }
          return
        }
        if (JSON.stringify(tel) !== JSON.stringify(zeg)) {
          fail('telefon ma co innego niz pokazywal zegarek', 'sesja ' + s.id + ' (' + (s.localId || '') + ') cw ' + exId +
            ' krok ' + o.krok + ': zegarek ' + JSON.stringify(zeg) + ' telefon ' + JSON.stringify(tel))
        }
      })
      const obce = s.sets.filter((x) => !o.wpisy[x.exerciseId])
      if (obce.length) fail('telefon ma serie spoza planu zegarka', JSON.stringify(obce))
    })
    phone.sessions.forEach((s) => {
      const byla = {}
      s.sets.forEach((x) => {
        const k = x.exerciseId + '@' + x.doneAt
        if (byla[k]) fail('ta sama seria dwa razy na telefonie', 'sesja ' + s.id + ' ' + k)
        byla[k] = true
      })
    })
    // Znany przypadek po stronie telefonu, nie zegarka: pusta sesja zaczęta na
    // telefonie znika (po ośmiu godzinach albo przy starcie z zegarka), zanim
    // dojadą serie, które zegarek do niej przypisał. Odmowę widać na zegarku.
    const odmowy = phone.odmowy.filter((o) => !phone.skasowane[Number(o.p.sid)])
    if (odmowy.length) fail('telefon odrzucil polecenia', JSON.stringify(odmowy.slice(0, 3)))
    // Slad powtorzony to slad, ktory zegarek zapisal dwa razy.
    const powtorki = phone.slady.filter((t, i) => phone.slady.indexOf(t) !== i)
    if (powtorki.length) fail('ten sam slad dwa razy', powtorki[0])
    const otwarte = phone.sessions.filter((s) => s.endedAt == null)
    if (otwarte.length > 1) fail('dwie trwajace sesje na telefonie', JSON.stringify(otwarte.map((s) => s.id)))
  }
  zabij(true)
  return { bledy, slad, phone }
}

async function main() {
  const od = Number(process.argv[2] || 1)
  const ile = Number(process.argv[3] || 200)
  const krokow = Number(process.argv[4] || 140)
  const rodzaje = {}
  let zle = 0
  let nieobsluzone = 0
  process.on('unhandledRejection', (e) => {
    nieobsluzone++
    console.log('Nieobsluzone odrzucenie obietnicy: ' + ((e && e.stack) || e))
  })
  for (let s = od; s < od + ile; s++) {
    const wynik = await run(s, krokow)
    if (!wynik.bledy.length) continue
    zle++
    const rodzaj = wynik.bledy[0].split(':')[0]
    if (!rodzaje[rodzaj]) {
      rodzaje[rodzaj] = { seed: s, ile: 0 }
      console.log('\n=== ziarno ' + s + ': ' + wynik.bledy[0].slice(0, 600))
      if (process.env.SLAD) {
        fs.writeFileSync(process.env.SLAD + '-' + s + '.txt', wynik.slad.join('\n') +
          '\n\nBLEDY:\n' + wynik.bledy.join('\n') +
          '\n\nTELEFON:\n' + wynik.phone.sessions.map((x) =>
          x.id + ' ' + x.localId + ' start ' + x.startedAt + ' koniec ' + x.endedAt + ' serii ' + x.sets.length).join('\n'))
      }
    }
    rodzaje[rodzaj].ile++
  }
  console.log('\nPrzebiegow: ' + ile + ' po ' + krokow + ' krokow, z bledem: ' + zle)
  Object.keys(rodzaje).forEach((k) => console.log('  ' + rodzaje[k].ile + 'x  ' + k + '  (pierwsze ziarno ' + rodzaje[k].seed + ')'))
  process.exit(zle || nieobsluzone ? 1 : 0)
}

if (require.main === module) {
  main().catch((e) => {
    console.error('Fuzzer wywalil sie: ' + ((e && e.stack) || e))
    process.exit(2)
  })
}

module.exports = { run, makePhone }
