shader_type spatial;
render_mode cull_back;
uniform sampler2D tx : source_color, filter_linear_mipmap_anisotropic, repeat_disable;
uniform float dead = 0.0;
void fragment() { vec4 t = texture(tx, UV); ALBEDO = mix(t.rgb * 1.02, vec3(.55, .56, .55), dead * .5); ALPHA = 1.0; ALPHA_SCISSOR_THRESHOLD = .5; ALPHA = step(.5, t.a); ROUGHNESS = .06; SPECULAR = .62; CLEARCOAT = .6; CLEARCOAT_ROUGHNESS = .03; }
