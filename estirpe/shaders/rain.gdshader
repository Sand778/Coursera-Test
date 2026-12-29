shader_type spatial;
// Lluvia o nieve alrededor de la camara. CUSTOM.xyz = posicion aleatoria 0..1, w = variacion.
render_mode unshaded, cull_disabled, depth_draw_never, shadows_disabled;
uniform float snow = 0.0;
uniform float amount = 1.0;
uniform vec3 center;
uniform vec3 box = vec3(22.0, 12.0, 22.0);
global uniform float g_wind;
global uniform float g_night;
varying float k;
void vertex() {
	vec3 r = INSTANCE_CUSTOM.xyz; float v = mix(15.0, 1.1, snow) * (.8 + .4 * INSTANCE_CUSTOM.w); vec3 p = r * box; p.y -= TIME * v; p.x += TIME * g_wind * mix(1.6, .5, snow) + snow * sin(TIME * 1.2 + r.z * 40.0) * .3; p.z += snow * cos(TIME + r.x * 40.0) * .3;
	p = mod(p - center, box) - box * vec3(.5, .15, .5) + center; k = step(INSTANCE_CUSTOM.w, amount);
	vec3 up = snow > .5 ? INV_VIEW_MATRIX[1].xyz : normalize(vec3(-g_wind * .1, 1.0, 0.0)); vec3 rt = normalize(cross(up, INV_VIEW_MATRIX[2].xyz)); float d = length(INV_VIEW_MATRIX[3].xyz - p); vec2 s = snow > .5 ? vec2(.028) : vec2(.0045 + d * .0005, .34); POSITION = PROJECTION_MATRIX * VIEW_MATRIX * vec4(p + rt * VERTEX.x * s.x * k + up * VERTEX.y * s.y * k, 1.0);
}
void fragment() { float r = length(UV - .5) * 2.0; ALBEDO = vec3(.80, .86, .92) * mix(1.0, .3, g_night); ALPHA = snow > .5 ? smoothstep(1.0, .4, r) * .85 : smoothstep(1.0, .0, abs(UV.x - .5) * 2.0) * smoothstep(0.0, .3, UV.y) * .26; }
