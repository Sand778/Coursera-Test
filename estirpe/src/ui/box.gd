class_name Box
extends ColorRect
## Ventana centrada con titulo, cierre y contenido desplazable. Base de casi todas las pantallas.
signal closed
var frame: Frame
var body: VBoxContainer
var headbox: HBoxContainer
var foot: HBoxContainer
var esc := true
var sc: ScrollContainer
func setup(title: String, sz: Vector2, icon := "", scrolls := true) -> Box:
	color = Color(0, 0, 0, .45); Ui.full(self); mouse_filter = Control.MOUSE_FILTER_STOP
	frame = Frame.new(); frame.custom_minimum_size = sz; frame.set_anchors_preset(Control.PRESET_CENTER); frame.grow_horizontal = Control.GROW_DIRECTION_BOTH; frame.grow_vertical = Control.GROW_DIRECTION_BOTH; add_child(frame)
	frame.resized.connect(_below_bar); resized.connect(_below_bar)
	var v := Ui.v(10); frame.add_child(Ui.margin(v, 10, 6, 10, 8)); headbox = Ui.h(12); v.add_child(headbox)
	if icon: headbox.add_child(Ui.ico(icon, 34, Ui.GOLD))
	headbox.add_child(Ui.title(title, 28)); headbox.add_child(Ui.spring()); headbox.add_child(Ui.ibtn("cancel", close, T.s("Cerrar (Esc)|Close (Esc)"), 40, "Ghost")); v.add_child(HSeparator.new())
	body = Ui.v(10)
	if scrolls: sc = Ui.scroll(body); v.add_child(sc)
	else: Ui.fill(body); v.add_child(body)
	foot = Ui.h(12); foot.alignment = BoxContainer.ALIGNMENT_END; v.add_child(foot)
	frame.modulate.a = 0
	if frame.is_node_ready(): _show_in()
	else: frame.ready.connect(_show_in)
	return self
## las ventanas altas empiezan bajo la barra superior en vez de taparla
func _below_bar() -> void: var h := frame.get_combined_minimum_size().y; var dy := maxf(0.0, minf(108.0, size.y - h - 8.0) - (size.y - h) / 2); frame.offset_top = dy; frame.offset_bottom = dy
func _show_in() -> void: frame.create_tween().tween_property(frame, "modulate:a", 1.0, .12)
func close() -> void: closed.emit(); queue_free()
## ventana secundaria: se va con la ventana que la abrio
func under(w: Node) -> Box: w.tree_exiting.connect(queue_free); return self
func _input(e: InputEvent) -> void:
	if esc and e.is_action_pressed("ui_cancel") and is_visible_in_tree() and get_parent().get_child(get_parent().get_child_count() - 1) == self: get_viewport().set_input_as_handled(); close()
