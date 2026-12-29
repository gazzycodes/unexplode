in vec3 v_p, v_n, v_l; in float v_s; out vec4 o;
#include light
uniform sampler2D u_noise; uniform vec3 u_eye, u_rim; uniform float u_age, u_r, u_half, u_live;      // age: the clock of the city, so it boils backwards too
void main() {
    vec3 d = v_p - u_eye; float dist = length(d); d /= dist; vec3 n = normalize(v_n); float q = length(v_l.xy) / u_r; bool wall = v_l.z > -u_half + 0.001; float lod = max(0.0, log2(dist * 0.010));
    float nv = clamp(-dot(n, d), 0.0, 1.0); float limb = pow(1.0 - nv, 2.5); float k; float body; vec3 c;
    if (u_tint > 0.5) {          // the void: a hole that everything spins into
        float a = v_s; float lr = log(q * 3.0 + 0.25); vec2 s = wall ? vec2(a * 6.0, v_l.z * 0.03) : vec2(a * 3.0 + lr * 0.55 - u_age * 0.10, lr * 0.55 + u_age * 0.16);
        vec4 n1 = textureLod(u_noise, s, lod); vec4 n2 = textureLod(u_noise, s * vec2(2.0, 1.4) + vec2(n1.r * 0.10 - u_age * 0.12, n1.b * 0.12), lod); body = n1.g * 0.55 + n2.r * 0.45;
        float disc = wall ? 1.0 : smoothstep(0.30, 0.62, q); float ring = exp(-pow((q - 0.34) * 22.0, 2.0)) + 0.35 * exp(-pow((q - 0.44) * 30.0, 2.0)); k = disc * (0.05 + 1.25 * smoothstep(0.34, 0.80, body) * smoothstep(1.25, 0.5, q)); c = fire(k) + (wall ? vec3(0.0) : fire(1.15) * ring) + fire(0.55) * limb * 0.6;
    } else {                     // the core: cells of plasma that well up, with dark seams between them and fine threads up close
        vec2 p = wall ? vec2(v_s * floor(u_r * 0.12 + 1.5), v_l.z * 0.021) : v_l.xy * 0.019; vec2 out_ = wall ? vec2(0.0, 0.05) : normalize(v_l.xy + 1e-4) * 0.012;
        vec4 w = textureLod(u_noise, p * (wall ? vec2(1.0, 0.7) : vec2(0.62)) + vec2(0.013, 0.021) * u_age, lod); vec2 b = (w.rb - 0.5);
        vec4 n1 = textureLod(u_noise, p * (wall ? vec2(1.0) : vec2(1.55)) + b * 0.30 - out_ * u_age, lod); vec4 n2 = textureLod(u_noise, p * (wall ? vec2(2.0) : vec2(4.3)) - b * 0.42 + vec2(-0.03, 0.02) * u_age, lod + 1.2);
        float near_ = smoothstep(95.0, 25.0, dist); float fine = near_ > 0.0 ? textureLod(u_noise, p * (wall ? vec2(7.0, 6.0) : vec2(13.0)) + b * 0.7 + n2.rb * 0.05, 0.0).g : 0.5;
        body = n1.g * 0.50 + n2.g * 0.32 + w.g * 0.18; float cell = smoothstep(0.30, 0.74, body + (fine - 0.5) * 0.30 * near_); float seam = smoothstep(0.10, 0.0, abs(n2.a - 0.5)) * 0.16;
        k = 0.10 + 0.92 * cell * cell + 0.55 * smoothstep(0.62, 0.86, body) + seam * (0.4 + cell); c = fire(k) + fire(0.85) * limb * 0.8;
    }
    // the lip is the edge that counts: its line says what happens if you let go now, and its light runs under the barrel
    float lip = wall ? v_l.z + u_half : (1.0 - q) * u_r; float w1 = fwidth(lip) + 0.02; float wide = 0.10 + 0.0040 * dist; float line = 1.0 - smoothstep(wide - w1, wide + w1, lip);
    if (wall) { float back_ = u_half - v_l.z; line = max(line, 1.0 - smoothstep(wide - w1, wide + w1, back_)); c = c * 0.50 + u_rim * vec3(1.0, 0.82, 1.0) * u_live * (0.10 + 0.55 * smoothstep(0.35, 0.8, body)); }
    vec3 rim = u_rim * vec3(1.0, 0.86, 1.0); c += rim * u_live * (exp(-lip * 1.6) * 0.85 * (0.45 + 1.1 * body) + exp(-lip * 0.35) * 0.22); c = mix(c, rim * 2.4 + 0.35, line * (0.25 + 0.75 * u_live));
    // it tears open in front of your eyes, along its own cells
    float close = 1.0 - smoothstep(2.5, 11.0, dist); if (close > 0.0) { float e = body * 1.3 - close * 1.15; if (e < 0.0) discard; c += fire(1.2) * smoothstep(0.10, 0.0, e); }
    o = vec4(veil(c, v_p - vec3(0.0, u_eye.y, 0.0)), 1.0);
}
