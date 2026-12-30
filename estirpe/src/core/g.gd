extends Node
## Estado global: partida, ajustes, guardado y localizacion.
signal lang_changed
signal settings_changed

const SAVE_DIR := "user://saves"
const VERSION := "2.0.0"
var sim: Sim
var speed := 0             ## 0 pausa, 1..5
var last_speed := 2
var settings := {lang=-1, music=.7, sfx=.8, master=.9, fullscreen=true, vsync=true, quality=2, ui_scale=1.0, autosave=50, battles=true, pause_events=true, hints=true, res=.85, dyn=true, shadows=2, ssao=true, light=false, tex=1, fps=60, daynight=true, seen_gpu=""}

func _ready() -> void:
	DirAccess.make_dir_recursive_absolute(SAVE_DIR)
	var c := ConfigFile.new()
	if c.load("user://settings.cfg") == OK:
		for k in settings: settings[k] = c.get_value("s", k, settings[k])
	if int(settings.lang) < 0: settings.lang = 0 if OS.get_locale_language() in ["es","ca","gl","eu","pt"] else 1
	T.lang = settings.lang
	if DisplayServer.get_name() != "headless":
		var gpu := RenderingServer.get_video_adapter_name()
		if settings.seen_gpu != gpu: settings.seen_gpu = gpu; preset(guess(gpu)); save_settings()
		Mat.skip = 0 if int(settings.tex) > 0 else 1; apply_settings()

## calidad de partida segun la tarjeta; una GTX 1050 Ti cae en "Alta" (2)
func guess(n: String) -> int:
	n = n.to_lower(); var kind := RenderingServer.get_video_adapter_type()
	for k in ["rtx", "rx 5600", "rx 5700", "rx 6", "rx 7", "rx 8", "rx 9", "gtx 1070", "gtx 1080", "gtx 1660", "gtx 980", "arc a7", "arc b"]: if n.contains(k): return 3
	for k in ["gtx 1050", "gtx 1060", "gtx 1650", "gtx 960", "gtx 970", "gtx 780", "rx 47", "rx 48", "rx 55", "rx 56", "rx 57", "rx 58", "rx 59", "arc a3", "quadro p", "quadro t"]: if n.contains(k): return 2
	if kind == RenderingDevice.DEVICE_TYPE_DISCRETE_GPU: return 1
	return 0
func q() -> int: return clampi(int(settings.quality), 0, 3)
func preset(i: int) -> void:
	settings.quality = i; settings.res = [.6, .75, .85, 1.0][i]; settings.shadows = i if i else 1; settings.ssao = i >= 2; settings.light = i >= 3; settings.tex = 0 if i == 0 else 1

## resolucion dinamica: si la tarjeta no llega al objetivo, baja la escala 3D poco a poco; si le sobra, sube hasta la nativa
var dyn_t := 0.0
func _process(dt: float) -> void:
	if not settings.dyn or DisplayServer.get_name() == "headless": return
	dyn_t += dt
	if dyn_t < 1.5: return
	dyn_t = 0.0; var vp: Viewport = view if is_instance_valid(view) else get_viewport()
	if vp.disable_3d or not get_window().has_focus(): return
	var ms := RenderingServer.viewport_get_measured_render_time_gpu(vp.get_viewport_rid()); var goal: float = 1000.0 / (settings.fps if int(settings.fps) > 0 else 60); var s: float = vp.scaling_3d_scale; var top := 1.0
	if ms > goal * .95: s = maxf(.5, s - clampf((ms / goal - .85) * .25, .04, .15))
	elif ms > 0 and ms < goal * .66 and s < top: s = minf(top, s + .04)
	if absf(s - vp.scaling_3d_scale) > .02: vp.scaling_3d_scale = s

func save_settings() -> void:
	var c := ConfigFile.new()
	for k in settings: c.set_value("s", k, settings[k])
	c.save("user://settings.cfg")

func apply_settings() -> void:
	T.lang = settings.lang
	var shot := OS.has_feature("editor") or "--windowed" in OS.get_cmdline_user_args()
	if not shot:
		var want := DisplayServer.WINDOW_MODE_FULLSCREEN if settings.fullscreen else DisplayServer.WINDOW_MODE_WINDOWED
		if DisplayServer.window_get_mode() != want: DisplayServer.window_set_mode(want)
	DisplayServer.window_set_vsync_mode(DisplayServer.VSYNC_ENABLED if settings.vsync else DisplayServer.VSYNC_DISABLED)
	get_window().content_scale_factor = clampf(settings.ui_scale, .75, 1.5)
	var qu := q(); tune(get_viewport())
	if is_instance_valid(view): tune(view)
	Engine.max_fps = int(settings.fps)
	var sh := clampi(int(settings.shadows), 0, 3); RenderingServer.directional_shadow_atlas_set_size([1024, 2048, 3072, 4096][sh], true); RenderingServer.directional_soft_shadow_filter_set_quality([RenderingServer.SHADOW_QUALITY_HARD, RenderingServer.SHADOW_QUALITY_SOFT_VERY_LOW, RenderingServer.SHADOW_QUALITY_SOFT_LOW, RenderingServer.SHADOW_QUALITY_SOFT_MEDIUM][sh])
	RenderingServer.environment_set_ssao_quality(RenderingServer.ENV_SSAO_QUALITY_LOW if qu < 3 else RenderingServer.ENV_SSAO_QUALITY_MEDIUM, qu < 3, .5, 2, 50, 300)
	settings_changed.emit()

## calidad de una vista 3D: la principal o la de una batalla
func tune(vp: Viewport) -> void:
	var qu := q()
	vp.msaa_3d = [Viewport.MSAA_DISABLED, Viewport.MSAA_2X, Viewport.MSAA_2X, Viewport.MSAA_4X][qu]; vp.screen_space_aa = Viewport.SCREEN_SPACE_AA_FXAA if qu < 3 else Viewport.SCREEN_SPACE_AA_DISABLED
	vp.scaling_3d_mode = Viewport.SCALING_3D_MODE_FSR if settings.res < .99 or settings.dyn else Viewport.SCALING_3D_MODE_BILINEAR; vp.scaling_3d_scale = clampf(settings.res, .4, 1.0); vp.fsr_sharpness = .35; vp.mesh_lod_threshold = [3.0, 2.0, 1.0, 1.0][qu]; vp.anisotropic_filtering_level = [Viewport.ANISOTROPY_2X, Viewport.ANISOTROPY_4X, Viewport.ANISOTROPY_8X, Viewport.ANISOTROPY_16X][qu]
	RenderingServer.viewport_set_measure_render_time(vp.get_viewport_rid(), settings.dyn)
## mientras haya una batalla, la tarjeta solo dibuja la batalla y no el mapa que queda detras
var view: Viewport
func take_view(vp: Viewport) -> void: view = vp; tune(vp); get_viewport().disable_3d = true
func drop_view() -> void: view = null; get_viewport().disable_3d = false

func set_lang(i: int) -> void: settings.lang = i; T.lang = i; save_settings(); lang_changed.emit()

# ---------------------------------------------------------------- partidas
func path_of(slot: String) -> String: return "%s/%s.sav" % [SAVE_DIR, slot]
func save(slot: String) -> bool:
	if sim == null: return false
	var meta := {ver=VERSION, year=sim.year, era=sim.era, house=sim.H().name, ruler=sim.ME().first, realm=sim.R().name, gov=sim.R().gov, flag=sim.H().flag, provs=sim.R().provs.size(), time=Time.get_unix_time_from_system()}
	# se escribe en un temporal y luego se sustituye: un corte de luz no corrompe la partida
	var tmp := path_of(slot) + ".tmp"
	var f := FileAccess.open_compressed(tmp, FileAccess.WRITE, FileAccess.COMPRESSION_ZSTD)
	if f == null: return false
	f.store_var(meta); f.store_var(sim.save_dict()); f.close()
	if FileAccess.file_exists(path_of(slot)):
		DirAccess.copy_absolute(path_of(slot), path_of(slot) + ".bak"); DirAccess.remove_absolute(path_of(slot))
	return DirAccess.rename_absolute(tmp, path_of(slot)) == OK
func meta(slot: String) -> Dictionary:
	var f := FileAccess.open_compressed(path_of(slot), FileAccess.READ, FileAccess.COMPRESSION_ZSTD)
	if f == null: return {}
	var v = f.get_var()
	return v if v is Dictionary else {}
func load_game(slot: String) -> bool:
	for p in [path_of(slot), path_of(slot) + ".bak"]:
		if not FileAccess.file_exists(p): continue
		var f := FileAccess.open_compressed(p, FileAccess.READ, FileAccess.COMPRESSION_ZSTD)
		if f == null: continue
		var _m = f.get_var(); var d = f.get_var()
		if not d is Dictionary: continue
		var n := Sim.new()
		if n.load_dict(d):
			drop(); sim = n; return true
	return false
func saves() -> Array:
	var o := []
	for f in DirAccess.get_files_at(SAVE_DIR):
		if f.ends_with(".sav"):
			var m := meta(f.get_basename())
			if m.size(): m["slot"] = f.get_basename(); o.append(m)
	o.sort_custom(func(a, b): return a.time > b.time)
	return o
func delete_save(slot: String) -> void:
	for x in ["", ".bak"]: if FileAccess.file_exists(path_of(slot) + x): DirAccess.remove_absolute(path_of(slot) + x)
func drop() -> void:
	if sim: sim.dispose(); sim = null
