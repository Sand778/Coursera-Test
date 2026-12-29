uniform int pat = 0;
uniform vec3 ca : source_color = vec3(0.5,0.1,0.1);
uniform vec3 cb : source_color = vec3(0.9,0.7,0.2);
uniform vec3 cc : source_color = vec3(0.9,0.9,0.85);
uniform vec3 ec : source_color = vec3(0.95,0.9,0.8);
uniform float es = 0.6;
uniform vec2 epos = vec2(0.5, 0.5);
uniform sampler2D em : filter_linear_mipmap;
uniform bool has_em = true;
uniform float aspect = 1.5;
float aa(float d) { float w = max(fwidth(d), 0.0008); return clamp(0.5 - d / w, 0.0, 1.0); }
vec3 flag_color(vec2 u) {
	vec2 p = vec2((u.x - 0.5) * aspect, u.y - 0.5); vec3 c = ca;
	if (pat == 1) c = mix(ca, cb, aa(abs(u.x - 0.5) - 0.17));
	else if (pat == 2) c = mix(ca, cb, aa(abs(u.y - 0.5) - 0.17));
	else if (pat == 3) { c = mix(ca, cb, aa(0.3333 - u.x)); c = mix(c, cc, aa(0.6667 - u.x)); }
	else if (pat == 4) { c = mix(ca, cb, aa(0.3333 - u.y)); c = mix(c, cc, aa(0.6667 - u.y)); }
	else if (pat == 5) { float k = (u.x - 0.5) * (u.y - 0.5); c = mix(ca, cb, step(0.0, k)); }
	else if (pat == 6) c = mix(ca, cb, aa(p.y - p.x / aspect));
	else if (pat == 7) { float d = min(abs(p.y - p.x / aspect), abs(p.y + p.x / aspect)) * 0.83; c = mix(ca, cb, aa(d - 0.09)); }
	else if (pat == 8) c = mix(ca, cb, aa(min(abs(p.x), abs(p.y)) - 0.09));
	else if (pat == 9) { float d = min(abs(p.x + 0.22), abs(p.y)); c = mix(ca, cb, aa(d - 0.12)); c = mix(c, cc, aa(d - 0.05)); }
	else if (pat == 10) { c = mix(ca, cb, aa(0.5 - u.y)); c = mix(c, cc, aa(u.x + abs(p.y) * 1.0 - 0.5 + 0.02)); }
	else if (pat == 11) { float d = abs(p.y + 0.12 - abs(p.x) * 0.62) - 0.1; c = mix(ca, cb, aa(d)); }
	else if (pat == 12) c = mix(ca, cb, smoothstep(-0.04, 0.04, sin(u.y * 3.14159 * 7.0 - 1.5708 + 3.14159)));
	else if (pat == 13) { float d = min(min(u.x * aspect, (1.0 - u.x) * aspect), min(u.y, 1.0 - u.y)); c = mix(ca, cb, aa(d - 0.1)); }
	else if (pat == 14) { float a = atan(p.y, p.x); c = mix(ca, cb, smoothstep(-0.05, 0.05, sin(a * 8.0))); }
	else if (pat == 15) c = mix(ca, cb, aa(abs(p.x) / aspect + abs(p.y) - 0.42));
	else if (pat == 16) c = mix(ca, cb, aa(u.x - 0.5));
	else if (pat == 17) { vec2 g = floor(vec2(u.x * 6.0, u.y * 4.0)); c = mix(ca, cb, mod(g.x + g.y, 2.0)); }
	if (has_em && es > 0.01) {
		vec2 q = (vec2((u.x - epos.x) * aspect, u.y - epos.y)) / es + 0.5;
		if (q.x > 0.0 && q.x < 1.0 && q.y > 0.0 && q.y < 1.0) {
			float sh = texture(em, q - vec2(0.02, 0.03)).a; c = mix(c, c * 0.35, sh * 0.5);
			c = mix(c, ec, texture(em, q).a);
		}
	}
	return c;
}
