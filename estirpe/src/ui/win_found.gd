class_name WinFound
extends Box
var game: Game
func _ready() -> void:
	var s := G.sim; setup(T.s("Fundar la tribu|Found the tribe"), Vector2(860, 0), "totem", false); body.add_child(Ui.para(T.f("La banda se detiene en %s. Aquí se encenderá un fuego que no se apagará. ¿Cómo os llamarán?|The band stops at %s. Here a fire will be lit that will not go out. What will they call you?", [s.provs[s.band.pid].name()]), 22, Ui.TEXT, 0, "book"))
	var fh := CenterContainer.new(); fh.add_child(FlagView.make(s.H().flag, Vector2(270, 180))); body.add_child(fh); var e := LineEdit.new(); e.max_length = 22; e.text = s.H().name; e.placeholder_text = T.s("Nombre de la tribu|Tribe name"); e.alignment = HORIZONTAL_ALIGNMENT_CENTER; e.add_theme_font_size_override("font_size", 28); body.add_child(e)
	for x in s.found_reqs(): body.add_child(Ui.chip("check-mark" if x[1] else "cancel", T.s(x[0]), "", Ui.GOOD if x[1] else Ui.BAD))
	var b := Ui.btn(T.s("Encender el fuego|Light the fire"), func(): _go(e), "campfire", "Primary"); b.disabled = not s.can_found(); foot.add_child(b); e.grab_focus.call_deferred()
func _go(e: LineEdit) -> void:
	var n := e.text.replace("|", "").strip_edges(); if n == "": n = G.sim.H().name
	G.sim.found_tribe(n); Audio.play("fanfare"); Platform.unlock("TRIBU"); G.sim.map_changed.emit(); var g := game; close(); g.enter_city(G.sim.R().capital)
