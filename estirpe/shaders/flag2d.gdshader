shader_type canvas_item;
#include "flag.gdshaderinc"
uniform float wave = 1.0;
uniform float dim = 1.0;
void fragment() {
	float w = sin(UV.x * 7.0 - TIME * 2.2) * wave * UV.x;
	vec2 u = vec2(UV.x, UV.y + w * 0.012);
	vec3 c = flag_color(clamp(u, 0.0, 1.0));
	c *= 1.0 + cos(UV.x * 7.0 - TIME * 2.2) * 0.10 * wave;
	c *= 0.94 + 0.06 * sin(UV.x * 520.0) * sin(UV.y * 360.0);
	float v = smoothstep(0.0, 0.06, min(min(UV.x * aspect, (1.0 - UV.x) * aspect), min(UV.y, 1.0 - UV.y)));
	COLOR = vec4(c * mix(0.72, 1.0, v) * dim, 1.0);
}
