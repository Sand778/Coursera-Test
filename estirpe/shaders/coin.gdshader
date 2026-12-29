shader_type canvas_item;
// Moneda acunada, billete o ficha digital. kind: 0 moneda, 1 billete, 2 ficha
uniform int kind = 0; uniform vec3 metal : source_color = vec3(0.89, 0.7, 0.23); uniform vec3 ink : source_color = vec3(0.31, 0.48, 0.35); uniform int shape = 0; uniform float asp = 1.0;
uniform sampler2D em : filter_linear_mipmap; uniform bool has_em = false; uniform sampler2D face : filter_linear_mipmap; uniform bool has_face = false;
float sdp(vec2 p, int n) { float a = atan(p.x, p.y), k = 6.28318 / float(n); return cos(floor(0.5 + a / k) * k - a) * length(p); }
float form(vec2 p) { if (shape == 1) return sdp(p, 8) - 0.93; if (shape == 2) return max(max(abs(p.x), abs(p.y)) - 0.84, length(p) - 1.02); if (shape == 3) return max(length(p) - 0.95, 0.20 - max(abs(p.x), abs(p.y))); return length(p) - 0.95; }
float lum(vec2 q) { if (!has_face) return 0.0; vec4 c = texture(face, q); return dot(c.rgb, vec3(0.33)); }
float hgt(vec2 p) {
	float d = form(p); float h = smoothstep(0.0, -0.035, d) * 0.6; h -= smoothstep(-0.075, -0.10, d) * 0.28; h += smoothstep(0.012, 0.0, abs(d + 0.30)) * 0.12;
	float a = atan(p.y, p.x); h += smoothstep(0.4, 0.9, sin(a * 60.0)) * smoothstep(0.02, 0.0, abs(d + 0.115)) * 0.22;
	if (has_face) { vec2 q = p / 1.10 + vec2(0.5, 0.53); if (length(p) < 0.60) h += lum(q) * 0.75 * smoothstep(0.62, 0.52, length(p)); }
	if (has_em) { vec2 q = has_face ? (p - vec2(0.40, 0.36)) / 0.34 + 0.5 : p / 0.98 + 0.5; if (q.x > 0.0 && q.y > 0.0 && q.x < 1.0 && q.y < 1.0) h += texture(em, q).a * 0.40; }
	return h; }
void fragment() {
	vec2 p = (UV - 0.5) * 2.0;
	if (kind == 0) {
		float d = form(p); vec2 e = vec2(0.008, 0.0); float h = hgt(p); vec3 n = normalize(vec3((hgt(p - e.xy) - hgt(p + e.xy)) * 9.0, (hgt(p - e.yx) - hgt(p + e.yx)) * 9.0, 1.0));
		vec3 L = normalize(vec3(-0.5, -0.65, 0.75)); float df = max(dot(n, L), 0.0); float sp = pow(max(dot(reflect(-L, n), vec3(0, 0, 1)), 0.0), 18.0); float w = fract(sin(dot(floor(p * 140.0), vec2(12.9, 78.2))) * 43758.5);
		vec3 c = metal * (0.20 + 0.95 * df) + sp * mix(metal, vec3(1.0), 0.5) * 0.55; c *= 0.93 + 0.08 * w; c = mix(c, metal * 0.16, smoothstep(0.35, 0.0, h) * 0.5); float sh = smoothstep(0.10, -0.03, form(p - vec2(0.03, 0.05)));
		COLOR = vec4(mix(vec3(0.0), c, smoothstep(0.008, -0.008, d)), max(smoothstep(0.008, -0.008, d), sh * 0.45));
	} else if (kind == 1) {
		vec2 q = UV * vec2(asp, 1.0); vec3 paper = vec3(0.90, 0.88, 0.78) * (0.97 + 0.04 * fract(sin(dot(floor(q * 260.0), vec2(12.9, 78.2))) * 43758.5)); float b = min(min(UV.x * asp, (1.0 - UV.x) * asp), min(UV.y, 1.0 - UV.y));
		float g = 0.0; vec2 c = q - vec2(asp * 0.5, 0.5); float r = length(c), a = atan(c.y, c.x); for (int i = 0; i < 4; i++) g += smoothstep(0.05, 0.0, abs(sin(r * 46.0 + sin(a * float(8 + i * 4)) * (1.6 + float(i))))) * 0.22; for (int i = 0; i < 3; i++) g += smoothstep(0.10, 0.0, abs(sin(q.x * 40.0 + sin(q.y * 25.0 + float(i) * 2.1) * 2.5))) * 0.10;
		vec3 col = mix(paper, ink, clamp(g * 0.42, 0.0, 0.5)); float fr = smoothstep(0.045, 0.040, b) * smoothstep(0.018, 0.022, b); float gu = 0.5 + 0.5 * sin((q.x + q.y) * 180.0) * sin((q.x - q.y) * 180.0); col = mix(col, ink * 0.8, fr * (0.45 + 0.5 * gu)); col = mix(col, ink * 0.55, smoothstep(0.004, 0.0, abs(b - 0.055)));
		vec2 fc = (q - vec2(asp * 0.5, 0.50)) / vec2(0.30, 0.375); float ov = length(fc); if (ov < 1.0) { vec3 o = mix(paper, ink * 0.75, 0.25 + 0.2 * step(0.5, fract(q.y * 70.0))); if (has_face) { float l = lum(fc * 0.5 * vec2(0.94, 0.94) + vec2(0.5, 0.48)); float ht = 0.5 + 0.5 * sin((q.x * 0.7 + q.y) * 420.0); o = mix(ink * 0.35, paper, smoothstep(0.02, 0.30, pow(l, 1.2) * (0.72 + 0.5 * ht))); } else if (has_em) { o = mix(o, ink * 0.5, texture(em, fc * 0.5 + 0.5).a); } col = o; } col = mix(col, ink * 0.5, smoothstep(0.05, 0.0, abs(ov - 1.02)));
		if (has_em && has_face) { vec2 q2 = (q - vec2(asp * 0.815, 0.50)) / 0.34 + 0.5; if (q2.x > 0.0 && q2.x < 1.0 && q2.y > 0.0 && q2.y < 1.0) col = mix(col, ink * 0.7, texture(em, q2).a * 0.85); }
		COLOR = vec4(col, smoothstep(0.0, 0.006, b));
	} else {
		float d = length(p) - 0.93; float a = atan(p.y, p.x); vec3 c = mix(vec3(0.03, 0.05, 0.08), ink * 0.45, smoothstep(0.9, 0.1, length(p))); float seg = smoothstep(0.02, 0.0, abs(d + 0.05)) * step(0.15, fract(a * 3.82)) + smoothstep(0.012, 0.0, abs(d + 0.20)) + smoothstep(0.03, 0.0, abs(d + 0.13)) * step(0.7, fract(a * 9.55 + TIME * 0.12));
		float hx = smoothstep(0.03, 0.0, abs(fract(p.x * 7.0) - 0.5) - 0.46) * 0.0 + 0.08 * step(0.93, fract(p.y * 34.0 + TIME * 0.3)); c += (ink * 1.6 + 0.15) * (seg + hx); vec2 q = p / (has_face ? 1.15 : 1.0) + 0.5; if (has_face && length(p) < 0.68) { float l = lum(q); c += (ink * 1.8 + 0.12) * l * (0.8 + 0.4 * sin(p.y * 160.0)); }
		if (has_em) { vec2 q2 = has_face ? (p - vec2(0.42, 0.40)) / 0.36 + 0.5 : p + 0.5; if (q2.x > 0.0 && q2.x < 1.0 && q2.y > 0.0 && q2.y < 1.0) c += (ink * 1.5 + 0.3) * texture(em, q2).a; } COLOR = vec4(c, smoothstep(0.01, -0.01, d)); }
}
