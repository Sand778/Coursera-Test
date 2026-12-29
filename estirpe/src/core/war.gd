class_name War
extends Rec
var id := 0
var a := 0
var d := 0
var ah: Array = []         ## aliados del atacante
var dh: Array = []
var start := 0
var ended := 0
var score := 0.0           ## >0 favorece al atacante
var goal := 0
var casus := ""
var battles: Array = []
var name := ""
func side(r: int) -> int:
	if r == a or r in ah: return 1
	if r == d or r in dh: return -1
	return 0
