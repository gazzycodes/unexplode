in vec3 v_p; in vec2 v_w; in vec4 v_s; out vec4 o;
#include light
uniform sampler2D u_mirror, u_noise; uniform vec3 u_eye; uniform vec4 u_ring[4];       // z ahead, radius, strength, seed
void main() {
    vec3 d = normalize(v_p - u_eye); vec4 n = texture(u_noise, v_w * 0.021); vec4 n2 = texture(u_noise, v_w * 0.11); float wet = smoothstep(0.38, 0.62, n.r);
    vec2 uv = v_s.xy / v_s.w * 0.5 + 0.5; uv += (n2.rb - 0.5) * vec2(0.035, 0.05) * (1.0 - 0.75 * wet); uv.y += 0.004;
    vec3 mir = textureLod(u_mirror, clamp(uv, 0.002, 0.998), 0.0).rgb; float f = pow(1.0 - max(-d.y, 0.0), 3.5); vec3 c = vec3(0.030, 0.029, 0.034) * (0.6 + 0.8 * n2.g); c *= u_amb * 1.6 + u_top * 0.4;
    float x = abs(v_w.x); float e = fwidth(v_w.x) + 0.02; float dash = smoothstep(e, 0.0, x - 0.16) * step(0.45, fract(v_w.y / 9.0)); float side = smoothstep(e, 0.0, abs(x - 8.6) - 0.10); c += vec3(1.0, 0.80, 0.45) * (dash * 0.30 + side * 0.20) * (0.4 + 0.6 * n2.r);
    c = mix(c, mir, (0.22 + 0.70 * f) * mix(0.40, 0.95, wet));
    if (x > 10.4) c = mix(c, vec3(0.05) * u_amb + mir * 0.25 * f, 0.8);
    for (int i = 0; i < 4; i++) { if (u_ring[i].z <= 0.0) continue; float r = length(vec2(v_p.x, -v_p.z - u_ring[i].x)); float k = (r - u_ring[i].y) / (1.2 + u_ring[i].y * 0.12); c += fire(exp(-k * k) * u_ring[i].z) * 0.7; }
    for (int i = 0; i < 4; i++) { vec3 q = u_blast[i].xyz - v_p; float l2 = dot(q, q); c += vec3(1.0, 0.36, 0.08) * u_blast[i].w * 0.05 * (0.4 + n2.g) / (1.0 + l2 * 0.006); }
    o = vec4(veil(c, v_p - vec3(0.0, u_eye.y, 0.0)), 1.0);
}
