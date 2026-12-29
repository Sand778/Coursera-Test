shader_type spatial;
// Mar: oleaje, fondo visible en la orilla, espuma por profundidad y reflejo del cielo.
render_mode specular_schlick_ggx, shadows_disabled;
uniform sampler2D wn : hint_normal, filter_linear_mipmap_anisotropic, repeat_enable;
uniform sampler2D noise : filter_linear_mipmap, repeat_enable;
uniform sampler2D dep : hint_depth_texture, filter_nearest, repeat_disable;
uniform sampler2D scr : hint_screen_texture, filter_linear_mipmap, repeat_disable;
uniform vec3 deep : source_color = vec3(.02, .12, .20);
uniform vec3 shal : source_color = vec3(.10, .42, .44);
uniform float amp = .045;
uniform float clar = 1.1;
global uniform float g_wind;
global uniform float g_night;
varying vec3 w;
void vertex() { w = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz; float t = TIME; float h = sin(w.x * .55 + t * 1.1) * .5 + sin(w.z * .8 - t * 1.4 + w.x * .3) * .35 + sin(w.x * 1.7 + w.z * 1.3 + t * 2.0) * .15; VERTEX.y += h * amp * (.6 + .6 * g_wind); }
void fragment() {
	float t = TIME * .022; vec3 a = texture(wn, w.xz * .11 + vec2(t, t * .6)).rgb * 2.0 - 1.0; vec3 b = texture(wn, w.xz * .29 + vec2(-t * 1.3, t)).rgb * 2.0 - 1.0; vec3 c = texture(wn, w.xz * .041 + vec2(t * .3, -t * .4)).rgb * 2.0 - 1.0; vec2 g = a.xy * .55 + b.xy * .4 + c.xy * .5; float ws = .22 + .2 * g_wind;
	vec3 N = normalize(vec3(g.x * ws, 1.0, -g.y * ws)); NORMAL = normalize((VIEW_MATRIX * vec4(N, 0.0)).xyz);
	vec2 off = g * .012; float z = texture(dep, SCREEN_UV + off).r; vec4 v = INV_PROJECTION_MATRIX * vec4((SCREEN_UV + off) * 2.0 - 1.0, z, 1.0); float d = max(0.0, VERTEX.z - v.z / v.w); vec2 uv = SCREEN_UV + off;
	float z0 = texture(dep, SCREEN_UV).r; vec4 v0 = INV_PROJECTION_MATRIX * vec4(SCREEN_UV * 2.0 - 1.0, z0, 1.0); float d0 = max(0.0, VERTEX.z - v0.z / v0.w); if (v.z / v.w > VERTEX.z) { uv = SCREEN_UV; d = d0; }
	float k = 1.0 - exp(-d * clar); vec3 body = mix(shal, deep, 1.0 - exp(-d * clar * .45)); vec3 under = textureLod(scr, uv, 0.0).rgb;
	float fn = texture(noise, w.xz * .25 + vec2(t * 2.0, -t)).r; float wave = sin(d0 * 9.0 - TIME * 1.3 + fn * 5.0) * .5 + .5; float foam = smoothstep(.55, .05, d0 + (fn - .5) * .4) * (.55 + .45 * wave) + smoothstep(.66, .82, fn) * smoothstep(.75, 1.4, g_wind) * .5; foam = clamp(foam, 0.0, 1.0) * smoothstep(.3, .6, texture(noise, w.xz * 1.1 - t).g + foam * .5);
	float lum = mix(1.0, .10, g_night); ALBEDO = mix(body * k * .55, vec3(.9, .95, .96), foam * .85); EMISSION = under * (1.0 - k) * (1.0 - foam * .85) + body * k * .10 * lum; ROUGHNESS = mix(.07, .6, foam); SPECULAR = .5; METALLIC = 0.0;
}
