class_name Court
extends RefCounted
## La corte: consejo, grandes figuras, reliquias, educacion de los herederos y hazanas.
var s: Sim
var seats := {}            ## puesto -> id de persona
var auto := true           ## cubrir vacantes sin preguntar
var figs: Array = []       ## [{id, k, y, until, bio}]
var relics: Array = []     ## [{id, k, n, o, y, e, on}]
var edu := {}              ## hijo -> habilidad
var tutor := 0             ## hijo al que ensena en persona el gobernante
var deeds := {}            ## hazana -> anio
var goals := {}            ## hazana -> [meta, desde]: se fija al empezar la era segun lo que ya tenias
func _init(sim: Sim) -> void: s = sim
func pack() -> Dictionary: return {seats=seats, auto=auto, figs=figs, relics=relics, edu=edu, tutor=tutor, deeds=deeds, goals=goals}
func unpack(d: Dictionary) -> void:
	for k in ["seats","auto","figs","relics","edu","tutor","deeds","goals"]: if d.has(k): set(k, d[k])

func ready_() -> bool: return not s.nomad()
func mods(m: Dictionary) -> void:
	## suma a los modificadores del reino
	for k in seats:
		var p: Person = s.people.get(seats[k])
		if p and p.alive(): for e in CourtDB.SEATS[k].e: m[e] = m.get(e, 0.0) + CourtDB.SEATS[k].e[e] * p.skill(k)
	for f in figs: for e in CourtDB.FIGS[f.k].e: m[e] = m.get(e, 0.0) + float(CourtDB.FIGS[f.k].e[e])
	for r in relics:
		if not r.on: continue
		var x := relic_eff(r)
		for e in x: m[e] = m.get(e, 0.0) + x[e]

# ------------------------------------------------------------------ consejo
func candidates(k: String) -> Array:
	var o := []
	for p in s.family(): if p.id != s.me and p.age(s.year) >= 16 and p.house == s.ph: o.append(p)
	var sp: Person = s.people.get(s.ME().spouse)
	if sp and sp.alive() and not o.has(sp): o.append(sp)
	for f in figs: if s.people.has(f.id): o.append(s.people[f.id])
	o.sort_custom(func(a, b): return a.skill(k) > b.skill(k))
	return o
func seat_of(id: int) -> String:
	for k in seats: if seats[k] == id: return k
	return ""
func appoint(k: String, id: int) -> void:
	var old := seat_of(id)
	if old: seats.erase(old)
	if id: seats[k] = id
	else: seats.erase(k)
	s.recalc()
func fill_auto() -> void:
	## reparte los puestos vacios buscando la mejor suma, sin mover a quien ya sirve
	for i in 5:
		var bk := ""; var bp := 0; var bv := 3
		for k in CourtDB.SEATS:
			if seats.has(k): continue
			for p in candidates(k):
				if seat_of(p.id): continue
				if p.skill(k) > bv: bv = p.skill(k); bk = k; bp = p.id
				break
		if bk == "": return
		seats[bk] = bp; s.recalc()
func _council_year() -> void:
	for k in seats.keys():
		var p: Person = s.people.get(seats[k])
		if p == null or not p.alive() or p.id == s.me or (p.house != s.ph and p.house != 0): seats.erase(k); s.recalc()
	if auto and seats.size() < 5 and s.year % 3 == 0: fill_auto()

# ------------------------------------------------------------------ grandes figuras
func fig_max() -> int: return 2 + int(s.era / 3)
func fig_chance() -> float:
	var n := 0.0
	for pid in s.R().provs: n += s.provs[pid].count("know") + s.provs[pid].count("faith") * .6 + s.provs[pid].count("craft") * .4
	return minf(.034, .006 + n * .0009 + s.R().res.prestige * .000005) * (1.0 + s.ME().skill("lea") * .02)
func fig_name(f: Dictionary) -> String:
	var p: Person = s.people.get(f.id); return T.s(CourtDB.FIGS[f.k].n[1 if p and p.female else 0])
func arrive(k := "") -> Dictionary:
	if k == "": var ks := CourtDB.FIGS.keys().filter(func(x): return not figs.any(func(f): return f.k == x)); k = ks[s.rng.randi() % ks.size()]
	var F: Dictionary = CourtDB.FIGS[k]; var cul := s.H().cul if s.rng.randf() < .6 else s.provs[s.R().provs[s.rng.randi() % s.R().provs.size()]]._cul
	var p := s.make_person(0, cul, s.rng.randf() < .5, s.year - s.rng.randi_range(24, 38)); var sk: String = "int_" if F.sk == "int" else F.sk; p.set(sk, clampi(p.get(sk) + 6, 11, 18))
	var f := {id=p.id, k=k, y=s.year, bio=CourtDB.BIOS[k][s.rng.randi() % 3]}; figs.append(f); s.stats["figures"] = s.stats.get("figures", 0) + 1; s.recalc()
	s.add_log("figure", [p.first, F.n[1 if p.female else 0]], false, F.icon); return f
func dismiss(id: int) -> void:
	figs = figs.filter(func(f): return f.id != id); var k := seat_of(id); if k: seats.erase(k)
	s.recalc()
func act(id: int) -> String:
	## obra unica: la figura deja la corte despues de darlo todo
	var f := {}
	for x in figs: if x.id == id: f = x
	if f.is_empty(): return ""
	var p: Person = s.people[id]; var r := s.R(); var out := ""
	match f.k:
		"artista":
			var q := add_relic("", p.first, "Obra maestra de %s, hecha para la casa %s.|A masterpiece by %s, made for house %s." % [p.first, s.H().name, p.first, s.H().name]); r.res.prestige += 25 + s.era * 8; out = T.s(q.n)
		"sabio": var g := ceilf(DB.TECH_COST[s.era] * .8); r.res.rp += g; out = T.f("+%s de investigación|+%s research", [T.num(g)])
		"estratega": r.mods.append({e={atk=.10, def=.10}, until=s.year + 40}); r.men += 2; out = T.s("Un ejército nuevo durante 40 años.|A new army for 40 years.")
		"mercader": s.gain("goods" if s.barter() else "money", ceilf(70.0 * s.es())); r.mods.append({e={trade=.15}, until=s.year + 40}); out = T.s("La caravana vuelve cargada.|The caravan returns fully laden.")
		"predicador": r.stab = minf(100.0, r.stab + 14); s.faith.sermon(); out = T.s("Las plazas se llenan para escuchar.|Squares fill up to listen.")
		"constructor": r.mods.append({e={build=.25}, until=s.year + 40}); out = T.s("Se abren canteras y caminos por todo el reino.|Quarries and roads open across the realm.")
		"explorador":
			var c := s.reach(s.work_province().id, 6 + s.era)
			for i in mini(c.size(), 26): s.reveal(c[s.rng.randi() % c.size()], 1)
			if c.size() and s.rng.randf() < .6:
				var pv := s.provs[c[s.rng.randi() % c.size()]]; var q := add_relic("", pv.both(), "Hallada por %s en la gran expedición a %s.|Found by %s on the great expedition to %s." % [p.first, pv._es, p.first, pv._en]); out = T.s(q.n)
			else: out = T.s("Los mapas crecen.|The maps grow.")
			s.map_changed.emit()
		"sanador": s.calam.cure(); r.mods.append({e={health=.2}, until=s.year + 50}); out = T.s("Las fiebres ceden.|The fevers recede.")
	s.add_log("figact", [p.first, CourtDB.FIGS[f.k].act], true, CourtDB.FIGS[f.k].icon); dismiss(id); s.stats["masterworks"] = s.stats.get("masterworks", 0) + 1; return out
func _figs_year() -> void:
	for f in figs.duplicate():
		var p: Person = s.people.get(f.id)
		if p == null or not p.alive(): dismiss(f.id)
	if figs.size() < fig_max() and s.rng.randf() < fig_chance() and s.cooldown.get("fig", 0) <= s.year:
		s.cooldown["fig"] = s.year + 20; var f := arrive(); var p: Person = s.people[f.id]; s.say(T.f("%s, %s, llega a tu corte.|%s, %s, arrives at your court.", [p.first, fig_name(f).to_lower()]), CourtDB.FIGS[f.k].icon)

# ------------------------------------------------------------------ reliquias
func slots() -> int: return 3 + int(s.era / 2)
func add_relic(k: String, who: String, origin: String) -> Dictionary:
	if k == "":
		var o := []
		for x in CourtDB.RELICS: if s.era >= CourtDB.RELICS[x].era[0] and s.era <= CourtDB.RELICS[x].era[1]: o.append(x)
		k = o[s.rng.randi() % o.size()]
	var w := who.split("|"); var R_: Dictionary = CourtDB.RELICS[k]; var of: PackedStringArray = R_.of.split("|")
	var r := {id=s.nid(), k=k, n="%s|%s" % [of[0] % w[0], of[1] % w[-1]], o=origin, y=s.year, e=s.era, on=shown().size() < slots()}
	relics.append(r); s.stats["relics"] = s.stats.get("relics", 0) + 1; s.recalc(); s.add_log("relic", [r.n], true, R_.icon); return r
func shown() -> Array: return relics.filter(func(r): return r.on)
func toggle(id: int) -> bool:
	for r in relics:
		if r.id != id: continue
		if not r.on and shown().size() >= slots(): return false
		r.on = not r.on; s.recalc(); return true
	return false
func age_k(r: Dictionary) -> float: return 1.0 + minf(1.5, (s.year - int(r.y)) / 1000.0 * .5)      # lo antiguo pesa mas
func relic_eff(r: Dictionary) -> Dictionary:
	var o := {}; var k := age_k(r)
	for e in CourtDB.RELICS[r.k].e: o[e] = CourtDB.RELICS[r.k].e[e] * k
	return o
func worth(r: Dictionary) -> float: return ceilf((30.0 + minf(120.0, (s.year - int(r.y)) * .05)) * s.es())
func sell(id: int) -> void:
	for r in relics: if r.id == id: s.gain("goods" if s.barter() else "money", worth(r)); s.R().res.prestige = maxf(0.0, s.R().res.prestige - 10); s.add_log("relic_sold", [r.n], false, "cash")
	relics = relics.filter(func(r): return r.id != id); s.recalc()
func give(id: int, house: int) -> void:
	## una reliquia regalada se recuerda durante siglos
	for r in relics: if r.id == id: s.dip.remember(s.ph, house, "relic"); s.add_log("relic_gift", [r.n, s.houses[house].name], true, "present")
	relics = relics.filter(func(r): return r.id != id); s.recalc()
func lose_relic(to: int) -> void:
	if relics.is_empty(): return
	var r: Dictionary = relics[s.rng.randi() % relics.size()]; relics.erase(r); s.recalc(); s.add_log("relic_lost", [r.n, s.houses[to].name if s.houses.has(to) else "—"], true, "broken-heart")
	s.say(T.f("Se llevan %s.|They take %s.", [T.s(r.n)]), "broken-heart")
	if s.houses.has(to): s.dip.remember(to, s.ph, "looted")
func after_ruler(p: Person) -> void:
	## los reinados largos o celebres dejan un objeto a la casa
	var reign := p.ruled.y - p.ruled.x
	if s.nomad() or reign < 18 or s.rng.randf() > (.30 if p.nick != "" else .10) * (1.0 if relics.size() < 14 else .35): return
	var by := "" 
	if p.skill("mar") >= 11: by = ["lanza","espada","casco","estandarte"][s.rng.randi() % 4]
	elif p.skill("lea") >= 11: by = ["tablilla","libro","cristal","reloj"][s.rng.randi() % 4]
	else: by = ["corona","caliz","vasija","cuadro","idolo"][s.rng.randi() % 5]
	if s.era < CourtDB.RELICS[by].era[0] or s.era > CourtDB.RELICS[by].era[1]: by = ""
	add_relic(by, p.first, "Perteneció a %s, que gobernó %d años.|Belonged to %s, who ruled for %d years." % [p.first, reign, p.first, reign])

# ------------------------------------------------------------------ educacion
func kids() -> Array:
	var o := []
	for p in s.family(): if p.house == s.ph and p.age(s.year) >= 5 and p.age(s.year) < 16: o.append(p)
	o.sort_custom(func(a, b): return a.born < b.born); return o
func edu_of(p: Person) -> String:
	if edu.has(p.id): return edu[p.id]
	var b := "ste"; var bv := -1
	for k in DB.SKILLS: if p.skill(k) > bv: bv = p.skill(k); b = k
	return b
const EDU_TR := {dip=["generoso","honesto"], mar=["valiente","robusto"], ste=["justo","avaro"], int=["astuto","ambicioso"], lea=["sabio","sereno"]}
func _edu_year() -> void:
	for p in kids():
		var k := edu_of(p); var m: Person = s.people.get(seats.get(k, 0)); var q := .13 + (m.skill(k) * .008 if m else 0.0) + (s.ME().skill(k) * .012 if tutor == p.id else 0.0)
		if s.rng.randf() < q: var f: String = "int_" if k == "int" else k; p.set(f, mini(18, p.get(f) + 1))
		if p.age(s.year) == 15:
			if s.rng.randf() < .35 + (.25 if tutor == p.id else 0.0): s._add_trait(p, EDU_TR[k][s.rng.randi() % 2])
			edu.erase(p.id); if tutor == p.id: tutor = 0
	if s.year % 40 == 0: for id in edu.keys(): if not s.people.has(id) or not s.people[id].alive(): edu.erase(id)

# ------------------------------------------------------------------ hazanas
func _count(l: String) -> int:
	var n := 0
	for pid in s.R().provs: n += s.provs[pid].count(l)
	return n
func metric(k: String) -> float:
	var r := s.R()
	match k:
		"known": return s.provs.filter(func(p): return p and p.known).size()
		"caves": return s.stats.caves
		"family": return s.family().size()
		"provs": return r.provs.size()
		"routes": return r.routes.size()
		"faith": return s.faith.followers(r.faith) if r.faith else 0
		"council": return seats.size()
		"battles": return s.stats.battles
		"relics": return relics.size()
		"wonders": return _count("wonder")
		"allies": return r.allies.size()
		"dev": var b := 0.0; for pid in r.provs: b = maxf(b, s.provs[pid].dev); return b
		"figures": return s.stats.get("figures", 0)
		"stab": return r.stab
		"walls": return r.provs.filter(func(x): return s.provs[x].count("wall") > 0).size()
		"vassals": return s.realms.values().filter(func(o): return o.ended == 0 and o.vassal_of == s.pr).size()
		"branches": return s.houses.values().filter(func(h): return h.parent == s.ph).size()
		"ports": return r.provs.filter(func(x): return s.provs[x].count("port") > 0).size()
		"craft", "know", "power": return _count(k)
		"rich": return 1.0 if r.res.money >= 900.0 * s.es() else 0.0
		"relief": return s.stats.get("relief", 0)
		"colonies": return s.cosmos.own.size()
		"share": return s.share() * 100.0
		"mast": var n := 0; for q in s.flags.get("mast", {}): n += int(s.flags.mast[q]); return n
	return 0
## meta de una hazana de la era: nunca viene hecha de la era anterior
func goal(d: Array) -> Array:
	if goals.has(d[0]): return goals[d[0]]
	var m := metric(d[4]); var b := float(d[5]); var g := [b, 0.0]
	match d[4]:
		"battles", "relief", "branches": g = [m + b, m]
		"figures": g = [maxf(b, m + ceilf(b * .25)), 0.0]
		"provs", "faith": g = [clampf(ceilf(m * 1.2), b, maxf(b, 100.0)), 0.0]
		"walls", "ports", "craft", "know", "wonders", "vassals": g = [maxf(b, m + ceilf(b * .34)) if m >= b else b, 0.0]
	goals[d[0]] = g; return g
## texto en los dos idiomas
func deed_text(d: Array) -> String: var g := goal(d); return d[3].replace(str(int(d[5])), str(int(g[0] - g[1])))
func _deeds_year() -> void:
	if (s.year + 3) % 4: return
	for d in CourtDB.deeds_of(s.era):
		if deeds.has(d[0]) or metric(d[4]) < goal(d)[0]: continue
		deeds[d[0]] = s.year; var pr := 12 + s.era * 6; s.R().res.prestige += pr; s.R().res.rp += ceilf(DB.TECH_COST[s.era] * .2)
		s.add_log("feat", [d[2]], true, "laurels-trophy"); s.say(T.f("Hazaña cumplida: %s (+%d de prestigio)|Deed accomplished: %s (+%d prestige)", [T.s(d[2]), pr]), "laurels-trophy")
		if CourtDB.deeds_of(s.era).all(func(x): return deeds.has(x[0])): add_relic("", s.H().name, "Hecha para recordar que la casa %s cumplió todas las hazañas de su era.|Made to remember that house %s accomplished every deed of its age." % [s.H().name, s.H().name])

func year_tick() -> void:
	if s.nomad(): _edu_year(); _deeds_year(); return
	_council_year(); _figs_year(); _edu_year(); _deeds_year()
