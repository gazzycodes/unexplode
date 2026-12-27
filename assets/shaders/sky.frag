in vec3 v_d; out vec4 o;
#include light
uniform sampler2D u_noise; uniform float u_world;
void main() {
    vec3 d = normalize(v_d); vec3 c = sky(d); float a = acos(clamp(dot(d, SUN), -1.0, 1.0));
    // the sun: a disc with soft bands
    float disc = smoothstep(0.150, 0.143, a); vec3 face = u_sun * (1.1 + 0.6 * smoothstep(0.15, 0.0, a)); c = mix(c, face, disc); c += u_sun * 0.13 * exp(-max(a - 0.14, 0.0) * 8.0);
    // clouds lit from below
    vec2 q = d.xz / (abs(d.y) + 0.16); vec4 n = textureLod(u_noise, q * 0.045 + vec2(u_world * 0.0025, u_world * 0.001), 0.0); float k = smoothstep(0.50, 0.78, n.r * 0.7 + n.b * 0.4) * smoothstep(0.02, 0.22, d.y); c = mix(c, c * 0.55 + u_sun * 0.30 * exp(-a * 1.6), k * 0.75);
    // the city goes on behind
    float x = atan(d.x, -d.z); float h = 0.0; for (int i = 0; i < 3; i++) { float f = 26.0 + 17.0 * float(i); float id = floor(x * f + float(i) * 7.7); float t = (0.035 + 0.115 * hash(vec2(id, float(i)))) * (1.0 - 0.22 * float(i)); float in_ = step(d.y, t); c = mix(c, mix(u_low * 0.75, u_amb * 0.5, 0.25 + 0.25 * float(i)), in_ * 0.62); }
    o = vec4(c, 1.0);
}
