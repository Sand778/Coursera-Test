shader_type spatial;
// Material unico de edificios y objetos: la capa de textura viaja en UV2.x, el tinte y la oclusion en COLOR.
render_mode diffuse_burley, specular_schlick_ggx;
uniform sampler2DArray ta : source_color, filter_linear_mipmap_anisotropic, repeat_enable;
uniform sampler2DArray tn : filter_linear_mipmap_anisotropic, repeat_enable;
uniform sampler2DArray to : filter_linear_mipmap_anisotropic, repeat_enable;
global uniform float g_night;
global uniform float g_snow;
global uniform float g_wet;
global uniform float g_wind;
varying flat float layer;
varying flat float flag;
varying vec3 wn;
varying vec3 wp;
void vertex() {
	layer = floor(UV2.x + .5); flag = UV2.y;
	wp = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz; wn = mat3(MODEL_MATRIX) * NORMAL;
	if (UV2.y > 0.0) {
		float t = TIME * 2.6 + wp.x * 1.7 + wp.z * 2.3; float w = UV2.y * g_wind;
		VERTEX += vec3(sin(t - UV2.y * 5.0) * .25, sin(t * 1.3 - UV2.y * 4.0) * .16, cos(t * .9 - UV2.y * 5.5)) * w * .13;
	}
}
void fragment() {
	vec3 u = vec3(UV, layer);
	vec3 a = texture(ta, u).rgb * COLOR.rgb * COLOR.rgb * 4.0;
	vec2 n = texture(tn, u).rg; vec4 o = texture(to, u);
	float up = normalize(wn).y;
	float r = o.g;
	float s = smoothstep(.45, .8, up + (o.r - .8) * .7) * g_snow;
	a = mix(a, vec3(.86, .90, .95), s); r = mix(r, .72, s);
	float wet = g_wet * (1.0 - s) * (1.0 - o.b); a *= mix(1.0, .62, wet * .8); r = mix(r, r * .35 + .04, wet * smoothstep(.1, .9, up) + wet * .35);
	ALBEDO = a; ROUGHNESS = r; METALLIC = o.b * (1.0 - s); SPECULAR = .5;
	NORMAL_MAP = vec3(mix(n, vec2(.5), s * .7), 1.0); NORMAL_MAP_DEPTH = 1.0;
	AO = o.r * COLOR.a; AO_LIGHT_AFFECT = .45;
	// flag < 0: cristal, solo se enciende de noche; el resto de luces van siempre
	float glass = step(flag, -.0001);
	float lit = glass * smoothstep(.25, .75, g_night) * step(-flag, .62) * (.55 + .45 * fract(flag * 37.7));
	vec3 warm = mix(vec3(1.0, .62, .26), vec3(1.0, .82, .55), fract(flag * 91.3));
	EMISSION = o.a * (warm * lit * 2.4 + (1.0 - glass) * a * mix(1.5, 3.2, g_night)) * (1.0 - s * .8);
}
