class_name Sim
extends RefCounted
## Simulacion completa del mundo, sin nodos: se puede ejecutar y probar sin graficos.

signal log_added(e: Dictionary)
signal asked(ev: Dictionary)
signal toast(txt: String, icon: String, pid: int)
signal chapter_done(n: int)
signal ruler_changed(old_id: int, new_id: int)
signal victory
signal finished(kind: String)
signal map_changed
signal struck(pid: int, kind: String, fell: Array)

const SAVE_VERSION := 1

var year := 1
var era := 1
var seed_ := 1
var rng := RandomNumberGenerator.new()
var difficulty := 1        ## 0 cronista, 1 fundador, 2 conquistador
var provs: Array[Prov] = []
var realms := {}
var houses := {}
var people := {}
var armies := {}
var wars := {}
var next_id := 1
var pr := 0                ## reino del jugador
var ph := 0                ## casa del jugador
var me := 0                ## persona controlada
var band := {pid=0, n=24.0, dep={}}
var chron: Array = []
var chapters: Array = []
var great: Array = []      ## gobernantes de la familia {id,name,from,to,dna,female,nick,era}
var flags := {}
var stats := {wars_won=0, wars_lost=0, battles=0, born=0, provinces_taken=0, built=0, caves=0, techs=0, traded=0, bought=0}
var history: Array = []    ## muestras [anio, provincias, poblacion, prestigio, tesoro]
var prices := {}
var used_names := {}
var known_goods := {}
var queue: Array = []      ## eventos pendientes de decision
var cooldown := {}
var over := false

var war: SimWar
var dip: SimDip
var ai: SimAI
var ev: Events
var stock: Stock
var cosmos: Cosmos
var court: Court
var faith: Faith
var calam: Calam

static var world := {}     ## datos fijos del mapa

func _init() -> void:
	war = SimWar.new(self); dip = SimDip.new(self); ai = SimAI.new(self); ev = Events.new(self); stock = Stock.new(self); cosmos = Cosmos.new(self); court = Court.new(self); faith = Faith.new(self); calam = Calam.new(self)

func dispose() -> void:
	for x in [war, dip, ai, ev, stock, cosmos, court, faith, calam]: if x: x.s = null

static func load_world() -> Dictionary:
	if world.is_empty():
		var j: Dictionary = JSON.parse_string(FileAccess.get_file_as_string("res://assets/map/world.json"))
		world = j
	return world

func nid() -> int:
	next_id += 1
	return next_id

# ------------------------------------------------------------------ creacion
func _make_provs() -> void:
	var w := load_world()
	provs.clear(); provs.resize(w.provinces.size() + 1)
	for o in w.provinces:
		var p := Prov.new()
		p.id = int(o.id); p._es = o.es; p._en = o.en; p._cul = o.cul; p._ter = o.ter
		p._area = o.area; p._lat = o.lat; p._lon = o.lon; p._elev = int(o.elev)
		p._pos = Vector2(o.x, o.y)
		if o.port != null: p._port = Vector2(o.port[0], o.port[1])
		for a in o.adj: p._adj.append(int(a))
		provs[p.id] = p
	for i in w.sea.size():
		var l: Array = w.sea[i]
		provs[int(l[0])]._sea.append([int(l[1]), int(l[2]), i]); provs[int(l[1])]._sea.append([int(l[0]), int(l[2]), i])

func _pick_good(p: Prov, for_era: int) -> String:
	var t: String = p._ter
	var o: Array = []
	match t:
		"plains": o = ["grano","ganado","sal","algodon","vino"]
		"forest": o = ["pieles","madera","ambar","hierro","ganado"]
		"jungle": o = ["madera","especias","cacao","azucar","gemas","marfil","cafe"]
		"desert": o = ["sal","incienso","oro","cobre","gemas"]
		"tundra": o = ["pieles","ambar","marfil","oro"]
		"mountain": o = ["cobre","hierro","plata","gemas","obsidiana"]
		"hills": o = ["cobre","hierro","vino","te","plata","seda"]
		"steppe": o = ["ganado","pieles","sal","algodon","cobre"]
	if p.coastal() : o = o + ["pescado"]
	if p._cul in ["chinese"]: o = o + ["seda","te","seda"]
	if p._cul in ["indian","malay","seasian"]: o = o + ["especias","te","algodon","especias"]
	if p._cul in ["mesoamerican","carib"]: o = o + ["cacao","obsidiana","azucar"]
	if p._cul in ["latin","greek"]: o = o + ["vino"]
	o = o.filter(func(g): return DB.GOODS[g].from <= for_era)
	return "pieles" if o.is_empty() else o[rng.randi() % o.size()]

func new_game(cfg: Dictionary) -> void:
	## cfg: seed, difficulty, first, female, dna, house, flag, pid, cul
	seed_ = int(cfg.get("seed", randi())); rng.seed = seed_
	difficulty = int(cfg.get("difficulty", 1))
	_make_provs()
	for p in provs:
		if p == null: continue
		p.good = _pick_good(p, 1)
		p.cave = 1 if rng.randf() < .42 else 0
		p.pop = base_cap(p) * rng.randf_range(.12, .3)
		p.dev = rng.randf_range(1, 5)
	for g in ["food","wood","stone","metal","goods","energy"]: prices[g] = 1.0
	# casa y persona del jugador
	var h := House.new(); h.id = nid(); h.name = cfg.get("house", "Karun"); h.cul = cfg.get("cul", "latin"); h.flag = cfg.flag; h.player = true
	houses[h.id] = h; ph = h.id; used_names[h.name] = true
	var r := Realm.new(); r.id = nid(); r.name = h.name; r.house = h.id; r.gov = "nomad"; r.player = true; r.flag = h.flag; r.color = Color(h.flag.a)
	r.coin = Heraldry.default_coin(1); r.uniform = Heraldry.default_uniform(h.flag)
	realms[r.id] = r; pr = r.id; h.realm = r.id
	var p1 := make_person(h.id, cfg.get("cul", "latin"), bool(cfg.get("female", false)), 1 - 19)
	p1.first = cfg.get("first", "Aru"); p1.dna = cfg.dna; p1.traits = ["valiente"] if rng.randf() < .5 else ["sereno"]; p1.dynast = true
	p1.hp = 1.15; me = p1.id; r.ruler = p1.id; p1.ruled = Vector2i(1, 0)
	band = {pid=int(cfg.get("pid", 11)), n=24.0, dep={}}
	r.res = {food=30.0, wood=8.0, stone=0.0, metal=0.0, goods=6.0, money=0.0, energy=0.0, rp=0.0, prestige=0.0}
	r.teams = [new_team("hunt", 50), new_team("gather", 40), new_team("explore", 10)]
	# mundo
	var n_ai := 74
	var spots := range(1, provs.size()); _shuffle(spots)
	var taken := {band.pid: true}
	var near_free := 0
	for pid in spots:
		if n_ai <= 0: break
		if taken.has(pid): continue
		if provs[band.pid]._adj.has(pid):
			near_free += 1
			if near_free > 1: continue
		if provs[pid]._ter == "tundra" and rng.randf() < .6: continue
		taken[pid] = true; n_ai -= 1
		make_ai_realm(pid)
	# al menos una tribu vecina con la que emparentar
	var has_nb := false
	for a in reach(band.pid, 2): if provs[a].owner > 0: has_nb = true
	if not has_nb:
		for a in reach(band.pid, 2):
			if a != band.pid: make_ai_realm(a); break
	reveal(band.pid, 2)
	add_log("born", [p1.first, h.name], true, "campfire")
	recalc()

func _shuffle(a: Array) -> void:
	for i in range(a.size() - 1, 0, -1):
		var j := rng.randi() % (i + 1); var t = a[i]; a[i] = a[j]; a[j] = t

func make_person(house: int, cul: String, female: bool, born: int, fa: Person = null, mo: Person = null) -> Person:
	var p := Person.new(); p.id = nid(); p.house = house; p.cul = cul; p.female = female; p.born = born
	p.first = Names.first(rng, cul, female); var near := {}
	for x in [fa, mo]: if x: near[x.first] = true; for k in x.kids: if people.has(k) and people[k].alive(): near[people[k].first] = true
	for i in 12: if near.has(p.first): p.first = Names.first(rng, cul, female)   # dos hermanos vivos no comparten nombre
	for k in ["dip","mar","ste","int_","lea"]:
		var b := rng.randfn(5.0, 2.4)
		if fa and mo: b = (fa.get(k) + mo.get(k)) * .3 + rng.randfn(2.2, 2.0)
		p.set(k, clampi(int(roundf(b)), 0, 16))
	if fa and mo:
		p.father = fa.id; p.mother = mo.id; p.dna = DNA.child(rng, fa.dna, mo.dna, female)
		for t in fa.traits + mo.traits:
			if t in ["genio","gigante","bello","fertil","robusto","enfermizo"] and rng.randf() < .28: _add_trait(p, t)
	else: p.dna = DNA.random(rng, cul, female)
	p.hp = clampf(rng.randfn(1.0, .15), .5, 1.5)
	for i in 2: _add_trait(p, _rand_trait())
	people[p.id] = p
	return p

func _rand_trait() -> String:
	var k: String = DB.TRAITS.keys()[rng.randi() % DB.TRAITS.size()]
	if DB.TRAITS[k].get("rare", false) and rng.randf() < .88: return _rand_trait()
	return k
func _add_trait(p: Person, t: String) -> void:
	if p.traits.has(t) or p.traits.size() >= 5: return
	if p.traits.has(DB.TRAITS[t].get("opp", "")): return
	p.traits.append(t)

func make_house(cul: String, parent := 0) -> House:
	var h := House.new(); h.id = nid(); h.name = Names.house(rng, used_names); used_names[h.name] = true
	h.cul = cul; h.founded = year; h.parent = parent
	h.flag = Heraldry.cadet(rng, houses[parent].flag) if parent else Heraldry.random_flag(rng)
	houses[h.id] = h
	return h

func make_ai_realm(pid: int, house_id := 0) -> Realm:
	var p := provs[pid]
	var h: House = houses[house_id] if house_id else make_house(p._cul)
	var r := Realm.new(); r.id = nid(); r.house = h.id; r.founded = year; r.capital = pid
	r.name = Names.tribe(rng) if era <= 2 else p.both()
	r.gov = ai_gov(); r.flag = h.flag; r.color = _realm_color(h.flag)
	r.aggr = rng.randf(); r.tech = rng.randf_range(.1, .4)
	r.coin = Heraldry.default_coin(era); r.uniform = Heraldry.default_uniform(h.flag)
	realms[r.id] = r; h.realm = r.id; h.exile = false
	var ru := make_person(h.id, h.cul, rng.randf() < .4, year - rng.randi_range(20, 45)); r.ruler = ru.id; ru.ruled = Vector2i(year, 0)
	set_owner(pid, r.id)
	if p.nat == 0: p.nat = r.id
	return r

func ai_gov() -> String:
	match era:
		1: return "tribe"
		2: return "tribe" if rng.randf() < .5 else "kingdom"
		3, 4, 5, 6: return ["kingdom","kingdom","kingdom","theocracy","republic" if era >= 4 else "kingdom"][rng.randi() % 5]
		7: return ["kingdom","democracy","republic","dictatorship"][rng.randi() % 4]
		8: return ["democracy","democracy","dictatorship","republic","kingdom"][rng.randi() % 5]
		_: return ["democracy","technocracy","dictatorship","republic"][rng.randi() % 4]

func _realm_color(f: Dictionary) -> Color:
	var c := Color(f.a)
	if c.get_luminance() < .06 or c.s < .12: c = Color(f.b)
	c.h = fposmod(c.h + rng.randf_range(-.05, .05), 1.0); c.v = clampf(c.v + rng.randf_range(-.1, .15), .35, .95); c.s = clampf(c.s + rng.randf_range(-.1, .1), .25, .9)
	return c

# ------------------------------------------------------------------ accesos
func R() -> Realm: return realms[pr]
func H() -> House: return houses[ph]
func ME() -> Person: return people[me]
func P(pid: int) -> Prov: return provs[pid]
func ruler(r: Realm) -> Person: return people.get(r.ruler)
func alive_realms() -> Array:
	return realms.values().filter(func(x): return x.ended == 0)
func nomad() -> bool: return R().gov == "nomad"
func es() -> float: return DB.ES[era]
func cy() -> int: return year - (era - 1) * 1000
func barter() -> bool: return era <= 2

func add_log(k: String, args: Array, major := false, icon := "") -> void:
	var e := {y=year, k=k, a=args, m=major, i=icon if icon else Chron.icon(k)}
	chron.append(e); log_added.emit(e)

func say(txt: String, icon: String, pid := 0) -> void:
	toast.emit(txt, icon, pid)

func share() -> float:
	var n := float(R().provs.size())
	for r in realms.values(): if r.ended == 0 and r.vassal_of == pr: n += r.provs.size() * .5
	return n / float(provs.size() - 1)

# ------------------------------------------------------------------ modificadores
var _mods := {}
func recalc() -> void: _mods.clear()

func mod(r: Realm, k: String) -> float:
	if not r.player:
		var t := r.tech
		var v := 0.0
		match k:
			"atk","def": v = .55 * t + (.06 if era > 1 else 0.0)
			"move": v = .3 * t
			"men": v = .1 + (.07 if era > 1 else 0.0) + (.12 if difficulty == 2 else (-.12 if difficulty == 0 else 0.0))
			"pop": v = .15 * t
		return v + float(DB.GOVS[r.gov].eff.get(k, 0.0))
	if _mods.is_empty(): _build_mods(r)
	return _mods.get(k, 0.0)

func _build_mods(r: Realm) -> void:
	var m := {"_":0.0}
	var add := func(e: Dictionary):
		for k in e:
			if e[k] is String: continue
			m[k] = m.get(k, 0.0) + float(e[k])
	for id in r.techs:
		var t := DB.tech(id)
		if t[1] == era:
			var e: Dictionary = t[4].duplicate(); e.erase("sea"); add.call(e)
	add.call(DB.GOVS[r.gov].eff)
	for q in flags.get("mast", {}): for k in DB.MASTERY[q].e: m[k] = m.get(k, 0.0) + DB.MASTERY[q].e[k] * flags.mast[q]
	for l in DB.LAWS: add.call(DB.LAWS[l].o[int(r.laws.get(l, 0))][2])
	for l in houses[r.house].legacies: add.call(DB.LEGACIES[l].e)
	for x in r.mods: add.call(x.e)
	court.mods(m); faith.mods(m)
	var ru := ruler(r)
	if ru: m["stab"] = m.get("stab", 0.0) + ru.trait_sum("stab")
	_mods = m

func has_tech(r: Realm, id: String) -> bool:
	if id == "": return true
	var t := DB.tech(id)
	if t[1] < era: return true
	if r.player: return r.techs.has(id)
	return t[1] == era and r.tech > .5

func sea_range(r: Realm) -> float:
	var v := 0.0
	for t in DB.TECHS:
		if t[4].has("sea") and has_tech(r, t[0]): v = maxf(v, t[4].sea)
	if era >= 7: v = 99999.0
	return v * (1.0 + (mod(r, "searange") if r.player else 0.0))

func line_ok(l: String) -> bool:
	var L: Dictionary = DB.LINES[l]
	return era >= L.from and has_tech(R(), L.get("tech", ""))

# ------------------------------------------------------------------ provincias
func base_cap(p: Prov) -> float:
	return 9000.0 * clampf(sqrt(p._area / 300000.0), .45, 2.0) * DB.TERRAIN[p._ter].cap * DB.POPCAP[era]

func cap(p: Prov) -> float:
	var homes := 0.0
	for b in p.blds: if b.l == "home": homes += .10 * minf(1.0, .45 + .55 * DB.ES[b.e] / es())
	return base_cap(p) * (.55 + p.dev / 100.0 + homes) * (1.0 + (mod(realms[p.owner], "pop") if p.owner else 0.0))

func pf(p: Prov) -> float: return p.pop / base_cap(p)

func fort(p: Prov) -> float:
	var f := .2 + p.dev / 160.0
	for b in p.blds: if b.l == "wall": f += minf(1.0, .4 + .6 * DB.ES[b.e] / es())
	return f

func men_cap(r: Realm) -> float:
	var v := 2.0
	for pid in r.provs:
		var p := provs[pid]
		var k := 1.0 + (.35 * p.count("mil") if r.player else p.dev / 120.0)
		v += 1.9 * minf(pf(p), 1.6) * (.6 + p.dev / 100.0) * k
	if r.gov == "nomad": v = band.n / 14.0
	return maxf(1.0, v * (1.0 + mod(r, "men")))

func set_owner(pid: int, rid: int) -> void:
	var p := provs[pid]
	var old := p.owner
	if old == rid: return
	if old and realms.has(old): realms[old].provs.erase(pid)
	p.owner = rid; p.occ = 0; p.siege = 0.0; p.nat_y = 0
	p.hist.append([year, rid])
	if p.hist.size() > 40: p.hist = p.hist.slice(p.hist.size() - 40)
	if rid:
		var r: Realm = realms[rid]
		r.provs.append(pid)
		if r.capital == 0 or not r.provs.has(r.capital): r.capital = pid
		if rid == pr: reveal(pid, 2 + int(era / 3))
	if old and realms.has(old):
		var o: Realm = realms[old]
		if o.capital == pid and o.provs.size() > 0: o.capital = _best_prov(o)
		if o.provs.is_empty() and not o.player and o.ended == 0: war.vanish(o, rid)
	map_changed.emit()

func _best_prov(r: Realm) -> int:
	var b: int = r.provs[0]
	for x in r.provs: if provs[x].dev * provs[x].pop > provs[b].dev * provs[b].pop: b = x
	return b

func reach(pid: int, hops: int) -> Array:
	var seen := {pid: true}; var fr := [pid]
	for i in hops:
		var nx := []
		for x in fr:
			for a in provs[x]._adj: if not seen.has(a): seen[a] = true; nx.append(a)
			for l in provs[x]._sea: if l[1] < 700 and not seen.has(l[0]): seen[l[0]] = true; nx.append(l[0])
		fr = nx
	return seen.keys()

func reveal(pid: int, hops: int) -> void:
	for x in reach(pid, hops): provs[x].known = true
	map_changed.emit()

func neighbors(pid: int, rng_km: float) -> Array:
	var o: Array = provs[pid]._adj.duplicate()
	for l in provs[pid]._sea: if l[1] <= rng_km and not o.has(l[0]): o.append(l[0])
	return o

## adonde puede ir la banda: tierras vecinas y, desde una isla, las tres costas mas cercanas en canoa
func band_reach() -> Array:
	var o := neighbors(band.pid, sea_range(R()))
	if provs[band.pid]._adj.size() < 2:
		var l: Array = provs[band.pid]._sea.duplicate(); l.sort_custom(func(a, b): return a[1] < b[1])
		for x in l.slice(0, 3): if not o.has(x[0]): o.append(x[0])
	return o

func realm_neighbors(r: Realm) -> Array:
	var out := {}
	var km := sea_range(r) if not r.player else sea_range(r)
	for pid in r.provs:
		for n in neighbors(pid, minf(km, 2500.0) if era < 7 else 4000.0):
			var o := provs[n].owner
			if o and o != r.id: out[o] = true
	return out.keys()

func borders_player(pid: int) -> bool:
	if nomad(): return band_reach().has(pid)
	for n in neighbors(pid, sea_range(R())): if provs[n].owner == pr: return true
	return false

# ------------------------------------------------------------------ economia del jugador
func new_team(k: String, sh: int) -> Dictionary: return {id=nid(), k=k, share=sh, lead=0, name=""}

func work_province() -> Prov: return provs[band.pid] if nomad() else provs[R().capital]

func team_yield(t: Dictionary) -> Dictionary:
	var T_: Dictionary = DB.TEAMS[t.k]; var p := work_province(); var ter: Dictionary = DB.TERRAIN[p._ter]
	var f := minf(1.6, band.n / 60.0) if nomad() else clampf(.45 + pf(p) * .8, .45, 1.6)
	f *= t.share / 100.0
	var ld: Person = people.get(t.lead)
	if ld and ld.alive(): f *= 1.0 + ld.skill(T_.sk) * .03
	var o := {}
	for k in T_.out:
		var v: float = T_.out[k] * es() * f
		match k:
			"food":
				v *= ter.food * (1.0 + mod(R(), "food"))
				if t.k == "hunt": v *= (1.0 + mod(R(), "hunt")) * (1.15 if p._ter in ["forest","steppe"] else 1.0)
				elif t.k == "farm": v *= 1.0 + mod(R(), "farm")
				if nomad(): v *= clampf(1.0 - band.dep.get(band.pid, 0.0), .25, 1.0)
			"wood": v *= ter.wood * (1.0 + mod(R(), "wood"))
			"stone", "metal": v *= ter.stone * (1.0 + mod(R(), "mine"))
			"goods": v *= 1.0 + mod(R(), "goods")
			"rp": v *= 1.0 + mod(R(), "rp") + (mod(R(), "explore") if t.k == "explore" else 0.0)
		o[k] = v
	return o

func prov_yield(p: Prov) -> Dictionary:
	var r := realms[p.owner] as Realm
	var ter: Dictionary = DB.TERRAIN[p._ter]
	var f := minf(pf(p), 1.7); var E := es()
	var o := {food=3.0 * ter.food * f * E, wood=.9 * ter.wood * f * E, stone=.45 * ter.stone * f * E, metal=.25 * ter.stone * f * E, goods=.45 * f * E, money=1.5 * f * (.4 + p.dev / 90.0) * E, rp=.10 * f * E, prestige=0.0, energy=0.0}
	for b in p.blds:
		var L: Dictionary = DB.LINES[b.l]
		for k in L.eff:
			var v: float = L.eff[k] * DB.ES[b.e]
			if k == "prestige": v = L.eff[k]
			match b.l:
				"farm": v *= ter.food * (1.0 + mod(r, "farm"))
				"hunt": v *= 1.0 + mod(r, "hunt")
				"wood": v *= ter.wood
				"mine": v *= ter.stone * (1.0 + mod(r, "mine"))
			o[k] = o.get(k, 0.0) + v
	var pen := 1.0 - clampf(p.unrest / 140.0, 0.0, .7)
	if p.occ: pen *= .2
	if p.nat != r.id and p.nat != 0: pen *= .85
	for k in o: o[k] *= pen
	return o

func income() -> Dictionary:
	## balance anual completo del jugador, con desglose
	var r := R(); var t := {food=0.0, wood=0.0, stone=0.0, metal=0.0, goods=0.0, money=0.0, energy=0.0, rp=0.0, prestige=0.0}
	var br := {}   # recurso -> [[texto, valor]]
	var put := func(k: String, label: String, v: float):
		if absf(v) < .005: return
		t[k] += v
		if not br.has(k): br[k] = []
		br[k].append([label, v])
	var sumv := {}
	for pid in r.provs:
		var y := prov_yield(provs[pid])
		for k in y: sumv[k] = sumv.get(k, 0.0) + y[k]
	for k in sumv:
		var v: float = sumv[k]
		match k:
			"food": v *= 1.0 + mod(r, "food")
			"wood": v *= 1.0 + mod(r, "wood")
			"goods": v *= 1.0 + mod(r, "goods")
			"rp": v *= 1.0 + mod(r, "rp") + ME().skill("lea") * .015
			"prestige": v *= 1.0 + mod(r, "prestige")
			"energy": v *= 1.0 + mod(r, "energy")
			"money": v *= (1.0 + mod(r, "tax")) * (.55 + r.stab / 110.0) * (1.0 + ME().skill("ste") * .015) * (1.0 if r.in_office else .35)
		put.call(k, "Provincias|Provinces", v)
	for tm in r.teams:
		var y := team_yield(tm)
		for k in y: put.call(k, DB.TEAMS[tm.k].n, y[k])
	for rt in r.routes: put.call("money", "Rutas comerciales|Trade routes", dip.route_income(rt))
	for o in realms.values():
		if o.ended == 0 and o.vassal_of == pr: put.call("money", "Tributo de vasallos|Vassal tribute", o.provs.size() * .5 * es())
	var c := cosmos.income()
	for k in c: put.call(k, "Colonias espaciales|Space colonies", c[k])
	if era >= 6: put.call("money", "Dividendos|Dividends", stock.dividends())
	# consumo
	var eat: float = band.n / 60.0 * 1.6 if nomad() else 0.0
	for pid in r.provs: eat += 2.0 * minf(pf(provs[pid]), 1.8) * es()
	put.call("food", "Consumo de la población|Population consumption", -eat)
	var reg := 0.0
	for a in armies.values(): if a.realm == pr: reg += a.size()
	put.call("food", "Raciones del ejército|Army rations", -reg * .22 * es())
	if era >= 3 and r.provs.size() > 1: put.call("money", "Administración|Administration", -.22 * pow(r.provs.size(), 1.3) * es())
	if era >= 3: put.call("money", "Soldadas|Army pay", -reg * .16 * es())
	if r.provs.size() > 0: put.call("wood", "Mantenimiento|Upkeep", -_upkeep(r))
	if era >= 8:
		var need := 0.0
		for pid in r.provs: need += .35 * minf(pf(provs[pid]), 1.6) * es() * .1
		put.call("energy", "Consumo energético|Energy use", -need)
	if r.debt > 0: put.call("money", "Intereses de la deuda|Debt interest", -r.debt * .06)
	if barter() and t.money != 0.0:
		var m: float = t.money; t.money = 0.0
		if br.has("money"):
			br.erase("money")
			put.call("goods", "Trueque|Barter", m * .6)
	r.inc = t
	return {t=t, br=br}

func _upkeep(r: Realm) -> float:
	var n := 0.0
	for pid in r.provs: for b in provs[pid].blds: n += DB.ES[b.e]
	return n * .035

func cost_of(base: Dictionary, k := 1.0) -> Dictionary:
	var o := {}
	for x in base: o[x] = ceilf(base[x] * k)
	if barter() and o.has("money"): o["goods"] = o.get("goods", 0.0) + o.money; o.erase("money")
	return o
func can_pay(c: Dictionary) -> bool:
	for k in c: if R().res.get(k, 0.0) < c[k] - .001: return false
	return true
func pay(c: Dictionary) -> bool:
	if not can_pay(c): return false
	for k in c: R().res[k] -= c[k]
	return true
func gain(k: String, v: float) -> void:
	if k == "money" and barter(): k = "goods"
	R().res[k] = maxf(0.0, R().res.get(k, 0.0) + v)

# ------------------------------------------------------------------ construccion
const GRID := 26
func slots(p: Prov) -> int: return 5 + era * 2 + int(minf(pf(p), 1.8) * 9.0)
func used_slots(p: Prov) -> int: return p.blds.filter(func(b): return b.l != "wall" and b.l != "home").size()
func build_cost(p: Prov, l: String, e := 0) -> Dictionary:
	var L: Dictionary = DB.LINES[l]; if e == 0: e = era
	var k := DB.ES[e] * (1.0 + .05 * p.blds.size()) * maxf(.4, 1.0 - mod(R(), "build"))
	var c := cost_of(L.cost, k)
	if e >= 3 and l != "home": c["money"] = ceilf(8.0 * k * (4.0 if l == "wonder" else 1.0))
	if e >= 5 and not c.has("goods"): c["goods"] = ceilf(3.0 * k)
	return c
func why_not_build(p: Prov, l: String) -> String:
	var L: Dictionary = DB.LINES[l]
	if era < L.from: return T.s("Aún no existe en esta era.|Does not exist in this era yet.")
	if not has_tech(R(), L.get("tech", "")): return T.s("Falta investigar: |Research needed: ") + T.s(DB.tech(L.tech)[2])
	if L.get("coast", false) and not p.coastal(): return T.s("Necesita costa.|Needs a coast.")
	if L.get("uniq", false) and p.count(l) > 0: return T.s("Ya hay una en esta ciudad.|This city already has one.")
	if L.get("wonder", false):
		for pid in R().provs: for b in provs[pid].blds: if b.l == "wonder" and b.e == era: return T.s("Ya levantaste la maravilla de esta era.|You already raised this era's wonder.")
	if l != "wall" and l != "home" and used_slots(p) >= slots(p): return T.s("Sin manos libres: haz crecer la población.|No free hands: grow the population.")
	if not can_pay(build_cost(p, l)): return T.s("Faltan recursos.|Not enough resources.")
	return ""
func fits(p: Prov, l: String, x: int, y: int, skip := -1) -> bool:
	var z: int = DB.LINES[l].sz
	if x < 0 or y < 0 or x + z > GRID or y + z > GRID: return false
	if l != "port" and p.coastal() and y + z > GRID - 4: return false
	if l == "port" and y + z != GRID - 2: return false
	for i in p.blds.size():
		if i == skip: continue
		var b: Dictionary = p.blds[i]; var q: int = DB.LINES[b.l].sz
		if x < b.x + q and b.x < x + z and y < b.y + q and b.y < y + z: return false
	return true
func find_spot(p: Prov, l: String) -> Vector2i:
	var z: int = DB.LINES[l].sz; var c := GRID / 2 - 1
	if l == "port":
		for d in GRID:
			for sx in [c + d, c - d]: if fits(p, l, sx, GRID - 2 - z): return Vector2i(sx, GRID - 2 - z)
		return Vector2i(-1, -1)
	var best := Vector2i(-1, -1); var bd := 1e9
	for x in GRID:
		for y in GRID:
			if (x % 4 == 3) or (y % 4 == 3 and l != "wall"): pass
			var d := Vector2(x + z * .5 - GRID * .5, y + z * .5 - GRID * .5).length()
			if l in ["farm","hunt","wood","mine"]: d = absf(d - 8.5) + float((x * 7 + y * 13) % 5) * .3
			elif l == "wall": d = absf(d - 11.0)
			else: d += float((x * 5 + y * 11) % 4) * .35
			if d < bd and fits(p, l, x, y): bd = d; best = Vector2i(x, y)
	return best
func build(pid: int, l: String, x: int, y: int, rot := 0) -> bool:
	var p := provs[pid]
	if p.owner != pr or why_not_build(p, l) != "" or not fits(p, l, x, y): return false
	pay(build_cost(p, l)); p.blds.append({l=l, e=era, x=x, y=y, r=rot}); stats.built += 1
	if l == "wonder":
		add_log("wonder", [DB.LINES[l].n[era], p.both()], true, "egyptian-pyramids"); R().res.prestige += 60
		dip.world_op(4)
	elif l == "gov" and p.id == R().capital: add_log("palace", [DB.LINES[l].n[era], p.both()], false, "throne-king")
	recalc(); map_changed.emit()
	return true
func upgrade_cost(p: Prov, i: int) -> Dictionary:
	var c := build_cost(p, p.blds[i].l)
	for k in c: c[k] = ceilf(c[k] * .55)
	return c
func upgrade(pid: int, i: int) -> bool:
	var p := provs[pid]; var b: Dictionary = p.blds[i]
	if b.e >= era or b.l == "wonder" or not pay(upgrade_cost(p, i)): return false
	b.e = era; map_changed.emit()
	return true
## edificios de una provincia que son de una era anterior (las maravillas conservan su aspecto)
func old_blds(p: Prov) -> Array:
	var l := []
	for i in p.blds.size(): if p.blds[i].e < era and p.blds[i].l != "wonder": l.append(i)
	l.sort_custom(func(a, b): return p.blds[a].e < p.blds[b].e); return l
func upgrade_all_cost(p: Prov) -> Dictionary:
	var t := {}
	for i in old_blds(p): var c := upgrade_cost(p, i); for k in c: t[k] = t.get(k, 0.0) + c[k]
	return t
func upgrade_all(pid: int) -> int:
	var n := 0
	for i in old_blds(provs[pid]): if upgrade(pid, i): n += 1
	return n
## modernizacion automatica: unas pocas obras al anio y sin gastar nunca mas de la mitad de lo guardado
func auto_up() -> bool: return flags.get("auto_up", true)
func _auto_upgrade(r: Realm) -> void:
	if not auto_up() or nomad(): return
	var left: int = 2 + r.provs.size() / 3; var ps: Array = r.provs.duplicate(); var st: int = year % maxi(1, ps.size()); ps = [r.capital] + ps.slice(st) + ps.slice(0, st)
	for pid in ps:
		if provs[pid].owner != pr or provs[pid].occ: continue
		for i in old_blds(provs[pid]):
			var c := upgrade_cost(provs[pid], i)
			for k in c: if r.res.get(k, 0.0) * .5 < c[k]: return
			upgrade(pid, i); left -= 1
			if left <= 0: return
func demolish(pid: int, i: int) -> void:
	provs[pid].blds.remove_at(i); map_changed.emit()

func settle_cost() -> Dictionary: return cost_of({food=26.0, wood=20.0, goods=8.0}, es() * (1.0 + .22 * R().provs.size()))
func can_settle(pid: int) -> String:
	var p := provs[pid]
	if p.owner: return T.s("Ya tiene dueño.|Already owned.")
	if nomad(): return T.s("Primero funda tu tribu.|Found your tribe first.")
	if not borders_player(pid): return T.s("Demasiado lejos.|Too far away.")
	if not can_pay(settle_cost()): return T.s("Faltan recursos.|Not enough resources.")
	return ""
func settle(pid: int) -> bool:
	if can_settle(pid) != "": return false
	pay(settle_cost()); set_owner(pid, pr); provs[pid].nat = pr; provs[pid].dev = 4
	add_log("settle", [provs[pid].both()], false, "footprint")
	return true

# ------------------------------------------------------------------ banda nomada y fundacion
func band_move(pid: int) -> bool:
	if not nomad() or not band_reach().has(pid): return false
	R().res.food = maxf(0.0, R().res.food - 5.0)   # con hambre tambien se puede andar: si no, la banda quedaria atrapada
	band.pid = pid; reveal(pid, 1 + int(R().techs.has("perro")))
	if provs[pid].cave == 1 and rng.randf() < .5: provs[pid].cave = 2; say(T.s("Hallas una cueva en |You find a cave in ") + provs[pid].name(), "cave-entrance", pid)
	map_changed.emit()
	return true
func found_reqs() -> Array:
	var p := provs[band.pid]
	return [["Tener pareja|Have a partner", ME().spouse > 0], ["Al menos 40 personas|At least 40 people", band.n >= 40], ["60 de alimento|60 food", R().res.food >= 60], ["Tierra sin dueño|Unclaimed land", true] if p.owner == 0 else (["Tierra sin dueño, o pagar %d bienes a la casa que la cede|Unclaimed land, or pay %d goods to the house that yields it" % [LAND_PRICE, LAND_PRICE], can_buy_land(p) and R().res.goods >= LAND_PRICE])]
const LAND_PRICE := 30
## una casa con mas tierras puede ceder una provincia que no sea su hogar
func can_buy_land(p: Prov) -> bool: return p.owner > 0 and realms.has(p.owner) and realms[p.owner].provs.size() > 1 and realms[p.owner].capital != p.id
func can_found() -> bool:
	return nomad() and found_reqs().all(func(x): return x[1])
func found_tribe(tribe_name: String) -> bool:
	if not can_found(): return false
	var r := R(); var p := provs[band.pid]
	if p.owner: r.res.goods -= LAND_PRICE; dip.remember(ph, realms[p.owner].house, "gift")
	r.res.food -= 40; r.name = tribe_name; r.gov = "tribe"; r.founded = year; r.custom_name = true
	set_owner(p.id, r.id); r.capital = p.id; p.nat = r.id; p.pop = maxf(p.pop, base_cap(p) * .3); p.dev = 6
	r.res.prestige += 20; r.stab = 65
	for t in r.teams: if t.k == "explore": t.share = 10
	add_log("found", [tribe_name, p.both(), ME().first], true, "totem"); reveal(p.id, 3); recalc()
	map_changed.emit()
	return true

# ------------------------------------------------------------------ investigacion
func tech_cost(id: String) -> float:
	var t := DB.tech(id); var n := 0
	for x in R().techs: if DB.tech(x)[1] == era: n += 1
	return ceilf(DB.TECH_COST[t[1]] * (1.0 + .55 * n) * (1.0 + .30 * maxi(0, R().provs.size() - 1)))
func can_research(id: String) -> String:
	var t := DB.tech(id)
	if t[1] != era: return T.s("Pertenece a otra era.|Belongs to another era.")
	if R().techs.has(id): return T.s("Ya la conoces.|Already known.")
	if t[5] != "" and not has_tech(R(), t[5]): return T.s("Requiere: |Requires: ") + T.s(DB.tech(t[5])[2])
	if R().res.rp < tech_cost(id): return T.s("Faltan puntos de investigación.|Not enough research points.")
	return ""
func research(id: String) -> bool:
	if can_research(id) != "": return false
	R().res.rp -= tech_cost(id); learn(id)
	return true
## maestrias: se abren al conocer todos los saberes de la era y quedan obsoletas al cambiar de era
func all_known() -> bool:
	for t in DB.techs_of(era): if not R().techs.has(t[0]): return false
	return true
func mast(k: String) -> int: return int(flags.get("mast", {}).get(k, 0))
func mast_cost(k: String) -> float: return ceilf(DB.TECH_COST[era] * 2.5 * pow(1.28, mast(k)) * (1.0 + .30 * maxi(0, R().provs.size() - 1)))
func study_mast(k: String) -> bool:
	if not all_known() or R().res.rp < mast_cost(k): return false
	R().res.rp -= mast_cost(k); var d: Dictionary = flags.get("mast", {}); d[k] = int(d.get(k, 0)) + 1; flags["mast"] = d; recalc()
	return true
func learn(id: String) -> void:
	var t := DB.tech(id); R().techs[id] = year; stats.techs += 1
	add_log("tech", [t[2]], id in ["fuego","siembra","escritura","moneda","imprenta","vapor","atomo","ia","agujero"], t[3]); recalc()

func explore_cave(pid: int, quality: float) -> Dictionary:
	## quality 0..1 segun lo bien que se descifraron las pinturas
	var p := provs[pid]; p.cave = 3; stats.caves += 1
	var g := ceilf((10.0 + 26.0 * quality) * (1.0 + .5 * mod(R(), "explore")) * DB.TECH_COST[era] / 28.0 * .6)
	R().res.rp += g; R().res.prestige += 3
	add_log("cave", [p.both()], stats.caves == 1, "cave-entrance"); map_changed.emit()
	if rng.randf() < .3 * quality + .05: court.add_relic("", p.both(), "Hallada al fondo de una cueva pintada en %s.|Found at the back of a painted cave in %s." % [p._es, p._en])
	return {rp=g}

# ------------------------------------------------------------------ gobierno y leyes
func can_design() -> bool: return DB.GOVS[R().gov].abs and R().in_office
func gov_block(g: String) -> String:
	var G_: Dictionary = DB.GOVS[g]; var r := R()
	if r.gov == g: return T.s("Es tu gobierno actual.|This is your current government.")
	if era < G_.from: return T.s("Aún no es posible en esta era.|Not possible in this era yet.")
	if nomad(): return T.s("Primero funda tu tribu.|Found your tribe first.")
	if r.provs.size() < G_.get("need", 1): return T.f("Necesitas %d provincias.|You need %d provinces.", [G_.need])
	if r.res.prestige < gov_cost(): return T.f("Necesitas %d de prestigio.|You need %d prestige.", [gov_cost()])
	if year - r.law_year.get("gov", -99) < 25: return T.s("El último cambio de gobierno es demasiado reciente.|The last change of government is too recent.")
	return ""
func gov_cost() -> int: return 40 + era * 25
func set_gov(g: String) -> bool:
	if gov_block(g) != "": return false
	var r := R(); r.res.prestige -= gov_cost(); r.gov = g; r.law_year["gov"] = year; r.stab = maxf(10, r.stab - 12); r.in_office = true
	if DB.GOVS[g].has("elect"): r.next_vote = year + int(DB.GOVS[g].elect)
	add_log("gov", [ME().full2(), DB.GOVS[g].n], true, DB.GOVS[g].icon); recalc(); map_changed.emit()
	return true
func set_law(l: String, i: int) -> String:
	var r := R()
	if not r.in_office: return T.s("No estás en el poder.|You are not in office.")
	if year - r.law_year.get(l, -99) < 10: return T.s("Hay que esperar 10 años entre reformas.|Reforms need 10 years between them.")
	if r.res.prestige < 10: return T.s("Necesitas 10 de prestigio.|You need 10 prestige.")
	r.res.prestige -= 10; r.laws[l] = i; r.law_year[l] = year; recalc()
	add_log("law", [DB.LAWS[l].n, DB.LAWS[l].o[i][0]], false, DB.LAWS[l].icon)
	return ""
func rename_realm(n: String) -> void:
	R().name = n; R().custom_name = true; add_log("rename", [n], true, "flying-flag"); map_changed.emit()

func realm_limit() -> int: return int((5 + era * 4 + ME().skill("ste") / 3) * (1.3 if R().gov == "empire" else 1.0))
func stab_target() -> Array:
	var r := R(); var l := [["Base|Base", 50.0]]
	var f := 0.0
	for pid in r.provs: for b in provs[pid].blds: f += DB.LINES[b.l].get("stab", 0.0) * minf(1.0, .4 + .6 * DB.ES[b.e] / es())
	l.append(["Templos y palacios|Temples and palaces", minf(30.0, f / maxf(1.0, sqrt(r.provs.size())))])
	l.append(["Leyes, saberes y legado|Laws, knowledge and legacy", mod(r, "stab")])
	var lim := realm_limit()
	if r.provs.size() > lim: l.append(["Dominio demasiado extenso|Overextension", -1.7 * pow(r.provs.size() - lim, .85)])
	var fo := 0
	for pid in r.provs: if provs[pid].nat != pr: fo += 1
	if fo: l.append(["Pueblos con otra identidad|Peoples with another identity", -18.0 * fo / float(r.provs.size())])
	if ME().age(year) < 16: l.append(["Regencia|Regency", -12.0])
	for w in wars.values(): if w.ended == 0 and w.side(pr) != 0: l.append(["Guerra|War", -minf(15.0, 2.0 + (year - w.start) * .8)])
	if r.res.food <= 0: l.append(["Hambre|Famine", -18.0])
	if era >= 8 and r.res.energy <= 0 and r.inc.get("energy", 0.0) < 0: l.append(["Apagones|Blackouts", -10.0])
	l.append(["Prestigio|Prestige", minf(10.0, r.res.prestige / 100.0)])
	if r.faith: l.append(["Unidad de fe|Unity of faith", faith.stab()])
	return l

# ------------------------------------------------------------------ TICK
func tick() -> void:
	if over: return
	year += 1; DNA.wild = era == 1 or era >= 9
	if (year - 1) % 1000 == 0:
		_end_chapter(); return
	var r := R()
	if r.mods.size():
		var n := r.mods.size(); r.mods = r.mods.filter(func(x): return x.until > year)
		if r.mods.size() != n: recalc()
	_player_year(r); _world_year(); _people_year()
	if over: return
	ai.year_tick(); war.year_tick(); dip.year_tick(); stock.year_tick(); cosmos.year_tick(); court.year_tick(); faith.year_tick(); calam.year_tick()
	ev.year_tick()
	if year % 5 == 0: history.append([year, r.provs.size(), int(_total_pop(r)), int(r.res.prestige), int(r.res.money)])
	if history.size() > 2400: history = history.slice(history.size() - 2000)
	if not flags.has("v33") and share() >= .33:
		flags["v33"] = year; add_log("v33", [H().name], true, "planet-conquest"); victory.emit()

func _total_pop(r: Realm) -> float:
	if r.gov == "nomad": return band.n
	var n := 0.0
	for pid in r.provs: n += provs[pid].pop
	return n

func _player_year(r: Realm) -> void:
	var inc: Dictionary = income().t
	for k in inc: r.res[k] = r.res.get(k, 0.0) + inc[k]
	if r.debt > 0 and r.res.money > r.debt * .1:
		var pay_ := minf(r.debt, r.res.money * .05); r.debt = int(r.debt - pay_); r.res.money -= pay_
	_auto_upgrade(r)
	if r.res.money < 0 and not barter():
		r.debt = int(r.debt - r.res.money); r.res.money = 0
		if r.debt > 400 * es() and r.debt % 7 == 0: r.stab -= 3
	elif r.res.money < 0: r.res.money = 0.0
	for k in ["wood","stone","metal","goods","energy","rp","prestige"]: r.res[k] = maxf(0.0, r.res[k])
	r.res.prestige *= .992
	# el almacen tiene limite: lo que sobra se pierde lentamente
	for k in ["food","wood","stone","metal","goods"]:
		var lim := (220.0 + 60.0 * r.provs.size()) * es()
		if r.res[k] > lim: r.res[k] = lerpf(r.res[k], lim, .2)
	var mlim := (500.0 + 90.0 * r.provs.size()) * es()
	if r.res.money > mlim: r.res.money = lerpf(r.res.money, mlim, .05)
	var hungry: bool = r.res.food < 0
	if hungry: r.res.food = 0
	if nomad():
		band.n = band.n * (.94 if hungry else 1.0) + (0.0 if hungry else band.n * .035 * (1.0 + mod(r, "health")) * clampf((130.0 - band.n) / 40.0, 0, 1)); band.n = clampf(band.n, 6.0, 170.0)
		for k in band.dep.keys():
			band.dep[k] = maxf(0.0, band.dep[k] - .03)
			if band.dep[k] == 0.0: band.dep.erase(k)
		band.dep[band.pid] = minf(.8, band.dep.get(band.pid, 0.0) + .085)
		if hungry: _hint("hungry", "La banda pasa hambre: muévete a tierras con más caza.|The band is starving: move to lands with more game.", "death-skull")
		elif band.dep[band.pid] > .45: _hint("dep", "La caza escasea aquí. Es hora de seguir a las manadas.|Game is scarce here. Time to follow the herds.", "footprint")
	var foreign_rate := 1.0 + mod(r, "assim")
	for pid in r.provs.duplicate():
		var p := provs[pid]; var c := cap(p)
		if hungry: p.pop *= .97
		else: p.pop += p.pop * .022 * clampf(1.0 - p.pop / c, -1.0, 1.0)
		var tgt := minf(100.0, 5.0 + p.blds.size() * 3.4)
		p.dev = move_toward(p.dev, tgt, .35)
		var u := 0.0
		if p.nat != pr and p.nat != 0:
			p.nat_y += 1; u += 34.0 * (1.0 + mod(r, "unrest")) - fort(p) * 6.0
			if p.nat_y > 230.0 / foreign_rate: p.nat = pr; p.nat_y = 0; add_log("assim", [p.both(), r.name], false, "three-friends")
		u += (48.0 - r.stab) * .9 + (12.0 if hungry else 0.0)
		p.unrest = clampf(move_toward(p.unrest, clampf(u, 0, 100), 3.0), 0, 100)
		if p.unrest > 62 and rng.randf() < .012 * (1.0 + r.provs.size() / 30.0) and r.provs.size() > 1 and not cooldown.get("rev", 0) > year:
			cooldown["rev"] = year + 12; ev.revolt(p)
		if era >= 7 and p.good2 == "" and rng.randf() < .004: _find_strategic(p)
	var st := 0.0
	for x in stab_target(): st += x[1]
	r.stab = clampf(move_toward(r.stab, clampf(st, 0, 100), 1.2), 0, 100)
	# hombres
	var mc := men_cap(r); var mil := 0.0
	for t in r.teams: if t.k == "raid": mil += t.share / 100.0
	var fielded := 0.0
	for a in armies.values(): if a.realm == pr: fielded += a.size()
	r.men = clampf(r.men + mc * (.045 + mil * .08), 0.0, maxf(0.0, mc - fielded))
	# exploracion
	for t in r.teams:
		if t.k == "explore" and rng.randf() < t.share / 100.0 * .5 * (1.0 + mod(r, "explore")): _explore_find()
	if DB.GOVS[r.gov].has("elect") and year >= r.next_vote: ev.election()

func _hint(k: String, txt: String, icon: String) -> void:
	if cooldown.get(k, 0) > year: return
	cooldown[k] = year + 6; say(T.s(txt), icon, band.pid)

func _find_strategic(p: Prov) -> void:
	var o := []
	for g in DB.GOODS: if DB.GOODS[g].get("strat", false) and DB.GOODS[g].from <= era: o.append(g)
	if o.is_empty(): return
	p.good2 = o[rng.randi() % o.size()]
	say(T.f("Yacimiento de %s en %s|%s deposit found in %s", [T.s(DB.GOODS[p.good2].n), p.name()]), DB.GOODS[p.good2].icon, p.id)

func _explore_find() -> void:
	var c := reach(work_province().id, 2 + int(era / 2)); _shuffle(c)
	for x in c:
		if provs[x].cave == 1:
			provs[x].cave = 2; provs[x].known = true
			say(T.s("Tus exploradores hallan una cueva pintada en |Your scouts find a painted cave in ") + provs[x].name(), "cave-entrance", x); map_changed.emit(); return
	if era > 1:
		for x in c:
			if provs[x].ruin > 0:
				provs[x].ruin = 0; var g := ceilf(DB.TECH_COST[era] * rng.randf_range(.12, .3)); R().res.rp += g
				say(T.f("Ruinas en %s: +%d de investigación|Ruins in %s: +%d research", [provs[x].name(), int(g)]), "ancient-columns", x); return
	if rng.randf() < .4: reveal(c[0], 1)

func _world_year() -> void:
	for i in range(1 + year % 5, provs.size(), 5):
		var p := provs[i]
		if p.owner == pr: continue
		var c := cap(p) if p.owner else base_cap(p) * .5
		p.pop += p.pop * .10 * clampf(1.0 - p.pop / c, -1.0, 1.0)
		if p.owner:
			var r: Realm = realms[p.owner]
			p.dev = minf(p.dev + .28 * rng.randf() * (.7 + r.tech), minf(95.0, 14.0 + era * 8.0 + (12.0 if r.capital == i else 0.0)))
			if p.nat != p.owner:
				p.nat_y += 5
				if p.nat_y > 260 or p.nat == 0: p.nat = p.owner; p.nat_y = 0
	if year % 60 == 0 and provs.size():
		var x := provs[1 + rng.randi() % (provs.size() - 1)]
		if x.cave == 0 and x.ruin == 0: x.ruin = 1
	for g in prices: prices[g] = clampf(prices[g] + rng.randfn(0, .05) + (1.0 - prices[g]) * .06, .45, 2.4)

# ------------------------------------------------------------------ personas
const LIFE: Array[float] = [0, 44, 47, 50, 53, 52, 56, 64, 78, 86, 118]
func death_p(p: Person) -> float:
	var a := p.age(year); var h := (1.0 + mod(R(), "health") if p.dynast else 1.0 + .3 * (.5)) * p.hp * (1.0 + p.trait_sum("health"))
	var acc: float = [0, .009, .008, .007, .006, .006, .005, .003, .002, .0014, .0008][era]
	if a < 5: acc *= 2.6
	var old := .016 * exp((a - LIFE[era]) / 9.0)
	return (acc + old + p.wound * .02 + p.sick * .05) / maxf(.35, h)

func family(living := true) -> Array:
	var o := []
	for p in people.values():
		if p.dynast and (not living or p.alive()): o.append(p)
	return o

var _yg := 0     # jovenes de la familia, contados una vez al anio
func _people_year() -> void:
	_yg = _young_dynasts()
	for id in people.keys():
		var p: Person = people.get(id)
		if p == null or p.died: continue
		var k3 := 1.0
		if not p.dynast:
			if (id + year) % 3: continue     # los ajenos a la familia se revisan cada tres anios
			k3 = 3.0
		if p.wound > 0 and rng.randf() < .3: p.wound -= 1
		if p.sick > 0 and rng.randf() < .35: p.sick -= 1
		if rng.randf() < death_p(p) * k3:
			var a := p.age(year); var c := "vejez|old age"
			if a < LIFE[era]: c = ["enfermedad|illness","una fiebre|a fever","una caída|a fall","una herida infectada|an infected wound"][rng.randi() % 4]
			kill(p, c)
			if over: return
		elif p.dynast: _dynast_year(p)

func _dynast_year(p: Person) -> void:
	var a := p.age(year)
	if a == 16: _add_trait(p, _rand_trait())
	var sp: Person = people.get(p.spouse)
	if p.id != me and p.house == ph and a >= 19 and a < 45 and p.spouse == 0 and rng.randf() < .09 and _yg < 20 and not (p.id == heir_id() and a < 27):
		var c := make_person(0, DB_cul(p), not p.female, year - a + rng.randi_range(-4, 4)); marry(p, c, false); sp = c
	# nacimientos: solo se cuenta una vez, desde la madre o desde quien tenga conyuge no dinasta
	if sp and sp.alive():
		var mo := p if p.female else sp
		if p.female and sp.dynast and sp.house == ph: return
		var ma := mo.age(year)
		if ma >= 16 and ma <= 43 and p.kids.size() < 8:
			var f := .17 * (1.0 - p.kids.size() * .09) * (1.0 + mod(R(), "fert") + p.trait_sum("fert") + sp.trait_sum("fert"))
			if era >= 8: f *= .75
			if _yg <= 5: f *= 1.7          # una familia menguada se vuelca en continuar
			elif p.id != me and _yg > 14: f *= .2
			if p.id != me and p.id != heir_id() and _yg > 5: f *= .55
			if rng.randf() < f: birth(p, sp)

func DB_cul(_p: Person) -> String:
	var k := work_province()
	return k._cul if rng.randf() < .6 else provs[1 + rng.randi() % (provs.size() - 1)]._cul if era >= 6 else H().cul

func _living_dynasts() -> int:
	var n := 0
	for p in people.values(): if p.dynast and p.died == 0: n += 1
	return n
## los que aun pueden continuar el linaje; los ancianos no frenan los nacimientos
func _young_dynasts() -> int:
	var n := 0
	for p in people.values(): if p.dynast and p.died == 0 and p.house == ph and year - p.born < 45: n += 1
	return n

func birth(p: Person, sp: Person) -> Person:
	var fa := sp if p.female else p; var mo := p if p.female else sp
	var c := make_person(p.house, H().cul, rng.randf() < .5, year, fa, mo)
	c.dynast = true; p.kids.append(c.id); sp.kids.append(c.id); stats.born += 1
	if p.id == me or p.id == heir_id(): add_log("birth", [c.first, p.first, sp.first], false, "baby-face")
	if p.id == me: say(T.f("Nace %s, de tu sangre.|%s is born, of your blood.", [c.first]), "baby-face")
	if era < 7 and rng.randf() < .012 * (1.0 if era > 2 else 1.6): kill(mo, "el parto|childbirth")
	return c

func marry(a: Person, b: Person, noted := true) -> void:
	a.spouse = b.id; b.spouse = a.id
	if noted: add_log("wed", [a.first, b.first, houses[b.house].name if b.house and houses.has(b.house) else "—"], a.id == me, "diamond-ring")
	if b.house and b.house != a.house and houses.has(b.house): dip.remember(a.house, b.house, "marriage")

func kill(p: Person, cause: String) -> void:
	if not p.alive(): return
	p.died = year; p.cause = cause
	var sp: Person = people.get(p.spouse)
	if sp and sp.spouse == p.id: sp.spouse = 0; sp.exes.append(p.id)
	for t in R().teams: if t.lead == p.id: t.lead = 0
	for a in armies.values(): if a.commander == p.id: a.commander = 0
	if p.id == me: _succession(p); return
	if p.dynast:
		var close: bool = p.id == heir_id_raw() or p.father == me or p.mother == me
		if close: say(T.f("Muere %s (%s)|%s has died (%s)", [p.first, T.s(cause)]), "tombstone")
		_prune()
		return
	for r in realms.values():
		if r.ruler == p.id and r.ended == 0 and not r.player: ai.succession(r, p); break
	if p.id == ME().spouse or p.exes.has(me): say(T.f("Muere %s, tu pareja.|Your partner %s has died.", [p.first]), "tombstone")
	if not _referenced(p): people.erase(p.id)

func _referenced(p: Person) -> bool:
	for k in p.kids: if people.has(k) and people[k].dynast: return true
	return p.dynast

func _prune() -> void:
	## dinastas lejanos ya muertos: se conserva solo la linea directa y sus hijos
	if people.size() < 900: return
	var keep := {}
	for g in great: keep[g.id] = true
	for id in people.keys():
		var p: Person = people[id]
		if p.alive() or keep.has(id) or year - p.died < 150: continue
		if keep.has(p.father) or keep.has(p.mother): continue
		people.erase(id)

func heir_id_raw() -> int: return heir_of(ME())
var _heir_y := -1
var _heir := 0
func heir_id() -> int:
	if _heir_y != year: _heir_y = year; _heir = heir_of(ME())
	return _heir
func heir_of(p: Person) -> int:
	var ks := _alive_kids(p)
	if ks.is_empty():
		for k in p.kids:
			var c: Person = people.get(k)
			if c: ks += _alive_kids(c)
	if ks.is_empty():
		for par in [p.father, p.mother]:
			var q: Person = people.get(par)
			if q and q.dynast: ks += _alive_kids(q).filter(func(x): return x.id != p.id)
	if ks.is_empty():
		for par in [p.father, p.mother]:
			var q: Person = people.get(par)
			if q:
				for k in q.kids: if people.has(k): ks += _alive_kids(people[k])
	if ks.is_empty(): ks = family().filter(func(x): return x.id != p.id and x.house == ph)
	if ks.is_empty(): return 0
	match int(R().laws.succ):
		0: ks.sort_custom(func(a, b): return a.born < b.born)
		1: ks.sort_custom(func(a, b): return a.born > b.born)
		2: ks.sort_custom(func(a, b): return a.total() + (0 if a.age(year) >= 16 else -20) > b.total() + (0 if b.age(year) >= 16 else -20))
	return ks[0].id
func _alive_kids(p: Person) -> Array:
	var o := []
	for k in p.kids:
		var c: Person = people.get(k)
		if c and c.alive() and c.house == ph and not c.bastard: o.append(c)
	return o

func _succession(old: Person) -> void:
	var r := R(); old.ruled.y = year
	var reign := year - old.ruled.x
	if old.nick == "":
		var N := Names.NICKS_F if old.female else Names.NICKS
		var k := ""
		if flags.get("reign_prov", 0) >= 3: k = "war"
		elif flags.get("reign_built", 0) - stats.built <= -14: k = "build"
		elif old.skill("lea") >= 13: k = "wise"
		elif old.age(year) >= LIFE[era] + 18: k = "old"
		elif reign < 4: k = "young"
		elif old.traits.has("cruel") and rng.randf() < .5: k = "cruel"
		elif r.stab > 80 and rng.randf() < .4: k = "kind"
		elif r.res.money > 900 * es(): k = "rich"
		if k != "" and rng.randf() < .8: old.nick = N[k][rng.randi() % N[k].size()]
	great.append({id=old.id, name=old.first, nick=old.nick, from=old.ruled.x, to=year, dna=old.dna, female=old.female, era=era, cause=old.cause, age=old.age(year), tr=old.traits, born=old.born})
	add_log("death", [old.full2(), str(old.age(year)), old.cause], true, "tombstone")
	flags["reign_prov"] = 0; flags["reign_built"] = stats.built; court.after_ruler(old)
	var h := heir_of(old)
	if h == 0:
		# una rama menor puede recoger el nombre
		for c in houses.values():
			if c.parent == ph and c.realm and realms.has(c.realm) and realms[c.realm].ended == 0:
				var np := make_person(ph, H().cul, rng.randf() < .5, year - rng.randi_range(18, 30)); np.dynast = true; h = np.id
				add_log("cadet_heir", [np.first, c.name], true, "family-tree"); break
	if h == 0 and (difficulty == 0 or year < [9999, 400, 150][difficulty] or (difficulty == 1 and flags.get("cousin", 0) < era)):
		# alguien de la misma sangre, lejano, recoge el testigo (en dificultad normal, una vez por capitulo)
		var np := make_person(ph, H().cul, rng.randf() < .5, year - rng.randi_range(17, 24)); np.dynast = true; h = np.id; flags["cousin"] = era
		# no llega solo: trae pareja y una hermana o hermano menor, para que el linaje pueda rehacerse
		marry(np, make_person(0, H().cul, not np.female, year - rng.randi_range(17, 24)), false)
		var sib := make_person(ph, H().cul, rng.randf() < .5, year - rng.randi_range(8, 16)); sib.dynast = true
		r.res.prestige *= .5; r.stab = maxf(10.0, r.stab - 12); add_log("cousin", [np.first], true, "family-tree")
	if h == 0:
		over = true; add_log("end", [H().name], true, "death-skull"); finished.emit("extinct"); return
	var n: Person = people[h]; me = h; r.ruler = h; n.ruled = Vector2i(year, 0); n.dynast = true; _heir_y = -1
	queue = queue.filter(func(e): return e.get("c", {}).get("sib", 0) != h and e.get("c", {}).get("kid", 0) != h)   # quien pedia algo a la corona ahora la lleva
	add_log("succ", [n.first, old.first, str(n.age(year))], false, "crown"); recalc()
	r.stab = maxf(5.0, r.stab - (10.0 if n.age(year) < 16 else 5.0))
	_prune(); ruler_changed.emit(old.id, h)
	ev.after_succession(old, n)

# ------------------------------------------------------------------ ramas de la familia
func found_branch(person_id: int, pid: int, friendly := true) -> House:
	if person_id == me or not people.has(person_id) or not people[person_id].alive() or people[person_id].house != ph or provs[pid].owner != pr: return null   # quien gobierna no puede marcharse de su propia casa
	var p: Person = people[person_id]
	var h := make_house(H().cul, ph); var r := make_ai_realm(pid, h.id)
	r.name = provs[pid].both(); people.erase(r.ruler); r.ruler = p.id; p.house = h.id; p.dynast = false; p.ruled = Vector2i(year, 0)
	r.founded = year; r.vassal_of = pr if friendly else 0; r.faith = R().faith
	for k in p.kids: if people.has(k): people[k].house = h.id; people[k].dynast = false
	# la rama hereda, debilitada, la memoria de la casa madre
	for o in H().mem:
		h.mem[o] = []
		for m in H().mem[o]: if absf(m[2]) >= 25: h.mem[o].append([m[0], m[1], m[2] * .5, m[3]])
	dip.remember(ph, h.id, "kin")
	if not friendly: dip.remember(h.id, ph, "schism")
	add_log("branch" if friendly else "schism", [p.first, h.name, provs[pid].both(), H().name], true, "family-tree")
	_heir_y = -1
	return h

# ------------------------------------------------------------------ cambio de capitulo
func _end_chapter() -> void:
	var r := R(); var ch := int((year - 1) / 1000)
	Chron.close_chapter(self, ch)
	if ch >= 10:
		if ch == 10: flags["ended10"] = true; add_log("ten", [H().name], true, "galaxy")
		chapter_done.emit(ch); return
	era = ch + 1; flags.erase("mast")
	# tecnologias de golpe: todo lo anterior se da por sabido y llegan los dos pilares de la nueva era
	for t in DB.techs_of(ch): r.techs[t[0]] = r.techs.get(t[0], year)
	var base := DB.techs_of(era)
	for i in 2: r.techs[base[i][0]] = year
	for o in realms.values(): if o.ended == 0 and not o.player: o.tech = clampf(o.tech * .35 + rng.randf_range(.05, .2), .1, .5)
	if ch == 1: _fill_world()
	# las monedas y gobiernos se renuevan salvo que el jugador tuviera los suyos
	var newc := Heraldry.default_coin(era)
	for k in ["motto","em","portrait"]: newc[k] = r.coin.get(k, newc[k])
	if r.coin.get("custom", false): newc.n = r.coin.n; newc["custom"] = true; newc.m = r.coin.m; newc.col = r.coin.col
	r.coin = newc
	if era == 3: r.res.money = maxf(r.res.money, r.res.goods * .4 + 60)
	if nomad(): _force_found()
	if r.gov == "tribe" and era == 3: r.gov = "kingdom"
	for o in realms.values():
		if o.ended or o.player: continue
		if rng.randf() < .45 or (era == 3 and o.gov == "tribe"): o.gov = ai_gov()
		if era == 3 and not o.custom_name: o.name = provs[o.capital].both()
	for p in provs: if p: p.good = _pick_good(p, era) if rng.randf() < .35 else p.good
	if era >= 7: for p in provs: if p: p.known = true
	if era == 6: stock.open()
	r.res.rp = minf(r.res.rp * .25, DB.TECH_COST[era] * .8)
	recalc(); add_log("era", [DB.ERAS[era].n], true, DB.ERAS[era].icon); map_changed.emit()
	chapter_done.emit(ch)

func _force_found() -> void:
	## quien llegue nomada al bronce se asienta por necesidad
	var c := reach(band.pid, 6); var t: int = band.pid
	for x in c: if provs[x].owner == 0: t = x; break
	if provs[t].owner:
		var o: Realm = realms[provs[t].owner]
		if o.provs.size() == 1: ai.collapse(o)
	set_owner(t, pr); R().gov = "tribe"; R().capital = t; provs[t].nat = pr; add_log("found", [R().name, provs[t].both(), ME().first], true, "totem")

func _fill_world() -> void:
	## al empezar la segunda era no queda tierra sin tribu
	var free := []
	for p in provs: if p and p.owner == 0: free.append(p.id)
	_shuffle(free)
	for pid in free:
		if provs[pid].owner: continue
		var nb: Array = provs[pid]._adj.filter(func(x): return provs[x].owner > 0 and provs[x].owner != pr)
		if nb.size() and rng.randf() < .55: set_owner(pid, provs[nb[rng.randi() % nb.size()]].owner); provs[pid].nat = provs[pid].owner
		else: make_ai_realm(pid)

# ------------------------------------------------------------------ guardar / cargar
func save_dict() -> Dictionary:
	var d := {v=SAVE_VERSION}
	for k in ["year","era","seed_","difficulty","next_id","pr","ph","me","band","chron","chapters","great","flags","stats","history","prices","used_names","queue","cooldown","over"]: d[k] = get(k)
	d.rng = rng.state
	d.provs = provs.map(func(p): return p.pack() if p else null)
	for k in ["realms","houses","people","armies","wars"]:
		var o := {}
		for id in get(k): o[id] = get(k)[id].pack()
		d[k] = o
	d.stock = stock.pack(); d.cosmos = cosmos.pack(); d.court = court.pack(); d.faith = faith.pack(); d.calam = calam.pack()
	return d

func load_dict(d: Dictionary) -> bool:
	if int(d.get("v", 0)) != SAVE_VERSION: return false
	DNA.wild = int(d.get("era", 1)) == 1 or int(d.get("era", 1)) >= 9
	_make_provs()
	for k in ["year","era","seed_","difficulty","next_id","pr","ph","me","band","chron","chapters","great","flags","stats","history","prices","used_names","queue","cooldown","over"]:
		if d.has(k): set(k, d[k])
	rng.seed = seed_; rng.state = d.rng
	for i in range(1, provs.size()): provs[i].unpack(d.provs[i])
	for pair in [["realms", Realm], ["houses", House], ["people", Person], ["armies", Army], ["wars", War]]:
		var o := {}
		for id in d[pair[0]]: var x: Rec = pair[1].new(); x.unpack(d[pair[0]][id]); o[id] = x
		set(pair[0], o)
	stock.unpack(d.stock); cosmos.unpack(d.cosmos)
	if d.has("court"): court.unpack(d.court); faith.unpack(d.faith); calam.unpack(d.calam)
	recalc()
	if not d.has("court") and not nomad(): court.fill_auto()      # partidas de versiones anteriores
	return true
