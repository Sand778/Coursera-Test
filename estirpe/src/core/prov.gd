class_name Prov
extends Rec
var id := 0
var owner := 0
var pop := 1000.0
var dev := 5.0
var blds: Array = []       ## [{l=linea, e=era, x, y, r}]
var nat := 0               ## reino con cuya identidad se siente esta tierra
var nat_y := 0
var unrest := 0.0
var occ := 0
var siege := 0.0
var good := "pieles"
var good2 := ""
var cave := 0              ## 0 no, 1 oculta, 2 hallada, 3 explorada
var ruin := 0
var hist: Array = []       ## [[anio, reino]]
var known := false
var city := ""
var faith := 0             ## religion mayoritaria (0: viejas costumbres)
## datos fijos (no se guardan)
var _es := ""
var _en := ""
var _cul := ""
var _ter := "plains"
var _area := 100000.0
var _lat := 0.0
var _lon := 0.0
var _pos := Vector2.ZERO
var _port := Vector2(-1, -1)
var _adj: Array = []
var _sea: Array = []       ## [[id, km, indice de ruta]]
var _elev := 0
func name() -> String: return _es if T.lang == 0 else _en
func both() -> String: return _es + "|" + _en
func coastal() -> bool: return _port.x >= 0
func count(l: String) -> int:
	var n := 0
	for b in blds: if b.l == l: n += 1
	return n
