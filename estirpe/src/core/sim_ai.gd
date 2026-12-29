class_name SimAI
extends RefCounted
## Conducta de los demas reinos: expansion, guerras, alianzas, herencias y rupturas.
var s: Sim
func _init(sim: Sim) -> void: s = sim

func year_tick() -> void:
	var y := s.year; var me := s.R()
	me.strength = _strength(me)
	var n_wars := 0
	for w in s.wars.values(): if w.ended == 0: n_wars += 1
	for r in s.realms.values():
		if r.ended or r.player: continue
		if (r.id + y) % 3 == 0:
			r.strength = _strength(r)
			r.tech = minf(1.0, r.tech + .0032 * s.rng.randf() * (1.0 + minf(1.0, r.provs.size() * .08)))
		if (r.id * 7 + y) % 5 == 0: _act(r, n_wars)
	if y % 25 == 0: _rebirth()
	if y % 50 == 0: _clean()

func _strength(r: Realm) -> float:
	if r.player:
		var v := 0.0
		for a in s.armies.values(): if a.realm == r.id: v += s.war.power(a)
		return maxf(1.0, v + r.men * .8)
	return maxf(1.0, s.men_cap(r) * (1.12 + (.15 if s.difficulty == 2 else 0.0)))

func _act(r: Realm, n_wars: int) -> void:
	var rng := s.rng
	# tierra libre
	if s.era == 1 and rng.randf() < .035 + r.aggr * .03 and r.provs.size() < 4:
		var c := []
		for pid in r.provs: for n in s.provs[pid]._adj: if s.provs[n].owner == 0 and not (s.nomad() and (n == s.band.pid or s.provs[s.band.pid]._adj.has(n))): c.append(n)   # nadie acorrala a la banda del jugador
		if c.size(): var t: int = c[rng.randi() % c.size()]; s.set_owner(t, r.id); s.provs[t].nat = r.id; return
	if r.vassal_of: return
	# guerra
	if n_wars < 7 and rng.randf() < .035 * (.35 + r.aggr):
		var nb := s.realm_neighbors(r)
		if nb.size():
			var best: Realm = null; var bv := 0.0
			for id in nb:
				var o: Realm = s.realms[id]
				if r.allies.has(id) or s.dip.has_truce(r, o) or o.vassal_of == r.id: continue
				if o.player: continue
				var v := r.strength / maxf(1.0, o.strength) - s.dip.mem_sum(r.house, o.house) * .012 + rng.randf() * .4
				if o.vassal_of == s.pr: v -= .8
				if v > bv: bv = v; best = o
			if best and bv > 1.35 - r.aggr * .3 and s.dip.at_war(r.id, best.id) == null:
				s.war.declare(r, best); return
	# contra el jugador
	if not s.nomad() and s.R().provs.size() > 0: _consider_player(r)
	# alianzas entre reinos
	if rng.randf() < .03 and r.allies.size() < 2:
		var nb := s.realm_neighbors(r)
		if nb.size():
			var o: Realm = s.realms[nb[rng.randi() % nb.size()]]
			if not o.player and o.allies.size() < 2 and s.dip.mem_sum(r.house, o.house) > -8 and not r.allies.has(o.id): s.dip.make_ally(r, o)
			elif o.player and s.provs[r.capital].known and s.dip.opinion(r, o) > 22 and not r.allies.has(o.id) and s.cooldown.get("offer", 0) < s.year: s.cooldown["offer"] = s.year + 15; s.ev.offer_ally(r)
	if rng.randf() < .02 and r.allies.size(): 
		var o: Realm = s.realms.get(r.allies[0])
		if o == null or o.ended: r.allies.remove_at(0)
		elif not o.player and rng.randf() < .25: s.dip.break_ally(r, o)

func _consider_player(r: Realm) -> void:
	var me := s.R(); var y := s.year
	if s.cooldown.get("war_me", 0) > y or s.dip.has_truce(r, me) or r.allies.has(me.id) or s.dip.at_war(r.id, me.id): return
	for w in s.wars.values(): if w.ended == 0 and w.side(r.id) != 0: return
	if s.cy() < 60 and s.era == 1: return
	var op := s.dip.opinion(r, me); var q := r.strength / maxf(1.0, me.strength)
	if not s.realm_neighbors(r).has(me.id): return
	var want: float = -.9 + q * .75 - op / 70.0 + (r.aggr - .5) * .8 + [-.45, 0.0, .25][s.difficulty]
	if want > 0 and s.rng.randf() < .10 * minf(want, 1.5):
		s.cooldown["war_me"] = y + [70, 40, 22][s.difficulty]
		var cb := "conquest"
		if s.dip.mem_sum(r.house, me.house) < -22: cb = "revenge"
		s.war.declare(r, me, cb); s.ev.war_on_me(r, cb)

func succession(r: Realm, old: Person) -> void:
	var h: House = s.houses[r.house]; var rng := s.rng
	# hijo ficticio pero con sangre real: mezcla el ADN del padre
	var sp := s.make_person(0, h.cul, not old.female, s.year - 40); s.people.erase(sp.id)
	var n := s.make_person(h.id, h.cul, rng.randf() < .35, s.year - rng.randi_range(16, 36), old, sp); n.father = 0; n.mother = 0
	r.ruler = n.id; n.ruled = Vector2i(s.year, 0)
	if r.provs.size() >= 4 and rng.randf() < .05 + r.provs.size() * .012 and s.alive_realms().size() < 110: _split(r)
	elif r.provs.size() >= 2 and rng.randf() < .04: _identity_revolt(r)

func _split(r: Realm) -> void:
	## una rama menor de la casa se queda con parte de la herencia
	var h: House = s.houses[r.house]; var c := s.make_house(h.cul, h.id)
	var seed_p: int = r.provs[s.rng.randi() % r.provs.size()]
	if seed_p == r.capital: seed_p = r.provs[-1] if r.provs[-1] != r.capital else r.provs[0]
	if seed_p == r.capital: return
	var part := [seed_p]; var goal := maxi(1, int(r.provs.size() * s.rng.randf_range(.25, .5)))
	for pid in part:
		for n in s.provs[pid]._adj:
			if part.size() < goal and r.provs.has(n) and n != r.capital and not part.has(n): part.append(n)
	var nr := s.make_ai_realm(seed_p, c.id)
	for pid in part: if pid != seed_p: s.set_owner(pid, nr.id)
	nr.tech = r.tech; nr.gov = r.gov
	for o in h.mem:
		c.mem[o] = []
		for m in h.mem[o]: if absf(m[2]) >= 28: c.mem[o].append([m[0], m[1], m[2] * .6, m[3]])
	s.dip.remember(c.id, h.id, "schism")
	if s.provs[seed_p].known and s.era > 1: s.add_log("ai_schism", [h.name, c.name, nr.name], false, "family-tree")

func _identity_revolt(r: Realm) -> void:
	var c := r.provs.filter(func(x): return s.provs[x].nat != r.id and s.provs[x].nat != 0)
	if c.is_empty(): return
	liberate(c[s.rng.randi() % c.size()])

func liberate(pid: int) -> Realm:
	## una tierra recupera la nacion con la que se identifica: si habia muerto, renace con su casa
	var p := s.provs[pid]; var old: Realm = s.realms.get(p.nat); var from := p.owner
	if old == null or old.id == from: 
		var h := s.make_house(p._cul); p.nat = 0; var nr := s.make_ai_realm(pid, h.id); p.nat = nr.id
		return nr
	if old.player: return null
	if old.ended:
		old.ended = 0; old.vassal_of = 0; old.allies = []; old.provs = []
		var h: House = s.houses.get(old.house)
		if h == null or (h.realm and s.realms.has(h.realm) and s.realms[h.realm].ended == 0 and h.realm != old.id): h = s.make_house(p._cul); old.house = h.id
		h.realm = old.id; h.exile = false
		var ru := s.make_person(h.id, h.cul, s.rng.randf() < .4, s.year - s.rng.randi_range(20, 40)); old.ruler = ru.id
		old.gov = s.ai_gov(); old.tech = s.realms[from].tech if s.realms.has(from) and not s.realms[from].player else .4
		if s.era >= 3 and not old.custom_name and T.s(old.name) == old.name: old.name = p.both()
		if p.known: s.add_log("reborn", [old.name, h.name, str(s.year - old.founded)], true, "flying-flag")
	s.set_owner(pid, old.id)
	for n in p._adj: if s.provs[n].owner == from and s.provs[n].nat == old.id and s.rng.randf() < .7: s.set_owner(n, old.id)
	return old

func collapse(o: Realm) -> void:
	for pid in o.provs.duplicate(): s.set_owner(pid, 0)
	o.ended = s.year; s.houses[o.house].exile = true; s.houses[o.house].realm = 0
	for r in s.realms.values(): r.allies.erase(o.id)

func _rebirth() -> void:
	## los gigantes se resquebrajan; las casas en el exilio conspiran
	for r in s.alive_realms():
		if r.player or r.provs.size() < 12: continue
		if s.rng.randf() < (r.provs.size() - 10) * .03: _split(r)
	if s.rng.randf() < .5:
		var c := []
		for p in s.provs:
			if p and p.owner and p.owner != s.pr and p.nat and p.nat != p.owner and s.realms.has(p.nat) and s.realms[p.nat].ended and s.realms[p.owner].provs.size() > 2: c.append(p.id)
		if c.size(): liberate(c[s.rng.randi() % c.size()])

func _clean() -> void:
	## retira reinos extintos sin huella para que la partida no crezca sin fin
	var used := {}
	for p in s.provs:
		if p:
			used[p.nat] = true; used[p.owner] = true
			if p.hist.size() > 14: p.hist = p.hist.slice(p.hist.size() - 14)
			for h in p.hist: used[h[1]] = true
	for w in s.wars.values(): used[w.a] = true; used[w.d] = true
	for id in s.realms.keys():
		var r: Realm = s.realms[id]
		if r.ended and not used.has(id) and s.year - r.ended > 200: s.realms.erase(id)
	var hu := {s.ph: true}
	for r in s.realms.values(): hu[r.house] = true
	for id in s.houses.keys():
		var h: House = s.houses[id]
		if hu.has(id) or h.parent == s.ph: continue
		if s.H().mem.has(id):
			var keep := false
			for m in s.H().mem[id]: if absf(SimDip.weight(m, s.year)) > 10: keep = true
			if keep: continue
		s.houses.erase(id); s.used_names.erase(h.name)
		for q in s.houses.values(): q.mem.erase(id)
	for h in s.houses.values():
		if h.id == s.ph: continue
		for o in h.mem.keys():
			if not s.houses.has(o): h.mem.erase(o); continue
			h.mem[o] = h.mem[o].filter(func(m): return absf(SimDip.weight(m, s.year)) > 1.5)
			if h.mem[o].is_empty(): h.mem.erase(o)
	for id in s.people.keys():
		var p: Person = s.people[id]
		if not p.dynast and not p.alive() and not s._referenced(p): s.people.erase(id)
		elif not p.dynast and p.alive() and p.spouse == 0 and not s.realms.values().any(func(r): return r.ruler == id) and p.kids.is_empty(): s.people.erase(id)
