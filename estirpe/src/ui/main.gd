class_name Main
extends Node
## Arranque y cambio de pantallas: menu, creacion de partida y juego.
var layer: CanvasLayer
var root: Control
var fade: ColorRect
var map: WorldMap
var screen: Control
static var me: Main

func _ready() -> void:
	me = self; process_mode = Node.PROCESS_MODE_ALWAYS; get_tree().auto_accept_quit = false
	layer = CanvasLayer.new(); add_child(layer); root = Ui.full(Control.new()); root.theme = Ui.theme(); root.mouse_filter = Control.MOUSE_FILTER_IGNORE; layer.add_child(root)
	var fl := CanvasLayer.new(); fl.layer = 50; add_child(fl); fade = Ui.full(ColorRect.new()); fade.color = Color("0b0908"); fade.mouse_filter = Control.MOUSE_FILTER_IGNORE; fl.add_child(fade)
	var load_ := Ui.title("ESTIRPE", 54); load_.set_anchors_and_offsets_preset(Control.PRESET_CENTER); fade.add_child(load_); load_.position -= load_.get_minimum_size() / 2
	Portrait.studio = Portrait.Studio.new(); add_child(Portrait.studio)
	G.lang_changed.connect(func(): if screen is Menu: go("menu"))
	await get_tree().process_frame; await get_tree().process_frame
	Sim.load_world(); map = WorldMap.new(); add_child(map); map.menu_mode(true); load_.queue_free(); await go("menu")
	if OS.get_cmdline_user_args().has("--autoprueba"): _autotest()

func go(n: String, arg = null) -> void:
	var tw := create_tween(); fade.mouse_filter = Control.MOUSE_FILTER_STOP; tw.tween_property(fade, "modulate:a", 1.0, .18); await tw.finished
	if is_instance_valid(screen): screen.queue_free()
	map.active = true; map.visible = true; map.cam.current = true
	match n:
		"menu": Audio.ambient(""); G.drop(); map.menu_mode(true); screen = Menu.new(); Audio.music("menu")
		"new": map.menu_mode(true); screen = NewGame.new()
		"game": map.menu_mode(false); map.start(); screen = Game.new(); screen.map = map
		"end": map.menu_mode(true); screen = Ending.new(); screen.kind = arg
	Ui.full(screen); root.add_child(screen); await get_tree().process_frame; fade.mouse_filter = Control.MOUSE_FILTER_IGNORE
	create_tween().tween_property(fade, "modulate:a", 0.0, .35)

func _notification(w: int) -> void:
	if w == NOTIFICATION_WM_CLOSE_REQUEST: quit()
func quit() -> void:
	if G.sim and screen is Game and not G.sim.over: G.save("auto")
	Platform.shutdown(); get_tree().quit()

## con un dialogo abierto, Escape cierra el dialogo y no la ventana de debajo
class Modal extends ColorRect:
	func _input(e: InputEvent) -> void:
		if e.is_action_pressed("ui_cancel"): get_viewport().set_input_as_handled(); queue_free()
## ventana modal simple: texto y botones [[texto, callable, tipo], ...]
func dialog(title: String, txt: String, opts: Array, w := 620.0) -> Control:
	var bg := Ui.full(Modal.new()); bg.color = Color(0, 0, 0, .55); var f := Frame.new(); var c := CenterContainer.new(); Ui.full(c); bg.add_child(c); c.add_child(f); var v := Ui.v(14); v.custom_minimum_size.x = w; f.add_child(Ui.margin(v, 14, 10, 14, 10))
	v.add_child(Ui.center(Ui.title(title, 28))); if txt: v.add_child(Ui.center(Ui.para(txt, 20, Ui.TEXT, w)))
	var h := Ui.h(12); h.alignment = BoxContainer.ALIGNMENT_CENTER; v.add_child(h)
	for o in opts: h.add_child(Ui.btn(o[0], func(): bg.queue_free(); if o[1] is Callable and o[1].is_valid(): o[1].call(), "", o[2] if o.size() > 2 else ""))
	for o in opts:   # si la ventana que pregunta desaparece, la pregunta tambien
		var ow = o[1].get_object() if o[1] is Callable and o[1].is_valid() else null
		if ow is Node and not ow.is_queued_for_deletion() and ow != self: ow.tree_exiting.connect(bg.queue_free); break
	root.add_child(bg); if h.get_child_count(): h.get_child(0).grab_focus.call_deferred()
	return bg

## comprobacion del ejecutable publicado: Estirpe.exe -- --autoprueba   (sale con 0 si todo va bien)
func _autotest() -> void:
	var rn := RandomNumberGenerator.new(); rn.seed = 11; G.drop(); var s := Sim.new(); G.sim = s
	s.new_game({seed=11, difficulty=1, first="Ayla", female=true, dna=DNA.preset(2), house="Prueba", flag=Heraldry.random_flag(rn), pid=60, cul="latin"}); await go("game"); var g: Game = screen; if g.win: g.win.close()
	for i in 140:
		s.tick()
		while s.queue.size(): s.ev.choose(s.queue[0], 0)
		if s.can_found(): s.found_tribe("Prueba")
		if s.war.battle: s.war.finish(s.war.battle)
	g.pending.clear(); var y := s.year; var ok := G.save("autoprueba") and G.load_game("autoprueba") and G.sim.year == y; await go("game"); await get_tree().create_timer(1.5).timeout; await RenderingServer.frame_post_draw
	get_viewport().get_texture().get_image().save_png("user://autoprueba.png"); G.delete_save("autoprueba"); print("AUTOPRUEBA %s anio=%d video=%s" % ["OK" if ok else "FALLO", y, RenderingServer.get_video_adapter_name()]); G.sim.over = true; get_tree().quit(0 if ok else 1)
