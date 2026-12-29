extends SceneTree
## Partida completa sin graficos con un jugador automatico. Uso: -- seed=1 years=10000 [diff=1]
func _init() -> void:
	var a := {seed="1", years="10000", diff="1"}
	for x in OS.get_cmdline_user_args(): var p := x.split("="); if p.size() == 2: a[p[0]] = p[1]
	var ok := run(int(a.seed), int(a.years), int(a.diff))
	quit(0 if ok else 1)
func run(sd: int, years: int, diff: int) -> bool:
	var t0 := Time.get_ticks_msec(); var r := RandomNumberGenerator.new(); r.seed = sd
	var s := Sim.new(); s.war.interactive = false
	s.new_game({seed=sd, difficulty=diff, first="Ayla", female=sd % 2 == 0, dna=DNA.preset(sd % 16), house="Karun", flag=Heraldry.random_flag(r), pid=1 + r.randi() % 250, cul="latin"})
	var bot := Bot.new(s, r); var last := {}; var n33 := [0]; var ch := []; var td := {}
	s.victory.connect(func(): n33[0] = s.year)
	s.chapter_done.connect(func(n): ch.append(n))
	s.finished.connect(func(k): print("  FIN ", k, " en ", s.year))
	while s.year < years and not s.over:
		s.tick(); bot.play()
		if not td.has(s.era) and DB.techs_of(s.era).all(func(t): return s.R().techs.has(t[0])): td[s.era] = s.cy()
		if s.year % 1000 == 999 or s.year == years:
			var R := s.R(); var al := s.alive_realms(); al.sort_custom(func(x, y): return x.provs.size() > y.provs.size())
			print("  s%d y%d era%d gob=%s prov=%d est=%d pob=%s RP=%d com=%d mad=%d din=%d pres=%d | reinos=%d mayor=%d casas=%d pers=%d cron=%d gob#=%d tec=%d guerras+%d-%d  %.1fs" % [sd, s.year, s.era, R.gov, R.provs.size(), R.stab, T.num(s._total_pop(R)), R.res.rp, R.res.food, R.res.wood, R.res.money, R.res.prestige, al.size(), al[0].provs.size(), s.houses.size(), s.people.size(), s.chron.size(), s.great.size(), s.stats.techs, s.stats.wars_won, s.stats.wars_lost, (Time.get_ticks_msec() - t0) / 1000.0])
			var e := check(s); if e != "": print("ERROR invariante: ", e); return false
	# guardar y cargar da el mismo mundo
	var d: Dictionary = bytes_to_var(var_to_bytes(s.save_dict())); var q := Sim.new(); if not q.load_dict(d): print("ERROR carga"); return false
	if q.year != s.year or q.R().provs != s.R().provs or q.people.size() != s.people.size() or q.chron.size() != s.chron.size(): print("ERROR guardado distinto"); return false
	for i in 30: q.tick(); if q.queue.size(): q.ev.choose(q.queue[0], 0)
	print("  ok s%d: 33%%=%d capitulos=%s colonias=%d guardado=%d KB stats=%s\n   era completa (anio)=%s" % [sd, n33[0], ch, s.cosmos.own.size(), var_to_bytes(d).size() / 1024, s.stats, td])
	print("   corte: puestos=%d figuras=%d reliquias=%d hazanas=%d/40 fes=%s mayor=%d propia=%d epidemia=%s" % [s.court.seats.size(), s.stats.get("figures", 0), s.court.relics.size(), s.court.deeds.size(), s.faith.all.size(), s.faith.all.keys().map(func(x): return s.faith.followers(x)).max() if s.faith.all.size() else 0, s.faith.followers(s.R().faith), s.calam.plague.size() > 0])
	s.dispose(); q.dispose()
	return true
func check(s: Sim) -> String:
	for p in s.provs:
		if p == null: continue
		if is_nan(p.pop) or p.pop < 0: return "pob %s" % p._es
		if p.owner and (not s.realms.has(p.owner) or not s.realms[p.owner].provs.has(p.id)): return "dueno %s" % p._es
		if p.owner and s.realms[p.owner].ended: return "dueno extinto %s" % p._es
	for r in s.realms.values():
		if r.ended == 0 and not r.player and r.provs.is_empty(): return "reino vacio %s" % r.name
		if r.ended == 0 and not s.people.has(r.ruler): return "sin gobernante %s" % r.name
		if r.ended == 0 and not s.houses.has(r.house): return "sin casa %s" % r.name
		for k in r.res: if is_nan(r.res[k]): return "nan " + k
	if not s.over and (not s.people.has(s.me) or not s.people[s.me].alive()): return "jugador muerto"
	for k in s.court.seats: if not s.people.has(s.court.seats[k]): return "consejo " + k
	for f in s.court.figs: if not s.people.has(f.id): return "figura sin persona"
	for p in s.provs: if p and p.faith and not s.faith.all.has(p.faith): return "fe inexistente"
	for e in s.chron: if Chron.line(e).contains("%s"): return "cronica " + e.k
	return ""
