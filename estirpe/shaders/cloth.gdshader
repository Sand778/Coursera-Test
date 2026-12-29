shader_type spatial;
render_mode cull_disabled, diffuse_burley;
uniform sampler2D tx : source_color, filter_linear_mipmap_anisotropic, repeat_enable;
uniform vec3 c1 : source_color = vec3(.6, .1, .1);
void fragment() {
	vec3 t = texture(tx, UV).rgb; float l = dot(t, vec3(.33)); vec3 d = c1 * min(l * 1.35, 1.25); ALBEDO = mix(t, d, step(.5, UV2.x)); ROUGHNESS = .82; SPECULAR = .3; if (!FRONT_FACING) NORMAL = -NORMAL;
	float h = l; vec3 dx = dFdx(VERTEX); vec3 dy = dFdy(VERTEX); vec3 r1 = cross(dy, NORMAL); vec3 r2 = cross(NORMAL, dx); float det = dot(dx, r1); NORMAL = normalize(abs(det) * NORMAL - sign(det) * (dFdx(h) * r1 + dFdy(h) * r2) * .0022); RIM = .25; RIM_TINT = .6;
}
