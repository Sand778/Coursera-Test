class_name Realm
extends Rec
var id := 0
var name := ""
var custom_name := false
var house := 0
var ruler := 0
var gov := "tribe"
var capital := 0
var founded := 1
var ended := 0
var flag := {}
var color := Color.WHITE
var provs: Array = []
var player := false
var stab := 55.0
var tech := 0.2
var techs := {}
var res := {food=60.0, wood=40.0, stone=20.0, metal=0.0, goods=10.0, money=0.0, energy=0.0, rp=0.0, prestige=0.0}
var inc := {}
var focus := ""
var strength := 5.0
var men := 5.0
var aggr := 0.5
var laws := {succ=0, army=0, learn=0, trade=0, folk=0}
var law_year := {}
var allies: Array = []
var truce := {}
var vassal_of := 0
var routes: Array = []
var teams: Array = []
var coin := {}
var uniform := {}
var next_vote := 0
var in_office := true
var debt := 0
var last_act := 0
var mods: Array = []
var faith := 0             ## religion del gobierno

func alive() -> bool: return ended == 0
func title() -> String:
	var n := T.s(name)
	var one := T.lang == 0
	match gov:
		"nomad": return ("Banda de %s" if one else "Band of %s") % n
		"tribe": return ("Tribu %s" if one else "%s Tribe") % n
		"kingdom": return ("Reino de %s" if one else "Kingdom of %s") % n
		"empire": return ("Imperio de %s" if one else "Empire of %s") % n
		"republic": return ("República de %s" if one else "Republic of %s") % n
		"theocracy": return ("Teocracia de %s" if one else "Theocracy of %s") % n
		"dictatorship": return ("Estado de %s" if one else "State of %s") % n
		"technocracy": return ("Directorio de %s" if one else "Directorate of %s") % n
	return n
