extends Node
## Estado global: partida, ajustes, guardado y localizacion.
signal lang_changed
signal settings_changed

const SAVE_DIR := "user://saves"
const VERSION := "1.0.0"
var sim: Sim
var speed := 0             ## 0 pausa, 1..5
var last_speed := 2
var settings := {lang=-1, music=.7, sfx=.8, master=.9, fullscreen=true, vsync=true, quality=2, ui_scale=1.0, autosave=50, battles=true, pause_events=true, hints=true}

func _ready() -> void:
	DirAccess.make_dir_recursive_absolute(SAVE_DIR)
	var c := ConfigFile.new()
	if c.load("user://settings.cfg") == OK:
		for k in settings: settings[k] = c.get_value("s", k, settings[k])
	if int(settings.lang) < 0: settings.lang = 0 if OS.get_locale_language() in ["es","ca","gl","eu","pt"] else 1
	T.lang = settings.lang
	if DisplayServer.get_name() != "headless": apply_settings()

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
	var vp := get_viewport()
	vp.msaa_3d = [Viewport.MSAA_DISABLED, Viewport.MSAA_2X, Viewport.MSAA_4X][settings.quality]
	vp.scaling_3d_scale = [.7, 1.0, 1.0][settings.quality]
	settings_changed.emit()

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
