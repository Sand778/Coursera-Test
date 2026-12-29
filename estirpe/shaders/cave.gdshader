shader_type canvas_item;
uniform vec2 torch = vec2(0.5); uniform vec2 px = vec2(1200.0, 600.0);
float h2(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float ns(vec2 p) { vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f); return mix(mix(h2(i), h2(i + vec2(1, 0)), f.x), mix(h2(i + vec2(0, 1)), h2(i + vec2(1, 1)), f.x), f.y); }
float fb(vec2 p) { float a = 0.5, s = 0.0; for (int i = 0; i < 6; i++) { s += a * ns(p); p = p * 2.02 + 3.1; a *= 0.5; } return s; }
float hh(vec2 p) { return fb(p * 2.0 + fb(p * 1.3) * 0.7) + 0.10 * fb(p * 16.0); }
void fragment() {
	vec2 a = px / 600.0; vec2 p = UV * a; vec2 e = vec2(0.006, 0.0); float h = hh(p); vec3 n = normalize(vec3(hh(p - e.xy) - hh(p + e.xy), hh(p - e.yx) - hh(p + e.yx), 0.075)); vec2 t = torch * a; vec3 L = vec3(t - p, 0.28); float d = length(L); L /= d; float fl = 0.88 + 0.12 * sin(TIME * 9.0) * sin(TIME * 5.3 + 1.0) + 0.05 * sin(TIME * 23.0);
	vec3 alb = mix(vec3(0.34, 0.25, 0.17), vec3(0.60, 0.47, 0.32), h); alb = mix(alb, vec3(0.45, 0.24, 0.13), smoothstep(0.5, 0.75, fb(p * 4.0 + 9.0)) * 0.5); vec3 c = alb * (vec3(1.0, 0.66, 0.34) * max(dot(n, L), 0.0) * fl * 0.55 / (0.12 + d * d * 1.3) + vec3(0.05, 0.045, 0.06)); c *= smoothstep(0.0, 0.18, min(min(UV.x, 1.0 - UV.x) * a.x, min(UV.y, 1.0 - UV.y))) * 0.75 + 0.25; COLOR = vec4(c, 1.0);
}
