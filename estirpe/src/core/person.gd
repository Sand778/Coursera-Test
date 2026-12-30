class_name Person
extends Rec
var id := 0
var first := ""
var house := 0
var female := false
var born := 0
var died := 0
var father := 0
var mother := 0
var spouse := 0
var exes: Array = []
var kids: Array = []
var cul := "latin"
var dip := 5
var mar := 5
var ste := 5
var int_ := 5
var lea := 5
var hp := 1.0
var wound := 0
var sick := 0
var traits: Array = []
var dna := {}
var nick := ""
var cause := ""
var ruled := Vector2i.ZERO
var bastard := false
var dynast := false

func alive() -> bool: return died == 0
func age(y: int) -> int: return (died if died > 0 else y) - born
func skill(k: String) -> int:
	var v := 0
	match k:
		"dip": v = dip
		"mar": v = mar
		"ste": v = ste
		"int": v = int_
		"lea": v = lea
	for t in traits: v += int(DB.TRAITS[t].e.get(k, 0))
	return maxi(v, 0)
func total() -> int: return skill("dip") + skill("mar") + skill("ste") + skill("int") + skill("lea")
func trait_sum(k: String) -> float:
	var v := 0.0
	for t in traits: v += float(DB.TRAITS[t].e.get(k, 0.0))
	return v
func full() -> String: return first if nick == "" else first + " " + T.s(nick)
func full2() -> String: return first if nick == "" else "%s %s|%s %s" % [first, nick.get_slice("|", 0), first, nick.get_slice("|", 1)]   ## en los dos idiomas, para guardar
func trait_name(t: String) -> String:
	var n := T.s(DB.TRAITS[t].n)
	if T.lang == 0 and female and n.ends_with("o") and t != "genio": n = n.substr(0, n.length() - 1) + "a"
	return n
