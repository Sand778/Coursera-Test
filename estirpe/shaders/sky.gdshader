shader_type sky;
// Cielo: gradiente segun la hora, sol, luna, estrellas y dos capas de nubes iluminadas.
render_mode use_quarter_res_pass;
uniform sampler2D noise : filter_linear_mipmap, repeat_enable;
uniform vec3 top : source_color = vec3(.18, .36, .68);
uniform vec3 hor : source_color = vec3(.70, .80, .88);
uniform vec3 gnd : source_color = vec3(.36, .34, .30);
uniform vec3 suncol : source_color = vec3(1.0, .9, .7);
uniform vec3 sund = vec3(.4, .6, .3);
uniform float night = 0.0;
uniform float cover = .45;
uniform float drift = 0.0;
uniform float space = 0.0;
float h31(vec3 p) { p = fract(p * vec3(.1031, .1030, .0973)); p += dot(p, p.yxz + 33.33); return fract((p.x + p.y) * p.z); }
vec4 clouds(vec3 d) {
	if (d.y < .01) return vec4(0.0);
	vec2 u = d.xz / (d.y + .16) * .09 + vec2(drift, drift * .37); float a = texture(noise, u).r * .62 + texture(noise, u * 2.9 + 3.1).g * .27 + texture(noise, u * 7.3 - drift * .6).r * .11;
	float th = mix(.66, .34, cover); float c = smoothstep(th, th + .20, a) * smoothstep(.01, .16, d.y);
	vec2 l = normalize(sund.xz + vec2(.001)) * .018; float b = texture(noise, u + l).r * .62 + texture(noise, (u + l) * 2.9 + 3.1).g * .38; float sh = clamp(.55 + (a - b) * 3.2, 0.0, 1.0);
	vec3 lit = mix(suncol * 1.15 + vec3(.1), vec3(1.0), .35) * mix(1.0, .10, night); vec3 dk = mix(hor, top, .45) * mix(.72, .30, cover) * mix(1.0, .35, night);
	vec3 col = mix(dk, lit, sh * (1.0 - cover * .45)) + suncol * pow(max(dot(d, sund), 0.0), 9.0) * .35 * (1.0 - c * .6) * (1.0 - night); return vec4(col, c * .94);
}
void sky() {
	vec3 d = EYEDIR; vec3 c;
	if (AT_QUARTER_RES_PASS) { vec4 q = clouds(d); COLOR = q.rgb; ALPHA = q.a; }
	else {
		float e = max(d.y, 0.0); c = mix(hor, top, 1.0 - exp(-e * 3.4)); c = mix(c, gnd, smoothstep(0.0, -.12, d.y));
		float s = max(dot(d, sund), 0.0); c += suncol * (pow(s, 6.0) * .18 + pow(s, 60.0) * .35) * (1.0 - night * .92);
		if (!AT_CUBEMAP_PASS) {
			c += suncol * smoothstep(.99965, .99985, s) * 14.0 * (1.0 - night) * (1.0 - cover * .7);
			vec3 md = normalize(vec3(-sund.x, max(.35, -sund.y), -sund.z)); float m = dot(d, md); float disc = smoothstep(.99955, .9997, m); vec2 mu = (d - md * m).xy * 40.0; c += night * (disc * vec3(.95, .95, .88) * (1.1 + .5 * texture(noise, mu * .8).r) + pow(max(m, 0.0), 260.0) * vec3(.25, .3, .4));
			float st = max(night, space); if (st > .02 && d.y > -.02) { vec3 g = d * 190.0; vec3 i = floor(g); float r = h31(i); float tw = .7 + .3 * sin(TIME * 2.0 + r * 90.0); float p = smoothstep(.42, .0, length(fract(g) - .5)); c += st * step(.9965, r) * p * tw * mix(vec3(.7, .8, 1.0), vec3(1.0, .85, .65), fract(r * 713.0)) * 1.6; float mw = exp(-pow(dot(d, normalize(vec3(.4, .5, -.76))) * 3.2, 2.0)); c += st * mw * vec3(.10, .11, .17) * (texture(noise, d.xz * .8 + d.y).r + .1); }
		}
		vec4 q = AT_CUBEMAP_PASS ? clouds(d) : QUARTER_RES_COLOR; COLOR = mix(c, q.rgb, q.a);
	}
}
