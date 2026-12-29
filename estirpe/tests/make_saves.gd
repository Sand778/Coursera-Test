extends Node
## Crea partidas de prueba en varias epocas: -- semilla anio,anio,...
func _ready() -> void:
	var a := OS.get_cmdline_user_args(); var sd := int(a[0]); var ys := Array(a[1].split(",")).map(func(x): return int(x)); var r := RandomNumberGenerator.new(); r.seed = sd
	var s := Sim.new(); G.sim = s
	s.new_game({seed=sd, difficulty=1, first="Ayla", female=true, dna=DNA.preset(2), house="Karun", flag={pat=10, a="8c1f28", b="e0a92e", c="1c1b1e", em="stag-head", ec="efe9da", es=.62, ex=.58, ey=.5}, pid=60, cul="latin"})
	var bot := Bot.new(s, r)
	while not s.over and ys.size():
		s.tick(); bot.play()
		if s.year >= ys[0]: G.save("t%d" % ys.pop_front()); print("guardada ", s.year, " prov ", s.R().provs.size())
	get_tree().quit()
