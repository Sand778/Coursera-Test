class_name Bot
extends RefCounted
## Jugador automatico que usa las mismas acciones que la interfaz.
var s: Sim
var r: RandomNumberGenerator
func _init(sim: Sim, rng: RandomNumberGenerator) -> void: s = sim; r = rng
func play() -> void:
	if s.over: return
	while s.queue.size():
		var e: Dictionary = s.queue[0]; var ok := []
		for i in e.opts.size(): if s.ev.can_choose(e.opts[i]): ok.append(i)
		s.ev.choose(e, ok[r.randi() % ok.size()] if ok.size() else e.opts.size() - 1)
	var R := s.R(); var y := s.year
	if s.nomad():
		if s.band.dep.get(s.band.pid, 0) > .4:
			var n := s.band_reach().filter(func(x): return s.provs[x].owner == 0)
			if n.is_empty(): n = s.band_reach()
			n.sort_custom(func(a, b): return DB.TERRAIN[s.provs[a]._ter].food * (1.0 - s.band.dep.get(a, 0.0)) > DB.TERRAIN[s.provs[b]._ter].food * (1.0 - s.band.dep.get(b, 0.0)))
			if n.size(): s.band_move(n[r.randi() % mini(2, n.size())])
		if s.can_found(): s.found_tribe(Names.tribe(r))
	for p in s.family(): if p.spouse == 0 and p.house == s.ph and p.age(y) >= 17 and p.age(y) < 45 and (p.id == s.me or p.id == s.heir_id()): s.dip.propose(p, s.dip.candidates(p)[r.randi() % s.dip.candidates(p).size()])
	for p in s.provs: if p and p.cave == 2: s.explore_cave(p.id, r.randf())
	for t in DB.techs_of(s.era): if s.research(t[0]): break
	if y % 4 == 0 and s.all_known(): s.study_mast(DB.MASTERY.keys()[r.randi() % 4])
	if s.nomad(): return
	if y % 10 == 0:
		R.teams.clear(); var food: float = R.res.food
		R.teams.append(s.new_team("farm" if s.has_tech(R, "siembra") else "hunt", 40 if food > 80 * s.es() else 70)); R.teams.append(s.new_team("log", 20)); R.teams.append(s.new_team("mine" if y % 20 else "craft", 10)); R.teams.append(s.new_team("explore" if y % 30 else "study", 0 if food < 80 * s.es() else 20))
	if y % 3 == 0:
		var pid: int = R.provs[r.randi() % R.provs.size()]; var p := s.provs[pid]
		var want := ["farm","home","wood","know","craft","trade","mine","faith","mil","gov","wall","hunt","port","power","space","wonder"]
		if R.inc.get("food", 0.0) < 2 * s.es(): want = ["farm","hunt","port"]
		elif R.stab < 45: want = ["faith","gov"]
		var l: String = want[r.randi() % want.size()]
		if s.why_not_build(p, l) == "":
			var q := s.find_spot(p, l)
			if q.x >= 0: s.build(pid, l, q.x, q.y)
		elif p.blds.size(): s.upgrade(pid, r.randi() % p.blds.size())
	if y % 6 == 0 and R.res.food > 60 * s.es():
		for pid in R.provs:
			for n in s.provs[pid]._adj: if s.can_settle(n) == "": s.settle(n); return
	if y % 5 == 0 and R.men > 2 and R.inc.get("food", 0) > s.es(): s.war.recruit(["inf","rng","cav","art"][r.randi() % 4])
	for w in s.wars.values():
		if w.ended == 0 and w.side(s.pr) != 0:
			var side: int = w.side(s.pr)
			for a in s.armies.values():
				if a.realm != s.pr or a.path.size(): continue
				var foe: Realm = s.realms[w.d if side == 1 else w.a]
				var tg := foe.provs.filter(func(x): return w.side(s.provs[x].occ) != side) if s.provs[a.pid].occ == s.pr or s.provs[a.pid].owner == s.pr else []
				if tg.size(): s.war.order(a, w.goal if tg.has(w.goal) else tg[0])
			if s.war.my_score(w) > 25:
				var oc := s.war.occupied(w, side); var take := []; var pr := 0.0
				for x in oc: if s.war.offer_ok(w, pr + s.war.prov_price(x)): pr += s.war.prov_price(x); take.append(x)
				if take.size(): s.war.peace(w, take)
	if y % 15 == 0 and R.in_office:
		var nb := s.realm_neighbors(R)
		if nb.size():
			var o: Realm = s.realms[nb[r.randi() % nb.size()]]
			var act: String = ["gift","trade","ally","tribute","vassal","murder","steal","amends","insult"][r.randi() % 9]
			if s.dip.blocked(act, o) == "": s.dip.act(act, o)
			if R.stab > 55 and s.dip.blocked("war", o) == "" and R.strength > o.strength * 1.2 and R.res.food > 60 * s.es() and r.randf() < .5: s.war.declare(R, o, s.war.casus_for(R, o)[0][0])
	if y % 9 == 0:
		var C := s.court; var F := s.faith
		if F.can_found() == "" and R.faith == 0: F.found(F.random_name(), "sun", "d9b25f", F._tenets(3))
		elif R.faith == 0 and F.all.size() and r.randf() < .1: F.adopt(F.all.keys()[r.randi() % F.all.size()])
		if R.faith: var t := F.targets(); if t.size(): F.mission(t[0])
		if C.figs.size() >= C.fig_max() and r.randf() < .3: C.act(C.figs[0].id)
		if C.relics.size() > 20: C.sell(C.relics[r.randi() % C.relics.size()].id)
		elif C.relics.size() > 3 and r.randf() < .1: var al := s.alive_realms().filter(func(o): return not o.player); if al.size(): C.give(C.relics[-1].id, al[r.randi() % al.size()].house)
		for k in C.kids(): if not C.edu.has(k.id): C.edu[k.id] = DB.SKILLS.keys()[r.randi() % 5]; C.tutor = k.id
	if y % 100 == 0:
		for g in ["empire","kingdom","democracy","technocracy"]: if s.gov_block(g) == "": s.set_gov(g); break
		var l: String = DB.LAWS.keys()[r.randi() % 5]; s.set_law(l, r.randi() % 3)
	if s.era >= 6 and y % 20 == 0 and s.stock.cos.size(): s.stock.buy(r.randi() % s.stock.cos.size(), 5); s.stock.sell(r.randi() % s.stock.cos.size(), 5)
	if s.era >= 8: for n in Cosmos.NODES: if s.cosmos.blocked(n[0]) == "": s.cosmos.launch(n[0]); break
	if y % 1000 == 1 and s.H().legacies.size() < 10: var k: String = DB.LEGACIES.keys()[r.randi() % 12]; if not s.H().legacies.has(k): s.H().legacies.append(k); s.recalc()
