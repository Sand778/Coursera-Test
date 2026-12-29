class_name Stock
extends RefCounted
## Bolsa de valores (desde la sexta era). Los precios reaccionan a guerras, comercio y energia.
var s: Sim
var cos: Array = []        ## {n, good, p, h:[...], own, div, vol}
var mood := 0.0
var news := ""
func _init(sim: Sim) -> void: s = sim
func pack() -> Dictionary: return {cos=cos, mood=mood, news=news}
func unpack(d: Dictionary) -> void: cos = d.cos; mood = d.mood; news = d.news

const KINDS := [["Compañía de %s|%s Company","especias"],["Banca %s|%s Bank","oro"],["Astilleros %s|%s Shipyards","madera"],["Textiles %s|%s Textiles","algodon"],["Minera %s|%s Mining","hierro"],["Cafés %s|%s Coffee","cafe"],["Armería %s|%s Arms","cobre"],["Navieras %s|%s Lines","te"]]
const NEW := {7:[["Ferrocarriles %s|%s Railways","carbon"],["Acerías %s|%s Steel","hierro"]], 8:[["Petróleos %s|%s Oil","petroleo"],["Atómica %s|%s Atomics","uranio"],["Aerolíneas %s|%s Airlines","petroleo"]], 9:[["Redes %s|%s Networks","raras"],["Baterías %s|%s Batteries","litio"],["Mentes %s|%s Minds","raras"]], 10:[["Minería Lunar %s|%s Lunar Mining","raras"],["Fusión %s|%s Fusion","uranio"]]}
func open() -> void:
	if cos.size(): return
	for k in KINDS: _add(k)
	news = "Abre la primera bolsa de valores.|The first stock exchange opens."
func _add(k: Array) -> void:
	var c := Names.house(s.rng, {}); var parts: PackedStringArray = k[0].split("|")
	cos.append({n=parts[0] % c + "|" + parts[1] % c, good=k[1], p=s.rng.randf_range(8, 30) * s.es() * .3, h=[], own=0, div=s.rng.randf_range(.015, .045), vol=s.rng.randf_range(.05, .16)})
func year_tick() -> void:
	if s.era < 6: return
	if cos.is_empty(): open()
	if s.cy() == 30 and NEW.has(s.era) and cos.size() < 18: for k in NEW[s.era]: _add(k)
	mood = mood * .85 + s.rng.randfn(0, .025)
	var wars := 0
	for w in s.wars.values(): if w.ended == 0: wars += 1
	if s.rng.randf() < .012: mood -= .22; news = "Pánico: los inversores venden a cualquier precio.|Panic: investors sell at any price."; s.say(T.s(news), "chart")
	elif s.rng.randf() < .012: mood += .16; news = "Fiebre especulativa en todas las plazas.|Speculative fever in every market."
	for c in cos:
		var g := .012 + mood + s.rng.randfn(0, c.vol)
		if String(c.n).begins_with("Arm"): g += wars * .008
		elif wars > 4: g -= .012
		var fair: float = 6.0 * s.es()
		g += clampf((fair - c.p) / maxf(fair, c.p) * .06, -.08, .08)
		c.p = maxf(.4, c.p * (1.0 + clampf(g, -.6, .6))); c.h.append(snappedf(c.p, .01))
		if c.h.size() > 80: c.h.remove_at(0)
func dividends() -> float:
	var v := 0.0
	for c in cos: v += c.own * c.p * c.div * .5
	return v
func buy(i: int, n: int) -> bool:
	var c: Dictionary = cos[i]; var v: float = c.p * n
	if s.R().res.money < v or c.own + n > 1000: return false
	s.R().res.money -= v; c.own += n; c.p *= 1.0 + n * .0004
	return true
func sell(i: int, n: int) -> bool:
	var c: Dictionary = cos[i]
	if c.own < n: return false
	c.own -= n; s.R().res.money += c.p * n * .99; c.p *= 1.0 - n * .0004
	return true
func value() -> float:
	var v := 0.0
	for c in cos: v += c.own * c.p
	return v
