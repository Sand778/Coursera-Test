class_name Events
extends RefCounted
## Sucesos: elige, redacta y aplica decisiones. Las cadenas ya van resueltas en ambos idiomas.
var s: Sim
var _last := {}
func _init(sim: Sim) -> void: s = sim

func year_tick() -> void:
	if s.queue.size() > 0: return
	if s.year - s.flags.get("ev_y", -10) < 4: return
	var pr_: float = [0, .16, .09, .08, .08, .08, .08, .08, .08, .08, .08][s.era]
	if s.rng.randf() > pr_: return
	var pool := []; var tot := 0.0
	for e in EventsDB.L:
		if s.era < e[1] or s.era > e[2] or s.cooldown.get("ev_" + e[0], -999) > s.year: continue
		var c := _ctx(e[4])
		if c.is_empty(): continue
		pool.append([e, c]); tot += e[3]
	if pool.is_empty(): return
	var x := s.rng.randf() * tot
	for q in pool:
		x -= q[0][3]
		if x <= 0: fire(q[0], q[1]); return

func _ctx(cond: String) -> Dictionary:
	## comprueba la condicion y reune los nombres que usara el texto; {} = no aplicable
	var me := s.ME(); var r := s.R(); var c := {ok=true, house=0, kid=0, sib=0, g=[]}
	var nomad := s.nomad()
	if cond != "nomad" and nomad and cond in ["coast","abs","grudge","bond","house","space","relic","figure","faith","court"]: return {}
	match cond:
		"nomad": if not nomad: return {}
		"spouse": if me.spouse == 0 or me.age(s.year) > 45: return {}
		"sibling":
			if r.provs.size() < 3: return {}
			var l := []
			for par in [me.father, me.mother]:
				var q: Person = s.people.get(par)
				if q: for k in q.kids: if k != me.id and s.people.has(k) and s.people[k].alive() and s.people[k].house == s.ph and s.people[k].age(s.year) >= 18: l.append(k)
			if l.is_empty(): return {}
			c.sib = l[s.rng.randi() % l.size()]
		"kid", "kid_single":
			var l := s._alive_kids(me).filter(func(p): return p.age(s.year) >= (17 if cond == "kid_single" else 6) and p.age(s.year) < 30 and (cond == "kid" or p.spouse == 0))
			if l.is_empty(): return {}
			c.kid = l[s.rng.randi() % l.size()].id
		"grudge", "bond":
			var best := []; var bv := 0.0
			for h in s.H().mem:
				var o: House = s.houses.get(h)
				if o == null or o.realm == 0 or not s.realms.has(o.realm) or s.realms[o.realm].ended: continue
				for m in s.dip.memories(h, s.ph):
					var ago: int = s.year - m[1]
					if ago < 60 or (cond == "grudge" and m[0] > -9) or (cond == "bond" and m[0] < 9): continue
					var v: float = absf(m[0]) * sqrt(ago) * s.rng.randf_range(.5, 1.5)
					if v > bv: bv = v; best = [h, m]
			if best.is_empty(): return {}
			c.house = best[0]; c.g = best[1]
		"house":
			var l := s.alive_realms().filter(func(o): return not o.player and s.provs[o.capital].known)
			if l.is_empty(): return {}
			c.house = l[s.rng.randi() % l.size()].house
		"coast": if not r.provs.any(func(x): return s.provs[x].coastal()): return {}
		"abs": if not DB.GOVS[r.gov].abs: return {}
		"space": if s.cosmos.own.is_empty(): return {}
		"relic":
			if s.court.relics.is_empty(): return {}
			var q: Dictionary = s.court.relics[s.rng.randi() % s.court.relics.size()]; c.rel = q.id; c.rel_n = q.n
		"figure":
			if s.court.figs.is_empty(): return {}
			c.fig = s.court.figs[s.rng.randi() % s.court.figs.size()].id
		"faith": if r.faith == 0: return {}
		"minor": if me.age(s.year) >= 15 or me.age(s.year) < 5: return {}
		"old": if me.age(s.year) < DB.TECHS.size() * 0 + int(s.LIFE[s.era]) + 6: return {}
	if c.house == 0:
		var l := s.alive_realms().filter(func(o): return not o.player and s.provs[o.capital].known)
		if l.size(): c.house = l[s.rng.randi() % l.size()].house
	if c.kid == 0:
		var l := s._alive_kids(me).filter(func(p): return p.age(s.year) >= 5)
		if l.size(): c.kid = l[s.rng.randi() % l.size()].id
	return c

func _fmt(txt: String, c: Dictionary) -> String:
	var parts := txt.split("|"); var out := []
	var r := s.R(); var p := s.work_province()
	if r.provs.size(): p = s.provs[c.get("pid", r.provs[s.rng.randi() % r.provs.size()])]
	c["pid"] = p.id
	for i in parts.size():
		var old := T.lang; T.lang = i
		var d := {me=s.ME().first, sp=s.people[s.ME().spouse].first if s.people.has(s.ME().spouse) else "—", prov=p.name(), cap=s.work_province().name(), kid=s.people[c.kid].first if s.people.has(c.kid) else ("un niño" if i == 0 else "a child"), sib=s.people[c.sib].first if s.people.has(c.sib) else "—", house=s.houses[c.house].name if s.houses.has(c.house) else "—", good=T.s(DB.GOODS[p.good].n).to_lower(), gago0=str(s.year - 1)}
		d["rel"] = T.s(c.get("rel_n", "—")); d["fig"] = s.people[c.fig].first if s.people.has(c.get("fig", 0)) else "—"; d["fe"] = s.faith.title(r.faith)
		if c.g.size():
			d["gy"] = str(c.g[1]); d["gago"] = str(s.year - int(c.g[1]))
			var doer: House = s.houses.get(int(c.g[3])); var other: House = s.H() if int(c.g[3]) == c.house else s.houses[c.house]
			d["gtext"] = T.f(DB.MEM[c.g[2]].n, [doer.name if doer else "?", other.name])
		out.append(parts[i].format(d)); T.lang = old
	return "|".join(out)

func fire(e: Array, c: Dictionary) -> void:
	var opts := []
	for o in e[8]: opts.append({t=_fmt(o[0], c), e=o[1]})
	s.cooldown["ev_" + e[0]] = s.year + 110; s.flags["ev_y"] = s.year
	ask({id=e[0], icon=e[5], title=_fmt(e[6], c), text=_fmt(e[7], c), who=_who(e[4], c), opts=opts, c=c})
func _who(cond: String, c: Dictionary) -> int:
	if cond in ["grudge","bond","house"] and s.houses.has(c.house):
		var h: House = s.houses[c.house]
		if h.realm and s.realms.has(h.realm): return s.realms[h.realm].ruler
	if cond in ["kid","kid_single"]: return c.kid
	if cond == "sibling": return c.sib
	if cond == "figure": return c.fig
	if cond == "spouse": return s.ME().spouse
	return s.me
func ask(ev: Dictionary) -> void:
	s.queue.append(ev); s.asked.emit(ev)

func can_choose(o: Dictionary) -> bool:
	for k in ["money","food","goods","wood","stone","metal"]:
		var v: float = o.e.get(k, 0.0)
		if v < 0:
			var kk: String = "goods" if k == "money" and s.barter() else k
			if s.R().res.get(kk, 0.0) < -v * s.es() * (.6 if k == "money" and s.barter() else 1.0): return false
	return true
func choose(ev: Dictionary, i: int) -> Dictionary:
	## resuelve la opcion; devuelve {t=texto de resultado, fx=[...]}
	s.queue.erase(ev); var e: Dictionary = ev.opts[i].e; var fx := []
	_apply(e, ev.get("c", {}), fx); var t := ""
	if e.has("p"):
		var ok := s.rng.randf() < float(e.p)
		_apply(e.win if ok else e.lose, ev.get("c", {}), fx); t = _fmt(e.wt if ok else e.lt, ev.c)
	s.recalc()
	return {t=T.s(t), fx=fx}

func tip(e: Dictionary) -> String:
	## efectos visibles antes de elegir
	var l := []
	_tip(e, l)
	if e.has("p"): l.append("%d %%" % int(e.p * 100))
	return "  ".join(l)
func _tip(e: Dictionary, l: Array) -> void:
	for k in e:
		var v = e[k]
		if DB.RES.has(k):
			var kk: String = "goods" if k == "money" and s.barter() else k
			l.append("%s %s" % [T.signed(_amt(k, v)), T.s(DB.RES[kk].n).to_lower()])
		elif k == "stab": l.append("%+d %s" % [v, T.s("estabilidad|stability")])
		elif k in ["pop","band"]:
			if (k == "band") == s.nomad(): l.append("%+d %% %s" % [int(v * 100), T.s("población|population")])
		elif k == "men": l.append("%+d %s" % [v, T.s("regimientos|regiments")])
		elif k == "op": l.append(T.s("mejora la relación|improves relations") if DB.MEM[v].w > 0 else T.s("empeora la relación|worsens relations"))
		elif k == "soothe": l.append(T.s("alivia viejas ofensas|eases old offences"))
		elif k == "hurt": l.append(T.s("riesgo de muerte|risk of death"))
		elif k == "mod": l.append(DB.eff_text(v) + " (%d %s)" % [e.my, T.s("años|years")])
		elif k in ["skill","kid_skill"]: l.append("+1 " + T.s(DB.SKILLS[v].n).to_lower())
func _amt(k: String, v: float) -> float:
	if k == "rp": return ceilf(v * DB.TECH_COST[s.era])
	if k == "prestige": return v
	if k == "money" and s.barter(): return ceilf(absf(v) * .6 * s.es()) * signf(v)
	return ceilf(absf(v) * s.es()) * signf(v)

func _apply(e: Dictionary, c: Dictionary, fx: Array) -> void:
	var r := s.R(); var me := s.ME()
	_tip(e, fx)
	for k in e:
		var v = e[k]
		if DB.RES.has(k): s.gain(k, _amt(k, v)); continue
		match k:
			"stab": r.stab = clampf(r.stab + v, 0, 100)
			"pop": for pid in r.provs: s.provs[pid].pop *= 1.0 + v
			"band": if s.nomad(): s.band.n = maxf(6.0, s.band.n * (1.0 + v))
			"men": r.men = maxf(0.0, r.men + v)
			"op":
				if s.houses.has(c.get("house", 0)): s.dip.remember(s.ph, c.house, String(v))
			"soothe": for m in s.houses[c.house].mem.get(s.ph, []): if m[2] < 0: m[2] *= 1.0 - v
			"world_op": s.dip.world_op(v)
			"hurt":
				if s.rng.randf() < v: s.kill(me, "heridas|wounds")
				else: me.wound = 2
			"spouse_hurt": if s.people.has(me.spouse) and s.rng.randf() < v: s.kill(s.people[me.spouse], "el parto|childbirth")
			"health", "heal": me.hp = clampf(me.hp + v, .4, 2.0)
			"skill":
				var sk: String = "int_" if v == "int" else v
				me.set(sk, me.get(sk) + 1)
			"kid_skill":
				if s.people.has(c.kid):
					var sk: String = "int_" if v == "int" else v
					s.people[c.kid].set(sk, s.people[c.kid].get(sk) + 2)
			"heir_skill":
				if s.heir_id():
					var h: Person = s.people[s.heir_id()]
					h.ste += 1; h.dip += 1; h.lea += 1
			"tr_": s._add_trait(me, v)
			"mod": r.mods.append({e=v, until=s.year + int(e.my)})
			"fx": _fx(v, c)

func _fx(k: String, c: Dictionary) -> void:
	var r := s.R()
	match k:
		"branch":
			var l := r.provs.filter(func(x): return x != r.capital)
			if l.size(): s.found_branch(c.sib, l[-1])
		"schism":
			var l := r.provs.filter(func(x): return x != r.capital)
			if l.size() and c.sib != s.me and s.people.has(c.sib) and s.people[c.sib].alive() and s.people[c.sib].house == s.ph:
				var pid: int = l[s.rng.randi() % l.size()]; var h := s.found_branch(c.sib, pid, false)
				for n in s.provs[pid]._adj: if s.provs[n].owner == s.pr and n != r.capital and r.provs.size() > 3 and s.rng.randf() < .5: s.set_owner(n, h.realm)
				s.say(T.f("La casa %s nace de la discordia.|House %s is born of discord.", [h.name]), "cracked-shield", pid)
		"bastard":
			var q := s.make_person(0, s.H().cul, not s.ME().female, s.year - 25); var b := s.birth(s.ME(), q); b.bastard = true; b.born = s.year - 5; s.people.erase(q.id)
		"kid_wed", "kid_run":
			if s.people.has(c.kid):
				var p: Person = s.people[c.kid]; var q := s.make_person(0, s.DB_cul(p), not p.female, p.born + 1); s.marry(p, q)
				if k == "kid_run": s.R().stab -= 2; p.bastard = true
		"rebuild": s.calam.rebuild(c.pid)
		"relief": s.stats["relief"] = s.stats.get("relief", 0) + 1
		"quarantine": s.calam.quar = s.year + 10
		"hospitals": if s.calam.plague.size(): s.calam.plague.sev *= .55
		"relic_gone": s.court.relics = s.court.relics.filter(func(x): return x.id != c.get("rel", 0)); s.add_log("relic_lost", [c.get("rel_n", "—"), s.houses[c.house].name if s.houses.has(c.house) else "—"], false, "broken-heart")
		"relic_given": s.court.give(c.get("rel", 0), c.house)
		"relic_new": var pv := s.provs[c.pid]; s.court.add_relic("", pv.both(), "Desenterrada en %s.|Unearthed in %s." % [pv._es, pv._en])
		"figure_gone": s.court.dismiss(c.get("fig", 0))
		"figure_new": if s.court.figs.size() < s.court.fig_max() + 1: s.court.arrive()
		"faith_spread": s.faith.sermon()
		"democracy": if s.era >= 7: s.R().res.prestige += s.gov_cost(); s.R().law_year.erase("gov"); s.set_gov("democracy")
		"revolt_give": s.ai.liberate(c.pid); s.add_log("revolt", [s.provs[c.pid].both()], true, "torch"); r.stab = minf(100, r.stab + 6)
		"revolt_fight":
			var p: Prov = s.provs[c.pid]
			if s.rng.randf() < clampf(.35 + r.men / 30.0 + s.ME().skill("mar") * .02, .2, .9): p.unrest = 25; r.men = maxf(0, r.men - 1.5); p.pop *= .92; s.add_log("crush", [p.both()], false, "sword-brandish")
			else: s.ai.liberate(c.pid); r.men = maxf(0, r.men - 2); s.add_log("revolt", [p.both()], true, "torch"); s.say(T.f("%s se independiza.|%s becomes independent.", [p.name()]), "torch", c.pid)
		"revolt_talk": s.provs[c.pid].unrest = 30; s.provs[c.pid].nat_y += 40
		"ally_yes": if s.realms.has(c.realm): s.dip.make_ally(s.realms[c.realm], r)
		"ally_no": if s.realms.has(c.realm): s.dip.remember(s.ph, s.realms[c.realm].house, "refuse")
		"peace_white": if s.wars.has(c.war) and s.wars[c.war].ended == 0: s.war.white_peace(s.wars[c.war])
		"peace_lose": if s.wars.has(c.war) and s.wars[c.war].ended == 0: s.war.surrender(s.wars[c.war])
		"peace_win": s.flags["open_peace"] = c.war
		"brothers_gift": for q in _siblings(): s.dip.world_op(0); r.stab += 1

func _siblings() -> Array:
	var o := []; var me := s.ME()
	for par in [me.father, me.mother]:
		var q: Person = s.people.get(par)
		if q and q.dynast: for k in q.kids: if k != me.id and s.people.has(k) and s.people[k].alive() and s.people[k].house == s.ph: o.append(s.people[k])
	return o

func after_succession(old: Person, n: Person) -> void:
	## los hermanos que no heredan pueden partir la casa
	var r := s.R(); var sib := _siblings().filter(func(p): return p.age(s.year) >= 18 and not p.bastard and s.court.seat_of(p.id) == "")   # quien tiene puesto en el consejo no se rebela
	if sib.is_empty() or r.provs.size() < 3: return
	var x: Person = null
	for p in sib: if p.traits.has("ambicioso") or (r.laws.succ == 2 and p.born < n.born) or p.skill("mar") >= 13: x = p; break
	if x == null or s.rng.randf() > .30 + (.2 if r.laws.succ == 2 else 0.0) or s.cooldown.get("schism", 0) > s.year: return
	s.cooldown["schism"] = s.year + 90
	ask({id="schism", icon="cracked-shield", who=x.id, c={ok=true, sib=x.id, house=0, kid=0, g=[]},
		title="La herencia disputada|The disputed inheritance", text="%s no se arrodilla ante %s. «La misma sangre», dice, «y no la misma suerte». Media corte espera a ver qué respondes.|%s does not kneel before %s. \"The same blood,\" they say, \"and not the same luck.\" Half the court waits to see how you answer." % [x.first, n.first, x.first, n.first],
		opts=[{t="Fundar una casa hermana con sus propias tierras|Found a sister house with lands of their own", e={fx="branch"}}, {t="Comprar su lealtad|Buy their loyalty", e={money=-24, prestige=-5}}, {t="Que se arrodille o se marche|Kneel or leave", e={p=.45, win={prestige=10, stab=2}, lose={fx="schism", stab=-6}, wt="Se arrodilla. Despacio.|They kneel. Slowly.", lt="Se marcha, y no se va solo. Dentro de mil años aún se contará.|They leave, and not alone. It will still be told a thousand years from now."}}]})

func revolt(p: Prov) -> void:
	var nn := ""
	if s.realms.has(p.nat) and p.nat != s.pr: nn = T.s(s.realms[p.nat].name)
	var why_es := "Dicen que son %s, no súbditos." % nn if nn != "" else "Dicen que ya no tienen nada que perder."
	var why_en := "They say they are %s, not subjects." % nn if nn != "" else "They say they have nothing left to lose."
	ask({id="revolt", icon="torch", who=s.me, c={ok=true, pid=p.id, house=0, kid=0, sib=0, g=[]}, title="Revuelta en %s|Revolt in %s" % [p._es, p._en],
		text="Han echado a tus recaudadores de %s y cerrado las puertas. %s|They have thrown your collectors out of %s and barred the gates. %s" % [p._es, why_es, p._en, why_en],
		opts=[{t="Sofocarla|Put it down", e={fx="revolt_fight", stab=-2}}, {t="Negociar privilegios|Negotiate privileges", e={money=-22, fx="revolt_talk", stab=1}}, {t="Dejarlos marchar|Let them go", e={fx="revolt_give"}}]})

func election() -> void:
	var r := s.R(); var g: Dictionary = DB.GOVS[r.gov]; r.next_vote = s.year + int(g.elect)
	var p := election_odds()
	var ok := s.rng.randf() < p; var was := r.in_office; r.in_office = ok
	if ok != was or s.rng.randf() < .12: s.add_log("election" if ok else "election_lost", [s.ME().full2()], ok != was, "vote")
	if ok != was: s.say(T.s("Tu familia vuelve al poder.|Your family returns to office.") if ok else T.s("Pierdes las elecciones. Tu familia pasa a la oposición.|You lose the election. Your family goes into opposition."), "vote")
	s.recalc()
func election_odds() -> float:
	var r := s.R()
	return clampf(.22 + r.stab / 170.0 + s.ME().skill("dip") * .018 + minf(.15, r.res.prestige / 5000.0) + (.06 if r.in_office else 0.0), .08, .95)

func offer_ally(o: Realm) -> void:
	ask({id="offer_ally", icon="shaking-hands", who=o.ruler, c={ok=true, realm=o.id, house=o.house, kid=0, sib=0, g=[]}, title="Una mano tendida|An outstretched hand",
		text="La casa %s propone una alianza. Si aceptas, sus guerras serán las tuyas.|House %s proposes an alliance. If you accept, their wars will be yours." % [s.houses[o.house].name, s.houses[o.house].name], opts=[{t="Aceptar|Accept", e={fx="ally_yes"}}, {t="Declinar con cortesía|Decline politely", e={fx="ally_no"}}]})
func peace_offer(w: War, foe: Realm, kind: String) -> void:
	s.cooldown["ask_w"] = w.id; var n: String = s.houses[foe.house].name
	var tx: String = {submit="La casa %s no puede más. Pide conocer tus condiciones.|House %s can take no more. They ask to hear your terms.", demand="La casa %s exige que aceptes su victoria y entregues lo que ya ha tomado.|House %s demands that you accept its victory and hand over what it has already taken.", white="La casa %s propone dejar las armas y que todo quede como estaba.|House %s proposes laying down arms and leaving everything as it was."}[kind]
	var op: Array = {submit=[{t="Dictar condiciones|Dictate terms", e={fx="peace_win"}}, {t="Paz sin condiciones|Peace without conditions", e={fx="peace_white", prestige=15}}, {t="Seguir luchando|Fight on", e={}}],
		demand=[{t="Aceptar la derrota|Accept defeat", e={fx="peace_lose"}}, {t="Jamás|Never", e={stab=-2}}], white=[{t="Firmar la paz|Sign the peace", e={fx="peace_white"}}, {t="Seguir luchando|Fight on", e={}}]}[kind]
	ask({id="peace", icon="peace-dove", who=foe.ruler, c={ok=true, war=w.id, house=foe.house, kid=0, sib=0, g=[]}, title="Bandera blanca|White flag", text=tx % [n, n], opts=op})
func war_on_me(r: Realm, cb: String) -> void:
	var n: String = s.houses[r.house].name; var why := "Quieren tus tierras. No fingen otra cosa.|They want your land. They pretend nothing else."
	if cb == "revenge":
		var ms := s.dip.memories(r.house, s.ph).filter(func(m): return m[0] < 0)
		if ms.size():
			var old := T.lang; T.lang = 0; var a := s.dip.mem_text(ms[0], r.house, s.ph); T.lang = 1; var b := s.dip.mem_text(ms[0], r.house, s.ph); T.lang = old
			why = "No lo han olvidado. «%s».|They have not forgotten. \"%s\"." % [a, b]
	var p := why.split("|")
	ask({id="war_me", icon="crossed-swords", who=r.ruler, c={ok=true, house=r.house, kid=0, sib=0, g=[]}, title="La casa %s viene a por ti|House %s is coming for you" % [n, n], text=p[0] + "|" + p[1], opts=[{t="A las armas|To arms", e={men=2}}, {t="Que esperen tras los muros|Let them wait behind the walls", e={stab=3}}]})

func exile(foe: Realm) -> void:
	## sin tierras: la familia se refugia en el rincon mas revuelto del vencedor o en tierra libre
	var t := 0; var bv := -1.0
	for p in s.provs:
		if p == null: continue
		var v := -1.0
		if p.owner == 0: v = 50.0
		elif p.nat == s.pr: v = 100.0 - p.dev
		elif s.realms[p.owner].provs.size() > 2: v = 30.0 - p.dev * .2
		if v > bv: bv = v; t = p.id
	if t == 0: s.over = true; s.finished.emit("exile"); return
	s.set_owner(t, s.pr); s.provs[t].blds = []; s.provs[t].dev = 6; s.R().stab = 45; s.R().capital = t
	for r in s.realms.values(): s.R().truce[r.id] = s.year + 50; r.truce[s.pr] = s.year + 50
	s.cooldown["war_me"] = s.year + 90
	s.add_log("exile", [s.provs[t].both()], true, "footprint"); s.say(T.f("Tu familia lo pierde todo y empieza de nuevo en %s.|Your family loses everything and starts again in %s.", [s.provs[t].name()]), "footprint", t)
