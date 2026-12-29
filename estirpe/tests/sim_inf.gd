extends SceneTree
## Modo sin fin: carga una partida del final del capitulo X y sigue varios milenios. Uso: -- slot=t9900 years=12050
func _init() -> void:
	var a := {slot="t9900", years="12050"}
	for x in OS.get_cmdline_user_args(): var p := x.split("="); if p.size() == 2: a[p[0]] = p[1]
	var f := FileAccess.open_compressed("user://saves/%s.sav" % a.slot, FileAccess.READ, FileAccess.COMPRESSION_ZSTD)
	if f == null: print("no hay partida ", a.slot, " ", DirAccess.get_files_at("user://saves")); quit(2); return
	f.get_var(); var s := Sim.new(); s.war.interactive = false; if not s.load_dict(f.get_var()): quit(3); return
	var r := RandomNumberGenerator.new(); r.seed = 9; var bot := Bot.new(s, r); var ch := []; s.chapter_done.connect(func(n): ch.append(n)); var t0 := Time.get_ticks_msec()
	while s.year < int(a.years) and not s.over: s.tick(); bot.play()
	print("fin y%d era%d capitulos=%s cerrados=%d colonias=%d prov=%d over=%s cron=%d  %.0f s" % [s.year, s.era, ch, s.chapters.size(), s.cosmos.own.size(), s.R().provs.size(), s.over, s.chron.size(), (Time.get_ticks_msec() - t0) / 1000.0])
	quit(0 if s.over or ch.has(11) else 1)
