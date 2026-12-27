// light shafts: the bright parts smeared away from the sun
in vec2 v_uv; out vec4 o; uniform sampler2D u_tex; uniform vec2 u_sunAt;
void main() { vec2 d = (u_sunAt - v_uv) * 0.115; vec2 p = v_uv; vec3 c = vec3(0.0); float w = 1.0; for (int i = 0; i < 8; i++) { c += min(textureLod(u_tex, p, 0.0).rgb, vec3(4.0)) * w; p += d; w *= 0.84; } o = vec4(c * 0.17, 1.0); }
