in vec2 v_uv; in vec3 v_p; out vec4 o;
#include light
uniform sampler2D u_noise; uniform float u_age, u_power, u_hollow; uniform vec3 u_right, u_up;
void main() {
    float r = length(v_uv); vec3 n = vec3(v_uv, sqrt(max(1.0 - r * r, 0.0))); float a = smoothstep(1.0, 0.985, r);
    vec2 q = vec2(atan(n.x, n.z), n.y) * 0.16; vec4 k = textureLod(u_noise, q + vec2(u_age * 0.03, -u_age * 0.05), 0.0); vec4 k2 = textureLod(u_noise, q * 2.7 - vec2(u_age * 0.05, 0.0), 0.0); float b = k.g * 0.6 + k2.r * 0.4; float rim = pow(1.0 - n.z, 2.0);
    vec3 c = fire(0.55 + 1.0 * b * b + rim * 0.9); vec3 halo = fire(0.9) * exp(-max(r - 1.0, 0.0) * 6.0) * (1.0 - a) * 0.55 * smoothstep(1.5, 1.2, r); if (u_hollow > 0.0) { o = vec4(fire(rim * 0.85 + 0.35 * b * b) * a * (0.15 + rim) + halo * 1.3, 0.0) * u_power; return; } o = vec4(c * a + halo, a) * u_power;
}
