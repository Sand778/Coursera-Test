class_name Calam
extends RefCounted
## Calamidades y epidemias: golpean provincias de cualquiera, y como respondas se recuerda.
var s: Sim
var plague := {}           ## {n, y, sev, set={prov: anios}, done={prov: 1}}
var quar := 0              ## cuarentena hasta el anio
var last: Array = []       ## [{k, pid, y}] recientes, para el mapa
func _init(sim: Sim) -> void: s = sim
func pack() -> Dictionary: return {plague=plague, quar=quar, last=last}
func unpack(d: Dictionary) -> void: plague = d.plague; quar = int(d.quar); last = d.last

func _fits(k: String, p: Prov) -> bool:
	var B: Dictionary = CourtDB.BAD[k]
	if s.era < B.era[0] or s.era > B.era[1]: return false
	if B.ter.is_empty(): return p.dev > 20
	return (B.ter.has("coast") and p.coastal() and absf(p._lat) < 46) or B.ter.has(p._ter)
func pick(p: Prov) -> String:
	var l := []; var t := 0.0
	for k in CourtDB.BAD: if _fits(k, p): l.append(k); t += CourtDB.BAD[k].w
	if l.is_empty(): return ""
	var x := s.rng.randf() * t
	for k in l: x -= CourtDB.BAD[k].w; if x <= 0: return k
	return l[-1]
func strike(k: String, p: Prov) -> Array:
	## aplica el golpe y devuelve los edificios caidos
	var B: Dictionary = CourtDB.BAD[k]; var sev := s.rng.randf_range(.6, 1.4); p.pop *= 1.0 - B.pop * sev; p.dev = maxf(1.0, p.dev - (6.0 if B.bld else 2.0) * sev); var fell := []
	if p.owner == s.pr and B.bld:
		var guard := 1.0 - clampf(s.mod(s.R(), "build"), 0.0, .5) * .6
		for i in int(roundf(B.bld * sev * guard)):
			var c := range(p.blds.size()).filter(func(j): return p.blds[j].l not in ["wonder","gov"])
			if c.size() < 3: break
			var j: int = c[s.rng.randi() % c.size()]; fell.append(p.blds[j]); p.blds.remove_at(j)
	last.append({k=k, pid=p.id, y=s.year, f=fell.map(func(b): return [b.x, b.y, DB.LINES[b.l].sz, b.e])}); last = last.filter(func(x): return s.year - x.y < 6)
	s.struck.emit(p.id, k, fell); return fell
func year_tick() -> void:
	if s.nomad(): return
	var r := s.R(); _plague_year()
	if s.cooldown.get("calam", 0) <= s.year and s.queue.is_empty() and s.rng.randf() < .018 + minf(.03, r.provs.size() * .0008):
		var p := s.provs[r.provs[s.rng.randi() % r.provs.size()]]; var k := pick(p)
		if k != "": s.cooldown["calam"] = s.year + 14; _mine(k, p); return
	if s.rng.randf() < .06 and s.queue.is_empty():
		var c := s.alive_realms().filter(func(o): return not o.player and s.provs[o.capital].known)
		if c.size(): var o: Realm = c[s.rng.randi() % c.size()]; var p := s.provs[o.provs[s.rng.randi() % o.provs.size()]]; var k := pick(p); if k != "": strike(k, p); if s.cooldown.get("relief", 0) <= s.year: _theirs(k, p, o)
func _mine(k: String, p: Prov) -> void:
	var B: Dictionary = CourtDB.BAD[k]; var fell := strike(k, p); s.add_log("calam", [B.n, p.both()], true, B.icon); var x := {}
	for q in ["food","energy"]: if B.has(q): x[q] = -float(B[q])
	if B.has("rp"): x["rp"] = -float(B.rp)
	var fx := []; if x.size(): s.ev._apply(x, {}, fx)
	var tx: PackedStringArray = B.t.split("|"); var n := fell.size(); var de := (" Han caído %d edificios." % n if n > 1 else (" Ha caído un edificio." if n else "")); var dn := (" %d buildings have fallen." % n if n > 1 else (" One building has fallen." if n else ""))
	s.ev.ask({id="calam", icon=B.icon, who=s.me, pid=p.id, c={ok=true, pid=p.id, house=0, kid=0, sib=0, g=[]}, title="%s en %s|%s in %s" % [B.n.split("|")[0], p._es, B.n.split("|")[1], p._en], text=tx[0].format({prov=p._es}) + de + "|" + tx[1].format({prov=p._en}) + dn,
		opts=[{t="Abrir los almacenes y reconstruir|Open the stores and rebuild", e={food=-16, wood=-14, stab=6, prestige=5, fx="rebuild"}}, {t="Ir en persona a ayudar|Go in person to help", e={stab=4, p=.75, win={prestige=10, skill="ste"}, lose={hurt=.12}, wt="Nadie olvida ver a {me} cargando piedras con sus propias manos.|No one forgets seeing {me} carrying stones with their own hands.", lt="Un muro mal apoyado se vence sobre {me}.|A badly braced wall gives way onto {me}."}}, {t="Que se arreglen solos|Let them manage alone", e={stab=-7}}]})
func _theirs(k: String, p: Prov, o: Realm) -> void:
	s.cooldown["relief"] = s.year + 45; var B: Dictionary = CourtDB.BAD[k]; var h: String = s.houses[o.house].name
	s.ev.ask({id="relief", icon=B.icon, who=o.ruler, c={ok=true, pid=p.id, house=o.house, kid=0, sib=0, g=[]}, title="Desgracia en %s|Misfortune in %s" % [p._es, p._en],
		text="%s golpea a la casa %s en %s. Sus mensajeros no piden nada, pero han venido.|%s strikes house %s in %s. Their messengers ask for nothing, but they have come." % [B.n.split("|")[0], h, p._es, B.n.split("|")[1], h, p._en],
		opts=[{t="Enviar grano y manos|Send grain and hands", e={food=-14, goods=-6, op="relief", fx="relief", prestige=6}}, {t="Mandar condolencias|Send condolences", e={}}, {t="Aprovechar su debilidad|Exploit their weakness", e={money=12, op="raid", stab=-2}}]})
func rebuild(pid: int) -> void: if s.provs[pid]: s.provs[pid].dev = minf(100.0, s.provs[pid].dev + 5.0)

# ------------------------------------------------------------------ epidemias
func sick(pid: int) -> bool: return plague.size() > 0 and plague.set.has(pid)
func start(pid: int) -> void:
	plague = {n=CourtDB.PLAGUES[s.rng.randi() % CourtDB.PLAGUES.size()], y=s.year, sev=s.rng.randf_range(.05, .13) * [1, 1, 1, 1, 1.1, 1.4, 1.2, .8, .5, .3, .2][s.era], set={}, done={}, warned=false}; plague.set[pid] = 3; plague.done[pid] = 1
func _plague_year() -> void:
	if plague.is_empty():
		if s.era < 2 or s.rng.randf() > .0045 or s.cooldown.get("plague", 0) > s.year: return
		var c := s.provs.filter(func(p): return p and p.owner and s.pf(p) > .6)
		if c.is_empty(): return
		start(c[s.rng.randi() % c.size()].id); return
	var new := []; var me := 0
	for pid in plague.set.keys():
		var p := s.provs[pid]; var own := p.owner == s.pr; var hp := clampf(1.0 - s.mod(s.R(), "health") * .8, .3, 1.2) if own else 1.0
		p.pop *= 1.0 - plague.sev * hp * (.7 if own and quar > s.year else 1.0); if own: me += 1
		for x in p._adj:
			if plague.done.has(x) or s.provs[x].owner == 0: continue
			var mine: bool = s.provs[x].owner == s.pr
			if s.rng.randf() < .24 * (.35 if mine and quar > s.year else 1.0) * (hp if mine else 1.0): new.append(x)
		for q in p._sea.slice(0, 4): if not plague.done.has(q[0]) and s.provs[q[0]].owner and s.rng.randf() < .05 * (.2 if quar > s.year and s.provs[q[0]].owner == s.pr else 1.0): new.append(q[0])
		plague.set[pid] -= 1
		if plague.set[pid] <= 0: plague.set.erase(pid)
	for x in new:
		if plague.done.size() > 130: break
		plague.set[x] = s.rng.randi_range(2, 4); plague.done[x] = 1
	if me:
		for p in s.family(): if p.sick == 0 and s.rng.randf() < .03 * me / maxf(1.0, s.R().provs.size()): p.sick = 3
	if not plague.warned and s.queue.is_empty():
		var near := 0
		for pid in plague.set: if s.provs[pid].owner == s.pr or s.provs[pid]._adj.any(func(x): return s.provs[x].owner == s.pr): near = pid; break
		if near: _warn(near)
	if plague.set.is_empty():
		if plague.warned: s.add_log("plague_end", [plague.n, str(plague.done.size())], true, "medical-pack"); s.say(T.f("%s se apaga tras recorrer %d provincias.|%s burns out after crossing %d provinces.", [T.s(plague.n), plague.done.size()]), "medical-pack")
		plague = {}; s.cooldown["plague"] = s.year + 130; s.map_changed.emit()
	elif new.size(): s.map_changed.emit()
func _warn(pid: int) -> void:
	plague.warned = true; var p := s.provs[pid]; var n: PackedStringArray = plague.n.split("|"); s.add_log("plague", [plague.n, p.both()], true, "virus")
	s.ev.ask({id="plague", icon="virus", who=s.me, c={ok=true, pid=pid, house=0, kid=0, sib=0, g=[]}, title="%s|%s" % [n[0], n[1]], text="%s ya está en %s. Los caminos que traen especias traen también la fiebre.|%s has reached %s. The roads that bring spices also bring the fever." % [n[0], p._es, n[1], p._en],
		opts=[{t="Cerrar puertos y caminos|Close ports and roads", e={fx="quarantine", mod={trade=-.35}, my=10, stab=-2}}, {t="Pagar médicos y abrir hospitales|Pay doctors and open hospitals", e={money=-24, food=-8, fx="hospitals", stab=3}}, {t="Procesiones y rezos|Processions and prayers", e={stab=6, prestige=3}}]})
func cure() -> void:
	if plague.is_empty(): return
	for pid in plague.set.keys(): if s.provs[pid].owner == s.pr: plague.set.erase(pid)
	for pid in s.R().provs: plague.done[pid] = 1
	s.map_changed.emit()
