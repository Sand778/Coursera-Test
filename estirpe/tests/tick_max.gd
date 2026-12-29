extends SceneTree
## Busca los anios mas lentos de una partida guardada. Uso: -- partida anios
func _init() -> void:
	var a := OS.get_cmdline_user_args(); Sim.load_world(); G_load(a[0], int(a[1])); quit()
func G_load(slot: String, n: int) -> void:
	var f := FileAccess.open_compressed("user://saves/%s.sav" % slot, FileAccess.READ, FileAccess.COMPRESSION_ZSTD); f.get_var(); var d = f.get_var(); var s := Sim.new(); s.load_dict(d); s.war.interactive = false
	var l := []
	for i in n:
		var t := Time.get_ticks_usec(); s.tick(); l.append([(Time.get_ticks_usec() - t) / 1000.0, s.year]); while s.queue.size(): s.ev.choose(s.queue[0], 0)
		if s.over: break
	l.sort_custom(func(x, y): return x[0] > y[0]); var tot := 0.0; for x in l: tot += x[0]
	print(slot, " media %.1f ms  peores " % (tot / l.size()), l.slice(0, 5).map(func(x): return "%.0f ms anio %d" % x))
