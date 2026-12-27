in vec3 v_p, v_n; flat in float v_m; in vec3 v_l; out vec4 o;
#include light
uniform vec3 u_eye, u_glow; uniform float u_fuel;
void main() {
    vec3 n = normalize(v_n), d = normalize(v_p - u_eye); vec3 r = reflect(d, n); float f = pow(1.0 - clamp(dot(-d, n), 0.0, 1.0), 3.0);
    vec3 base = v_m < 0.5 ? vec3(0.62, 0.64, 0.70) : v_m < 1.5 ? vec3(0.03, 0.035, 0.05) : vec3(0.05); vec3 c = base * (u_amb * 0.9 + u_top * 0.5 * max(n.y, 0.0) + vec3(0.42) * max(dot(n, normalize(vec3(-0.3, 0.8, 0.6))), 0.0)); c += u_sun * f * 0.22; c += sky(vec3(r.x, abs(r.y), r.z)) * (0.08 + 0.35 * f);
    if (v_m > 1.5) c = u_glow * (1.2 + 3.0 * u_fuel); o = vec4(c, 1.0);
}
