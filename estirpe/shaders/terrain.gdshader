shader_type spatial;
render_mode diffuse_burley, specular_schlick_ggx;
// Terreno del mundo: relieve real, color politico, fronteras y tierra desconocida.
uniform sampler2D height_tex : filter_linear, repeat_disable;
uniform sampler2D albedo_tex : source_color, filter_linear_mipmap_anisotropic, repeat_disable;
uniform sampler2D normal_tex : filter_linear_mipmap_anisotropic, repeat_disable;
uniform sampler2D prov_id : filter_nearest, repeat_disable;
uniform sampler2D prov_sdf : filter_linear, repeat_disable;
uniform sampler2D lut : filter_nearest, repeat_disable;     // x=provincia; fila 0 color politico, 1 estado (conocida, seleccion, ocupada, luces), 2 color ocupante, 3 sitio de la ciudad (x e y en 16 bits)
uniform sampler2D noise_tex : filter_linear_mipmap, repeat_enable;
uniform vec2 map_size = vec2(409.6, 185.6);
uniform float hscale = 0.00055;
uniform float political = 0.55;
uniform float zoom = 0.5;            // 0 cerca, 1 lejos
uniform float night = 0.0;
uniform float era = 1.0;
uniform int hover = 0;
uniform int selected = 0;
uniform sampler2DArray ta : source_color, filter_linear_mipmap_anisotropic, repeat_enable;   // texturas de detalle de cerca
uniform sampler2DArray tn : filter_linear_mipmap_anisotropic, repeat_enable;
uniform sampler2D clouds : filter_linear_mipmap, repeat_enable;
uniform float drift = 0.0;
varying float elev;
varying vec2 muv;
void vertex() {
	muv = UV;
	elev = texture(height_tex, muv).r;
	float e = max(elev, -300.0);
	VERTEX.y = e > 0.0 ? 0.05 + e * hscale : e * hscale * 0.6 - 0.05;
}
// provincia con borde suave: votan los cuatro pixeles vecinos segun su cercania
vec2 vote(vec2 uv) {
	vec2 sz = vec2(textureSize(prov_id, 0)); vec2 p = uv * sz - 0.5; vec2 f = fract(p); ivec2 i = ivec2(floor(p)); vec2 a[4]; float w[4]; w[0] = (1.0 - f.x) * (1.0 - f.y); w[1] = f.x * (1.0 - f.y); w[2] = (1.0 - f.x) * f.y; w[3] = f.x * f.y;
	a[0] = texelFetch(prov_id, i, 0).rg; a[1] = texelFetch(prov_id, i + ivec2(1, 0), 0).rg; a[2] = texelFetch(prov_id, i + ivec2(0, 1), 0).rg; a[3] = texelFetch(prov_id, i + ivec2(1, 1), 0).rg;
	float best = -1.0; vec2 r = a[0]; for (int k = 0; k < 4; k++) { float s = 0.0; for (int j = 0; j < 4; j++) if (abs(a[j].x - a[k].x) < 0.002) s += w[j]; if (s > best) { best = s; r = a[k]; } } return r;
}
vec4 st(int id, int row) { return texelFetch(lut, ivec2(id, row), 0); }
void fragment() {
	vec2 warp = (vec2(texture(noise_tex, muv * vec2(120.0, 54.0)).r, texture(noise_tex, muv * vec2(120.0, 54.0) + 0.5).r) - 0.5) * vec2(2.4 / 4096.0, 2.4 / 1856.0);
	vec2 a = vote(muv + warp);
	int id = int(a.r * 255.0 + 0.5);
	int nb = int(a.g * 255.0 + 0.5);
	vec4 s = texture(prov_sdf, muv + warp);
	float bd = s.b * 25.5;                      // pixeles hasta la frontera
	float coast = (s.a * 255.0 - 128.0) / 4.0;  // >0 tierra
	float n1 = texture(noise_tex, muv * vec2(44.0, 20.0)).r;
	float n2 = texture(noise_tex, muv * vec2(190.0, 86.0)).r;
	vec3 base = texture(albedo_tex, muv).rgb;
	base *= mix(1.0, 0.72 + 0.56 * n2, 0.8 * (1.0 - zoom * 0.7));
	base *= 0.86 + 0.28 * n1;
	// detalle de cerca: hierba, bosque, arena, roca y nieve segun el color y el relieve reales
	vec2 dn = vec2(0.0); float near = 1.0 - smoothstep(0.10, 0.62, zoom); vec2 wp = muv * map_size; vec3 rn3 = texture(normal_tex, muv).rgb * 2.0 - 1.0;
	{
		float l0 = dot(base, vec3(0.3, 0.55, 0.15)); float sat = base.r - base.b;
		float ws = smoothstep(0.10, 0.24, sat) * smoothstep(0.12, 0.30, l0); float wn_ = smoothstep(0.50, 0.70, l0) * (1.0 - smoothstep(0.05, 0.15, sat)); float wr = clamp(smoothstep(0.22, 0.60, length(rn3.xy)) + smoothstep(2300.0, 3600.0, elev), 0.0, 1.0) * (1.0 - wn_); float wf = smoothstep(0.055, 0.025, l0);
		vec2 u = wp * 0.85; vec3 g = texture(ta, vec3(u, 54.0)).rgb / vec3(0.1216, 0.1988, 0.034); g = mix(vec3(dot(g, vec3(0.33))), g, 0.25); vec2 nn_ = texture(tn, vec3(u, 54.0)).rg;
		vec3 f = texture(ta, vec3(u, 57.0)).rgb / vec3(0.1214, 0.076, 0.0291); g = mix(g, vec3(dot(f, vec3(0.33))), wf * 0.6);
		if (ws > 0.02) { vec3 a = texture(ta, vec3(u * 0.8, 58.0)).rgb / vec3(0.6483, 0.4705, 0.232); g = mix(g, a, ws); nn_ = mix(nn_, texture(tn, vec3(u * 0.8, 58.0)).rg, ws); }
		if (wr > 0.02) { vec3 a = texture(ta, vec3(wp * 0.42, 59.0)).rgb / vec3(0.2511, 0.2274, 0.1896); g = mix(g, a, wr); nn_ = mix(nn_, texture(tn, vec3(wp * 0.42, 59.0)).rg, wr); base = mix(base, vec3(0.30, 0.27, 0.23) * (0.5 + l0 * 1.6), wr * 0.55 * near); }
		base *= mix(vec3(1.0), clamp(g, 0.25, 2.2), near * 0.80); dn = (nn_ - 0.5) * 2.0 * near;
	}
	// orilla clara
	base = mix(vec3(0.80, 0.72, 0.53), base, smoothstep(0.0, 0.9, coast + (n2 - 0.5) * 0.5));
	vec4 st1 = st(id, 1);
	vec4 pc = st(id, 0);
	vec4 pn = st(nb, 0);
	bool same = pc.a == pn.a && distance(pc.rgb, pn.rgb) < 0.003;
	float owned = pc.a > 0.0 ? 1.0 : 0.0;
	// tinte politico: borde intenso, interior suave
	float edge = same ? 0.0 : exp(-bd * mix(0.36, 0.20, zoom));
	float pol = owned * political * clamp(mix(0.16, 0.70, smoothstep(0.0, 0.8, zoom)) + edge * mix(0.55, 0.75, zoom), 0.0, 0.96);
	float lum = dot(base, vec3(0.3, 0.55, 0.15));
	vec3 pcol = pc.rgb;
	if (st1.b > 0.01) { // ocupada: rayas del ocupante
		float stripe = step(0.5, fract((muv.x * 4096.0 + muv.y * 1856.0) * 0.12));
		pcol = mix(pcol, st(id, 2).rgb, stripe * 0.9); pol = max(pol, 0.62 * political + 0.2);
	}
	vec3 col = mix(base, pcol * (0.45 + lum * 1.5), pol);
	// lineas
	float w = mix(0.75, 1.5, zoom);
	float line_p = 1.0 - smoothstep(w * 0.35, w * 0.9, bd);
	float line_r = 1.0 - smoothstep(w * 0.9, w * 1.9, bd);
	float land_edge = smoothstep(0.2, 1.2, coast);
	if (same) col = mix(col, col * 0.42, line_p * 0.6 * land_edge * step(0.02, political));
	else col = mix(col, mix(vec3(0.05, 0.03, 0.02), pcol * 0.25, 0.4), line_r * 0.92 * land_edge * step(0.02, political));
	// seleccion
	if (id == selected && selected > 0) { float g = exp(-bd * 0.35) * (0.65 + 0.35 * sin(TIME * 3.0)); col = mix(col, vec3(1.0, 0.86, 0.45), clamp(g, 0.0, 0.85)); EMISSION += vec3(0.9, 0.65, 0.2) * g * 0.35; }
	else if (id == hover && hover > 0) { col = mix(col, vec3(1.0, 0.95, 0.8), 0.13 + exp(-bd * 0.5) * 0.3); }
	// nieve en cumbres
	float snow = smoothstep(3400.0, 4700.0, elev + (n2 - 0.5) * 900.0);
	col = mix(col, vec3(0.93, 0.95, 0.98), snow * 0.75);
	// tierra desconocida: pergamino
	float known = st1.r; float kn = st(nb, 1).r;
	float fog = 1.0 - mix(known, mix(known, kn, 0.5), exp(-bd * 0.35));
	vec3 parch = vec3(0.33, 0.27, 0.19) * (0.74 + 0.4 * n1) * (0.90 + 0.16 * n2);
	col = mix(col, parch, fog * 0.93);
	// luces de las eras modernas: resplandor en cada ciudad y pueblos que se apagan con la distancia
	float lights = st1.a * night * known;
	if (lights > 0.003) {
		vec4 cp = floor(st(id, 3) * 255.0 + 0.5); float cd = length((muv - vec2(cp.r * 256.0 + cp.g, cp.b * 256.0 + cp.a) / 65535.0) * map_size);
		float town = smoothstep(0.64, 0.80, texture(noise_tex, muv * vec2(560.0, 254.0)).r);
		EMISSION += vec3(1.0, 0.68, 0.32) * lights * (exp(-cd * cd * 0.30) * 0.60 + town * exp(-cd * 0.40) * 1.3) * land_edge;
	}
	{ vec2 cu = muv * map_size * 0.011 + vec2(drift, drift * 0.3); float c = texture(clouds, cu).r * 0.62 + texture(clouds, cu * 2.7 + 3.1).g * 0.38; col *= 1.0 - 0.30 * smoothstep(0.52, 0.70, c) * smoothstep(0.05, 0.4, zoom) * (1.0 - fog); }
	ALBEDO = pow(col, vec3(1.04));
	vec3 nm = texture(normal_tex, muv).rgb * 2.0 - 1.0;
	nm.xy *= mix(1.5, 0.8, zoom) * (1.0 - fog * 0.6);
	nm.xy += (vec2(n2, texture(noise_tex, muv * vec2(190.0, 86.0) + 0.37).r) - 0.5) * 0.35 * (1.0 - zoom);
	nm.xy += dn * 0.9 * (1.0 - fog);
	vec3 wn = normalize(vec3(nm.x, nm.z, nm.y));
	NORMAL = normalize((VIEW_MATRIX * vec4(wn, 0.0)).xyz);
	ROUGHNESS = 0.95; SPECULAR = 0.04;
	if (coast < -0.6 && elev < 0.0) { ALBEDO = vec3(0.30, 0.42, 0.42); }
}
