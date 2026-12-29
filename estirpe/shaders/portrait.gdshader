shader_type canvas_item;
render_mode unshaded;
// Cabeza humana parametrica trazada con campos de distancia. Cada gen mueve una medida real de la cara.
uniform float skin = 0.3; uniform float face_w = 0.5; uniform float face_l = 0.5; uniform float jaw = 0.5; uniform float chin = 0.5; uniform float cheek = 0.5;
uniform float nose_l = 0.5; uniform float nose_w = 0.5; uniform float nose_b = 0.5; uniform float eye_s = 0.5; uniform float eye_d = 0.5; uniform float eye_t = 0.5; uniform float eye_c = 0.5;
uniform float brow_t = 0.5; uniform float brow_h = 0.5; uniform float brow_a = 0.5; uniform float lip = 0.5; uniform float mouth_w = 0.5; uniform float ear = 0.5;
uniform float hair_c = 0.5; uniform float build = 0.5; uniform float height = 0.5; uniform float freck = 0.0;
uniform int hair = 1; uniform int beard = 0; uniform int mark = 0; uniform int era = 1; uniform int hat = 0; uniform bool female = false;
uniform float age = 25.0; uniform float yaw = 0.38; uniform float zoom = 0.0; uniform bool dead = false;
uniform vec3 c1 : source_color = vec3(0.5, 0.15, 0.15); uniform vec3 c2 : source_color = vec3(0.85, 0.7, 0.3);
uniform float asp = 0.8;
varying flat float kid;

float h31(vec3 p) { p = fract(p * vec3(127.1, 311.7, 74.7)); p += dot(p, p.yzx + 19.19); return fract((p.x + p.y) * p.z); }
float ns(vec3 p) { vec3 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f);
	return mix(mix(mix(h31(i), h31(i + vec3(1,0,0)), f.x), mix(h31(i + vec3(0,1,0)), h31(i + vec3(1,1,0)), f.x), f.y), mix(mix(h31(i + vec3(0,0,1)), h31(i + vec3(1,0,1)), f.x), mix(h31(i + vec3(0,1,1)), h31(i + vec3(1,1,1)), f.x), f.y), f.z); }
float smin(float a, float b, float k) { float h = max(k - abs(a - b), 0.0) / k; return min(a, b) - h * h * k * 0.25; }
float smax(float a, float b, float k) { return -smin(-a, -b, k); }
float el(vec3 p, vec3 r) { float k0 = length(p / r); float k1 = length(p / (r * r)); return k0 * (k0 - 1.0) / max(k1, 0.0001); }
float cap(vec3 p, vec3 a, vec3 b, float r0, float r1) { vec3 pa = p - a, ba = b - a; float h = clamp(dot(pa, ba) / dot(ba, ba), 0.0, 1.0); return length(pa - ba * h) - mix(r0, r1, h); }
float tor(vec3 p, vec2 t) { return length(vec2(length(p.xz) - t.x, p.y)) - t.y; }

float FW() { return mix(0.90, 1.10, face_w); }
float FL() { return mix(0.90, 1.10, face_l) * mix(1.0, 0.86, kid); }
vec3 eyep() { return vec3(mix(0.27, 0.35, eye_d) * FW(), 0.03, 0.62); }
float eyer() { return mix(0.150, 0.185, eye_s) * mix(female ? 1.07 : 1.0, 1.16, kid); }

float headd(vec3 p) {
	vec3 q = vec3(abs(p.x), p.y, p.z); float fw = FW(), fl = FL();
	float d = el(p - vec3(0, 0.30, -0.12), vec3(0.76 * fw, 0.86, 0.88));
	float jw = (0.50 + 0.16 * jaw) * mix(1.0, 0.92, kid) * (female ? 0.88 : 1.0);
	d = smin(d, el(p - vec3(0, -0.36 * fl, 0.16), vec3(jw * fw, 0.66 * fl, 0.58)), 0.26);
	d = smin(d, el(q - vec3(jw * 0.72 * fw, -0.58 * fl, 0.05), vec3(0.17 + 0.05 * jaw, 0.20, 0.26)), 0.24);
	d = smin(d, length(p - vec3(0, -0.90 * fl, 0.50)) - (0.13 + 0.07 * chin) * (female ? 0.86 : 1.0), 0.24);
	d = smin(d, el(q - vec3(0.42 * fw, -0.14, 0.50), vec3(0.21, 0.16 + 0.03 * cheek, 0.14 + 0.05 * cheek)), 0.24); d = smin(d, el(q - vec3(0.30 * fw, -0.46 * fl, 0.42), vec3(0.24, 0.26, 0.24)), 0.22);
	d = smin(d, cap(q, vec3(0.05, 0.20, 0.72), vec3(0.42 * fw, 0.18, 0.55), female ? 0.055 : 0.082, 0.065), 0.13);
	d = smax(d, -(length((q - vec3(eyep().x, 0.03, 0.86)) * vec3(0.9, 1.15, 1.0)) - (female ? 0.120 : 0.130)), 0.12);
	if (age > 45.0) { float a = min((age - 45.0) / 35.0, 1.0); d = smax(d, -(el(q - vec3(0.40 * fw, -0.46 * fl, 0.72), vec3(0.10, 0.22, 0.10))), 0.16 * a + 0.001); }
	// nariz
	float nl = mix(0.20, 0.34, nose_l) * mix(1.0, 0.72, kid), nw = mix(0.085, 0.135, nose_w) * (female ? 0.88 : 1.0), nb = mix(0.0, 0.10, nose_b);
	vec3 tip = vec3(0, 0.02 - nl, 0.93 + nb * 0.4 - 0.05 * kid);
	float n = cap(p, vec3(0, 0.12, 0.70), tip + vec3(0, 0.05, -0.05), 0.050, 0.075);
	n = smin(n, length(p - vec3(0, 0.02 - nl * 0.45, 0.80 + nb)) - 0.055, 0.09);
	n = smin(n, length(p - tip) - (0.075 + nw * 0.22), 0.06);
	n = smin(n, el(q - vec3(nw * 0.92, tip.y - 0.005, tip.z - 0.10), vec3(0.062, 0.055, 0.085)), 0.055);
	d = smin(d, n, 0.085);
	d = smax(d, -(length((q - vec3(nw * 0.55, tip.y - 0.075, tip.z - 0.045)) * vec3(1.0, 1.3, 0.8)) - 0.022), 0.03);
	// boca
	float mw = mix(0.17, 0.25, mouth_w) * mix(1.0, 0.85, kid), lp = mix(0.028, 0.062, lip); float my = -0.55 * fl; float mz = 0.735 + 0.04 * chin;
	d = smin(d, el(p - vec3(0, my, mz - 0.10), vec3(0.28, 0.20, 0.18)), 0.12);
	float cx = q.x / mw; float up = my + 0.030 + 0.010 * cos(cx * 5.0);
	d = smin(d, el(p - vec3(0, up + lp * 0.35, mz + 0.045 - 0.06 * cx * cx), vec3(mw, lp, 0.055)), 0.030);
	d = smin(d, el(p - vec3(0, my - 0.030 - lp * 0.45, mz + 0.045 - 0.06 * cx * cx), vec3(mw * 0.84, lp * 1.15, 0.060)), 0.030);
	d = smax(d, -(el(p - vec3(0, my + 0.004 - 0.012 * cx * cx, mz + 0.115 - 0.05 * cx * cx), vec3(mw * 1.06, 0.010, 0.07))), 0.022);
	// orejas y cuello
	vec3 e = q - vec3(0.75 * fw, -0.03, -0.06); e.xz = mat2(vec2(0.92, 0.39), vec2(-0.39, 0.92)) * e.xz; float es = 0.85 + 0.35 * ear;
	float ed = el(e, vec3(0.055, 0.20, 0.13) * es); ed = smax(ed, -(el(e - vec3(0.05, 0.02, 0.03), vec3(0.05, 0.12, 0.07) * es)), 0.04); d = smin(d, ed, 0.05);
	float nk = mix(0.37, 0.50, build) * (female ? 0.86 : 1.0) * mix(1.0, 0.72, kid);
	d = smin(d, cap(p, vec3(0, -0.62, -0.16), vec3(0, -1.75, -0.24), nk, nk * 1.18), 0.16);
	d = smin(d, cap(q, vec3(0.06, -1.42, 0.05), vec3(0.42, -0.62, -0.22), 0.05, 0.06), 0.12);
	return d;
}
float browm(vec3 p) {
	float x = abs(p.x) - 0.105; float L = 0.43 * FW(); float t = clamp(x / L, 0.0, 1.0);
	float y = 0.205 + 0.07 * (brow_h - 0.5) + (sin(t * 2.3 + 0.45) - 0.4) * 0.075 + (brow_a - 0.5) * 0.16 * (t - 0.4);
	float th = mix(0.018, 0.050, brow_t) * (1.0 - 0.65 * t) * (female ? 0.75 : 1.0);
	return smoothstep(th + 0.022, th - 0.004, abs(p.y - y)) * step(0.0, x + 0.03) * smoothstep(L + 0.05, L - 0.03, x) * step(0.35, p.z);
}
float aper(vec3 q) {
	float r = eyer();
	float ti = (eye_t - 0.42) * 0.32; q.y -= q.x * ti;
	float open = mix(0.060, 0.092, eye_s) * (female ? 1.10 : 1.0) * mix(1.0, 1.25, kid) * (dead ? 0.0 : 1.0) * (age > 60.0 ? 0.84 : 1.0);
	float xx = q.x / (r * 0.98); float ap = open * (1.0 - xx * xx);
	return max(q.y - ap * 0.95, -q.y - ap * 0.72);
}
float lids(vec3 p) { vec3 q = vec3(abs(p.x), p.y, p.z) - eyep(); return smax(length(q) - eyer() * 1.12, -aper(q), 0.012); }
float eyes(vec3 p) { return length(vec3(abs(p.x), p.y, p.z) - eyep()) - eyer(); }

float curl(vec3 p, float f, float a) { return (ns(p * f) - 0.5) * a + (ns(p * f * 2.3 + 4.0) - 0.5) * a * 0.45; }
float hairline(vec3 p) { // <0 dentro de la zona con pelo
	float y = 0.62 - 0.10 * abs(p.x) - 0.16 * smoothstep(0.3, 0.75, abs(p.x)); if (hair == 11) y += 0.9;
	if (age > 40.0 && !female) y += min((age - 40.0) * 0.005, 0.16);
	float front = y - p.y; float side = p.z - 0.10 + 0.55 * max(0.0, p.y - 0.15) * -1.0;
	return smax(front - max(0.0, 0.35 - p.z) * 2.2, side * 0.0 + (-p.y - 0.62), 0.05);
}
float haird(vec3 p) {
	if (hair == 0) return 9.0;
	vec3 q = vec3(abs(p.x), p.y, p.z); float fw = FW(); float d; float th = 0.075;
	if (hair == 1) th = 0.075; else if (hair == 2) th = 0.13; else if (hair == 8) th = 0.22; else if (hair == 3 || hair == 4 || hair == 10) th = 0.12; else if (hair == 11 || hair == 7) th = 0.035;
	d = el(p - vec3(0, 0.33, -0.15), vec3(0.76 * fw + th, 0.87 + th, 0.90 + th));
	d = smax(d, hairline(p), 0.06);
	if (hair == 11) d = smax(d, p.y - 0.42, 0.10);
	if (hair == 7) { float m = el(p - vec3(0, 0.86, -0.22), vec3(0.13, 0.62, 0.86)); m = max(m, -p.y + 0.55); d = smin(d, m + curl(p * vec3(1.0, 0.3, 1.0), 9.0, 0.06), 0.05); }
	if (hair == 3 || hair == 4) {
		float len = hair == 4 ? -1.95 : -1.15;
		float s = cap(q, vec3(0.70 * fw, 0.45, -0.16), vec3(0.74, len, -0.12), 0.16, hair == 4 ? 0.13 : 0.20);
		float b = el(p - vec3(0, len * 0.42, -0.62), vec3(0.72 * fw, abs(len) * 0.62 + 0.45, 0.32)); d = smin(d, smin(s, b, 0.2), 0.18);
	}
	if (hair == 5) { d = smin(d, length(p - vec3(0, 1.22, -0.42)) - 0.31, 0.10); }
	if (hair == 6) {
		vec3 c = vec3(0.78, -0.3, 0.02); float y = clamp(p.y, -2.0, 0.35); float w = 0.115 * (1.0 - 0.25 * smoothstep(-0.6, -2.0, y)) + 0.022 * sin(y * 24.0 + (p.x > 0.0 ? 0.0 : 3.1));
		float b = length(vec3(q.x - 0.80 * fw + 0.05 * sin(y * 1.5), p.y - y, p.z - 0.05 - 0.10 * smoothstep(-0.8, -1.8, y))) - w; d = smin(d, b * 0.8, 0.06);
	}
	if (hair == 9) { d = smin(d, cap(p, vec3(0, 0.62, -1.02), vec3(0.55, -1.25, -0.72), 0.19, 0.10), 0.12); }
	if (hair == 10) { float f = el(p - vec3(0, 0.52, 0.52), vec3(0.66 * fw, 0.30, 0.38)); d = smin(d, max(f, 0.24 - p.y), 0.08); float s = cap(q, vec3(0.74 * fw, 0.4, 0.0), vec3(0.76 * fw, -0.62, 0.0), 0.13, 0.12); d = smin(d, s, 0.12); d = smin(d, el(p - vec3(0, -0.1, -0.6), vec3(0.72, 0.75, 0.32)), 0.15); }
	float g = hair == 8 ? curl(p, 7.0, 0.22) : (hair == 2 ? curl(p * vec3(1.0, 0.7, 1.0), 5.0, 0.17) : 0.0);
	float st = sin(p.x * 60.0 + ns(p * 5.0) * 7.0 + p.z * 26.0) * 0.006;
	return (d - g - st) * 0.75;
}
float beardd(vec3 p) {
	if (beard < 2 || kid > 0.2) return 9.0;
	vec3 q = vec3(abs(p.x), p.y, p.z); float fl = FL(), fw = FW(); float my = -0.55 * fl; float d = 9.0;
	float mo = cap(q, vec3(0.03, my + 0.125, 0.87), vec3(0.27, my + 0.01 - (beard == 7 ? 0.14 : 0.0), 0.70), 0.066, 0.034);
	if (beard == 2 || beard >= 3) d = mo;
	if (beard == 3) d = smin(d, el(p - vec3(0, my - 0.34, 0.66), vec3(0.15, 0.20, 0.13)), 0.06);
	if (beard >= 4) {
		float t = beard == 4 ? 0.05 : 0.10; float jw = (0.50 + 0.16 * jaw) * fw;
		float b = el(p - vec3(0, -0.44 * fl, 0.14), vec3(jw + t, 0.66 * fl + t, 0.58 + t));
		b = smin(b, el(q - vec3(jw * 0.72, -0.58 * fl, 0.05), vec3(0.22 + t, 0.24 + t, 0.30 + t)), 0.2);
		b = smax(b, p.y - (my + 0.02 + 0.55 * smoothstep(0.25, 0.65, q.x)), 0.08); b = smax(b, -(el(p - vec3(0, my, 0.85), vec3(0.20, 0.085, 0.3))), 0.05); b = smax(b, -p.z - 0.10, 0.1);
		if (beard >= 5) b = smin(b, el(p - vec3(0, -1.02 * fl, 0.44), vec3(0.34, 0.30, 0.24)), 0.18);
		if (beard >= 6) b = smin(b, cap(p, vec3(0, -1.0, 0.46), vec3(0, -1.75, 0.50), 0.28, beard == 7 ? 0.10 : 0.13), 0.16);
		if (beard == 7) { float y = clamp(p.y, -1.95, -1.05); b = smin(b, (length(vec3(p.x, p.y - y, p.z - 0.55)) - 0.12 - 0.025 * sin(y * 26.0)) * 0.8, 0.08); }
		d = smin(d, b, 0.05);
	}
	return (d - curl(p, 13.0, 0.04)) * 0.8;
}
float SW() { return mix(1.18, 1.62, build) * (female ? 0.88 : 1.0) * mix(1.0, 0.66, kid); }
vec2 clothd(vec3 p) {
	vec3 q = vec3(abs(p.x), p.y, p.z); float sw = SW(); float yb = mix(-2.36, -2.12, kid);
	float d = el(p - vec3(0, yb, -0.24), vec3(sw, 0.92, 0.70)); d = smin(d, length(q - vec3(sw * 0.80, yb + 0.12, -0.24)) - 0.42, 0.35);
	d = smin(d, cap(p, vec3(0, -1.55, -0.24), vec3(0, -2.0, -0.24), 0.52, 0.78), 0.25);
	if (zoom > 0.3) { d = smin(d, el(p - vec3(0, yb - 1.45, -0.2), vec3(sw * 0.72, 1.5, 0.56)), 0.3); d = smin(d, cap(q, vec3(sw * 0.98, yb + 0.05, -0.24), vec3(sw * 1.12, yb - 2.5, 0.05), 0.34, 0.24), 0.12); d = smin(d, el(p - vec3(0, yb - 2.7, -0.2), vec3(sw * 0.66, 0.7, 0.52)), 0.3); d = smin(d, cap(q, vec3(sw * 0.34, yb - 3.0, -0.2), vec3(sw * 0.40, yb - 6.0, -0.2), 0.42, 0.25), 0.12); d = smin(d, el(q - vec3(sw * 0.42, yb - 6.25, 0.02), vec3(0.24, 0.22, 0.48)), 0.12); d = smin(d, el(q - vec3(sw * 1.13, yb - 2.80, 0.09), vec3(0.17, 0.34, 0.22)), 0.06); }
	float m = 4.0; float o = 9.0; vec3 c = p - vec3(0, -1.40, -0.20); c.yz = mat2(vec2(0.95, -0.30), vec2(0.30, 0.95)) * c.yz;
	if (era == 1) { float mk = zoom > 0.3 ? smoothstep(-5.45, -5.25, p.y) * smoothstep(sw * 1.04, sw * 0.90, q.x + max(0.0, -2.5 - p.y) * -0.03) : 1.0; d -= (0.10 + curl(p * (zoom > 0.3 ? vec3(1.0, 0.45, 1.0) : vec3(1.0)), 6.5, zoom > 0.3 ? 0.09 : 0.17)) * mk; o = tor(c * vec3(1, 1.0, 1) - vec3(0, -0.04, 0), vec2(0.62, 0.17)) - curl(p, 7.0, 0.16); }
	else if (era == 2) { float w = length(c.xz); o = max(max(abs(c.y + 0.05 + (w - 0.6) * 0.45) - 0.045, w - 0.98), 0.50 - w); m = 5.0; }
	else if (era == 3) { o = tor(c, vec2(0.58, 0.15)); o = min(o, length(p - vec3(0.42, -1.70, 0.50)) - 0.13); if (length(p - vec3(0.42, -1.70, 0.50)) < 0.16) m = 5.0; }
	else if (era == 4) { float s = abs(p.x * 0.78 + p.y + 1.90); o = smax(d - 0.09, s - 0.36, 0.08) - 0.03 * sin((p.x * 0.78 + p.y) * 26.0); }
	else if (era == 5) { o = tor(c - vec3(0, 0.05, 0), vec2(0.52, 0.12)); m = 5.0; }
	else if (era == 6) { float a = atan(c.z, c.x); o = tor(c - vec3(0, 0.12, 0), vec2(0.66, 0.02)); o = (max(abs(c.y - 0.12 - 0.045 * sin(a * 26.0)) - 0.05, abs(length(c.xz) - 0.66) - 0.22) - 0.02) * 0.6; m = 6.0; }
	else if (era == 7) { o = max(tor(c * vec3(1, 0.55, 1) - vec3(0, 0.06, 0), vec2(0.45, 0.075)), -9.0); o = smin(o, el(p - vec3(0, -1.56, 0.44), vec3(0.17, 0.24, 0.14)), 0.08); m = 6.0; }
	else if (era == 8) { o = tor(c * vec3(1, 0.6, 1) - vec3(0, 0.03, 0), vec2(0.45, 0.06)); m = 6.0; }
	else if (era == 9) { o = tor(c * vec3(1, 0.5, 1) - vec3(0, 0.08, 0), vec2(0.47, 0.085)); }
	else { o = tor(c - vec3(0, 0.02, 0), vec2(0.62, 0.10)); m = 5.0; float g = tor(c - vec3(0, 0.12, 0), vec2(0.62, 0.030)); if (g < o) { o = g; m = 7.0; } }
	return o < d ? vec2(o, m) : vec2(d, 4.0);
}
vec2 hatd(vec3 p) {
	if (hat == 0) return vec2(9.0, 5.0);
	vec3 c = p - vec3(0, 0.80, -0.16); c.yz = mat2(vec2(0.985, 0.17), vec2(-0.17, 0.985)) * c.yz; c.z *= 0.86; float a = atan(c.z, c.x); float R = 0.80 * FW() + 0.05; float w = length(c.xz);
	if (hat == 1) { float h = 0.16 + 0.17 * pow(abs(cos(a * 4.0)), 3.0); float d = max(abs(w - R) - 0.030, max(-c.y - 0.12, c.y - h)); vec3 g = vec3(cos(floor(a / 0.7854 + 0.5) * 0.7854) * R, 0.0, sin(floor(a / 0.7854 + 0.5) * 0.7854) * R); float j = length(c - g) - 0.055; return j < d ? vec2(j * 0.8, 8.0) : vec2(d * 0.6, 5.0); }
	if (hat == 2) { float d = el(vec3(w - R, c.y + 0.05 * sin(a * 9.0), 0.0), vec3(0.07, 0.10 + 0.05 * sin(a * 18.0), 1.0)); return vec2(max(d * 0.6, 0.55 - abs(a - 1.5708)) * 0.9, 9.0); }
	float d = max(abs(w - R) - 0.028, abs(c.y) - 0.075); vec3 f = c - vec3(-0.45, 0.45, -0.50); f.xy = mat2(vec2(0.93, 0.36), vec2(-0.36, 0.93)) * f.xy; float k = el(f, vec3(0.10, 0.52, 0.03)); return k < d ? vec2(k * 0.7, 9.0) : vec2(d * 0.7, 9.5);
}
vec2 map(vec3 p) {
	float s = headd(p); s -= browm(p) * 0.018; vec2 r = vec2(smin(s, lids(p), 0.03), 1.0);
	float e = eyes(p); if (e < r.x) r = vec2(e, 2.0);
	float h = haird(p); if (h < r.x) r = vec2(h, 3.0); float b = beardd(p); if (b < r.x) r = vec2(b, 3.5);
	vec2 c = clothd(p); if (c.x < r.x) r = c; vec2 t = hatd(p); if (t.x < r.x) r = t; return r;
}
vec3 tap(int i) { return 0.5773 * (2.0 * vec3(float(((i + 3) >> 1) & 1), float((i >> 1) & 1), float(i & 1)) - 1.0); }

vec3 skin_col() { vec3 a = vec3(0.93, 0.67, 0.53), b = vec3(0.80, 0.50, 0.33), c = vec3(0.50, 0.27, 0.16), d = vec3(0.19, 0.09, 0.055); float t = skin; return t < 0.35 ? mix(a, b, t / 0.35) : (t < 0.7 ? mix(b, c, (t - 0.35) / 0.35) : mix(c, d, (t - 0.7) / 0.3)); }
vec3 hair_col() { float t = hair_c; vec3 r = t < 0.22 ? mix(vec3(0.72, 0.52, 0.24), vec3(0.55, 0.34, 0.12), t / 0.22) : (t < 0.42 ? mix(vec3(0.55, 0.34, 0.12), vec3(0.42, 0.12, 0.035), (t - 0.22) / 0.2) : (t < 0.7 ? mix(vec3(0.42, 0.12, 0.035), vec3(0.13, 0.058, 0.025), (t - 0.42) / 0.28) : mix(vec3(0.13, 0.058, 0.025), vec3(0.012, 0.010, 0.012), (t - 0.7) / 0.3)));
	return mix(r, vec3(0.62, 0.61, 0.60), clamp((age - 42.0) / 28.0, 0.0, 0.93)); }
vec3 iris_col() { float t = eye_c; return t < 0.25 ? mix(vec3(0.035, 0.016, 0.008), vec3(0.14, 0.055, 0.018), t * 4.0) : (t < 0.55 ? mix(vec3(0.14, 0.055, 0.018), vec3(0.13, 0.16, 0.045), (t - 0.25) / 0.3) : (t < 0.8 ? mix(vec3(0.13, 0.16, 0.045), vec3(0.08, 0.22, 0.40), (t - 0.55) / 0.25) : mix(vec3(0.08, 0.22, 0.40), vec3(0.28, 0.42, 0.52), (t - 0.8) / 0.2))); }

void vertex() { kid = clamp((15.0 - age) / 12.0, 0.0, 1.0); }
void fragment() {
	vec2 uv = vec2(UV.x * 2.0 - 1.0, UV.y * 2.0); // el rectangulo mide el doble: la vista cae en un solo triangulo
	vec2 u = (uv - 0.5) * vec2(asp, -1.0);
	float cy = mix(-0.36 + (hat > 0 ? 0.17 : 0.03), -3.72, zoom), cz = mix(7.2, 25.0, zoom); vec3 ro = vec3(sin(yaw) * cz, cy + 0.35, cos(yaw) * cz), ta = vec3(0.0, cy, -0.1);
	vec3 w = normalize(ta - ro), r = normalize(cross(w, vec3(0, 1, 0))), v = cross(r, w); vec3 rd = normalize(w * 2.28 + r * u.x + v * u.y);
	vec3 bg = mix(c1 * 0.55, vec3(0.018, 0.014, 0.012), smoothstep(0.05, 0.85, length(u - vec2(-0.08, 0.14)))) + 0.010 * ns(vec3(uv * 6.0, 1.0));
	if (era >= 9) bg += vec3(0.0, 0.02, 0.035) * smoothstep(0.96, 1.0, sin(uv.y * 60.0));
	float t = cz - 3.4 - 3.0 * zoom, far = cz + 4.0, sh = 1.0, st = 0.05, aoc = 0.0, aow = 1.0, ah = 0.0; int ph = 0, k = 0; float m = 0.0; vec3 P = vec3(0.0), N = vec3(0.0), q3 = ro + rd * t;
	vec3 L = mat3(vec3(cos(yaw * 0.6), 0, -sin(yaw * 0.6)), vec3(0, 1, 0), vec3(sin(yaw * 0.6), 0, cos(yaw * 0.6))) * normalize(vec3(-0.62, 0.62, 0.78));
	// un unico bucle con fases (avance, normal, sombra, oclusion): el campo se compila una sola vez
	for (int i = 0; i < 116; i++) {
		vec2 h = map(q3);
		if (ph == 0) {
			if (h.x < 0.00042 * t) { ph = 1; m = h.y; P = q3; q3 = P + tap(0) * 0.0022; }
			else { t += h.x * 0.86; if (t > far || i > 86) break; q3 = ro + rd * t; }
		} else if (ph == 1) {
			N += tap(k) * h.x; k++; q3 = P + tap(k) * 0.0022;
			if (k == 4) { N = normalize(N); if (dot(N, L) > -0.2) { ph = 2; q3 = P + N * 0.02 + L * st; } else { ph = 3; sh = 0.0; k = 1; ah = 0.05; q3 = P + N * ah; } }
		} else if (ph == 2) {
			sh = min(sh, 9.0 * h.x / st); st += clamp(h.x, 0.04, 0.24); q3 = P + N * 0.02 + L * st;
			if (sh < 0.01 || st > 2.6) { sh = clamp(sh, 0.0, 1.0); ph = 3; k = 1; ah = 0.05; q3 = P + N * ah; }
		} else {
			aoc += (ah - h.x) * aow; aow *= 0.62; k++; if (k > 4) { ph = 4; break; }
			ah = 0.03 * float(k * k) + 0.02; q3 = P + N * ah;
		}
	}
	vec3 col = bg;
	if (ph > 0) {
		vec3 p = P, n = N; vec3 al = vec3(0.5); float sp = 0.18, gl = 18.0, sss = 0.0; vec3 em = vec3(0.0);
		if (m < 1.5) {
			al = skin_col(); vec3 q = vec3(abs(p.x), p.y, p.z); float fl = FL();
			float red = smoothstep(0.34, 0.0, length((q - vec3(0.40, -0.24, 0.70)) * vec3(1.0, 1.2, 0.7))) * 0.5 + smoothstep(0.17, 0.0, length(p - vec3(0, -0.22, 0.95))) * 0.4;
			al = mix(al, al * vec3(1.10, 0.68, 0.60), red * (1.0 - skin * 0.7) * 0.75); al *= 0.95 + 0.09 * ns(p * 22.0);
			al *= mix(1.0, 0.86, smoothstep(0.20, 0.05, length((q - vec3(eyep().x, -0.10, 0.76)) * vec3(0.7, 1.4, 0.6))) * clamp((age - 25.0) / 40.0, 0.0, 0.8));
			float mw = mix(0.17, 0.25, mouth_w) * mix(1.0, 0.85, kid), lp = mix(0.028, 0.062, lip), my = -0.55 * fl; float cx = q.x / mw;
			float lm = smoothstep(1.12, 0.86, cx) * smoothstep(my + 0.045 + lp * 1.15, my + 0.026 + lp * 0.85, p.y + 0.014 * cos(cx * 5.0) * -1.0 + 0.045 * cx * cx) * smoothstep(my - 0.045 - lp * 1.65, my - 0.02 - lp * 1.20, p.y - 0.05 * cx * cx) * step(0.55, p.z);
			vec3 lc = mix(al * vec3(0.92, 0.50, 0.48), vec3(0.40, 0.11, 0.10), female ? 0.32 : 0.10); al = mix(al, lc, lm * 0.85); sp += lm * 0.25; al *= 1.0 - 0.65 * smoothstep(0.012, 0.0, abs(p.y - my - 0.004 + 0.012 * cx * cx)) * step(cx, 1.08) * step(0.6, p.z);
			if (beard == 1 || beard >= 3) { float s = smoothstep(my + 0.18, my - 0.05, p.y - 0.55 * smoothstep(0.3, 0.68, q.x)) * step(-0.05, p.z) * smoothstep(-1.20, -0.98, p.y) * (1.0 - lm) * (1.0 - kid); al = mix(al, hair_col() * 0.7 + al * 0.25, s * (0.30 + 0.25 * ns(p * 70.0))); }
			if (hair == 0 || hair == 7 || hair == 11) { float s = smoothstep(0.03, -0.06, hairline(p)) * step(0.0, 1.0); if (hair != 11 || p.y < 0.5) al = mix(al, hair_col() * 0.8 + al * 0.2, s * (0.38 + 0.2 * ns(p * 80.0))); }
			if (freck > 0.05) al = mix(al, al * vec3(0.66, 0.46, 0.36), smoothstep(0.66, 0.80, ns(p * 26.0)) * freck * smoothstep(0.62, 0.15, length(p - vec3(0, -0.12, 0.8))));
			float bm = browm(p); al = mix(al, hair_col() * 0.8, bm * (0.70 + 0.3 * ns(p * vec3(60.0, 20.0, 20.0))));
			vec3 eq = q - eyep(); float el0 = smoothstep(0.05, 0.02, abs(length(eq) - eyer() * 1.10)); float ho = aper(eq); al *= 1.0 - (female ? 0.85 : 0.55) * el0 * smoothstep(female ? 0.030 : 0.020, 0.004, ho) * (eq.y > 0.0 ? 1.0 : 0.35); al *= 1.0 - 0.25 * el0 * smoothstep(0.014, 0.0, abs(ho - 0.045)) * step(0.0, eq.y);
			if (age > 38.0) { float a = clamp((age - 38.0) / 34.0, 0.0, 1.0); float f = smoothstep(0.75, 1.0, sin(p.y * 52.0 + ns(p * 4.0) * 3.0)) * smoothstep(0.36, 0.50, p.y) * smoothstep(0.55, 0.2, abs(p.x)); f += smoothstep(0.022, 0.0, abs(length(q.xy - vec2(0.06, -0.52 * fl)) - 0.235 - 0.05 * mouth_w)) * smoothstep(-0.62, -0.30, p.y) * step(p.y, -0.24) * 1.2; f += smoothstep(0.7, 1.0, sin((q.y - 0.03) * 60.0 + q.x * 14.0)) * smoothstep(0.12, 0.02, abs(q.x - eyep().x - 0.22)) * smoothstep(0.14, 0.02, abs(q.y - 0.02)); al *= 1.0 - 0.34 * a * clamp(f, 0.0, 1.0); }
			if (mark == 1) { float s = smoothstep(0.022, 0.006, abs(p.x - 0.33 + p.y * 0.12)) * smoothstep(0.42, 0.34, abs(p.y - 0.02)); al = mix(al, vec3(0.70, 0.30, 0.26), s * 0.8 * step(0.3, p.z)); }
			else if (mark == 2) { float s = smoothstep(0.022, 0.006, abs(p.y + 0.34 + (p.x + 0.4) * 0.5)) * smoothstep(0.24, 0.18, abs(p.x + 0.42)); al = mix(al, vec3(0.70, 0.30, 0.26), s * 0.8 * step(0.2, p.z)); }
			else if (mark == 3) { float s = smoothstep(0.055, 0.045, abs(p.y + 0.10 + q.x * 0.12)) + smoothstep(0.03, 0.02, abs(p.y + 0.24 + q.x * 0.12)); al = mix(al, c1 * 0.9 + 0.02, clamp(s, 0.0, 1.0) * step(0.20, q.x) * smoothstep(0.75, 0.68, q.x) * step(0.2, p.z) * 0.85); }
			else if (mark == 4) { float s = smoothstep(0.35, 0.6, sin(length(q.xy - vec2(0.42, -0.36)) * 62.0)) * smoothstep(0.24, 0.20, length(q.xy - vec2(0.42, -0.36))) + smoothstep(0.022, 0.012, abs(q.x - 0.05)) * smoothstep(0.62, 0.58, p.y) * smoothstep(0.30, 0.34, p.y); al = mix(al, vec3(0.03, 0.06, 0.08), clamp(s, 0.0, 1.0) * 0.72 * step(0.2, p.z)); }
			else if (mark == 5) { float s = smoothstep(0.13, 0.12, abs(p.y - 0.03)); al = mix(al, vec3(0.05, 0.045, 0.045), s * 0.80 * step(0.1, p.z)); }
			sss = 0.5; sp = max(sp, 0.22); gl = 14.0;
			if (dead) al = mix(al, vec3(dot(al, vec3(0.33))) * vec3(0.8, 0.86, 0.9), 0.6);
		} else if (m < 2.5) {
			vec3 c = vec3(eyep().x * sign(p.x), eyep().yz); vec3 e = normalize(p - c); vec3 g = normalize(vec3(sin(yaw) * 0.42, 0.02, 1.0)); float a = acos(clamp(dot(e, g), -1.0, 1.0)); float ir = 0.50;
			al = mix(vec3(0.80, 0.76, 0.72), vec3(0.70, 0.45, 0.40), smoothstep(0.6, 1.3, a) * 0.6); float k = smoothstep(ir, ir - 0.05, a); vec3 ic = iris_col() * (0.75 + 0.9 * ns(vec3(atan(e.y, e.x) * 7.0, a * 3.0, 1.0))) * (0.7 + 1.0 * a / ir); ic *= smoothstep(ir, ir - 0.14, a) * 0.75 + 0.25; al = mix(al, ic, k); al = mix(al, vec3(0.004), smoothstep(0.235, 0.20, a)); sp = 1.3; gl = 190.0;
			al *= 0.55 + 0.45 * smoothstep(0.09, -0.02, p.y - 0.045);
		} else if (m < 3.9) { float st = ns(vec3(p.x * 34.0, p.y * 4.0, p.z * 34.0)); al = hair_col() * (0.62 + 0.75 * st); sp = 0.40; gl = 26.0; }
		else if (m < 4.5) {
			al = c1 * 0.75 + 0.03; float x = abs(p.x);
			if (era == 1) { al = mix(vec3(0.23, 0.13, 0.065), vec3(0.42, 0.28, 0.16), ns(p * vec3(18.0, 5.0, 18.0))); sp = 0.05; }
			else if (era == 2) { al = vec3(0.70, 0.62, 0.48) * (0.9 + 0.1 * sin(p.y * 70.0)); }
			else if (era == 3) { al *= 0.75 + 0.5 * step(0.6, fract(p.x * 3.0)) * 0.5 + 0.25 * step(0.6, fract(p.y * 3.0)); }
			else if (era == 4) { float s = abs(p.x * 0.78 + p.y + 1.90); al = s < 0.42 ? mix(c1 * 0.9, vec3(0.80, 0.77, 0.70), step(s, 0.30)) : vec3(0.80, 0.77, 0.70); }
			else if (era == 5) { al = mix(al, c2 * 0.8, smoothstep(0.17, 0.15, x) * smoothstep(0.02, 0.0, abs(fract(p.y * 4.0) - 0.5) - 0.3)); }
			else if (era == 6) { al = mix(al * 0.55, c2 * 0.7, smoothstep(0.03, 0.0, abs(x - 0.10)) + smoothstep(0.93, 1.0, sin(p.x * 18.0 + p.y * 5.0) * sin(p.y * 16.0))); }
			else if (era == 7 || era == 8) { float vv = x - (-1.62 - p.y) * -0.34; float inn = step(x, max(0.0, (p.y + 2.9) * 0.30)) * step(0.0, p.z); al = mix(vec3(0.035, 0.038, 0.05), vec3(0.80, 0.78, 0.74), inn); if (era == 8) al = mix(al, c1 * 0.9, inn * step(x, 0.075 + 0.03 * (-1.5 - p.y))); al = mix(al, vec3(0.07, 0.075, 0.095), smoothstep(0.03, 0.0, abs(x - max(0.0, (p.y + 2.9) * 0.30) - 0.12) - 0.08) * step(0.0, p.z) * step(-3.0, p.y)); }
			else if (era == 9) { al = mix(vec3(0.08, 0.10, 0.13), c1 * 0.8, smoothstep(0.02, 0.0, abs(x - 0.45 - (p.y + 2.0) * 0.35) - 0.05)); em = c2 * 0.7 * smoothstep(0.012, 0.0, abs(x - 0.52 - (p.y + 2.0) * 0.35)); sp = 0.6; }
			else { al = mix(vec3(0.62, 0.64, 0.70), c1 * 0.7, step(0.75, x)); em = vec3(0.35, 0.65, 1.0) * smoothstep(0.012, 0.0, abs(x - 0.75)); sp = 0.9; gl = 40.0; }
			al *= 0.88 + 0.2 * ns(p * 40.0); if (zoom > 0.3) { float yb = mix(-2.36, -2.12, kid), sw = SW(); bool bare = era <= 4, arm = x > sw * 0.98 - max(0.0, p.y + 2.6) * 0.5 && p.y < (era == 1 ? -2.75 : -3.5);
				if (p.y < -5.40) al = bare ? skin_col() : mix(al, vec3(0.10, 0.075, 0.055), 0.75);
				if (abs(p.y + (arm ? 99.0 : 4.02)) < 0.10) { al = era == 1 ? vec3(0.16, 0.09, 0.05) : c2 * 0.6; }
				if (bare && arm) { al = skin_col(); if (abs(p.y - yb + 2.15) < 0.17) al = vec3(0.17, 0.10, 0.055); }
				if (p.y < yb - 2.50 && x > sw * 0.95 && p.y > yb - 3.3) al = skin_col();
				if (p.y < (bare ? -7.6 : -8.0)) al = mix(vec3(0.14, 0.085, 0.05), vec3(0.09, 0.055, 0.03), step(0.5, fract(p.y * 3.0 + p.x * 1.2))); }
		}
		else if (m < 5.5) { al = era == 1 ? vec3(0.7, 0.66, 0.55) : vec3(0.86, 0.60, 0.20); sp = 1.7; gl = 46.0; if (era == 2) al = mix(al, vec3(0.05, 0.28, 0.33), step(0.5, fract(length(p.xz) * 9.0))); if (era == 10) al = vec3(0.55, 0.57, 0.64); }
		else if (m < 6.5) { al = vec3(0.86, 0.84, 0.79); sp = 0.1; }
		else if (m < 7.5) { em = vec3(0.4, 0.75, 1.3); }
		else if (m < 8.5) { al = c1 * 1.3 + 0.05; sp = 2.4; gl = 70.0; }
		else if (m < 9.2) { al = hat == 2 ? vec3(0.55, 0.42, 0.12) : vec3(0.75, 0.70, 0.60); sp = hat == 2 ? 1.2 : 0.2; }
		else { al = c1; }
		if (isnan(al.x + al.y + al.z)) al = m < 1.5 ? skin_col() : (m < 4.0 ? hair_col() : c1); // algunos controladores redondean mal el ruido
		float nl = dot(n, L); float ao = clamp(1.0 - 1.7 * aoc, 0.0, 1.0); if (sss > 0.0) { ao = mix(ao, 1.0, 0.38); sh = mix(sh, 1.0, 0.18); }
		float wr = sss * 0.42; float dif = clamp((nl + wr) / (1.0 + wr), 0.0, 1.0) * mix(1.0, sh, 0.86); vec3 dc = vec3(1.0, 0.89, 0.76) * 1.75 * dif;
		dc += vec3(0.95, 0.25, 0.12) * sss * 0.42 * smoothstep(0.0, 0.28, dif) * smoothstep(0.62, 0.22, dif);
		vec3 amb = mix(vec3(0.16, 0.115, 0.085), vec3(0.30, 0.36, 0.46), n.y * 0.5 + 0.5) * (0.45 + 0.75 * ao) * ao; amb += vec3(0.20, 0.17, 0.15) * clamp(dot(n, -rd), 0.0, 1.0) * ao;
		vec3 hv = normalize(L - rd); float spc = pow(clamp(dot(n, hv), 0.0001, 1.0), gl) * sp * mix(0.3, 1.0, sh); float fr = pow(clamp(1.0 - dot(n, -rd), 0.0001, 1.0), 3.4);
		vec3 rl = normalize(vec3(0.85, 0.25, -0.75)); float rim = pow(clamp(1.0 - dot(n, -rd), 0.0001, 1.0), 2.4) * clamp(dot(n, rl) * 0.8 + 0.35, 0.0, 1.0);
		if (isnan(dc.x + dc.y)) dc = vec3(1.0); if (isnan(amb.x + amb.z)) amb = vec3(0.2); vec3 aot = sss > 0.0 ? pow(vec3(max(ao, 0.001)), vec3(0.65, 1.1, 1.25)) : vec3(1.0); col = al * aot * (dc + amb * 1.12) + (isnan(spc) ? 0.0 : spc) * vec3(1.0, 0.94, 0.85) * 0.55 + (isnan(rim) ? 0.0 : rim) * ao * mix(vec3(0.55, 0.70, 0.95), c2, 0.35) * (0.42 + 0.3 * sp) + (isnan(fr) ? 0.0 : fr) * 0.03 + em;
	}
	if (isnan(col.x + col.y + col.z)) col = skin_col();
	col = col / (1.0 + col * 0.42); col *= 1.18; col *= 1.0 - 0.30 * smoothstep(0.42, 0.95, length((uv - 0.5) * vec2(1.0, 1.05)));
	COLOR = vec4(pow(clamp(col, 0.0001, 4.0), vec3(1.0 / 2.2)), 1.0);
}
