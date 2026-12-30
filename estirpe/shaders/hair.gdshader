shader_type spatial;
// Pelo, barba, cejas y pieles de abrigo: mechones con recorte y brillo a lo largo de la fibra.
render_mode cull_disabled, alpha_to_coverage;
uniform sampler2D tx : source_color, filter_linear_mipmap_anisotropic, repeat_disable;
uniform vec3 hairc : source_color = vec3(.2, .12, .06);
uniform float grey = 0.0;
uniform float own = 0.0;       // 1: pieles, el color viaja en el vertice
uniform float cut = .42;
uniform float bald = 0.0;
uniform float front = 0.0;     // las puntas de la barba caen por delante del cuello de la ropa
varying float sh;
varying vec3 tg;
void vertex() { vec3 o = vec3(UV2, 1.0 - abs(UV2.x) - abs(UV2.y)); if (o.z < 0.0) o.xy = (1.0 - abs(o.yx)) * vec2(o.x >= 0.0 ? 1.0 : -1.0, o.y >= 0.0 ? 1.0 : -1.0); tg = mat3(MODELVIEW_MATRIX) * normalize(o); sh = fract(sin(dot(floor(VERTEX * 90.0), vec3(12.99, 78.23, 37.7))) * 43758.5);
	vec4 p = MODELVIEW_MATRIX * vec4(VERTEX, 1.0); vec4 q = PROJECTION_MATRIX * p; vec4 k = PROJECTION_MATRIX * vec4(p.xyz * (1.0 - front * clamp((COLOR.a - .45) / .55, 0.0, 1.0) / max(length(p.xyz), .1)), 1.0); q.z = k.z / k.w * q.w; POSITION = q;
}
void fragment() {
	vec4 t = texture(tx, UV); float l = t.r / .55; vec3 c = mix(hairc, vec3(.62, .60, .57), clamp(grey * 1.25 - (1.0 - t.r) * .5 * (1.0 - grey), 0.0, 1.0));
	c = mix(c * COLOR.rgb * 2.0, COLOR.rgb * COLOR.rgb * 4.0 * vec3(.42, .36, .30), own); ALBEDO = c * mix(.35, 1.25, clamp(l * .62, 0.0, 1.0)) * mix(.7, 1.0, COLOR.a);
	ALPHA = t.a; ALPHA_SCISSOR_THRESHOLD = cut; ALPHA_ANTIALIASING_EDGE = .25; ALPHA_TEXTURE_COORDINATE = UV * vec2(1024.0); if (dot(NORMAL, VIEW) < -.05) NORMAL = -NORMAL; ROUGHNESS = .48; AO = mix(.6, 1.0, COLOR.a); AO_LIGHT_AFFECT = .4;
	SPECULAR = clamp(l * .5, .1, .9);
}
void light() {
	float nl = dot(NORMAL, LIGHT); float d = clamp((nl + .35) / 1.35, 0.0, 1.0); DIFFUSE_LIGHT += d * ATTENUATION * LIGHT_COLOR / PI;
	vec3 h = normalize(LIGHT + VIEW); vec3 t = normalize(tg + NORMAL * -.12); float th = dot(t, h); float s = sqrt(max(0.0, 1.0 - th * th)); float th2 = dot(normalize(tg + NORMAL * .10), h); float s2 = sqrt(max(0.0, 1.0 - th2 * th2)); float v = smoothstep(-.2, .5, nl);
	SPECULAR_LIGHT += (pow(s, 80.0) * .035 * vec3(1.0) + pow(s2, 18.0) * .35 * ALBEDO) * v * ATTENUATION * LIGHT_COLOR * SPECULAR_AMOUNT;
}
