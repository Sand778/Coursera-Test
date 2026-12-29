shader_type spatial;
// Gente, tropa y animales articulados en la tarjeta grafica: cada instancia lleva fase, animacion, semilla y velocidad en INSTANCE_CUSTOM.
render_mode diffuse_burley, specular_schlick_ggx;
uniform sampler2DArray ta : source_color, filter_linear_mipmap, repeat_enable;
uniform sampler2DArray tn : filter_linear_mipmap, repeat_enable;
uniform sampler2DArray to : filter_linear_mipmap, repeat_enable;
uniform vec3 c1[8];          // ropa principal
uniform vec3 c2[8];          // ropa secundaria
uniform vec3 sk[6];          // piel
uniform vec3 hr[6];          // pelo
uniform vec3 pa = vec3(1.0);  // pantalon del uniforme
uniform vec3 be = vec3(1.0);  // correaje
uniform float spear = 0.0;   // 1: arma de asta (vertical), 0: arma que apunta al frente, 2: arma de fuego o ballesta
uniform vec4 quad = vec4(0.0); // animales: altura de cadera, z delantera, z trasera, altura del cuello (en metros); x = 0 para personas
uniform bool single = false; // sin MultiMesh: usa solo_*
instance uniform vec4 solo = vec4(0.0, 0.0, 0.0, 1.0);
global uniform float g_night;
global uniform float g_snow;
global uniform float g_wet;
varying flat float layer;
varying vec3 dye;
varying float up;
const float K = .1744186;
const int PAR[14] = int[](-1, 0, 1, 1, 3, 1, 5, 0, 7, 0, 9, 6, 4, 0);
const vec3 PIV[14] = vec3[](vec3(0, .95, 0), vec3(0, 1.04, 0), vec3(0, 1.48, 0), vec3(.185, 1.42, 0), vec3(.228, 1.14, 0), vec3(-.185, 1.42, 0), vec3(-.228, 1.14, 0), vec3(.075, .93, 0), vec3(.088, .51, 0), vec3(-.075, .93, 0), vec3(-.088, .51, 0), vec3(-.272, .86, .03), vec3(.268, .9, .03), vec3(0));
void pose(int b, float t, int an, float sd, out vec3 a) {
	a = vec3(0.0); float s = sin(t), c = cos(t);
	if (quad.x > 0.0) {
		float amp = an == 8 ? .85 : (an == 1 || an == 7 || an == 12 ? .5 : 0.0); float g = an == 8 ? 0.9 : 0.0;
		if (b == 7) a.x = -sin(t) * amp; else if (b == 10) a.x = -sin(t + g) * amp; else if (b == 9) a.x = -sin(t + 3.14 - g) * amp; else if (b == 8) a.x = -sin(t + 3.14) * amp;
		else if (b == 1) a.x = amp > 0.0 ? .06 + sin(t * 2.0) * .06 : (sin(t * .11 + sd * 40.0) > .1 ? .95 + sin(t * .9) * .06 : sin(t * .3) * .08);
		else if (b == 13) a.z = sin(t * .8) * .35; else if (b == 0) a.x = an == 8 ? sin(t) * .08 : 0.0;
		return;
	}
	bool mv = an == 1 || an == 4 || an == 7 || an == 8; float A = an == 8 ? .95 : (an == 7 ? .55 : .48);
	if (mv) {
		if (b == 7) a.x = -s * A; else if (b == 9) a.x = s * A;
		else if (b == 8) a.x = .10 + max(0.0, c) * A * 1.7; else if (b == 10) a.x = .10 + max(0.0, -c) * A * 1.7;
		else if (b == 3) a.x = s * A * .85; else if (b == 5) a.x = -s * A * .85; else if (b == 4 || b == 6) a.x = an == 8 ? -1.1 : -.28 - .12 * abs(s);
		else if (b == 1) { a.x = an == 8 ? .26 : .05; a.y = -s * .10; } else if (b == 2) a.x = an == 8 ? -.2 : -.03; else if (b == 0) a.y = s * .07;
	} else if (an == 0 || an == 6 || an == 14) {
		if (b == 1) a.x = s * .012; else if (b == 2) { a.y = sin(t * .23 + sd * 30.0) * .5; a.x = sin(t * .31) * .06; } else if (b == 3) a.x = .02 + s * .02; else if (b == 5) a.x = .02 - s * .02; else if (b == 4 || b == 6) a.x = -.18;
		if (an == 6) { if (b == 5) a.x = -.55 + .22 * sin(t * 1.7); if (b == 6) a.x = -1.15 + .35 * sin(t * 2.3 + 1.0); if (b == 3) a.x = -.25; if (b == 4) a.x = -.8 + .2 * sin(t * 1.3); }
		if (an == 14) { if (b == 3) a = vec3(-2.6 + .25 * sin(t * 4.0), 0.0, -.25); if (b == 5) a = vec3(-2.6 + .25 * cos(t * 4.0), 0.0, .25); if (b == 4 || b == 6) a.x = -.3; }
	} else if (an == 2) {
		float k = pow(.5 + .5 * sin(t * 1.4), 2.0); if (b == 5) a.x = -.5 - 1.7 * k; else if (b == 6) a.x = -.7 - .4 * k; else if (b == 3) a.x = -.7; else if (b == 4) a.x = -.8; else if (b == 1) a.x = .32 - .16 * k; else if (b == 2) a.x = .2; else if (b == 7) a.x = -.25; else if (b == 8) a.x = .3; else if (b == 9) a.x = .15;
	} else if (an == 3) {
		float k = .5 + .5 * sin(t * 1.1); if (b == 5) a.x = -.7 - .7 * k; else if (b == 3) { a.x = -.9 - .6 * k; a.z = -.35; } else if (b == 6) a.x = -.55; else if (b == 4) a.x = -.7; else if (b == 1) a.x = .55 - .35 * k; else if (b == 2) a.x = .1; else if (b == 7) a.x = -.3; else if (b == 8) a.x = .25; else if (b == 9) a.x = .25;
	} else if (an == 5 || an == 12) {
		float r = an == 12 ? 1.0 : 0.0; if (b == 7) a = vec3(-1.42 + r * .35, 0.0, .42 * r); else if (b == 9) a = vec3(-1.42 + r * .35, 0.0, -.42 * r); else if (b == 8 || b == 10) a.x = 1.42 - r * .55; else if (b == 3) a.x = -.55; else if (b == 4) a.x = -.75; else if (b == 5) a.x = r > .5 ? -.35 : -.55; else if (b == 6) a.x = -.75; else if (b == 1) a.x = r * (.05 + .05 * sin(t)); else if (b == 2) a.y = sin(t * .2 + sd * 20.0) * .4;
	} else if (an == 9) {
		float k = sin(t * 2.2); if (b == 5) a.x = spear > .5 && spear < 1.5 ? -.55 - .5 * k : -1.35 + 1.05 * k; else if (b == 6) a.x = spear > .5 && spear < 1.5 ? -.7 + .4 * k : -.6; else if (b == 3) a.x = -.75; else if (b == 4) a.x = -.8; else if (b == 1) { a.x = .16 + .08 * k; a.y = .22 * k; } else if (b == 7) a.x = -.5 + .1 * k; else if (b == 8) a.x = .45; else if (b == 9) a.x = .38; else if (b == 10) a.x = .15;
	} else if (an == 10) {
		float k = pow(max(0.0, sin(t * .7)), 24.0); if (b == 5) a.x = -1.32 - .1 * k; else if (b == 6) a.x = -.25; else if (b == 3) { a.x = -1.42; a.z = -.4; } else if (b == 4) a.x = -.15; else if (b == 1) { a.x = -.03 - .06 * k; a.y = -.2; } else if (b == 7) a.x = -.3; else if (b == 8) a.x = .25; else if (b == 9) a.x = .3; else if (b == 2) a.y = .1;
	}
	if (b == 11) {      // arma o herramienta: compensa la mano
		if (spear > .5 && spear < 1.5) a.x = an == 8 ? 2.35 : (an == 9 ? 2.3 : (an == 7 || an == 1 ? .42 : (an == 12 ? 1.0 : (an == 10 ? 1.55 : .18))));
		else if (spear > 1.5) a.x = an == 10 ? 1.57 : (an == 7 || an == 0 || an == 12 ? -.75 : (an == 8 ? .9 : .3));
		else a.x = an == 7 || an == 0 ? -.55 : (an == 8 ? .5 : 0.0);
	}
}
int par(int b) { return quad.x > 0.0 ? (b == 0 ? -1 : 0) : PAR[b]; }
vec3 piv(int b) { if (quad.x > 0.0) { if (b == 0) return vec3(0.0, quad.x, 0.0); if (b == 1) return vec3(0.0, quad.w, quad.y); if (b == 7 || b == 9) return vec3(0.0, quad.x, quad.y); if (b == 8 || b == 10) return vec3(0.0, quad.x, quad.z); return vec3(0.0, quad.w, quad.z * 1.5); } return PIV[b]; }
mat3 rot(vec3 a) { float cx = cos(a.x), sx = sin(a.x), cy = cos(a.y), sy = sin(a.y), cz = cos(a.z), sz = sin(a.z); return mat3(vec3(cz, sz, 0), vec3(-sz, cz, 0), vec3(0, 0, 1)) * mat3(vec3(cy, 0, -sy), vec3(0, 1, 0), vec3(sy, 0, cy)) * mat3(vec3(1, 0, 0), vec3(0, cx, sx), vec3(0, -sx, cx)); }
void chain(int b, float t, int an, float sd, inout vec3 p, inout vec3 n) { for (int i = 0; i < 5; i++) { if (b < 0) break; vec3 a; pose(b, t, an, sd, a); mat3 r = rot(a); vec3 q = piv(b) * K; p = r * (p - q) + q; n = r * n; b = par(b); } }
void vertex() {
	vec4 cu = single ? solo : INSTANCE_CUSTOM; layer = floor(UV2.x + .5); float f = UV2.y; float sl = floor(f / 16.0 + .002); f -= sl * 16.0; int b = int(floor(f + .015)); float w = clamp((f - float(b)) / .96, 0.0, 1.0); int an = int(cu.y + .5);
	float t = TIME * 6.2 * cu.w + cu.x * 6.2832; if (an == 0 || an == 6 || an == 5) t = TIME * 1.6 * cu.w + cu.x * 6.2832;
	vec3 p = VERTEX, n = NORMAL; chain(b, t, an, cu.z, p, n);
	if (w > .01 && par(b) >= 0) { vec3 p2 = VERTEX, n2 = NORMAL; chain(par(b), t, an, cu.z, p2, n2); p = mix(p, p2, w); n = normalize(mix(n, n2, w)); }
	if (quad.x <= 0.0) { if (an == 1 || an == 4 || an == 7) p.y -= .035 * K * (1.0 - cos(t * 2.0)) * .5 + .02 * K; else if (an == 8) p.y += .05 * K * sin(t * 2.0); else if (an == 5) p.y -= .46 * K; else if (an == 3 || an == 2 || an == 9) p.y -= .03 * K; }
	else if (an == 8) p.y += .07 * K * sin(t);
	VERTEX = p; NORMAL = n; up = normalize(mat3(MODEL_MATRIX) * n).y;
	int s = int(sl + .5); float r1 = fract(cu.z * 7.13), r2 = fract(cu.z * 31.7 + .37), r3 = fract(cu.z * 57.3 + .11);
	dye = s == 1 ? c1[int(r1 * 7.99)] : (s == 2 ? c2[int(r2 * 7.99)] : (s == 3 ? sk[int(r3 * 5.99)] : (s == 4 ? hr[int(fract(r2 * 9.1) * 5.99)] : (s == 5 ? pa : (s == 6 ? be : vec3(1.0))))));
	if (quad.x > 0.0) dye *= mix(.72, 1.18, r1);
}
void fragment() {
	vec3 u = vec3(UV, layer); vec3 a = texture(ta, u).rgb * COLOR.rgb * COLOR.rgb * 4.0 * dye; vec2 n = texture(tn, u).rg; vec4 o = texture(to, u);
	float s = smoothstep(.75, .98, up) * g_snow * .35; a = mix(a, vec3(.86, .90, .95), s);
	ALBEDO = a; ROUGHNESS = mix(o.g, o.g * .6, g_wet * .6); METALLIC = o.b; SPECULAR = .4; NORMAL_MAP = vec3(n, 1.0); AO = o.r * COLOR.a; AO_LIGHT_AFFECT = .5;
	EMISSION = o.a * a * mix(1.5, 3.0, g_night) + a * .02;
}
