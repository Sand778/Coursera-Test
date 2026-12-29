extends SceneTree
## Mide la salud de la dinastia: desde una partida guardada, varias semillas. Uso: -- partida anios semillas [primera]
func _init() -> void:
	var a := OS.get_cmdline_user_args(); var yrs := int(a[1]); var n := int(a[2]); var ends := 0; var cous := 0; var sum := 0.0; var cnt := 0; var low := 0; var succ := 0; var rul := []
	for k in range(int(a[3]) if a.size() > 3 else 0, n + (int(a[3]) if a.size() > 3 else 0)):
		var tr := []
		var f := FileAccess.open_compressed("user://saves/%s.sav" % a[0], FileAccess.READ, FileAccess.COMPRESSION_ZSTD); f.get_var(); var raw: Variant = f.get_var(); var s := Sim.new()
		if not s.load_dict(raw): print("ERROR carga"); quit(1); return
		s.war.interactive = false; s.rng.seed = 1000 + k * 77; var r := RandomNumberGenerator.new(); r.seed = k + 1; var b := Bot.new(s, r); var y0 := s.year; var g0 := s.great.size(); var c0 := s.chron.filter(func(e): return e.k in ["cousin", "cadet_heir"]).size()
		while s.year < y0 + yrs and not s.over:
			s.tick(); b.play(); var l := s._living_dynasts(); sum += l; cnt += 1
			if l <= 2: low += 1
			if s.year % 8 == 0: tr.append("%d:%d(%d)" % [s.year, l, s.family().filter(func(p): return p.house == s.ph and p.age(s.year) < 45).size()])
		if s.over: ends += 1; print("  extincion semilla ", k, " anio ", s.year, " familia:(menores de 45) ", " ".join(tr.slice(-26)), " | ", s.chron.slice(-8).map(func(e): return "%d %s" % [e.y, Chron.line(e)]))
		succ += s.great.size() - g0; cous += s.chron.filter(func(e): return e.k in ["cousin", "cadet_heir"]).size() - c0
		for g in s.great.slice(g0): rul.append(g.age)
		s.dispose()
	var m := 0.0
	for x in rul: m += x
	print("%s: %d partidas x %d anios | familia viva media %.1f | anios con 2 o menos: %.1f%% | sucesiones %d (edad media al morir %.0f) | rescates %d | extinciones %d" % [a[0], n, yrs, sum / cnt, 100.0 * low / cnt, succ, m / maxi(1, rul.size()), cous, ends]); quit()
