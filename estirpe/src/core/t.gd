class_name T
## Texto bilingue. Todas las cadenas del juego son "espanol|english".
static var lang := 0

static func s(txt: String) -> String:
	var i := txt.find("|")
	if i < 0: return txt
	return txt.substr(0, i) if lang == 0 else txt.substr(i + 1)

static func f(txt: String, args: Array) -> String:
	return s(txt) % args

static func num(v: float) -> String:
	var a := absf(v)
	if a >= 1e9: return "%.2f %s" % [v / 1e9, s("mM|B")]
	if a >= 1e8: return "%d M" % int(roundf(v / 1e6))
	if a >= 1e6: return "%.2f M" % (v / 1e6)
	if a >= 1e5: return "%d k" % int(roundf(v / 1e3))
	if a >= 1e4: return "%.1f k" % (v / 1e3)
	if a >= 100 or is_equal_approx(v, roundf(v)): return str(int(roundf(v)))
	return "%.1f" % v

static func signed(v: float) -> String:
	return ("+" if v >= 0 else "") + num(v)

static func pct(v: float) -> String:
	return ("%+d %%" % int(roundf(v * 100.0)))

static func roman(n: int) -> String:
	var r := ""
	for p in [[1000,"M"],[900,"CM"],[500,"D"],[400,"CD"],[100,"C"],[90,"XC"],[50,"L"],[40,"XL"],[10,"X"],[9,"IX"],[5,"V"],[4,"IV"],[1,"I"]]:
		while n >= p[0]:
			r += p[1]; n -= p[0]
	return r
