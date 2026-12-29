class_name HumanView
extends SubViewportContainer
## Persona viva en 3D dentro de la interfaz: se gira arrastrando, parpadea y respira.
static var still := false    ## solo para pruebas sin tarjeta grafica: dibuja al cambiar, no en cada cuadro
var st: Studio3D
var d := {}
var yaw := .38
var full := 0.0
var goal := 0.0
var t := 0.0
var blink := 2.5
var spin := 0.0
static func make(p: Dictionary, sz: Vector2, body := false) -> HumanView:
	var v := HumanView.new(); v.custom_minimum_size = sz; v.stretch = true; v.d = p; v.goal = 1.0 if body else 0.0; v.full = v.goal; v.mouse_default_cursor_shape = Control.CURSOR_DRAG; v.tooltip_text = T.s("Arrastra para girar|Drag to turn"); v.st = Studio3D.new(Vector2i(sz), true); v.add_child(v.st); return v
func _ready() -> void: st.pose(d, yaw, full)
func set_dna(p: Dictionary) -> void: d = p; t = 0.0; st.pose(d, yaw, full)
func set_full(b: bool) -> void: goal = 1.0 if b else 0.0
func _gui_input(e: InputEvent) -> void:
	if e is InputEventMouseMotion and e.button_mask & MOUSE_BUTTON_MASK_LEFT: yaw += e.relative.x * .011; spin = 0.0; accept_event()
	elif e is InputEventMouseButton and e.pressed and e.button_index in [MOUSE_BUTTON_WHEEL_UP, MOUSE_BUTTON_WHEEL_DOWN]: goal = clampf(goal + (.2 if e.button_index == MOUSE_BUTTON_WHEEL_DOWN else -.2), 0, 1); accept_event()
func _process(dt: float) -> void:
	if not is_visible_in_tree() or st.man == null: return
	if still:
		if full != goal or t == 0.0: t = 1.0; full = goal; st.frame(yaw, full); st.render_target_update_mode = SubViewport.UPDATE_ONCE
		return
	t += dt; full = lerpf(full, goal, 1.0 - exp(-dt * 6.0)); st.frame(yaw + sin(t * .7) * .015, full); st.man.position.y = sin(t * 1.6) * .0012
	blink -= dt
	if blink < -.16: blink = randf_range(1.8, 5.5)
	var k := clampf(1.0 - absf(blink + .08) / .08, 0, 1)
	for i in st.man.parts.values():
		var q: int = i.find_blend_shape_by_name(&"shut")
		if q >= 0: i.set_blend_shape_value(q, k)
