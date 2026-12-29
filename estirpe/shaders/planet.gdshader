shader_type canvas_item;
uniform vec3 col : source_color = vec3(0.8); uniform int kind = 0; uniform float seed = 0.0; uniform float lit = 1.0; uniform float ring = 0.0;
float h2(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7)) + seed) * 43758.5453); }
float ns(vec2 p) { vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f); return mix(mix(h2(i), h2(i + vec2(1, 0)), f.x), mix(h2(i + vec2(0, 1)), h2(i + vec2(1, 1)), f.x), f.y); }
float fb(vec2 p) { float a = 0.5, s = 0.0; for (int i = 0; i < 5; i++) { s += a * ns(p); p *= 2.03; a *= 0.5; } return s; }
void fragment() {
	vec2 p = (UV - 0.5) * 4.0; float r = length(p); vec4 o = vec4(0.0);
	if (kind == 0) {
		if (r < 1.0) { vec3 n = vec3(p, sqrt(1.0 - r * r)); vec2 u = vec2(atan(n.x, n.z) + TIME * 0.05, asin(clamp(n.y, -1.0, 1.0))); float f = fb(u * vec2(2.2, 3.0) + seed); float b = fb(vec2(u.x * 0.6, u.y * 9.0 + seed)); vec3 c = col * (0.55 + 0.75 * mix(f, b, step(1.5, ring + 0.6))); c = mix(c, c * 0.55, smoothstep(0.55, 0.7, fb(u * 6.0 + 7.0))); float l = max(dot(n, normalize(vec3(-0.6, -0.45, 0.6))), 0.0); c *= 0.06 + 1.25 * l; c += col * pow(1.0 - n.z, 3.0) * 0.4 * (l + 0.2); o = vec4(c, smoothstep(1.0, 0.975, r)); }
		else { float g = exp(-(r - 1.0) * 9.0) * 0.35; o = vec4(col, g); }
		if (ring > 0.5) { vec2 q = vec2(p.x, p.y * 3.4 + p.x * 0.5); float d = length(q); float a = smoothstep(1.25, 1.32, d) * smoothstep(1.95, 1.88, d) * (0.45 + 0.4 * sin(d * 40.0)); if (r > 1.0 || p.y > -p.x * 0.147) o = mix(o, vec4(col * 0.9 + 0.1, 1.0), a * 0.8); }
	} else if (kind == 1) { float a = atan(p.y, p.x); float c = exp(-r * r * 9.0) * 2.2 + exp(-r * 2.6) * 0.75 + pow(max(0.0, 1.0 - abs(sin(a * 2.0)) * 3.0), 2.0) * exp(-r * 2.4) * 0.35 + fb(vec2(a * 3.0, r * 3.0 - TIME * 0.15)) * exp(-r * 3.0) * 0.4; o = vec4(mix(col, vec3(1.0), clamp(c - 0.8, 0.0, 1.0)), clamp(c, 0.0, 1.0)); }
	else { vec2 q = vec2(p.x + p.y * 0.35, p.y * 1.9 - p.x * 0.25); float d = length(q); float a = atan(q.y, q.x); float sp = 0.5 + 0.5 * sin(a * 2.0 - log(d + 0.08) * 5.2 + TIME * 0.06); float dust = fb(q * 5.0 + seed); float c = exp(-d * 5.0) * 1.7 + exp(-d * 1.9) * (0.10 + pow(sp, 2.5) * 0.95) * (0.45 + dust); c += step(0.985, h2(floor(q * 60.0))) * exp(-d * 1.2) * 0.8; o = vec4(mix(col, vec3(1.0, 0.95, 0.85), clamp(exp(-d * 4.0) * 1.2, 0.0, 1.0)), clamp(c, 0.0, 1.0) * smoothstep(2.0, 1.5, r)); }
	o.rgb *= mix(0.45, 1.0, lit); COLOR = o;
}
