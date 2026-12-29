shader_type spatial;
render_mode cull_disabled;
#include "flag.gdshaderinc"
void vertex() { VERTEX.z += sin(UV.x * 6.0 - TIME * 4.0) * 0.10 * UV.x; VERTEX.y += sin(UV.x * 4.0 - TIME * 3.0) * 0.04 * UV.x; }
void fragment() { ALBEDO = flag_color(UV); ROUGHNESS = 0.9; }
