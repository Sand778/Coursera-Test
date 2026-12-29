shader_type spatial;
render_mode unshaded, shadows_disabled, cull_disabled;
uniform vec3 c1 : source_color = vec3(.3, .1, .1);
uniform sampler2D noise : filter_linear_mipmap, repeat_enable;
void fragment() { vec2 p = UV - vec2(.46, .40); float d = length(p * vec2(1.0, 1.1)); float n = texture(noise, UV * vec2(.9, .5)).r * .5 + texture(noise, UV.yx * vec2(2.1, 1.3) + .3).r * .5; vec3 b = mix(vec3(.085, .062, .045), c1 * .30 + vec3(.05, .04, .032), .55); ALBEDO = b * mix(1.9, .28, smoothstep(.02, .55, d)) * mix(.72, 1.28, n); }
