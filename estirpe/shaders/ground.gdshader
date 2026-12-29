shader_type spatial;
// Suelo de las ciudades: color del terreno por vertice con hierba, claros de tierra y motas.
uniform float bare = 0.35;      // cuanta tierra asoma (llanura poca, desierto y estepa mas)
uniform vec3 tint = vec3(1.0);
varying vec3 w;
float h2(vec2 p) { p = fract(p * vec2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
float vn(vec2 p) { vec2 i = floor(p), f = fract(p); f = f * f * (3.0 - 2.0 * f); return mix(mix(h2(i), h2(i + vec2(1, 0)), f.x), mix(h2(i + vec2(0, 1)), h2(i + vec2(1, 1)), f.x), f.y); }
float fbm(vec2 p) { return vn(p) * 0.5 + vn(p * 2.03 + 7.1) * 0.27 + vn(p * 4.1 + 3.7) * 0.15 + vn(p * 8.3) * 0.08; }
void vertex() { w = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz; }
void fragment() {
	vec3 c = COLOR.rgb * tint; float big = fbm(w.xz * 0.16), mid = fbm(w.xz * 0.75 + 20.0), fine = vn(w.xz * 9.0) * 0.6 + vn(w.xz * vec2(23.0, 17.0)) * 0.4;
	c *= mix(0.62, 1.16, smoothstep(0.22, 0.78, big)) * mix(0.84, 1.12, mid) * mix(0.86, 1.10, fine);
	c = mix(c, c * vec3(1.20, 1.08, 0.66), smoothstep(0.52, 0.74, fbm(w.xz * 0.23 + 51.0)) * 0.55);                     // hierba seca
	vec3 dirt = vec3(0.235, 0.150, 0.082) * mix(0.8, 1.25, fine);
	c = mix(c, dirt, smoothstep(0.66 - bare * 0.22, 0.80 - bare * 0.22, fbm(w.xz * 0.42 + 90.0)) * 0.62 * step(w.y, 2.5));  // claros
	ALBEDO = c; ROUGHNESS = 0.95; SPECULAR = 0.12;
}
