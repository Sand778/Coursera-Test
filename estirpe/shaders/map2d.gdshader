shader_type canvas_item;
uniform sampler2D prov : filter_nearest;
void fragment() {
	vec4 p = texture(prov, UV); float a = p.a * 255.0; vec2 px = vec2(1.0 / 4096.0, 1.0 / 1856.0);
	if (a < 127.0) { float d = (128.0 - a) / 4.0; COLOR = vec4(mix(vec3(0.16, 0.38, 0.42), vec3(0.055, 0.13, 0.19), smoothstep(0.0, 22.0, d)), 1.0); }
	else { vec3 c = texture(TEXTURE, UV).rgb; float b = p.b * 25.5; COLOR = vec4(mix(c * 1.08, c * 0.62, smoothstep(2.2, 0.6, b) * 0.7), 1.0); }
}
