shader_type spatial;
// Hojas, hierba y flores: tarjetas con recorte, viento, estaciones y luz que atraviesa la hoja.
render_mode cull_disabled, diffuse_burley, specular_schlick_ggx, alpha_to_coverage;
uniform sampler2DArray ta : source_color, filter_linear_mipmap_anisotropic, repeat_disable;
uniform sampler2DArray tn : filter_linear_mipmap, repeat_disable;
global uniform float g_wind;
global uniform float g_snow;
global uniform float g_wet;
global uniform float g_autumn;
varying flat float layer;
varying vec3 tint;
varying float up;
void vertex() {
	layer = floor(UV2.x - 99.5); vec3 wp = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz; vec3 o = MODEL_MATRIX[3].xyz;
	float t = TIME * 1.9; float w = UV2.y * g_wind; float ph = o.x * 1.3 + o.z * 1.7;
	float gust = .55 + .45 * sin(TIME * .55 + o.x * .16 + o.z * .11);
	vec3 d = vec3(sin(t + ph + wp.y * 1.6) * .55 + gust * .5, sin(t * 1.7 + wp.x * 9.0) * .16, cos(t * .8 + ph * 1.2 + wp.y) * .4) * w * gust * .16;
	d += vec3(sin(t * 5.0 + wp.x * 23.0 + wp.z * 17.0), cos(t * 4.3 + wp.z * 21.0), 0.0) * w * .012;
	VERTEX += (vec4(d, 0.0) * MODEL_MATRIX).xyz / max(dot(MODEL_MATRIX[0].xyz, MODEL_MATRIX[0].xyz), .001);
	float h = fract(sin(dot(floor(o.xz * 7.0), vec2(12.9898, 78.233))) * 43758.5453); up = normalize(mat3(MODEL_MATRIX) * NORMAL).y;
	tint = COLOR.rgb * COLOR.rgb * 4.0 * mix(.82, 1.18, h);
	if ((layer > 3.5 && layer < 6.5) || layer > 14.5) { NORMAL = normalize(mix(NORMAL, inverse(mat3(MODEL_MATRIX)) * vec3(0.0, 1.0, 0.0) * length(MODEL_MATRIX[0].xyz), .85)); tint *= vec3(2.0, 1.75, 1.35); up = 1.0; if (layer > 4.5 && layer < 5.5) tint = mix(tint, vec3(dot(tint, vec3(.33))) * vec3(1.12, 1.02, .82), .45) * 1.35; }   // la hierba recibe la misma luz que el suelo
	// otono: solo las copas de hoja caduca (capas 0, 1 y 10)
	float dec = (layer < 1.5 || abs(layer - 10.0) < .5) ? 1.0 : 0.0;
	vec3 au = mix(vec3(2.6, .95, .35), vec3(2.3, 1.5, .4), fract(h * 7.3)); tint *= mix(vec3(1.0), au, g_autumn * dec * smoothstep(.0, .5, h + g_autumn - .35));
}
void fragment() {
	vec4 a = texture(ta, vec3(UV, layer)); vec2 tx = UV * 512.0; vec2 tdx = dFdx(tx); vec2 tdy = dFdy(tx);
	a.a *= 1.0 + (layer > 3.5 && layer < 6.5 ? .06 : .13) * max(0.0, .5 * log2(max(dot(tdx, tdx), dot(tdy, tdy))));   // de lejos el recorte no adelgaza las hojas
	if (!IN_SHADOW_PASS && (layer < 3.5 || layer > 6.5)) a.a *= smoothstep(.9, 2.2, -VERTEX.z);   // las copas pegadas a la camara se abren
	vec2 n = texture(tn, vec3(UV, layer)).rg;
	vec3 c = a.rgb * tint; float s = smoothstep(.25, .7, up * .8 + a.g * .4) * g_snow; c = mix(c, vec3(.86, .9, .95), s * .85);
	ALBEDO = c * mix(1.0, .8, g_wet); ALPHA = a.a; ALPHA_SCISSOR_THRESHOLD = .42; ALPHA_ANTIALIASING_EDGE = .3; ALPHA_TEXTURE_COORDINATE = UV * vec2(512.0);
	ROUGHNESS = mix(.72, .42, g_wet); SPECULAR = .3; if (!FRONT_FACING) NORMAL = -NORMAL;   // el motor ya la invirtio en la cara trasera: se deshace
	NORMAL_MAP = vec3(n, 1.0); NORMAL_MAP_DEPTH = .7;
	AO = ((layer > 3.5 && layer < 6.5) || layer > 14.5) ? mix(COLOR.a, 1.0, .75) : COLOR.a; AO_LIGHT_AFFECT = .6; BACKLIGHT = c * .45 * COLOR.a;
}
