class_name SimWar
extends RefCounted
## Ejercitos, batallas, asedios y paz.
signal battle_started(b: Dictionary)
signal battle_ended(b: Dictionary)
var s: Sim
var battle := {}           ## batalla interactiva en curso
var interactive := false
func _init(sim: Sim) -> void: s = sim

const TACTICS := {
	charge={n="Carga|Charge", icon="sword-clash", beats="flank", d="Golpe frontal. Vence al flanqueo.|Frontal blow. Beats flanking."},
	flank={n="Flanqueo|Flank", icon="divert", beats="hold", d="Rodear al enemigo. Vence a la defensa cerrada.|Surround the enemy. Beats a tight defence."},
	hold={n="Muro|Wall", icon="shield-reflect", beats="charge", d="Aguantar y contragolpear. Vence a la carga.|Hold and strike back. Beats a charge."},
}
const REG_MEN: Array[int] = [0, 20, 100, 250, 480, 400, 700, 1200, 3000, 2000, 800]

# ---------------------------------------------------------------- fuerza
func unit_power(k: String, siege := false) -> float:
	var U: Dictionary = DB.UNITS[k]
	return U.atk * (U.get("siege", 1.0) if siege else 1.0)
func power(a: Army, siege := false) -> float:
	var v := 0.0
	for k in a.units: v += a.units[k] * unit_power(k, siege)
	var r: Realm = s.realms[a.realm]; var c: Person = s.people.get(a.commander)
	v *= 1.0 + s.mod(r, "atk")
	if c and c.alive(): v *= 1.0 + c.skill("mar") * .028
	elif not r.player: v *= 1.12
	return v * (.5 + a.morale * .5)
func toughness(a: Army) -> float:
	var v := 0.0
	for k in a.units: v += a.units[k] * DB.UNITS[k].def
	return v * (1.0 + s.mod(s.realms[a.realm], "def"))
func men_of(a: Army) -> int: return int(a.size() * REG_MEN[s.era])

func recruit_cost(k: String) -> Dictionary:
	var c := s.cost_of(DB.UNITS[k].cost, s.es())
	if s.era >= 3: c["money"] = ceilf(5.0 * s.es() * DB.UNITS[k].atk)
	return c
func can_recruit(k: String) -> String:
	var U: Dictionary = DB.UNITS[k]
	if s.era < U.get("from", 1): return T.s("Aún no existe en esta era.|Does not exist in this era yet.")
	if s.nomad(): return T.s("Primero funda tu tribu.|Found your tribe first.")
	if s.R().men < 1.0: return T.s("No quedan hombres disponibles.|No men available.")
	if not s.can_pay(recruit_cost(k)): return T.s("Faltan recursos.|Not enough resources.")
	return ""
func recruit(k: String, a: Army = null) -> bool:
	if can_recruit(k) != "": return false
	if a == null: a = home_army()
	if a == null: a = new_army(s.pr, s.R().capital)
	s.pay(recruit_cost(k)); s.R().men -= 1.0; a.units[k] = a.units.get(k, 0.0) + 1.0
	return true
func home_army() -> Army:
	for a in s.armies.values(): if a.realm == s.pr and a.pid == s.R().capital and a.path.is_empty(): return a
	return null
func new_army(rid: int, pid: int) -> Army:
	var a := Army.new(); a.id = s.nid(); a.realm = rid; a.pid = pid
	var n := 1; var used := s.armies.values().filter(func(x): return x.realm == rid).map(func(x): return x.name)
	while used.has(T.roman(n)): n += 1
	a.name = T.roman(n); s.armies[a.id] = a
	if rid == s.pr and s.ME().age(s.year) >= 16 and s.ME().age(s.year) < 60 and not s.armies.values().any(func(x): return x.commander == s.me): a.commander = s.me
	s.map_changed.emit()
	return a
func disband(a: Army) -> void:
	if a.realm == s.pr: s.R().men += a.size()
	s.armies.erase(a.id); s.map_changed.emit()
func merge(a: Army, b: Army) -> void:
	for k in b.units: a.units[k] = a.units.get(k, 0.0) + b.units[k]
	if a.commander == 0: a.commander = b.commander
	s.armies.erase(b.id); s.map_changed.emit()
func split(a: Army) -> Army:
	if a.size() < 2: return null
	var b := new_army(a.realm, a.pid); b.war = a.war; b.commander = 0
	for k in a.units.keys():
		var h := floorf(a.units[k] / 2.0)
		if h > 0: b.units[k] = h; a.units[k] -= h
	if b.size() <= 0: s.armies.erase(b.id); return null
	return b
func order(a: Army, pid: int) -> bool:
	if a.pid == pid: a.path.clear(); a.prog = 0; return true
	var p := s.dip.path(a.pid, pid, s.sea_range(s.realms[a.realm]))
	if p.size() < 2: return false
	a.path = p.slice(1); a.prog = 0.0
	return true
func step_km(a: Army) -> Array:
	## [km del siguiente tramo, es_mar]
	var p := s.provs[a.pid]; var n: int = a.path[0]
	if p._adj.has(n): return [p._pos.distance_to(s.provs[n]._pos) * 9.8, false]
	for l in p._sea: if l[0] == n: return [float(l[1]), true]
	return [900.0, true]
func speed(a: Army, sea: bool) -> float:
	var v: float = [0, 420, 480, 560, 650, 620, 720, 1300, 2600, 4200, 9000][s.era]
	if sea: v = [0, 300, 450, 700, 900, 1000, 2600, 4000, 7000, 9000, 15000][s.era]
	return v * (1.0 + s.mod(s.realms[a.realm], "move")) * (1.15 if a.units.get("cav", 0.0) > a.size() * .5 else 1.0)

# ---------------------------------------------------------------- guerras
func declare(a: Realm, d: Realm, casus := "conquest", goal := 0) -> War:
	var w := War.new(); w.id = s.nid(); w.a = a.id; w.d = d.id; w.start = s.year; w.casus = casus
	w.goal = goal if goal else _goal(a, d)
	s.wars[w.id] = w
	s.dip.remember(a.house, d.house, "war", .6 if casus in ["revenge","reclaim"] else 1.0)
	if a.allies.has(d.id): s.dip.break_ally(a, d)
	if a.player or d.player:
		# llamada a los aliados
		for id in d.allies.duplicate():
			var o: Realm = s.realms.get(id)
			if o and o.ended == 0 and id != a.id and not a.allies.has(id) and (o.player or s.rng.randf() < .55 + s.dip.opinion(o, d) / 150.0): w.dh.append(id)
		for id in a.allies.duplicate():
			var o: Realm = s.realms.get(id)
			if o and o.ended == 0 and id != d.id and not w.dh.has(id) and (o.player or s.rng.randf() < .3 + s.dip.opinion(o, a) / 150.0): w.ah.append(id)
		for r in s.realms.values(): if r.ended == 0 and r.vassal_of == s.pr and r.id not in [a.id, d.id]: (w.ah if a.player else w.dh).append(r.id)
		if a.player:
			if casus == "conquest": s.dip.infamy(7); s.R().stab -= 3
			elif casus == "none": s.dip.infamy(12); s.R().stab -= 6
		s.add_log("war", [s.houses[a.house].name, s.houses[d.house].name, d.name], true, "crossed-swords")
		for id in [w.a, w.d] + w.ah + w.dh: if id != s.pr: _raise(s.realms[id], w)
		if d.player: s.say(T.f("¡%s te declara la guerra!|%s declares war on you!", [a.title()]), "crossed-swords", a.capital)
	s.map_changed.emit()
	return w
func _goal(a: Realm, d: Realm) -> int:
	var best := 0; var bv := -1.0
	for pid in d.provs:
		var v := s.provs[pid].dev + s.rng.randf() * 10
		if s.provs[pid].nat == a.id: v += 60
		var adj := false
		for n in s.provs[pid]._adj: if s.provs[n].owner == a.id: adj = true
		if adj: v += 35
		if v > bv: bv = v; best = pid
	return best
func _raise(r: Realm, w: War) -> void:
	var tot := maxf(2.0, r.strength * s.rng.randf_range(.7, .95)); var n := 1 if tot < 9 else (2 if tot < 24 else 3)
	for i in n:
		var a := new_army(r.id, r.capital if i == 0 or r.provs.size() < 2 else r.provs[s.rng.randi() % r.provs.size()]); a.war = w.id
		var t := tot / n
		a.units = {inf=ceilf(t * .5), rng=ceilf(t * .3)}
		if s.era >= 2: a.units["cav"] = floorf(t * .2)
		if s.era >= 3 and t > 5: a.units["art"] = floorf(t * .12)
		if r.ruler and i == 0: a.commander = r.ruler

func casus_for(a: Realm, d: Realm) -> Array:
	## motivos disponibles: [id, texto]
	var l := []
	for pid in d.provs: if s.provs[pid].nat == a.id: l.append(["reclaim", "Reclamar tierras de tu gente|Reclaim your people's lands"]); break
	if s.dip.mem_sum(a.house, d.house) < -22: l.append(["revenge", "Vengar viejas ofensas|Avenge old offences"])
	if s.houses[d.house].parent == a.house or s.houses[a.house].parent == d.house: l.append(["kin", "Reunificar la sangre|Reunite the bloodline"])
	l.append(["conquest", "Conquista|Conquest"])
	return l

# ---------------------------------------------------------------- cada anio
func year_tick() -> void:
	for a in s.armies.values():
		if not s.armies.has(a.id): continue
		if a.realm != s.pr: _ai_army(a)
		_move(a)
	for a in s.armies.values().duplicate():
		if not s.armies.has(a.id): continue
		var foe := _enemy_at(a)
		if foe: _clash(a, foe)
	for a in s.armies.values(): if s.armies.has(a.id): _siege(a)
	for w in s.wars.values().duplicate():
		if w.ended: continue
		if w.side(s.pr) != 0: _war_player(w)
		else: _war_abstract(w)
	for a in s.armies.values().duplicate():
		if a.size() < .5 or s.realms[a.realm].ended or (a.realm != s.pr and (not s.wars.has(a.war) or s.wars[a.war].ended)): s.armies.erase(a.id); continue
		var home: bool = s.provs[a.pid].owner == a.realm
		a.morale = minf(1.0, a.morale + (.12 if home else .04))
		if not home and a.path.is_empty() and s.dip.at_war(a.realm, s.provs[a.pid].owner) and s.rng.randf() < .5:
			for k in a.units: a.units[k] *= .985
	if s.year % 20 == 0:
		for id in s.wars.keys(): if s.wars[id].ended and s.year - s.wars[id].ended > 40: s.wars.erase(id)

func _move(a: Army) -> void:
	if a.path.is_empty(): return
	var left := 1.0
	while left > 0.0 and a.path.size():
		var st := step_km(a); var need: float = (1.0 - a.prog) * st[0] / speed(a, st[1])
		if need > left: a.prog += left * speed(a, st[1]) / st[0]; break
		left -= need; a.pid = a.path[0]; a.path.remove_at(0); a.prog = 0.0
		if a.realm == s.pr: s.reveal(a.pid, 1)
		if _enemy_at(a) or (s.provs[a.pid].owner and s.dip.at_war(a.realm, s.provs[a.pid].owner) and s.provs[a.pid].occ != a.realm and a.realm != s.pr): break

func _enemy_at(a: Army) -> Army:
	for b in s.armies.values(): if b.pid == a.pid and b.realm != a.realm and b.size() > 0 and s.dip.at_war(a.realm, b.realm): return b
	return null

func _ai_army(a: Army) -> void:
	var w: War = s.wars.get(a.war)
	if w == null or w.ended: return
	if not a.path.is_empty() and s.rng.randf() < .85: return
	var mine := w.side(a.realm); var best := 0; var bv := 1e9; var my := s.provs[a.pid]; var here: Vector2 = my._pos
	var pw := power(a)
	if my.owner and w.side(my.owner) == -mine and my.occ != a.realm and s.realms[my.occ if my.occ else my.owner].id != a.realm and not _enemy_at(a): return  # sigue el asedio
	var km := s.sea_range(s.realms[a.realm])
	for b in s.armies.values():
		if w.side(b.realm) == -mine:
			var d: float = s.provs[b.pid]._pos.distance_to(here); var q := power(b) / maxf(.1, pw)
			if q < 1.15: d *= .5
			else: d *= 2.5
			if d < bv: bv = d; best = b.pid
	for rid in ([w.d] + w.dh if mine == 1 else [w.a] + w.ah):
		var o: Realm = s.realms[rid]
		for pid in o.provs:
			if s.provs[pid].occ and w.side(s.provs[pid].occ) == mine: continue
			var d: float = s.provs[pid]._pos.distance_to(here) * (.8 if pid == w.goal else 1.0)
			if d < bv: bv = d; best = pid
	for pid in s.realms[a.realm].provs:
		if s.provs[pid].occ and w.side(s.provs[pid].occ) == -mine:
			var d: float = s.provs[pid]._pos.distance_to(here) * .5
			if d < bv: bv = d; best = pid
	if best and best != a.pid:
		var p := s.dip.path(a.pid, best, km)
		if p.size() >= 2: a.path = p.slice(1); a.prog = 0

func _siege(a: Army) -> void:
	if a.path.size() and a.prog > 0: return
	var p := s.provs[a.pid]
	if p.owner == 0: return
	var w := s.dip.at_war(a.realm, p.owner)
	if w == null:
		if p.owner == a.realm and p.occ and not _enemy_at(a): p.occ = 0; p.siege = 0; s.map_changed.emit()
		else:
			w = s.dip.at_war(a.realm, p.occ) if p.occ else null
			if w and w.side(p.owner) == w.side(a.realm): p.occ = 0; p.siege = 0; s.map_changed.emit()
		return
	if p.occ and w.side(p.occ) == w.side(a.realm): return
	if _enemy_at(a): return
	p.siege += power(a, true) / maxf(2.0, 3.2 * s.fort(p) * (4.0 + s.realms[p.owner].provs.size() * .25) * DB.TERRAIN[p._ter].def)
	if p.siege >= 1.0:
		p.siege = 0; p.occ = a.realm; p.pop *= .94
		var v := (22.0 if s.realms[p.owner].capital == p.id else 11.0) + (8.0 if p.id == w.goal else 0.0)
		w.score = clampf(w.score + v * w.side(a.realm), -100, 100)
		if a.realm == s.pr:
			s.add_log("siege", [p.both()], false, "castle"); s.say(T.f("Tomas %s|You take %s", [p.name()]), "conqueror", p.id)
			s.gain("money", 6.0 * s.es()); s.gain("goods", 5.0 * s.es())
		elif p.owner == s.pr: s.say(T.f("Has perdido %s|You have lost %s", [p.name()]), "broken-shield", p.id)
		s.map_changed.emit()

# ---------------------------------------------------------------- batalla
func _clash(a: Army, b: Army) -> void:
	var pl := a.realm == s.pr or b.realm == s.pr
	var bt := make_battle(a, b)
	if pl and interactive and battle.is_empty(): battle = bt; battle_started.emit(bt); return   # solo una en pantalla por anio; el resto se resuelve sola
	while not bt.over: round_(bt, _best_tactic(bt, 0), _ai_tactic())
	finish(bt)
## la batalla sigue siendo posible: ambos ejercitos existen y siguen enfrentados
func can_fight(bt: Dictionary) -> bool: return s.armies.has(bt.a) and s.armies.has(bt.b) and not bt.over
func make_battle(a: Army, b: Army) -> Dictionary:
	if b.realm == s.pr: var t := a; a = b; b = t
	var def_home: bool = s.provs[a.pid].owner == b.realm
	return {a=a.id, b=b.id, pid=a.pid, a0=a.size(), b0=b.size(), am=a.morale, bm=b.morale, n=0, log=[], over=false, won=0, y=s.year, bonus_b=DB.TERRAIN[s.provs[a.pid]._ter].def if def_home else 1.0, bonus_a=1.0 if def_home else (DB.TERRAIN[s.provs[a.pid]._ter].def if s.provs[a.pid].owner == a.realm else 1.0)}
func _ai_tactic() -> String: return TACTICS.keys()[s.rng.randi() % 3]
func _best_tactic(_b: Dictionary, _i: int) -> String: return _ai_tactic()
func round_(bt: Dictionary, ta: String, tb: String) -> Dictionary:
	var a: Army = s.armies[bt.a]; var b: Army = s.armies[bt.b]
	var ka := 1.0; var kb := 1.0
	if TACTICS[ta].beats == tb: ka = 1.35; kb = .8
	elif TACTICS[tb].beats == ta: kb = 1.35; ka = .8
	var pa: float = power(a) * bt.bonus_a * ka * s.rng.randf_range(.85, 1.15); var pb: float = power(b) * bt.bonus_b * kb * s.rng.randf_range(.85, 1.15)
	var la := clampf(.17 * pb / maxf(.5, toughness(a)), .02, .5); var lb := clampf(.17 * pa / maxf(.5, toughness(b)), .02, .5)
	for k in a.units: a.units[k] *= 1.0 - la
	for k in b.units: b.units[k] *= 1.0 - lb
	bt.am = maxf(0.0, bt.am - la * 1.5 * (1.15 if ka < 1 else .9)); bt.bm = maxf(0.0, bt.bm - lb * 1.5 * (1.15 if kb < 1 else .9))
	a.morale = bt.am; b.morale = bt.bm; bt.n += 1
	var e := {ta=ta, tb=tb, la=la, lb=lb, ka=ka}
	bt.log.append(e)
	if bt.am <= .28 or bt.bm <= .28 or bt.n >= 6 or a.size() < .6 or b.size() < .6:
		bt.over = true; bt.won = 1 if (bt.am * a.size() / maxf(.1, bt.a0)) >= (bt.bm * b.size() / maxf(.1, bt.b0)) else -1
	return e
func retreat(bt: Dictionary) -> void:
	bt.over = true; bt.won = -1; bt.am = maxf(.1, bt.am - .15); bt["fled"] = true
func finish(bt: Dictionary) -> void:
	var a: Army = s.armies.get(bt.a); var b: Army = s.armies.get(bt.b)
	battle = {}
	if a == null or b == null: return
	var w := s.dip.at_war(a.realm, b.realm)
	var win := a if bt.won == 1 else b; var lose := b if bt.won == 1 else a
	for k in lose.units: lose.units[k] *= (.92 if bt.get("fled", false) else .78)
	for x in [a, b]:
		for k in x.units.keys(): if x.units[k] < .35: x.units.erase(k)
	win.morale = minf(1.0, win.morale + .2); lose.morale = maxf(.25, lose.morale)
	var lost: float = (bt.b0 - b.size()) if bt.won == 1 else (bt.a0 - a.size())
	if w:
		w.score = clampf(w.score + clampf(4.0 + lost * 1.1, 4, 26) * w.side(win.realm), -100, 100)
		w.battles.append([s.year, bt.pid, win.realm, int(bt.a0 * REG_MEN[s.era]), int(bt.b0 * REG_MEN[s.era])])
	# retirada
	if lose.size() < 1.2: s.armies.erase(lose.id)
	else:
		var nb: Array = s.provs[lose.pid]._adj.filter(func(x): return s.provs[x].owner == lose.realm)
		if nb.is_empty(): nb = s.provs[lose.pid]._adj
		if nb.is_empty(): s.armies.erase(lose.id)
		else: lose.pid = nb[s.rng.randi() % nb.size()]; lose.path.clear(); lose.prog = 0
	if a.realm == s.pr or b.realm == s.pr:
		s.stats.battles += 1; var pw: bool = win.realm == s.pr; var other: Realm = s.realms[(lose if pw else win).realm]
		s.add_log("battle_won" if pw else "battle_lost", [s.provs[bt.pid].both(), s.houses[other.house].name, str(int((bt.a0 + bt.b0) * REG_MEN[s.era]))], bt.a0 + bt.b0 > 24, "sword-clash")
		if pw: s.gain("prestige", 5 + lost)
		var c: Person = s.people.get((a if a.realm == s.pr else b).commander)
		if c and c.alive() and s.rng.randf() < (.05 if pw else .14):
			if s.rng.randf() < .45: s.kill(c, "la batalla de %s|the battle of %s" % [s.provs[bt.pid]._es, s.provs[bt.pid]._en])
			else: c.wound = 3; s.say(T.f("%s ha sido herido en combate.|%s was wounded in battle.", [c.first]), "medical-pack")
	battle_ended.emit(bt); s.map_changed.emit()

# ---------------------------------------------------------------- paz
func occupied(w: War, side: int) -> Array:
	var o := []
	for rid in ([w.d] + w.dh if side == 1 else [w.a] + w.ah):
		for pid in s.realms[rid].provs: if s.provs[pid].occ and w.side(s.provs[pid].occ) == side: o.append(pid)
	return o
func prov_price(pid: int) -> float:
	var p := s.provs[pid]; var o: Realm = s.realms[p.owner]
	return (9.0 + p.dev / 9.0 + (10.0 if o.capital == pid else 0.0)) * (.6 if p.nat == s.pr else 1.0)
func my_score(w: War) -> float: return w.score * w.side(s.pr)
func offer_ok(w: War, price: float) -> bool: return my_score(w) >= price
func peace(w: War, takes: Array, extra := "") -> void:
	## el jugador impone condiciones como vencedor
	var foe: Realm = s.realms[w.d if w.side(s.pr) == 1 else w.a]
	for pid in takes:
		if s.provs[pid].owner == s.pr: continue
		var ow: Realm = s.realms[s.provs[pid].owner]; var cap: bool = ow.capital == pid and ow.provs.size() > 1
		s.set_owner(pid, s.pr); s.stats.provinces_taken += 1; s.flags["reign_prov"] = s.flags.get("reign_prov", 0) + 1
		s.add_log("conquer", [s.provs[pid].both(), s.houses[ow.house].name], true, "conqueror")
		if cap and s.rng.randf() < .45: var hn: String = s.houses[ow.house].name; s.court.add_relic("", hn, "Tomada de la casa %s al caer %s.|Taken from house %s when %s fell." % [hn, s.provs[pid]._es, hn, s.provs[pid]._en]); s.dip.remember(s.ph, ow.house, "looted")
	if takes.size(): s.dip.remember(s.ph, foe.house, "took", minf(1.8, .6 + takes.size() * .3)); s.dip.infamy(2.5 * takes.size() * (.4 if w.casus in ["reclaim","kin"] else 1.0))
	match extra:
		"tribute": var g := ceilf(30.0 * s.es() * (1.0 + foe.provs.size() * .2)); s.gain("money", g); s.dip.remember(s.ph, foe.house, "tribute")
		"vassal": if foe.ended == 0: s.dip.make_vassal(foe)
		"mercy": s.dip.remember(s.ph, foe.house, "mercy"); s.gain("prestige", 25); s.dip.world_op(6)
	s.stats.wars_won += 1 if my_score(w) > 0 else 0
	_end_war(w)
	s.add_log("peace", [s.houses[foe.house].name], false, "peace-dove"); s.gain("prestige", 15 if takes.size() or extra else 0)
func surrender(w: War) -> void:
	var foe: Realm = s.realms[w.a if w.side(s.pr) == -1 else w.d]
	_foe_takes(w, foe)
func _foe_takes(w: War, foe: Realm) -> void:
	var occ := occupied(w, -w.side(s.pr)).filter(func(x): return s.provs[x].owner == s.pr)
	occ.sort_custom(func(a, b): return (1 if a == w.goal else 0) > (1 if b == w.goal else 0))
	var n := mini(occ.size(), maxi(1, int(-my_score(w) / 22.0)))
	if occ.slice(0, n).has(s.R().capital): s.court.lose_relic(foe.house)
	for pid in occ.slice(0, n):
		s.set_owner(pid, foe.id); s.add_log("lost", [s.provs[pid].both(), s.houses[foe.house].name], true, "broken-shield")
	if n and occ.size(): s.dip.remember(foe.house, s.ph, "took", minf(1.8, .6 + n * .3))
	var g: float = minf(s.R().res.money * .4, 60.0 * s.es()); s.R().res.money -= g; s.R().res.prestige = maxf(0, s.R().res.prestige - 20)
	s.stats.wars_lost += 1; _end_war(w)
	s.say(T.f("Paz amarga con %s.|A bitter peace with %s.", [foe.title()]), "peace-dove")
	if s.R().provs.is_empty(): s.ev.exile(foe)
func white_peace(w: War) -> void:
	var foe: Realm = s.realms[w.d if w.side(s.pr) == 1 else w.a]
	s.dip.remember(s.ph, foe.house, "peace"); _end_war(w); s.add_log("peace", [s.houses[foe.house].name], false, "peace-dove")
func _end_war(w: War) -> void:
	w.ended = s.year
	for a in [w.a] + w.ah:
		for d in [w.d] + w.dh:
			if s.realms.has(a) and s.realms.has(d): s.realms[a].truce[d] = s.year + 12; s.realms[d].truce[a] = s.year + 12
	if w.side(s.pr) != 0:
		var us := ([w.a] + w.ah) if w.side(s.pr) == 1 else ([w.d] + w.dh)
		for id in us: if id != s.pr and s.realms.has(id): s.dip.remember(s.realms[id].house, s.ph, "aid")
	for p in s.provs:
		if p and p.occ and (w.side(p.occ) != 0) and (p.owner == 0 or w.side(p.owner) != 0): p.occ = 0; p.siege = 0
	for a in s.armies.values().duplicate(): if a.realm != s.pr and a.war == w.id: s.armies.erase(a.id)
	s.map_changed.emit()
func vanish(o: Realm, by: int) -> void:
	if by and s.realms.has(by): _annex(s.realms[by], o)
	else: _annex(null, o)
func _annex(winner: Realm, loser: Realm) -> void:
	if loser.ended: return
	loser.ended = s.year; loser.capital = 0
	var h: House = s.houses[loser.house]; h.exile = true; h.realm = 0
	if winner: s.dip.remember(winner.house, loser.house, "annexed")
	for r in s.realms.values(): r.allies.erase(loser.id); if r.vassal_of == loser.id: r.vassal_of = 0
	if loser.vassal_of: loser.vassal_of = 0
	for w in s.wars.values():
		if w.ended == 0 and (w.a == loser.id or w.d == loser.id): w.ended = s.year
	for a in s.armies.values().duplicate(): if a.realm == loser.id: s.armies.erase(a.id)
	if s.people.has(loser.ruler) and not s.people[loser.ruler].dynast: s.people.erase(loser.ruler)
	if winner and winner.player: s.add_log("annex", [h.name, loser.name], true, "burning-embers"); s.gain("prestige", 40)

func _war_player(w: War) -> void:
	var foe: Realm = s.realms[w.d if w.side(s.pr) == 1 else w.a]
	if foe.ended: w.ended = s.year; return
	var sc := my_score(w); var dur := s.year - w.start
	# el objetivo ocupado inclina la guerra con el tiempo
	if s.provs[w.goal].occ: w.score = clampf(w.score + 1.2 * w.side(s.provs[w.goal].occ), -100, 100)
	else: w.score = move_toward(w.score, 0, .25)
	if sc <= -70: s.say(T.s("Tu casa ya no puede sostener la guerra.|Your house can no longer sustain the war."), "broken-shield"); _foe_takes(w, foe); return
	if dur > 6 and s.rng.randf() < .12 and w.id != s.cooldown.get("ask_w", 0):
		if sc > 18: s.ev.peace_offer(w, foe, "submit")
		elif sc < -22: s.ev.peace_offer(w, foe, "demand")
		elif dur > 12: s.ev.peace_offer(w, foe, "white")

func _war_abstract(w: War) -> void:
	var a: Realm = s.realms[w.a]; var d: Realm = s.realms[w.d]
	if a.ended or d.ended: w.ended = s.year; return
	var k := a.strength * (1.0 + s.mod(a, "atk")) / maxf(.5, d.strength * 1.15 * (1.0 + s.mod(d, "def")))
	w.score += (clampf(log(k), -1.0, 1.0) * 9.0) + s.rng.randfn(0, 9)
	var dur := s.year - w.start
	if absf(w.score) < 45 and dur < 14: return
	if absf(w.score) >= 30:
		var win := a if w.score > 0 else d; var lose := d if w.score > 0 else a
		var n := 1 + int(absf(w.score) > 60) + int(s.rng.randf() < .3)
		var took := 0
		for i in n:
			var c: Array = lose.provs.filter(func(x): return s.provs[x]._adj.any(func(y): return s.provs[y].owner == win.id) or x == w.goal)
			if c.is_empty(): break
			c.sort_custom(func(x, y): return (x == w.goal) and (y != w.goal))
			s.set_owner(c[0], win.id); took += 1
			if lose.provs.is_empty(): break
		if took: s.dip.remember(win.house, lose.house, "took")
	_end_war(w)
