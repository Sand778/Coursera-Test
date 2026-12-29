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
	Sim.load_world(); map = WorldMap.new(); add_child(map); map.menu_mode(true); load_.queue_free(); go("menu")

func go(n: String, arg = null) -> void:
	var tw := create_tween(); fade.mouse_filter = Control.MOUSE_FILTER_STOP; tw.tween_property(fade, "modulate:a", 1.0, .18); await tw.finished
	if is_instance_valid(screen): screen.queue_free()
	map.active = true; map.visible = true; map.cam.current = true
	match n:
		"menu": G.drop(); map.menu_mode(true); screen = Menu.new(); Audio.music("menu")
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

## ventana modal simple: texto y botones [[texto, callable, tipo], ...]
func dialog(title: String, txt: String, opts: Array, w := 620.0) -> Control:
	var bg := Ui.full(ColorRect.new()); bg.color = Color(0, 0, 0, .55); var f := Frame.new(); var c := CenterContainer.new(); Ui.full(c); bg.add_child(c); c.add_child(f); var v := Ui.v(14); v.custom_minimum_size.x = w; f.add_child(Ui.margin(v, 14, 10, 14, 10))
	v.add_child(Ui.center(Ui.title(title, 28))); if txt: v.add_child(Ui.center(Ui.para(txt, 20, Ui.TEXT, w)))
	var h := Ui.h(12); h.alignment = BoxContainer.ALIGNMENT_CENTER; v.add_child(h)
	for o in opts: h.add_child(Ui.btn(o[0], func(): bg.queue_free(); if o[1] is Callable and o[1].is_valid(): o[1].call(), "", o[2] if o.size() > 2 else ""))
	root.add_child(bg); if h.get_child_count(): h.get_child(0).grab_focus.call_deferred()
	return bg
