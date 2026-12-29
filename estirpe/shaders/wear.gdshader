shader_type spatial;
// Ropa, joyas y tocados: capas del atlas de materiales en proyeccion triplanar sobre el propio cuerpo.
render_mode cull_disabled, diffuse_burley;
uniform sampler2DArray ta : source_color, filter_linear_mipmap_anisotropic, repeat_enable;
uniform sampler2DArray tn : filter_linear_mipmap_anisotropic, repeat_enable;
uniform sampler2DArray to : filter_linear_mipmap_anisotropic, repeat_enable;
uniform vec3 c1 : source_color = vec3(.6, .1, .1);
uniform vec3 c2 : source_color = vec3(.8, .7, .3);
varying vec3 op;
varying vec3 on;
varying flat float layer;
varying flat float slot;
void vertex() { op = VERTEX; on = NORMAL; layer = floor(UV2.x + .5); slot = floor(UV2.y + .5); }
void fragment() {
	float k = layer < 1.0 ? 3.0 : (layer == 18.0 ? 2.2 : (layer == 49.0 ? 9.0 : (layer == 50.0 ? 7.0 : (layer == 43.0 ? 1.1 : 4.0))));
	vec3 p = op * k; vec3 b = pow(abs(normalize(on)), vec3(4.0)); b /= b.x + b.y + b.z; vec2 ux = p.zy * vec2(1.0, -1.0); vec2 uy = p.xz; vec2 uz = p.xy * vec2(1.0, -1.0);
	vec3 a = texture(ta, vec3(ux, layer)).rgb * b.x + texture(ta, vec3(uy, layer)).rgb * b.y + texture(ta, vec3(uz, layer)).rgb * b.z; vec4 o = texture(to, vec3(ux, layer)) * b.x + texture(to, vec3(uy, layer)) * b.y + texture(to, vec3(uz, layer)) * b.z; vec2 n = texture(tn, vec3(ux, layer)).rg * b.x + texture(tn, vec3(uy, layer)).rg * b.y + texture(tn, vec3(uz, layer)).rg * b.z;
	float m = layer == 49.0 ? .605 : (layer == 50.0 ? .44 : (layer == 43.0 ? .62 : (layer == 47.0 ? .83 : (layer < 1.0 ? .57 : .3)))); vec3 ck = COLOR.rgb * COLOR.rgb * 4.0; float lu = dot(a, vec3(.3, .55, .15)) / m; float metal = o.b;
	if (slot > .5 && metal < .5) a = (slot < 1.5 ? c1 : c2) * mix(1.0, lu, .8); a *= mix(ck, sqrt(ck), 0.0);
	float ro = o.g; bool gem = layer < 1.0; if (gem) { ro = max(COLOR.r, max(COLOR.g, COLOR.b)) > .72 && min(COLOR.r, min(COLOR.g, COLOR.b)) < .5 ? .08 : .5; }
	if (metal > .5) ro = clamp(ro * .8, .16, .6); ALBEDO = a; ROUGHNESS = ro; METALLIC = metal; SPECULAR = .5;
	vec3 nn = NORMAL; if (!FRONT_FACING) nn = -nn; vec2 t = (n - .5) * 2.0; vec3 vx = normalize(cross(vec3(0.0, 1.0, 0.0), nn) + vec3(1e-4)); vec3 vy = cross(nn, vx); NORMAL = normalize(nn + (vx * t.x + vy * t.y) * (layer == 50.0 ? .35 : .7));
	if (layer == 47.0) { vec3 e = slot < .5 ? ck : (slot < 1.5 ? c1 : c2); EMISSION = (e + .15) * 2.6; } AO = o.r; if (layer == 50.0) { RIM = .55; RIM_TINT = .8; }
}
