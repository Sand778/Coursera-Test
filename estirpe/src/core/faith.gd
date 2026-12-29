class_name Faith
extends RefCounted
## Religiones del mundo: nacen, se extienden de provincia en provincia, se parten y pesan en la diplomacia.
var s: Sim
var all := {}              ## id -> {id, n, ic, col, ten, y, h, pid, from}
var miss_y := 0            ## proxima mision
func _init(sim: Sim) -> void: s = sim
func pack() -> Dictionary: return {all=all, miss_y=miss_y}
func unpack(d: Dictionary) -> void: all = d.all; miss_y = int(d.miss_y)

func get_(id: int) -> Dictionary: return all.get(id, {})
func title(id: int) -> String: return T.s(all[id].n) if all.has(id) else T.s("Viejas costumbres|Old ways")
var _cnt := {}; var _cnt_y := -1
func followers(id: int) -> int:
	if _cnt_y != s.year:
		_cnt_y = s.year; _cnt = {}
		for p in s.provs: if p and p.owner: _cnt[p.faith] = _cnt.get(p.faith, 0) + 1
	return _cnt.get(id, 0)
func unity(r: Realm) -> float:
	if r.faith == 0 or r.provs.is_empty(): return 0.0
	var n := 0.0
	for pid in r.provs: if s.provs[pid].faith == r.faith: n += 1
	return n / r.provs.size()
func mods(m: Dictionary) -> void:
	var r := s.R(); if r.faith == 0 or not all.has(r.faith): return
	var u := unity(r)
	for t in all[r.faith].ten: for e in CourtDB.TENETS[t].e: m[e] = m.get(e, 0.0) + float(CourtDB.TENETS[t].e[e]) * u
func stab() -> float:
	var r := s.R(); return 0.0 if r.faith == 0 else unity(r) * 9.0 - 3.0
func opinion(a: Realm, b: Realm) -> float:
	if a.faith == 0 or b.faith == 0: return 0.0
	if a.faith == b.faith: return 12.0
	var w: float = [0, 0, 5, 6, 8, 13, 12, 7, 4, 3, 2][s.era]
	if all.has(a.faith) and all[a.faith].ten.has("tolerancia"): w *= .4
	if all.get(a.faith, {}).get("from", 0) == b.faith or all.get(b.faith, {}).get("from", 0) == a.faith: w *= 1.4
	return -w

# ------------------------------------------------------------------ fundar
func random_name() -> String:
	for i in 40:
		var a: PackedStringArray = CourtDB.FAITH_A[s.rng.randi() % CourtDB.FAITH_A.size()].split("|"); var b: PackedStringArray = CourtDB.FAITH_B[s.rng.randi() % CourtDB.FAITH_B.size()].split("|"); var n := "%s %s|%s %s" % [a[0], b[0], a[1], b[1]]
		if not all.values().any(func(f): return f.n == n): return n
	return "La Fe de %s|The Faith of %s" % [s.H().name, s.H().name]
func create(r: Realm, n: String, ic: String, col: String, ten: Array, from := 0) -> Dictionary:
	var f := {id=s.nid(), n=n if n.contains("|") else n + "|" + n, ic=ic, col=col, ten=ten, y=s.year, h=r.house, pid=r.capital, from=from}; all[f.id] = f; r.faith = f.id
	s.provs[r.capital].faith = f.id
	for x in s.provs[r.capital]._adj: if s.provs[x].owner == r.id: s.provs[x].faith = f.id
	_cnt_y = -1; s.recalc(); s.map_changed.emit(); return f
func cost() -> int: return 25 + s.era * 10
func can_found() -> String:
	var r := s.R()
	if s.nomad(): return T.s("Primero funda tu tribu|Found your tribe first")
	if s.court._count("faith") == 0: return T.s("Necesitas un lugar sagrado construido|You need a sacred place built")
	if all.values().any(func(f): return f.h == s.ph and s.year - int(f.y) < 300): return T.s("Tu casa ya fundó una fe hace poco|Your house already founded a faith recently")
	if r.res.prestige < cost(): return T.f("Necesitas %d de prestigio|You need %d prestige", [cost()])
	return ""
func found(n: String, ic: String, col: String, ten: Array) -> bool:
	if can_found() != "" or ten.size() != 3: return false
	s.R().res.prestige -= cost(); var f := create(s.R(), n, ic, col, ten.duplicate()); s.add_log("faith", [s.ME().first, f.n], true, ic); return true
func adopt(id: int) -> void:
	var r := s.R(); if id == r.faith or not all.has(id): return
	r.faith = id; r.stab = maxf(5.0, r.stab - 8); s.provs[r.capital].faith = id; s.recalc(); s.add_log("convert", [s.ME().first, all[id].n], true, all[id].ic)
func reform(out_: String, in_: String) -> bool:
	var r := s.R(); if s.R().faith == 0 or r.res.prestige < cost() * 2: return false
	var f: Dictionary = all[r.faith]; if f.h != s.ph or not f.ten.has(out_) or f.ten.has(in_): return false
	r.res.prestige -= cost() * 2; f.ten[f.ten.find(out_)] = in_; s.recalc(); s.add_log("reform", [f.n, CourtDB.TENETS[in_].n], true, f.ic); return true

# ------------------------------------------------------------------ misiones
func targets() -> Array:
	var r := s.R(); if r.faith == 0: return []
	var o := []
	for p in s.provs: if p and p.owner and p.faith == r.faith: for x in p._adj: if s.provs[x].owner and s.provs[x].faith != r.faith and s.provs[x].known and not o.has(x): o.append(x)
	o.sort_custom(func(a, b): return mission_p(a) > mission_p(b)); return o
func mission_p(pid: int) -> float:
	var p := s.provs[pid]; var r := s.R(); var v := .30 + s.ME().skill("dip") * .015 + (.15 if p.owner == s.pr else 0.0) + (.2 if p.faith == 0 else 0.0) + (.12 if all[r.faith].ten.has("celo") else 0.0)
	if p.owner != s.pr and s.realms[p.owner].faith == p.faith and p.faith: v -= .12
	if p.owner != s.pr: v -= .10 + (.12 if s.realms[p.owner].capital == pid else 0.0) + clampf((followers(r.faith) - r.provs.size()) * .006, 0, .4)   # lejos de casa, una fe enorme se vuelve tibia
	return clampf(v, .08, .92)
func mission_cost() -> Dictionary: return s.cost_of({food=10.0, goods=8.0}, s.es())
func mission(pid: int) -> int:
	## 1 convertida, 0 fracaso, -1 no se puede
	if s.year < miss_y or not s.pay(mission_cost()): return -1
	miss_y = s.year + 10; var p := s.provs[pid]
	if s.rng.randf() < mission_p(pid): p.faith = s.R().faith; _cnt_y = -1; s.recalc(); s.R().res.prestige += 3; s.map_changed.emit(); return 1
	if p.owner != s.pr and s.rng.randf() < .4: s.dip.remember(s.ph, s.realms[p.owner].house, "refuse")
	return 0
func sermon() -> void:
	var r := s.R(); if r.faith == 0: return
	var n := 0
	for x in targets(): if n < 5 + s.era: s.provs[x].faith = r.faith; n += 1
	_cnt_y = -1; s.recalc(); s.map_changed.emit()

## color que ninguna fe viva este usando
func free_col() -> String:
	var l := CourtDB.FAITH_C.filter(func(c): return not all.values().any(func(f): return f.col == c and followers(f.id) > 0)); if l.is_empty(): l = CourtDB.FAITH_C
	return l[s.rng.randi() % l.size()]

# ------------------------------------------------------------------ paso del tiempo
func year_tick() -> void:
	if s.era < 2: return
	var y := s.year; var ch := false
	for i in range(1 + y % 12, s.provs.size(), 12):
		var p := s.provs[i]; if p.owner == 0: continue
		var r: Realm = s.realms[p.owner]; var v := {}; v[p.faith] = 2.6 if r.player or p.faith else 3.8
		for x in p._adj: var q: int = s.provs[x].faith; if q: v[q] = v.get(q, 0.0) + (1.6 if all.has(q) and all[q].ten.has("celo") else 1.0) * (1.0 if s.provs[x].owner == p.owner else .34)
		if r.faith: v[r.faith] = v.get(r.faith, 0.0) + 2.6 + (p.count("faith") * 1.2 if r.player else p.dev / 40.0) + (2.0 if r.gov == "theocracy" else 0.0)
		for f in all.values(): if f.pid == i: v[f.id] = v.get(f.id, 0.0) + 4.0
		var best: int = p.faith; var bv: float = v[p.faith]
		for k in v: if v[k] > bv: bv = v[k]; best = k
		if best != p.faith and s.rng.randf() < clampf((bv - v[p.faith]) * .10, .05, .5): p.faith = best; ch = true
		elif s.era >= 8 and p.faith and s.rng.randf() < .012: p.faith = 0; ch = true
	if ch: _cnt_y = -1; if y % 6 == 0: s.recalc()
	if y % 5: return
	# las casas del mundo tambien creen: adoptan la fe de su pueblo o fundan la suya
	var liv := 0
	for id in all.keys(): if followers(id) > 0: liv += 1
	for r in s.alive_realms():
		if r.player: continue
		if r.faith and s.rng.randf() < .02 and unity(r) < .2: r.faith = 0
		if r.faith == 0 and s.rng.randf() < .03:
			var c := s.provs[r.capital].faith
			if c == 0 and s.rng.randf() < .16:   # o la de un vecino de prestigio, que asi llega a su corte
				var nb := []
				for pid in r.provs: for x in s.provs[pid]._adj: if s.provs[x].owner and s.provs[x].owner != r.id and s.realms[s.provs[x].owner].faith: nb.append(s.realms[s.provs[x].owner].faith)
				if nb.size(): c = nb[s.rng.randi() % nb.size()]; s.provs[r.capital].faith = c; _cnt_y = -1
			if c: r.faith = c
	if liv < mini(5 + s.era, 14) and s.rng.randf() < (.55 if liv < 6 else .20):
		var c := s.alive_realms().filter(func(r): return not r.player and r.faith == 0 and r.provs.size() > 1)
		if c.size():
			var r: Realm = c[s.rng.randi() % c.size()]; var f := create(r, random_name(), CourtDB.FAITH_IC[s.rng.randi() % CourtDB.FAITH_IC.size()], free_col(), _tenets(3))
			if s.provs[r.capital].known: s.add_log("faith", [s.ruler(r).first if s.ruler(r) else s.houses[r.house].name, f.n], false, f.ic)
	# una fe demasiado grande se parte
	if s.era >= 4 and s.rng.randf() < .010:
		for id in all.keys():
			if followers(id) < 55 or s.cooldown.get("fs%d" % id, 0) > y: continue
			var c := s.alive_realms().filter(func(r): return not r.player and r.faith == id and r.house != all[id].h and r.provs.size() > 1)
			if c.is_empty(): continue
			s.cooldown["fs%d" % id] = y + 500; var r: Realm = c[s.rng.randi() % c.size()]; var o: Dictionary = all[id]; var ten: Array = o.ten.duplicate(); ten[s.rng.randi() % 3] = _tenets(1, ten)[0]
			var f := create(r, _reformed(o.n), o.ic, free_col(), ten, id)
			for pid in r.provs: if s.rng.randf() < .7: s.provs[pid].faith = f.id
			for q in c: if q.id != r.id and s.rng.randf() < .3: q.faith = f.id; s.provs[q.capital].faith = f.id
			s.add_log("fsplit", [o.n, f.n], id == s.R().faith, o.ic); if id == s.R().faith: s.say(T.f("Cisma: nace %s.|Schism: %s is born.", [T.s(f.n)]), "cracked-shield")
			break
func _reformed(n: String) -> String:
	var a := n.split("|"); return "%s (reformada)|%s (Reformed)" % [a[0].replace(" (reformada)", ""), a[-1].replace(" (Reformed)", "")]
func _tenets(n: int, no := []) -> Array:
	var o := []
	while o.size() < n: var t: String = CourtDB.TENETS.keys()[s.rng.randi() % CourtDB.TENETS.size()]; if not o.has(t) and not no.has(t): o.append(t)
	return o
