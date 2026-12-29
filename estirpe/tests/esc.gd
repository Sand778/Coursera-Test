extends Node
## Escape cierra primero el dialogo y despues la ventana.
func _ready() -> void:
	RenderingServer.render_loop_enabled = false; get_viewport().disable_3d = true; G.settings.hints = false; var m := Main.new(); add_child(m)
	while m.screen == null: await get_tree().process_frame
	G.load_game("t2500"); m.go("game"); await _f(4)
	while m.fade.modulate.a > .01 or m.screen == null: await get_tree().process_frame
	m.screen.open("family"); await _f(6); m.dialog("a", "b", [["x", Callable()]]); await _f(4)
	var d0 := _n(m); _esc(); await _f(4); var ok1: bool = d0 == 1 and _n(m) == 0 and m.screen.win != null
	_esc(); await _f(4); var ok2: bool = m.screen.win == null
	print("ESC dialogo primero: ", ok1, " | despues la ventana: ", ok2); get_tree().quit(0 if ok1 and ok2 else 1)
func _n(m: Main) -> int: return m.root.get_children().filter(func(c): return c is Main.Modal and not c.is_queued_for_deletion()).size()
func _esc() -> void:
	for p in [true, false]: var e := InputEventKey.new(); e.keycode = KEY_ESCAPE; e.physical_keycode = KEY_ESCAPE; e.pressed = p; Input.parse_input_event(e)
func _f(n: int) -> void: for i in n: await get_tree().process_frame
