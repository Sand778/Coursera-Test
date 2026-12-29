class_name SaveBox
extends Box
## Guardar y cargar.
var game: Game
func _init(g: Game = null) -> void: game = g
func _ready() -> void:
	setup(T.s("Partidas guardadas|Saved games"), Vector2(900, 720), "save"); _fill()
func _fill() -> void:
	Ui.clear(body)
	if game:
		var h := Ui.h(10); var e := LineEdit.new(); e.max_length = 28; e.text = "%s %d" % [G.sim.H().name, G.sim.year]; Ui.grow(e); h.add_child(e); body.add_child(h)
		h.add_child(Ui.btn(T.s("Guardar|Save"), func():
			var n := e.text.validate_filename().strip_edges(); if n == "": n = "partida"
			if G.save(n): Audio.play("good"); _fill()
			else: Main.me.dialog(T.s("No se pudo guardar|Could not save"), T.s("Comprueba el espacio libre del disco.|Check your free disk space."), [["OK", Callable()]]), "", "Primary"))
	var l := G.saves(); if l.is_empty(): body.add_child(Ui.para(T.s("Todavía no hay partidas guardadas.|There are no saved games yet."), 20, Ui.DIM))
	for m in l:
		var h := Ui.h(14); body.add_child(Ui.card(h)); h.add_child(FlagView.make(m.flag, Vector2(84, 56))); var v := Ui.v(2); Ui.grow(v); h.add_child(v)
		v.add_child(Ui.head(T.s("Guardado automático|Autosave") if m.slot == "auto" else m.slot, 20)); v.add_child(Ui.lab(T.f("%s · año %d · %s · %d provincias|%s · year %d · %s · %d provinces", [m.ruler + " " + m.house, m.year, T.s(DB.ERAS[m.era].n), m.provs]), 17, Ui.DIM))
		v.add_child(Ui.lab(Time.get_datetime_string_from_unix_time(int(m.time) + Time.get_time_zone_from_system().bias * 60, true).substr(0, 16), 15, Ui.DIM))
		h.add_child(Ui.btn(T.s("Cargar|Load"), func():
			if G.load_game(m.slot): Main.me.go("game")
			else: Main.me.dialog(T.s("No se pudo cargar|Could not load"), T.s("El archivo está dañado o es de otra versión.|The file is damaged or from another version."), [["OK", Callable()]])))
		h.add_child(Ui.ibtn("trash-can", func(): Main.me.dialog(T.s("¿Borrar esta partida?|Delete this game?"), m.slot, [[T.s("Cancelar|Cancel"), Callable()], [T.s("Borrar|Delete"), func(): G.delete_save(m.slot); _fill(), "Danger"]]), T.s("Borrar|Delete"), 42, "Danger"))
