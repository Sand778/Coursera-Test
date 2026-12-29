class_name Cosmos
extends RefCounted
## Conquista del espacio: Sistema Solar, estrellas cercanas y otras galaxias.
var s: Sim
var own := {}              ## id -> {y, dev}
var mission := {}          ## {id, eta, start, p}
var fails := {}
func _init(sim: Sim) -> void: s = sim
func pack() -> Dictionary: return {own=own, mission=mission, fails=fails}
func unpack(d: Dictionary) -> void: own = d.own; mission = d.mission; fails = d.fails

## [id, nombre, capa, x, y, radio, color, coste k, anios, exito base, ingresos, icono, previo]
const NODES := [
	["luna","Luna|Moon",0,.20,.36,.020,"c9c9cf",1.0,6,.75,{rp=1.5,prestige=1},"moon",""],
	["venus","Venus|Venus",0,.13,.62,.030,"e0b46a",1.8,9,.5,{energy=3,prestige=1},"planet-core","luna"],
	["marte","Marte|Mars",0,.34,.60,.026,"c25a35",1.6,10,.6,{metal=5,rp=2,prestige=2},"ringed-planet","luna"],
	["ceres","Ceres|Ceres",0,.45,.38,.014,"9a8f83",2.0,12,.6,{metal=9,goods=4},"asteroid","marte"],
	["europa","Europa|Europa",0,.57,.30,.020,"bcd3dd",2.6,15,.5,{rp=6,food=4},"snowing","ceres"],
	["ganimedes","Ganimedes|Ganymede",0,.62,.62,.024,"a08f78",2.6,15,.55,{metal=7,money=6},"moon","ceres"],
	["titan","Titán|Titan",0,.76,.44,.024,"d99b3f",3.2,18,.5,{energy=10,goods=4},"ringed-planet","ganimedes"],
	["triton","Tritón|Triton",0,.88,.66,.018,"9fc3d8",4.0,24,.5,{rp=8,prestige=3},"snowing","titan"],
	["alfa","Alfa Centauri|Alpha Centauri",1,.18,.55,.030,"ffe2a0",6.0,30,.45,{money=18,rp=8,prestige=5},"sun","triton"],
	["barnard","Estrella de Barnard|Barnard's Star",1,.30,.28,.022,"ff8a5c",6.5,30,.5,{metal=22,goods=10},"sun","alfa"],
	["sirio","Sirio|Sirius",1,.42,.62,.034,"cfe4ff",8.0,36,.42,{energy=26,prestige=6},"polar-star","alfa"],
	["epsilon","Épsilon Eridani|Epsilon Eridani",1,.52,.30,.024,"ffc27a",8.0,36,.45,{food=24,money=14},"sun","barnard"],
	["tau","Tau Ceti|Tau Ceti",1,.63,.55,.024,"ffe9b8",9.0,40,.42,{rp=22,prestige=6},"sun","sirio"],
	["trappist","TRAPPIST-1|TRAPPIST-1",1,.74,.30,.020,"ff6f55",11.0,46,.4,{money=30,goods=20,prestige=8},"star-formation","epsilon"],
	["kepler","Kepler-442|Kepler-442",1,.86,.56,.026,"ffb27a",13.0,52,.38,{food=40,rp=26,prestige=10},"world","tau"],
	["nucleo","Núcleo de la Vía Láctea|Milky Way Core",2,.16,.46,.050,"ffe7b0",18.0,60,.36,{energy=70,rp=30,prestige=20},"black-hole-bolas","kepler"],
	["magallanes","Nube de Magallanes|Magellanic Cloud",2,.34,.70,.036,"b9c7ff",24.0,70,.36,{metal=80,goods=40,prestige=20},"galaxy","nucleo"],
	["andromeda","Andrómeda|Andromeda",2,.52,.32,.058,"cdbcff",32.0,80,.32,{money=130,prestige=40},"galaxy","magallanes"],
	["triangulo","Galaxia del Triángulo|Triangulum Galaxy",2,.68,.66,.040,"a7e0ff",40.0,90,.32,{rp=120,prestige=40},"galaxy","andromeda"],
	["sombrero","Galaxia del Sombrero|Sombrero Galaxy",2,.84,.34,.044,"ffd2a6",55.0,100,.3,{money=220,energy=120,prestige=80},"galaxy","triangulo"],
]
const LAYERS := ["Sistema Solar|Solar System", "Estrellas vecinas|Neighbouring stars", "Otras galaxias|Other galaxies"]
static func node(id: String) -> Array:
	for n in NODES: if n[0] == id: return n
	return []
func reach_level() -> int:
	## 0 sin vuelo, 1 sistema solar, 2 estrellas, 3 galaxias
	var r := s.R(); var v := 0
	if s.has_tech(r, "cohetes") and s.era >= 8: v = 1
	if s.era >= 10 and s.has_tech(r, "antimateria"): v = 2
	if s.era >= 10 and s.has_tech(r, "agujero"): v = 3
	return v
func pads() -> int:
	var n := 0
	for pid in s.R().provs: n += s.provs[pid].count("space")
	return n
func cost(id: String) -> Dictionary:
	var k: float = node(id)[7] * s.es() / 42.0
	return {metal=ceilf(260 * k), energy=ceilf(160 * k), goods=ceilf(200 * k), money=ceilf(480 * k)}
func odds(id: String) -> float:
	return clampf(node(id)[9] + s.ME().skill("lea") * .012 + pads() * .03 + fails.get(id, 0) * .12 + (.12 if s.has_tech(s.R(), "marte") and s.era >= 9 else 0.0), .1, .97)
func blocked(id: String) -> String:
	var n := node(id)
	if own.has(id): return T.s("Ya es tuyo.|Already yours.")
	if mission.size(): return T.s("Ya hay una misión en curso.|A mission is already under way.")
	if pads() == 0: return T.s("Construye un centro de lanzamiento.|Build a launch centre.")
	if reach_level() <= n[2]: return T.s(["Falta Cohetería.|Rocketry needed.","Falta el motor de antimateria.|Antimatter drive needed.","Faltan los puentes de Einstein.|Einstein bridges needed."][n[2]])
	if n[12] != "" and not own.has(n[12]): return T.s("Antes: |First: ") + T.s(node(n[12])[1])
	if not s.can_pay(cost(id)): return T.s("Faltan recursos.|Not enough resources.")
	return ""
func launch(id: String) -> bool:
	if blocked(id) != "": return false
	s.pay(cost(id)); mission = {id=id, start=s.year, eta=s.year + int(node(id)[8]), p=odds(id)}
	s.add_log("launch", [node(id)[1]], false, "rocket")
	return true
func year_tick() -> void:
	if mission.is_empty() or s.year < mission.eta: return
	var n := node(mission.id); var ok: bool = s.rng.randf() < mission.p
	if ok:
		own[mission.id] = {y=s.year, dev=1}; s.add_log("colony", [n[1], s.H().name], true, n[11]); s.gain("prestige", 60 * (1 + n[2])); s.say(T.f("¡Colonia fundada en %s!|Colony founded on %s!", [T.s(n[1])]), "flag-objective")
	else:
		fails[mission.id] = fails.get(mission.id, 0) + 1; s.add_log("mission_lost", [n[1]], false, "death-skull"); s.say(T.f("La misión a %s se ha perdido.|The mission to %s was lost.", [T.s(n[1])]), "death-skull")
	mission = {}
func income() -> Dictionary:
	var o := {}
	for id in own:
		var n := node(id)
		for k in n[10]: o[k] = o.get(k, 0.0) + n[10][k] * (.5 + own[id].dev * .5) * (1.0 if k == "prestige" else s.es() / 30.0) * (.15 if k == "prestige" else 1.0)
	return o
func dev_cost(id: String) -> Dictionary:
	var c := cost(id)
	for k in c: c[k] = ceilf(c[k] * .6 * own[id].dev)
	return c
func develop(id: String) -> bool:
	if own[id].dev >= 5 or not s.pay(dev_cost(id)): return false
	own[id].dev += 1
	return true
