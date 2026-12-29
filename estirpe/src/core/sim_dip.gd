class_name SimDip
extends RefCounted
## Memoria historica entre casas, opinion, tratos, rutas comerciales e intrigas.
var s: Sim
func _init(sim: Sim) -> void: s = sim

# ---------------------------------------------------------------- memoria
func remember(doer: int, other: int, kind: String, k := 1.0) -> void:
	## doer hizo algo a other. Las clases positivas y mutuas cuentan para ambos.
	if doer == other or not s.houses.has(doer) or not s.houses.has(other): return
	var w: float = DB.MEM[kind].w * k
	_put(other, doer, kind, w, doer)
	if kind in ["marriage","ally","trade","kin","peace","aid"]: _put(doer, other, kind, w * (.6 if kind == "aid" else 1.0), doer)
	elif kind in ["war","took","annexed","murder","betray","schism","raid"]: _put(doer, other, kind, w * .35, doer)

func _put(who: int, about: int, kind: String, w: float, doer: int) -> void:
	var h: House = s.houses[who]
	if not h.mem.has(about): h.mem[about] = []
	var l: Array = h.mem[about]
	if kind == "trade":
		for m in l: if m[1] == kind and s.year - m[0] < 60: return
	l.append([s.year, kind, w, doer])
	if l.size() > 24:
		# se olvida lo mas leve; lo grave queda para siempre
		var y := s.year; var wi := 0; var wv := 1e9
		for i in l.size():
			var v := absf(weight(l[i], y))
			if v < wv: wv = v; wi = i
		l.remove_at(wi)

static func weight(m: Array, y: int) -> float:
	var hl: float = DB.MEM[m[1]].hl
	var k := pow(.5, float(y - int(m[0])) / hl)
	if absf(m[2]) >= 55.0: k = maxf(k, .28)    # hay cosas que una casa no olvida nunca
	return m[2] * k

func memories(who: int, about: int) -> Array:
	## [[peso actual, anio, clase, autor]] de mayor a menor importancia
	var o := []
	for m in s.houses[who].mem.get(about, []):
		var w := weight(m, s.year)
		if absf(w) >= 1.0: o.append([w, m[0], m[1], m[3]])
	o.sort_custom(func(a, b): return absf(a[0]) > absf(b[0]))
	return o

func mem_text(m: Array, who: int, about: int) -> String:
	var a: House = s.houses[int(m[3])]
	var other: int = about if int(m[3]) == who else who
	return T.f("Año %s · |Year %s · ", [str(m[1])]) + T.f(DB.MEM[m[2]].n, [a.name, s.houses[other].name])

func mem_sum(who: int, about: int) -> float:
	var v := 0.0
	for m in s.houses[who].mem.get(about, []): v += weight(m, s.year)
	return v

func opinion(who: Realm, about: Realm) -> float:
	var v := 0.0
	for x in opinion_parts(who, about, false): v += x[1]
	return clampf(v, -100, 100)

func opinion_parts(who: Realm, about: Realm, detail := true) -> Array:
	var l := []
	var m := mem_sum(who.house, about.house)
	var ru := s.ruler(who); var other := s.ruler(about)
	if ru and m < 0: m *= (1.5 if ru.traits.has("rencoroso") else (.5 if ru.traits.has("clemente") else 1.0))
	l.append(["Memoria histórica|Historical memory", clampf(m, -120, 90)])
	if other: l.append(["Diplomacia del gobernante|Ruler's diplomacy", (other.skill("dip") - 5) * 2.2])
	if about.allies.has(who.id): l.append(["Alianza|Alliance", 25.0])
	if who.vassal_of == about.id: l.append(["Vasallaje|Vassalage", 10.0])
	var bd := (about.strength - who.strength) / maxf(4.0, who.strength)
	if bd > 1.0 and not about.allies.has(who.id): l.append(["Teme tu poder|Fears your power", -clampf(bd * 5.0, 0, 18)])
	if about.player:
		var lg := s.mod(about, "op")
		if lg: l.append(["Palabra de honor|Word of honour", lg])
		if s.flags.get("infamy", 0.0) > 1: l.append(["Infamia|Infamy", -float(s.flags.infamy)])
		l.append(["Prestigio|Prestige", minf(14.0, about.res.prestige / 70.0)])
	var fo := s.faith.opinion(who, about)
	if fo: l.append(["Misma fe|Same faith" if fo > 0 else "Otra fe|Different faith", fo])
	if who.gov == about.gov: l.append(["Mismo gobierno|Same government", 4.0])
	return l

func world_op(v: float) -> void: s.flags["infamy"] = maxf(0.0, s.flags.get("infamy", 0.0) - v)
func infamy(v: float) -> void: s.flags["infamy"] = minf(70.0, s.flags.get("infamy", 0.0) + v)

func at_war(a: int, b: int) -> War:
	for w in s.wars.values(): if w.ended == 0 and w.side(a) * w.side(b) == -1: return w
	return null
func has_truce(a: Realm, b: Realm) -> bool: return a.truce.get(b.id, 0) > s.year or b.truce.get(a.id, 0) > s.year

# ---------------------------------------------------------------- tratos del jugador
const ACTIONS := {
	gift={n="Enviar regalo|Send gift", icon="present"}, trade={n="Abrir ruta comercial|Open trade route", icon="trade"}, ally={n="Proponer alianza|Propose alliance", icon="shaking-hands"},
	marry={n="Concertar matrimonio|Arrange marriage", icon="diamond-ring"}, tribute={n="Exigir tributo|Demand tribute", icon="tribal-pendant"}, vassal={n="Ofrecer vasallaje|Offer vassalage", icon="throne-king"},
	insult={n="Insultar|Insult", icon="shouting"}, amends={n="Reparar viejas ofensas|Make amends", icon="dove"}, breakally={n="Romper alianza|Break alliance", icon="backstab"},
	murder={n="Tramar asesinato|Plot murder", icon="hooded-assassin"}, steal={n="Robar saberes|Steal knowledge", icon="hooded-figure"}, free={n="Conceder libertad|Grant freedom", icon="breaking-chain"}, war={n="Declarar la guerra|Declare war", icon="crossed-swords"},
}

func cost(act: String, o: Realm) -> Dictionary:
	var e := s.es()
	match act:
		"gift": return s.cost_of({goods=14.0} if s.barter() else {money=26.0}, e)
		"trade": return s.cost_of({goods=10.0}, e)
		"amends": return s.cost_of({goods=30.0, prestige=0.0} if s.barter() else {money=80.0}, e).merged({prestige=25.0}, true)
		"murder": return s.cost_of({goods=16.0} if s.barter() else {money=40.0}, e).merged({prestige=10.0}, true)
		"steal": return s.cost_of({goods=12.0} if s.barter() else {money=30.0}, e)
	return {}

func blocked(act: String, o: Realm) -> String:
	var r := s.R()
	if not r.in_office and act in ["war","ally","vassal","tribute","breakally"]: return T.s("No estás en el poder.|You are not in office.")
	if s.nomad() and act in ["war","ally","vassal","tribute","trade"]: return T.s("Primero funda tu tribu.|Found your tribe first.")
	var w := at_war(r.id, o.id)
	if w and act not in ["murder","insult"]: return T.s("Estáis en guerra.|You are at war.")
	if act != "war" and act != "breakally" and act != "free" and s.cooldown.get("d_%s_%d" % [act, o.id], 0) > s.year: return T.f("Espera al año %d.|Wait until year %d.", [s.cooldown["d_%s_%d" % [act, o.id]]])
	match act:
		"trade":
			if r.routes.any(func(x): return x.r == o.id): return T.s("Ya hay una ruta abierta.|A route is already open.")
			if r.routes.size() >= max_routes(): return T.f("Límite de rutas: %d. Construye mercados o puertos.|Route limit: %d. Build markets or ports.", [max_routes()])
			if _trade_path(o).is_empty(): return T.s("No hay camino por tierra ni por mar.|No path by land or sea.")
		"ally": if r.allies.has(o.id): return T.s("Ya sois aliados.|Already allies.")
		"breakally": if not r.allies.has(o.id): return T.s("No sois aliados.|Not allies.")
		"free": if o.vassal_of != r.id: return T.s("No es tu vasallo.|Not your vassal.")
		"vassal": if o.vassal_of: return T.s("Ya es vasallo.|Already a vassal.")
		"marry": if _marriageable().is_empty(): return T.s("Nadie de tu familia puede casarse ahora.|No one in your family can marry now.")
		"war":
			if has_truce(r, o): return T.s("Hay una tregua en vigor.|A truce is in force.")
			if r.allies.has(o.id) or o.vassal_of == r.id: return T.s("Es tu aliado o vasallo.|It is your ally or vassal.")
	if not s.can_pay(cost(act, o)): return T.s("Faltan recursos.|Not enough resources.")
	return ""

func _marriageable() -> Array:
	return s.family().filter(func(p): return p.spouse == 0 and p.house == s.ph and p.age(s.year) >= 16 and p.age(s.year) <= 50)

func chance(act: String, o: Realm) -> Dictionary:
	## probabilidad de exito y sus motivos, visibles para el jugador
	var r := s.R(); var op := opinion(o, r); var me := s.ME(); var l := []
	var sr := r.strength / maxf(1.0, o.strength)
	match act:
		"trade": l = [["Base|Base", 35.0], ["Opinión|Opinion", op * .8], ["Diplomacia|Diplomacy", me.skill("dip") * 2.0]]
		"ally": l = [["Base|Base", -12.0], ["Opinión|Opinion", op * 1.1], ["Tu fuerza|Your strength", clampf((sr - .6) * 18, -20, 25)], ["Enemigos comunes|Common enemies", 18.0 if _common_enemy(o) else 0.0], ["Alianzas que ya tienes|Alliances you already have", -8.0 * r.allies.size()]]
		"marry": l = [["Base|Base", 25.0], ["Opinión|Opinion", op], ["Prestigio|Prestige", minf(25.0, r.res.prestige / 20.0)], ["Diplomacia|Diplomacy", me.skill("dip") * 1.6]]
		"tribute": l = [["Base|Base", -40.0], ["Tu fuerza|Your strength", clampf((sr - 1.0) * 32, -60, 95)], ["Opinión|Opinion", op * .15]]
		"vassal": l = [["Base|Base", -75.0], ["Tu fuerza|Your strength", clampf((sr - 1.0) * 26, -60, 95)], ["Opinión|Opinion", op * .8], ["Prestigio|Prestige", minf(20.0, r.res.prestige / 60.0)], ["Tamaño de su dominio|Size of their realm", -7.0 * o.provs.size()]]
		"murder": l = [["Base|Base", 8.0], ["Intriga|Intrigue", me.skill("int") * 3.6], ["Su guardia|Their guard", -(s.ruler(o).skill("int") if s.ruler(o) else 5) * 1.8], ["Legado|Legacy", s.mod(r, "plot") * 100.0]]
		"steal": l = [["Base|Base", 25.0], ["Intriga|Intrigue", me.skill("int") * 3.6], ["Legado|Legacy", s.mod(r, "plot") * 100.0]]
		"amends": l = [["Base|Base", 55.0], ["Diplomacia|Diplomacy", me.skill("dip") * 3.0], ["Su carácter|Their character", -25.0 if s.ruler(o) and s.ruler(o).traits.has("rencoroso") else 0.0]]
		_: return {p=1.0, l=[]}
	var v := 0.0
	for x in l: v += x[1]
	return {p=clampf(v / 100.0, 0.0, .97), l=l}

func _common_enemy(o: Realm) -> bool:
	for w in s.wars.values():
		if w.ended == 0 and w.side(s.pr) != 0 and mem_sum(o.house, s.realms[w.d if w.side(s.pr) == 1 else w.a].house) < -15: return true
	return false

func act(a: String, o: Realm) -> Dictionary:
	## ejecuta una accion diplomatica; devuelve {ok, t}
	var b := blocked(a, o)
	if b != "": return {ok=false, t=b}
	s.pay(cost(a, o)); s.cooldown["d_%s_%d" % [a, o.id]] = s.year + ({gift=5, insult=3, murder=8, steal=8, marry=6}.get(a, 12))
	var ok: bool = s.rng.randf() < chance(a, o).p
	var hn: String = s.houses[o.house].name; var ph := s.ph
	match a:
		"gift":
			remember(ph, o.house, "gift", 1.0 + (.4 if s.ME().traits.has("generoso") else 0.0)); return {ok=true, t=T.f("La casa %s agradece el regalo.|House %s is grateful for the gift.", [hn])}
		"insult":
			remember(ph, o.house, "insult"); s.gain("prestige", 3); return {ok=true, t=T.f("La casa %s no lo olvidará.|House %s will not forget this.", [hn])}
		"trade":
			if not ok: remember(o.house, ph, "refuse", .5); return {ok=false, t=T.s("Rechazan el trato.|They turn down the deal.")}
			open_route(o); return {ok=true, t=T.f("Ruta abierta con %s.|Route opened with %s.", [o.title()])}
		"ally":
			if not ok: remember(o.house, ph, "refuse", .5); return {ok=false, t=T.s("No confían lo suficiente en tu casa.|They do not trust your house enough.")}
			make_ally(s.R(), o); return {ok=true, t=T.f("Alianza sellada con %s.|Alliance sealed with %s.", [o.title()])}
		"breakally":
			break_ally(s.R(), o); return {ok=true, t=T.f("Has roto tu palabra con %s.|You have broken your word to %s.", [o.title()])}
		"tribute":
			remember(ph, o.house, "tribute"); infamy(3)
			if ok:
				var g := ceilf((8.0 + o.provs.size() * 6.0) * s.es()); s.gain("money", g); s.gain("food", g)
				return {ok=true, t=T.f("Entregan %d de tributo.|They hand over %d in tribute.", [int(g)])}
			return {ok=false, t=T.s("Se niegan y se preparan para la guerra.|They refuse and prepare for war.")}
		"vassal":
			if not ok: remember(ph, o.house, "tribute", .5); return {ok=false, t=T.s("Prefieren caer a arrodillarse.|They would rather fall than kneel.")}
			make_vassal(o); return {ok=true, t=T.f("%s jura vasallaje.|%s swears vassalage.", [o.title()])}
		"free":
			o.vassal_of = 0; remember(ph, o.house, "freed"); s.gain("prestige", 40); s.add_log("freed", [hn], true, "breaking-chain"); return {ok=true, t=T.f("%s vuelve a ser libre.|%s is free again.", [o.title()])}
		"amends":
			if not ok: return {ok=false, t=T.s("Las viejas heridas siguen abiertas.|The old wounds remain open.")}
			var l: Array = s.houses[o.house].mem.get(ph, [])
			for m in l: if m[2] < 0: m[2] *= .45
			s.add_log("amends", [hn], true, "dove"); return {ok=true, t=T.f("La casa %s acepta cerrar parte del pasado.|House %s agrees to close part of the past.", [hn])}
		"murder":
			var v := s.ruler(o)
			if ok and v:
				var vn := v.first; s.kill(v, "asesinato|murder")
				if s.rng.randf() < .35: remember(ph, o.house, "murder"); infamy(8); return {ok=true, t=T.f("%s ha muerto, pero han descubierto tu mano.|%s is dead, but your hand was discovered.", [vn])}
				return {ok=true, t=T.f("%s ha muerto. Nadie sospecha.|%s is dead. No one suspects.", [vn])}
			if s.rng.randf() < .6: remember(ph, o.house, "murder", .6); infamy(5); return {ok=false, t=T.s("El complot fracasa y saben que fuiste tú.|The plot fails and they know it was you.")}
			return {ok=false, t=T.s("El complot fracasa en silencio.|The plot fails in silence.")}
		"steal":
			if ok:
				var g := ceilf(DB.TECH_COST[s.era] * s.rng.randf_range(.35, .7) * (.6 + o.tech)); s.gain("rp", g); return {ok=true, t=T.f("Tus agentes traen %d de investigación.|Your agents bring back %d research.", [int(g)])}
			remember(ph, o.house, "raid", .5); return {ok=false, t=T.s("Capturan a tu agente.|Your agent is caught.")}
	return {ok=true, t=""}

func make_ally(a: Realm, b: Realm) -> void:
	if not a.allies.has(b.id): a.allies.append(b.id)
	if not b.allies.has(a.id): b.allies.append(a.id)
	remember(a.house, b.house, "ally")
	if a.player or b.player: s.add_log("ally", [s.houses[a.house].name, s.houses[b.house].name], true, "shaking-hands")
func break_ally(a: Realm, b: Realm, treason := true) -> void:
	a.allies.erase(b.id); b.allies.erase(a.id)
	if treason:
		remember(a.house, b.house, "betray")
		if a.player: infamy(8)
		if a.player or b.player: s.add_log("betray", [s.houses[a.house].name, s.houses[b.house].name], true, "backstab")
func make_vassal(o: Realm) -> void:
	o.vassal_of = s.pr; o.allies.clear()
	for r in s.realms.values(): r.allies.erase(o.id)
	s.add_log("vassal", [s.houses[o.house].name, o.name], true, "throne-king"); s.map_changed.emit()

# ---------------------------------------------------------------- comercio
func max_routes() -> int:
	var n := 1 + int(s.era / 3)
	for pid in s.R().provs: for b in s.provs[pid].blds: n += int(DB.LINES[b.l].get("routes", 0))
	return mini(n, 24)
func _trade_path(o: Realm) -> Array:
	var r := s.R()
	if r.provs.is_empty() or o.provs.is_empty(): return []
	return path(r.capital, o.capital, s.sea_range(r), 14 if s.era < 6 else 40)
func path(a: int, b: int, km: float, maxhops := 60) -> Array:
	## camino mas corto (Dijkstra) por tierra y mar
	var dist := {a: 0.0}; var prev := {}; var open := [[0.0, a]]
	while open.size():
		var mi := 0
		for i in range(1, open.size()): if open[i][0] < open[mi][0]: mi = i
		var cur: Array = open[mi]; open[mi] = open[-1]; open.pop_back()
		var x: int = cur[1]
		if x == b: break
		if cur[0] > dist[x]: continue
		var p := s.provs[x]
		for n in p._adj:
			var d: float = cur[0] + p._pos.distance_to(s.provs[n]._pos) * 10.0 * (1.5 if s.provs[n]._ter == "mountain" else 1.0)
			if d < dist.get(n, 1e12): dist[n] = d; prev[n] = x; open.append([d, n])
		for l in p._sea:
			if l[1] > km: continue
			var d: float = cur[0] + l[1] * .6 + 120.0
			if d < dist.get(l[0], 1e12): dist[l[0]] = d; prev[l[0]] = x; open.append([d, l[0]])
	if not prev.has(b): return [] if a != b else [a]
	var o := [b]
	while o[-1] != a: o.append(prev[o[-1]])
	o.reverse()
	return o if o.size() <= maxhops else []
func open_route(o: Realm) -> void:
	var r := s.R(); var g: String = s.provs[o.capital].good
	r.routes.append({r=o.id, g=g, since=s.year, path=_trade_path(o)})
	remember(s.ph, o.house, "trade"); s.stats.traded += 1
	if not s.known_goods.has(g): s.known_goods[g] = s.year
	s.add_log("route", [s.houses[o.house].name, DB.GOODS[g].n], r.routes.size() == 1, "trade"); s.map_changed.emit()
func route_income(rt: Dictionary) -> float:
	var o: Realm = s.realms.get(rt.r)
	if o == null or o.ended: return 0.0
	var v: float = DB.GOODS[rt.g].v
	var d := clampf(rt.path.size() / 6.0, .7, 1.8)
	return 1.5 * s.es() * v * d * (1.0 + s.mod(s.R(), "trade")) * (1.0 + s.ME().skill("ste") * .01) * clampf(.7 + opinion(o, s.R()) / 150.0, .4, 1.3)
func market(res: String, amount: float, buy: bool) -> float:
	## precio en moneda (o mercancias) por `amount` unidades
	var base: float = {food=.55, wood=.7, stone=.9, metal=1.4, goods=1.6, energy=2.2}.get(res, 1.0)
	return amount * base * s.prices.get(res, 1.0) * (1.15 if buy else .72)
func market_trade(res: String, amount: float, buy: bool) -> bool:
	var pay_k := "goods" if s.barter() else "money"
	if res == pay_k: return false
	var v := market(res, amount, buy); var r := s.R()
	if buy:
		if r.res[pay_k] < v: return false
		r.res[pay_k] -= v; r.res[res] += amount; s.prices[res] = minf(2.6, s.prices[res] * 1.02)
	else:
		if r.res.get(res, 0.0) < amount: return false
		r.res[res] -= amount; r.res[pay_k] += v; s.prices[res] = maxf(.4, s.prices[res] * .98)
	return true

# ---------------------------------------------------------------- matrimonios
func candidates(p: Person) -> Array:
	## pretendientes reales de otras casas: [{house, realm, person, chance}]
	var key := "cand_%d" % p.id
	if s.flags.has(key) and s.flags[key].y > s.year - 4:
		return s.flags[key].l.filter(func(c): return c.h == 0 or (s.houses.has(c.h) and s.realms.has(c.r) and s.realms[c.r].ended == 0))
	var pool := []
	for r in s.alive_realms():
		if r.player: continue
		var kp: Prov = s.provs[r.capital]
		if kp.known: pool.append(r)
	var home: Vector2 = s.work_province()._pos
	pool.sort_custom(func(a, b): return s.provs[a.capital]._pos.distance_squared_to(home) < s.provs[b.capital]._pos.distance_squared_to(home))
	pool = pool.slice(0, 12); s._shuffle(pool)
	var out := []; var y := s.year
	for r in pool.slice(0, 6):
		var h: House = s.houses[r.house]
		var q := s.make_person(h.id, h.cul, not p.female, y - clampi(p.age(y) + s.rng.randi_range(-6, 4), 16, 40)); s.people.erase(q.id)
		out.append({h=h.id, r=r.id, p=q.pack()})
	# siempre hay alguien del propio pueblo dispuesto
	for i in 2:
		var q := s.make_person(0, s.DB_cul(p), not p.female, y - clampi(p.age(y) + s.rng.randi_range(-6, 4), 16, 40)); s.people.erase(q.id)
		out.append({h=0, r=0, p=q.pack()})
	s.flags[key] = {y=y, l=out}
	return out
func wed_chance(c: Dictionary) -> float:
	if c.h == 0: return .97
	return chance("marry", s.realms[c.r]).p
func propose(p: Person, c: Dictionary) -> Dictionary:
	if c.has("no") and c.no > s.year: return {ok=false, t=T.s("Ya te han dicho que no.|They already said no.")}
	if s.rng.randf() > wed_chance(c):
		c["no"] = s.year + 6
		return {ok=false, t=T.s("Rechazan la propuesta.|They turn down the proposal.")}
	var q := Person.new(); q.unpack(c.p); s.people[q.id] = q
	s.marry(p, q); s.flags.erase("cand_%d" % p.id)
	if c.h: s.gain("prestige", 12)
	return {ok=true, t=T.f("%s y %s ya son familia.|%s and %s are now family.", [p.first, q.first])}

# ---------------------------------------------------------------- cada anio
func year_tick() -> void:
	var r := s.R(); s.flags["infamy"] = maxf(0.0, s.flags.get("infamy", 0.0) - .22)
	for rt in r.routes.duplicate():
		var o: Realm = s.realms.get(rt.r)
		if o == null or o.ended or at_war(r.id, o.id): r.routes.erase(rt); s.say(T.s("Una ruta comercial se ha cerrado.|A trade route has closed."), "broken-heart")
		elif (s.year - rt.since) % 60 == 59: remember(s.ph, o.house, "trade", .7)
	for id in r.allies.duplicate():
		var o: Realm = s.realms.get(id)
		if o == null or o.ended: r.allies.erase(id)
		elif opinion(o, r) < -25 and s.rng.randf() < .08:
			break_ally(o, r, false); s.say(T.f("%s abandona la alianza.|%s leaves the alliance.", [o.title()]), "cracked-shield", o.capital)
	if s.year % 7 == 0:
		for o in s.realms.values():
			if o.ended == 0 and o.vassal_of == s.pr and opinion(o, r) < -40 and o.strength > r.strength * .5 and s.rng.randf() < .2:
				o.vassal_of = 0; s.say(T.f("%s rompe su vasallaje.|%s breaks its vassalage.", [o.title()]), "breaking-chain", o.capital); s.add_log("unvassal", [o.name], false, "breaking-chain"); s.map_changed.emit()
