shader_type spatial;
// Piel: textura escaneada por origen, edad y sexo, tenida con el tono del personaje; cuero cabelludo, barba de sombra, pecas y marcas.
render_mode cull_back, specular_schlick_ggx;
uniform sampler2D t0 : source_color, filter_linear_mipmap_anisotropic, repeat_disable;
uniform sampler2D t1 : source_color, filter_linear_mipmap_anisotropic, repeat_disable;
uniform sampler2D t2 : source_color, filter_linear_mipmap_anisotropic, repeat_disable;
uniform vec3 tw = vec3(1.0, 0.0, 0.0);
uniform sampler2D noise : filter_linear_mipmap, repeat_enable;
uniform vec3 skin : source_color = vec3(.8, .6, .45);
uniform vec3 hairc : source_color = vec3(.2, .12, .06);
uniform vec3 paint : source_color = vec3(.6, .12, .08);
uniform float shave = .5;      // sombra de pelo en el cuero cabelludo
uniform float bald = 0.0;
uniform float stub = 0.0;      // sombra de barba
uniform float freck = 0.0;
uniform float flush = .5;
uniform float lipc = 0.0;
uniform float old = 0.0;
uniform int mark = 0;
uniform float dead = 0.0;
varying vec3 op;
float seg(vec2 p, vec2 a, vec2 b) { vec2 d = b - a; float t = clamp(dot(p - a, d) / dot(d, d), 0.0, 1.0); return length(p - a - d * t); }
void vertex() { op = VERTEX; }
void fragment() {
	vec2 uv = clamp(UV, vec2(.002), vec2(.998)); vec3 k = texture(t0, uv).rgb * tw.x; if (tw.y > .001) k += texture(t1, uv).rgb * tw.y; if (tw.z > .001) k += texture(t2, uv).rgb * tw.z;
	k /= .42; float w = COLOR.b; float dk = 1.0 - smoothstep(.02, .30, dot(skin, vec3(.33)));
	k = mix(k, vec3(dot(k, vec3(.33))), dk * .35); k = mix(vec3(1.0), k, mix(1.0, .72, dk));
	float n1 = texture(noise, op.xy * 22.0 + op.z * 17.0).r; float n2 = texture(noise, op.xy * 210.0 + op.zx * 170.0).r;
	// zona calva: borra el rapado de la foto
	float top = COLOR.a * bald; k = mix(k, vec3(1.02, .98, .95), top * COLOR.r);
	vec3 a = skin * mix(vec3(.97 + .06 * n1), k, w);
	vec2 q = vec2(uv.x, abs(uv.y - .5)); float side = uv.y - .5;
	// rubor en mejillas, nariz y orejas; labios
	float ch = exp(-pow(length((q - vec2(.665, .115)) * vec2(9.0, 11.0)), 2.0)) + .7 * exp(-pow(length((q - vec2(.675, .0)) * vec2(16.0, 20.0)), 2.0)); a *= mix(vec3(1.0), vec3(1.16, .84, .82), clamp(ch, 0.0, 1.0) * flush * w);
	float lp = smoothstep(.055, .035, length((q - vec2(.765, 0.0)) * vec2(1.35, .82))) * w * smoothstep(1.02, 1.22, k.r / max(k.g, .01)); a = mix(a, a * vec3(1.12, .62, .62), lp * lipc);
	float fr = smoothstep(.60, .72, texture(noise, uv * 9.0).r) * smoothstep(.13, .02, abs(uv.x - .645)) * smoothstep(.24, .06, q.y); a = mix(a, a * vec3(.62, .42, .30), fr * freck * w);
	float sc = COLOR.r * (1.0 - top) * shave; a = mix(a, hairc * .55, clamp(sc * (.55 + .9 * n2), 0.0, 1.0));
	float bd = COLOR.g * stub; a = mix(a, hairc * .5, clamp(bd * (.25 + 1.1 * n2), 0.0, .92));
	float sp = .5; float ro = mix(.52, .44, smoothstep(.10, .0, q.y) * w);
	if (mark > 0 && w > .3) {
		vec2 p = vec2(uv.x, side);
		if (mark == 1) { float d = seg(p, vec2(.475, .075), vec2(.665, .045)) + (n1 - .5) * .004; float m = smoothstep(.010, .003, d); a = mix(a, skin * vec3(1.18, .86, .80), m * .85); a *= 1.0 - .35 * smoothstep(.016, .010, d) * (1.0 - m); ro = mix(ro, .32, m); }
		if (mark == 2) { float d = min(seg(p, vec2(.62, .165), vec2(.735, .07)), seg(p, vec2(.66, .185), vec2(.75, .115))) + (n1 - .5) * .004; float m = smoothstep(.009, .003, d); a = mix(a, skin * vec3(1.18, .86, .80), m * .85); a *= 1.0 - .35 * smoothstep(.015, .009, d) * (1.0 - m); ro = mix(ro, .32, m); }
		if (mark == 3) { float d = min(abs(uv.x - .625 - q.y * .10), abs(uv.x - .665 - q.y * .10)); float m = smoothstep(.013, .009, d + (n1 - .5) * .008) * smoothstep(.045, .055, q.y) * smoothstep(.20, .17, q.y); a = mix(a, paint, m * .88); }
		if (mark == 4) { float d = 1.0; for (int i = 0; i < 3; i++) { float f = float(i) * .032; d = min(d, abs(length((q - vec2(.50, .10)) * vec2(1.0, .8)) - .05 - f)); } float m = smoothstep(.006, .003, d) * smoothstep(.02, .04, q.y) * step(uv.x, .60); float dt = smoothstep(.007, .004, length(vec2(mod(uv.x, .03) - .015, q.y))) * step(.36, uv.x) * step(uv.x, .53); float cn = smoothstep(.005, .003, abs(q.y - .012)) * step(.80, uv.x) * step(uv.x, .92); a = mix(a, vec3(.03, .05, .07), max(max(m, dt), cn) * .8); }
		if (mark == 5) { float m = smoothstep(.040, .034, abs(uv.x - .565 + q.y * .06) + (n1 - .5) * .012) * smoothstep(.27, .24, q.y); a = mix(a, paint * .8, m * .86); }
	}
	a = mix(a, vec3(dot(a, vec3(.3, .5, .2))) * vec3(.92, 1.0, 1.05), dead * .75);
	ALBEDO = a; ROUGHNESS = ro + sc * .2; SPECULAR = sp;
	float h = dot(k, vec3(.33)) * w * (1.0 - .6 * dk) * (1.0 - sc) + n2 * .06; vec3 dx = dFdx(VERTEX); vec3 dy = dFdy(VERTEX); vec3 r1 = cross(dy, NORMAL); vec3 r2 = cross(NORMAL, dx); float det = dot(dx, r1); vec3 gr = sign(det) * (dFdx(h) * r1 + dFdy(h) * r2); NORMAL = normalize(abs(det) * NORMAL - gr * .0016 * mix(1.0, 1.8, old));
	RIM = .12; RIM_TINT = .7;
}
void light() {
	float nl = dot(NORMAL, LIGHT); vec3 wr = vec3(.42, .20, .13); vec3 d = clamp((vec3(nl) + wr) / (1.0 + wr), 0.0, 1.0); DIFFUSE_LIGHT += d * d * (1.6 - .6 * d) * ATTENUATION * LIGHT_COLOR / PI;
	vec3 hv = normalize(LIGHT + VIEW); float nh = max(dot(NORMAL, hv), 0.0); float vh = max(dot(VIEW, hv), 0.0); float al = ROUGHNESS * ROUGHNESS; float a2 = al * al; float dd = nh * nh * (a2 - 1.0) + 1.0; float g = a2 / (PI * dd * dd); float f = .035 + .965 * pow(1.0 - vh, 5.0); float nv = max(dot(NORMAL, VIEW), .05); SPECULAR_LIGHT += g * f * max(nl, 0.0) / (4.0 * max(nl, .05) * nv) * ATTENUATION * LIGHT_COLOR * SPECULAR_AMOUNT;
}
