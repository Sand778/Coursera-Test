shader_type spatial;
// Nubes del mapa: solo se ven desde lejos y se abren al acercarse.
render_mode unshaded, cull_disabled, depth_draw_never, shadows_disabled;
uniform sampler2D clouds : filter_linear_mipmap, repeat_enable;
uniform float drift = 0.0;
uniform float zoom = 0.5;
uniform vec2 focus = vec2(0.5);
varying vec2 wp;
void vertex() { wp = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xz; }
void fragment() {
	vec2 cu = (wp + vec2(3.0, -4.0)) * 0.011 + vec2(drift, drift * 0.3); float c = texture(clouds, cu).r * 0.62 + texture(clouds, cu * 2.7 + 3.1).g * 0.38; float f = texture(clouds, cu * 9.0 - drift).r; float k = smoothstep(0.53, 0.74, c + (f - 0.5) * 0.16);
	float b = texture(clouds, cu + vec2(-0.012, -0.012)).r * 0.62 + texture(clouds, (cu + vec2(-0.012, -0.012)) * 2.7 + 3.1).g * 0.38; ALBEDO = mix(vec3(0.62, 0.68, 0.76), vec3(1.0, 0.98, 0.95), clamp(0.6 + (c - b) * 4.0, 0.0, 1.0));
	ALPHA = k * smoothstep(0.45, 1.0, zoom) * 0.55;
}
