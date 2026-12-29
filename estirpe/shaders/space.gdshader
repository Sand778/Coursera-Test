shader_type canvas_item;
uniform float layer = 0.0; uniform vec2 px = vec2(1400.0, 700.0);
float h2(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float ns(vec2 p) { vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f); return mix(mix(h2(i), h2(i + vec2(1, 0)), f.x), mix(h2(i + vec2(0, 1)), h2(i + vec2(1, 1)), f.x), f.y); }
float fb(vec2 p) { float a = 0.5, s = 0.0; for (int i = 0; i < 6; i++) { s += a * ns(p); p = p * 2.02 + 3.1; a *= 0.5; } return s; }
void fragment() {
	vec2 p = UV * px / 700.0; vec3 c = vec3(0.012, 0.015, 0.035); float n = fb(p * 2.2 + layer * 7.0); float m = fb(p * 3.6 + n * 1.8 + layer * 3.0); vec3 a = mix(vec3(0.10, 0.16, 0.42), vec3(0.42, 0.12, 0.34), clamp(layer * 0.5, 0.0, 1.0)); c += a * pow(clamp(n * m * 2.3 - 0.25, 0.0, 1.0), 1.6) * (0.7 + layer * 0.35); c += vec3(0.5, 0.32, 0.14) * pow(clamp(m - 0.52, 0.0, 1.0), 2.0) * 1.4;
	for (int i = 0; i < 3; i++) { vec2 q = p * (40.0 + float(i) * 45.0) + float(i) * 13.0; vec2 g = floor(q); float r = h2(g); if (r > 0.965) { vec2 o = vec2(h2(g + 1.7), h2(g + 9.2)) * 0.6 + 0.2; float d = length(fract(q) - o); float tw = 0.65 + 0.35 * sin(TIME * (0.6 + r * 2.0) + r * 90.0); c += mix(vec3(0.75, 0.85, 1.0), vec3(1.0, 0.86, 0.7), h2(g + 4.4)) * smoothstep(0.16, 0.0, d) * tw * (1.0 - float(i) * 0.25); } }
	if (layer < 0.5) { float d = length((UV - vec2(-0.03, 0.5)) * px / 700.0); c += vec3(1.0, 0.78, 0.42) * (exp(-d * 5.5) * 1.5 + exp(-d * 1.6) * 0.22); }
	COLOR = vec4(c, 1.0);
}
