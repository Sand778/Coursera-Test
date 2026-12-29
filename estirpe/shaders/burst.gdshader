shader_type spatial;
// Polvareda o humo de un solo golpe: "age" va de 0 a 1. CUSTOM = cuatro numeros al azar por bocanada.
render_mode unshaded, cull_disabled, depth_draw_never, shadows_disabled;
uniform sampler2D noise : filter_linear_mipmap, repeat_enable;
uniform sampler2D dep : hint_depth_texture, filter_nearest, repeat_disable;
uniform float age = 1.0;
uniform vec3 col : source_color = vec3(.7, .6, .45);
uniform vec3 box = vec3(.8, .05, 1.7);
uniform float size = .55;
uniform float rise = .5;
global uniform float g_wind;
global uniform float g_night;
varying flat vec4 cu;
varying float life;
void vertex() {
	cu = INSTANCE_CUSTOM; life = clamp((age * 1.35 - cu.w * .35), 0.0, 1.0); float s = size * mix(.35, 1.6, sqrt(life)) * (.6 + .8 * cu.x) * step(.0001, life) * step(life, .9999);
	vec3 o = MODEL_MATRIX[3].xyz + (cu.xyz * 2.0 - 1.0) * box + vec3(g_wind * life * .35, rise * life * (.4 + cu.y), 0.0); float r = cu.z * 6.28 + life * (cu.x - .5) * 2.0; vec2 q = mat2(vec2(cos(r), sin(r)), vec2(-sin(r), cos(r))) * VERTEX.xy * s;
	POSITION = PROJECTION_MATRIX * VIEW_MATRIX * vec4(o + INV_VIEW_MATRIX[0].xyz * q.x + INV_VIEW_MATRIX[1].xyz * q.y, 1.0); VERTEX = (VIEW_MATRIX * vec4(o, 1.0)).xyz;
}
void fragment() {
	float r = length(UV - .5) * 2.0; float n = texture(noise, UV * .3 + cu.xy * 5.0).r; float a = smoothstep(1.0, .1, r + (n - .5) * 1.2);
	vec4 v = INV_PROJECTION_MATRIX * vec4(SCREEN_UV * 2.0 - 1.0, texture(dep, SCREEN_UV).r, 1.0); a *= clamp((VERTEX.z - v.z / v.w) * 5.0 + .25, 0.0, 1.0);
	ALBEDO = col * mix(1.0, .2, g_night) * mix(.82, 1.12, n); ALPHA = a * smoothstep(0.0, .10, life) * (1.0 - life) * .34;
}
