shader_type spatial;
render_mode specular_schlick_ggx, cull_back;
uniform sampler2D height_tex : filter_linear, repeat_disable;
uniform sampler2D prov_sdf : filter_linear, repeat_disable;
uniform sampler2D noise_tex : filter_linear_mipmap, repeat_enable;
uniform sampler2D seen_tex : filter_linear, repeat_disable;
uniform sampler2D wn : hint_normal, filter_linear_mipmap_anisotropic, repeat_enable;
uniform sampler2D clouds : filter_linear_mipmap, repeat_enable;
uniform float drift = 0.0;
uniform float zoom = 0.5;
uniform vec3 deep : source_color = vec3(0.028, 0.115, 0.19);
uniform vec3 shallow : source_color = vec3(0.13, 0.42, 0.46);
void fragment() {
	float h = texture(height_tex, UV).r;
	float coast = (texture(prov_sdf, UV).a * 255.0 - 128.0) / 4.0;
	float d = clamp(-h / 4200.0, 0.0, 1.0);
	float t = TIME * 0.006;
	vec2 u1 = UV * vec2(70.0, 32.0); vec2 u2 = UV * vec2(160.0, 73.0);
	float a = texture(noise_tex, u1 + vec2(t, t * 0.6)).r; float b = texture(noise_tex, u1 * 1.31 - vec2(t * 0.8, t)).r;
	float c = texture(noise_tex, u2 + vec2(-t * 2.0, t * 1.4)).r; float e = texture(noise_tex, u2 * 1.17 + vec2(t * 1.7, -t * 2.1)).r;
	vec3 col = mix(shallow, deep, smoothstep(0.0, 0.42, d));
	col *= 0.86 + 0.28 * a;
	// lineas de batimetria muy tenues, como en una carta nautica
	float iso = abs(fract(-h / 900.0) - 0.5) * 2.0;
	col *= 1.0 - 0.07 * smoothstep(0.90, 0.99, iso) * zoom;
	// espuma en ondas junto a la costa
	float w = fract(coast * 0.42 + TIME * 0.07 + (b - 0.5) * 0.7);
	float foam = smoothstep(-5.5, -0.2, coast) * smoothstep(0.80, 0.98, w) * step(coast, 0.4);
	foam += smoothstep(-0.9, 0.0, coast) * 0.6;
	col = mix(col, vec3(0.80, 0.91, 0.92), clamp(foam, 0.0, 1.0) * 0.55);
	float seen = texture(seen_tex, UV).r;
	vec3 parch = vec3(0.225, 0.20, 0.155) * (0.80 + 0.34 * a);
	col = mix(parch, col, smoothstep(0.25, 0.75, seen));
	ALBEDO = col;
	float sk = smoothstep(0.25, 0.75, seen); vec2 wp = UV * vec2(409.6, 185.6); float t2 = TIME * 0.02;
	vec2 g = (texture(wn, wp * 0.16 + vec2(t2, t2 * 0.6)).rg + texture(wn, wp * 0.41 - vec2(t2 * 1.4, t2 * 0.5)).rg * 0.8 - 0.9) * (1.0 - zoom * 0.55) + (texture(wn, wp * 0.035 + vec2(-t2 * 0.2, t2 * 0.25)).rg - 0.5) * (0.4 + zoom * 0.6);
	NORMAL = normalize((VIEW_MATRIX * vec4(normalize(vec3(g.x * 0.55 * sk, 1.0, -g.y * 0.55 * sk)), 0.0)).xyz);
	vec2 cu = wp * 0.011 + vec2(drift, drift * 0.3); float cl = texture(clouds, cu).r * 0.62 + texture(clouds, cu * 2.7 + 3.1).g * 0.38; ALBEDO *= 1.0 - 0.30 * smoothstep(0.52, 0.70, cl) * smoothstep(0.05, 0.4, zoom) * sk;
	ROUGHNESS = mix(0.85, mix(0.16, 0.30, zoom), sk); SPECULAR = 0.5; METALLIC = 0.0;
}
