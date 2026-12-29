shader_type spatial;
// Humo, fuego y vaho: cada instancia es una bocanada. CUSTOM = fase, tipo (0 humo claro, 1 humo oscuro, 2 llama, 3 vapor), tamano, altura.
render_mode unshaded, cull_disabled, depth_draw_never, shadows_disabled;
uniform sampler2D noise : filter_linear_mipmap, repeat_enable;
global uniform float g_wind;
global uniform float g_night;
varying float life;
varying flat vec4 cu;
void vertex() {
	cu = INSTANCE_CUSTOM; float sp = cu.y > 1.5 && cu.y < 2.5 ? .9 : .16; life = fract(TIME * sp + cu.x); float s = cu.z * (cu.y > 1.5 && cu.y < 2.5 ? mix(1.0, .25, life) : mix(.35, 1.9, life));
	vec3 o = MODEL_MATRIX[3].xyz + vec3(g_wind * life * life * cu.w * .55 + sin(TIME + cu.x * 20.0) * .03 * life, life * cu.w, g_wind * life * life * cu.w * .22);
	float r = cu.x * 6.28 + life * .8; vec2 q = mat2(vec2(cos(r), sin(r)), vec2(-sin(r), cos(r))) * VERTEX.xy * s; vec3 p = o + INV_VIEW_MATRIX[0].xyz * q.x + INV_VIEW_MATRIX[1].xyz * q.y; POSITION = PROJECTION_MATRIX * VIEW_MATRIX * vec4(p, 1.0);
}
void fragment() {
	vec2 u = UV - .5; float r = length(u) * 2.0; float n = texture(noise, UV * .35 + cu.x * 7.0 + life * .08).r; float a = smoothstep(1.0, .15, r + (n - .5) * 1.1);
	if (cu.y > 1.5 && cu.y < 2.5) { ALBEDO = mix(vec3(3.2, 1.5, .35), vec3(2.2, .45, .08), life); ALPHA = a * (1.0 - life) * .85; }
	else { vec3 c = cu.y < .5 ? vec3(.62, .60, .58) : (cu.y < 1.5 ? vec3(.17, .16, .16) : vec3(.86, .88, .90)); ALBEDO = c * mix(1.0, .16, g_night) * mix(.8, 1.15, n); ALPHA = a * smoothstep(0.0, .12, life) * (1.0 - life) * (cu.y < .5 ? .30 : .42); }
}
