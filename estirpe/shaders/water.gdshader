shader_type spatial;
render_mode cull_disabled;
varying vec3 w;
void vertex() { w = (MODEL_MATRIX * vec4(VERTEX, 1.0)).xyz; }
void fragment() {
	float t = TIME * 0.6; vec2 g = vec2(cos(w.x * 1.7 + t) * 0.5 + cos(w.x * 3.1 - w.z * 2.3 + t * 1.6) * 0.35, cos(w.z * 2.1 - t * 1.2) * 0.5 + cos(w.z * 3.7 + w.x * 1.9 + t * 1.9) * 0.35);
	NORMAL = normalize((VIEW_MATRIX * vec4(normalize(vec3(-g.x * 0.10, 1.0, -g.y * 0.10)), 0.0)).xyz);
	float sh = smoothstep(13.5, 8.2, w.z); float foam = smoothstep(0.55, 1.0, sin((w.z - 9.4) * 5.0 + sin(w.x * 1.3 + t) * 0.8 - t * 2.0)) * smoothstep(11.6, 9.0, w.z);
	ALBEDO = mix(mix(vec3(0.012, 0.075, 0.13), vec3(0.03, 0.30, 0.34), sh), vec3(0.85, 0.92, 0.92), foam * 0.75); ROUGHNESS = 0.12 + foam * 0.5; SPECULAR = 0.6; ALPHA = mix(0.96, 0.72, sh);
}
