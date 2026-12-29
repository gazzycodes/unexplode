// flames that lick out from behind the core, or light that is dragged round the void
in vec2 v_uv; out vec4 o;
#include light
uniform sampler2D u_noise; uniform float u_age, u_wide, u_power; uniform vec3 u_rim;      // wide: how far this picture reaches, in radii
void main() {
    float r = length(v_uv) * u_wide; if (r < 0.90 || r > u_wide) discard; float a = atan(v_uv.x, -v_uv.y) / 6.2831853; float out_ = r - 1.0; float seam = 1.0;
    float turn = u_tint > 0.5 ? out_ * 0.9 - u_age * 0.10 : out_ * 0.10; vec4 n1 = textureLod(u_noise, vec2(a * 3.0 + turn, out_ * 0.55 - u_age * 0.22), 0.0); vec4 n2 = textureLod(u_noise, vec2(a * 9.0 + turn * 3.0 + n1.b * 0.15, out_ * 1.3 - u_age * 0.40), 0.0);
    float tall = 0.10 + 0.55 * smoothstep(0.30, 0.80, n1.g) ; float fl = exp(-max(out_, 0.0) / (tall * 0.42)) * (0.30 + 0.90 * smoothstep(0.28, 0.75, n2.g)); float glow = exp(-max(out_, 0.0) * 3.4) * 0.30;
    float end = smoothstep(u_wide, u_wide * 0.72, r); o = vec4((fire(fl * 0.95 + glow * 0.8) * 0.75 + u_rim * exp(-max(out_, 0.0) * 9.0) * 0.35) * end * u_power, 0.0);
}
