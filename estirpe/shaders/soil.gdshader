shader_type spatial;
// Suelo: mezcla de texturas segun pendiente, altura y una mascara pintada (R calle, G patio, B tierra pisada, A cultivo).
render_mode diffuse_burley, specular_schlick_ggx;
uniform sampler2DArray ta : source_color, filter_linear_mipmap_anisotropic, repeat_enable;
uniform sampler2DArray tn : filter_linear_mipmap_anisotropic, repeat_enable;
uniform sampler2D noise : filter_linear_mipmap, repeat_enable;
uniform sampler2D mask : filter_linear, repeat_disable, hint_default_black;
uniform float mask_size = 30.0;
uniform float l_base = 54.0;
uniform float l_alt = 55.0;
uniform float l_dirt = 56.0;
uniform float l_rock = 59.0;
uniform float l_shore = 58.0;
uniform float l_road = 9.0;
uniform float l_yard = 11.0;
uniform float s_road = 1.0;
uniform vec3 t_base = vec3(1.0);
uniform vec3 t_alt = vec3(1.0);
uniform vec3 t_road = vec3(1.0);
uniform vec3 t_yard = vec3(1.0);
uniform float bare = .3;
uniform float shore_y = -.1;
uniform float road_glow = 0.0;
uniform float peak = 8.0;
global uniform float g_snow;
global uniform float g_wet;
global uniform float g_night;
global uniform float g_autumn;
varying vec3 w;
varying vec3 gn;
void vertex() { w = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz; gn = normalize(mat3(MODEL_MATRIX) * NORMAL); }
void lay(float l, vec2 uv, vec2 dx, vec2 dy, out vec3 a, out vec2 n) { a = textureGrad(ta, vec3(uv, l), dx, dy).rgb; n = textureGrad(tn, vec3(uv, l), dx, dy).rg; }
void add(float l, vec2 uv, vec2 dx, vec2 dy, vec3 t, float k, inout vec3 c, inout vec2 n) { if (k > .01) { vec3 a; vec2 m; lay(l, uv, dx, dy, a, m); c = mix(c, a * t, k); n = mix(n, m, k); } }
void fragment() {
	vec2 p = w.xz; vec2 dx = dFdx(p), dy = dFdy(p); vec4 n1 = texture(noise, p * .013); vec4 n2 = texture(noise, p * .071 + .3); float f = n1.r * .6 + n2.g * .4;
	vec3 c; vec2 n; lay(l_base, p * .42, dx * .42, dy * .42, c, n); vec3 c2; vec2 m2; lay(l_base, p.yx * .131 + .37, dx.yx * .131, dy.yx * .131, c2, m2); c = mix(c, c2, .42) * t_base; n = mix(n, m2, .35);
	c *= mix(.72, 1.22, smoothstep(.25, .75, f)); c = mix(c, c * vec3(1.35, 1.0, .55), g_autumn * smoothstep(.35, .7, n2.r) * .55);
	add(l_alt, p * .38, dx * .38, dy * .38, t_alt, smoothstep(.52, .66, n1.g * .65 + n2.r * .35) * .8, c, n);
	add(l_dirt, p * .45, dx * .45, dy * .45, vec3(.95), smoothstep(.70 - bare * .30, .78 - bare * .30, n2.g * .55 + n1.b * .45) * .75, c, n);
	float slope = 1.0 - gn.y; add(l_rock, p * .22, dx * .22, dy * .22, vec3(1.0), smoothstep(.16, .34, slope + (n2.r - .5) * .16) + smoothstep(peak * .62, peak, w.y + (n2.g - .5) * 2.0), c, n);
	add(l_shore, p * .35, dx * .35, dy * .35, vec3(1.0), smoothstep(shore_y + .16, shore_y - .02, w.y + (n2.r - .5) * .10), c, n);
	vec2 mu = p / mask_size + .5; vec4 k = vec4(0.0); if (mu.x > 0.0 && mu.y > 0.0 && mu.x < 1.0 && mu.y < 1.0) k = texture(mask, mu + (n2.rg - .5) * .006);
	float e = texture(noise, p * .33).r - .5; float r = .92, met = 0.0; vec3 em = vec3(0.0); float ro = 0.0, ya = 0.0;
	add(l_dirt, p * .55, dx * .55, dy * .55, vec3(.92), smoothstep(.25, .75, k.b + e * .7), c, n);
	ya = smoothstep(.40, .56, k.g + e * .22); add(l_yard, p * s_road, dx * s_road, dy * s_road, t_yard, ya, c, n);
	ro = smoothstep(.42, .55, k.r + e * .20); add(l_road, p * s_road, dx * s_road, dy * s_road, t_road, ro, c, n); r = mix(r, .72, max(ro, ya));
	c *= 1.0 - .38 * k.a; // sombra de contacto alrededor de los edificios
	float s = smoothstep(.35, .62, g_snow * .85 + (n2.r - .5) * .5 + (n1.r - .5) * .3 - max(ro, ya) * .22 - slope * .9) ; s = max(s, smoothstep(peak * .95, peak * 1.12, w.y)); c = mix(c, vec3(.84, .88, .94), s * smoothstep(shore_y, shore_y + .1, w.y)); n = mix(n, vec2(.5), s * .7); r = mix(r, .62, s);
	float pud = g_wet * (1.0 - s) * smoothstep(.56, .70, n2.r * .5 + n1.b * .5) * max(max(ro, ya), .35); float wet = g_wet * (1.0 - s); c *= mix(1.0, .62, wet); r = mix(r, .45, wet * .7); r = mix(r, .06, pud); n = mix(n, vec2(.5), pud);
	if (road_glow > 0.0) { vec2 q = abs(fract(p) - .5); em = vec3(.26, .82, .91) * smoothstep(.03, .0, min(q.x, q.y)) * ro * road_glow * (.4 + 1.6 * g_night); }
	ALBEDO = c; ROUGHNESS = r; SPECULAR = mix(.25, .5, max(wet, ro)); EMISSION = em;
	NORMAL_MAP = vec3(n, 1.0); NORMAL_MAP_DEPTH = 1.0; TANGENT = normalize((VIEW_MATRIX * vec4(1, 0, 0, 0)).xyz); BINORMAL = normalize((VIEW_MATRIX * vec4(0, 0, -1, 0)).xyz);
}
