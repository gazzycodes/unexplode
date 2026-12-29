in vec3 v_p, v_n, v_l, v_ln; flat in vec4 v_m; in vec3 v_c, v_a; out vec4 o;
#include light
uniform sampler2D u_noise; uniform vec3 u_eye; uniform vec4 u_box; uniform vec3 u_edge; uniform float u_live, u_flip;      // the outside of the whole thing: middle x, y, half x, half z; how alarmed it is
vec3 m0(vec3 p) { vec3 a = dFdx(p), b = dFdy(p); return normalize(cross(a, b)); }
// 0 bare concrete, 1 front with windows, 2 glass, 3 light strip, 4 burning, 5 train, 6 road, 7 dark metal
void main() {
    vec3 n = m0(v_p);  vec3 d = normalize(v_p - u_eye); if (dot(n, d) > 0.0) n = -n; vec3 r = reflect(d, n); float nv = clamp(dot(-d, n), 0.0, 1.0); float f = pow(1.0 - nv, 4.0); float m = v_m.x;
    vec3 base = vec3(0.105, 0.10, 0.115) * (0.75 + 0.5 * v_m.z); vec3 glow = vec3(0.0); float gloss = 0.04;
    vec2 uv = abs(v_ln.x) > 0.5 ? v_l.zy : abs(v_ln.y) > 0.5 ? v_l.xz : v_l.xy;
    vec2 wide = fwidth(uv);
#ifdef MIRROR
    if (v_p.y * u_flip < -0.05) discard;
#endif
    bool outside = m > 0.5 && m < 1.5 && abs(v_ln.y) < 0.5 && (abs(v_ln.x) > 0.5 ? abs(v_l.x - u_box.x) > u_box.z - 0.08 : abs(v_l.z) > u_box.w - 0.08) || m > 0.5 && m < 1.5 && u_box.z < 0.0 && abs(v_ln.y) < 0.5;
    if (outside) {
        float kind = floor(v_m.w * 3.99); vec2 cell = kind < 1.0 ? vec2(1.9, 3.3) : kind < 2.0 ? vec2(3.6, 3.3) : kind < 3.0 ? vec2(1.25, 6.6) : vec2(8.0, 3.3); vec2 g = uv / cell; vec2 id = floor(g); vec2 k = abs(fract(g) - 0.5); vec2 e = wide / cell;
        vec2 pane = kind < 1.0 ? vec2(0.33, 0.36) : kind < 2.0 ? vec2(0.44, 0.30) : kind < 3.0 ? vec2(0.30, 0.45) : vec2(0.495, 0.34);
        float win = (1.0 - smoothstep(pane.x - e.x, pane.x + e.x, k.x)) * (1.0 - smoothstep(pane.y - e.y, pane.y + e.y, k.y)); float fade = clamp(1.4 - max(e.x, e.y) * 1.8, 0.0, 1.0); win = mix(pane.x * pane.y * 4.0 * 0.8, win, fade);
        float h = hash(id + v_m.w * 91.0); float on = step(0.66, h); vec3 warm = mix(vec3(1.0, 0.58, 0.22), vec3(0.55, 0.85, 1.0), step(0.93, h)); base = mix(vec3(0.17, 0.15, 0.16), vec3(0.30, 0.25, 0.23), v_m.w) * (0.8 + 0.2 * v_m.z);
        base = mix(base, vec3(0.02, 0.025, 0.035), win); gloss = mix(0.04, 0.55, win); vec2 in_ = (fract(g) - 0.5) / pane; float room = 0.55 + 0.45 * smoothstep(1.1, -0.6, in_.y) ; glow += warm * win * on * room * (0.30 + 0.75 * fract(h * 17.0)) * mix(0.34, 1.0, fade);
    } else if (m < 0.5) { base *= 0.62 + 0.75 * textureLod(u_noise, uv * 0.05 + v_m.z, 0.0).r; }
    else if (m > 1.5 && m < 2.5) { base = vec3(0.02, 0.05, 0.07); gloss = 0.9; }
    else if (m > 2.5 && m < 3.5) { glow += mix(u_neon, u_edge * 1.6, u_live) * (1.2 + v_m.w * 2.0); }
    else if (m > 4.5 && m < 5.5) { vec2 g = vec2(v_c.x * 0.42, v_c.y); float row = v_c.y > 0.35 ? 1.0 : 0.0; vec2 c2 = vec2(abs(fract(g.x) - 0.5) - 0.24, abs(v_c.y - mix(-0.75, 1.45, row)) - 0.46); vec2 ew = vec2(wide.x * 0.42, wide.y) + 0.01; float away = length(max(c2 * vec2(2.38, 1.0), 0.0)) - 0.14; float win = (1.0 - smoothstep(-ew.y, ew.y, away)) * step(0.5, abs(v_ln.z)); float id = hash(vec2(floor(g.x), row) + v_m.z * 31.0);
        // steel with a painted band, and in the windows a warm car with a lamp on its ceiling, the shapes of seats, and here and there a dark one
        float in2 = (v_c.y - mix(-0.75, 1.45, row)) / 0.6; float seat = smoothstep(0.02, -0.02, in2 + 0.35 - 0.28 * smoothstep(0.24, 0.20, abs(fract(g.x * 2.0) - 0.5))); vec3 room = mix(vec3(1.0, 0.62, 0.28), vec3(1.0, 0.80, 0.52), smoothstep(-0.5, 1.0, in2)) * (0.45 + 0.9 * smoothstep(0.55, 0.95, in2) + 0.25 * id) * mix(1.0, 0.28, seat) * step(0.14, id);
        base = mix(vec3(0.20, 0.21, 0.25), vec3(0.75, 0.13, 0.05), smoothstep(0.24, 0.22, abs(v_c.y - 0.38))) * (0.85 + 0.15 * step(0.12, abs(fract(v_c.x * 0.105) - 0.5) * 2.0)); base = mix(base, vec3(0.02), win); gloss = mix(0.30, 0.7, win); glow += win * room * 1.25; }
    else if (m > 5.5 && m < 6.5) { base = vec3(0.05, 0.05, 0.058); glow += vec3(1.0, 0.85, 0.5) * 0.8 * step(abs(v_l.x), 0.22) * step(0.5, v_ln.y); }
    else if (m > 8.5) {          // a turbine's blade: dark steel in plates, and in the seams between them burns what drives it
        float along = abs(v_l.x) > abs(v_l.y) ? v_l.x : v_l.y, across = abs(v_l.x) > abs(v_l.y) ? v_l.y : v_l.x; float r_ = abs(along); base = vec3(0.045, 0.047, 0.060) * (0.8 + 0.5 * textureLod(u_noise, v_l.xy * 0.03, 0.0).g); gloss = 0.45; vec3 e = abs(v_a);
        if (abs(v_ln.z) > 0.5) { float s = (r_ + abs(across) * 1.1) * 0.42; float w = (wide.x + wide.y) * 0.46 + 0.02; float k = abs(fract(s) - 0.5) * 2.0; float seam = smoothstep(0.90 - w, 0.90 + w, k) * smoothstep(2.4, 3.4, r_); float spine = smoothstep(0.13, 0.05, abs(across)) * smoothstep(12.6, 6.0, r_); glow += mix(u_neon, u_edge, u_live) * (seam * 0.9 + spine * (0.9 + 0.8 * exp(-r_ * 0.3))); base *= 0.75 + 0.5 * fract(s); } else glow += mix(u_neon, u_edge, u_live) * 0.10; }
    else if (m > 7.5) {          // black glass that doesn't belong here, lit along its edges
        vec3 e = abs(v_a); float k = abs(v_ln.x) > 0.5 ? max(e.y, e.z) : abs(v_ln.y) > 0.5 ? e.z : e.y; vec4 n4 = textureLod(u_noise, v_c.xy * 0.045 + v_m.z * 5.0, 0.0); base = vec3(0.016, 0.008, 0.030); gloss = 0.85;
        glow += u_edge * smoothstep(0.70, 1.0, k) * 1.5 + fire(0.55 * smoothstep(0.55, 0.85, n4.g + 0.12 * n4.a)) * 0.9 + u_edge * 0.7 * smoothstep(0.5, 1.0, v_a.x * -sign(v_l.x)); }
    else if (m > 6.5) { base = vec3(0.035, 0.035, 0.045); gloss = 0.3; }
    float up = n.y * 0.5 + 0.5; vec3 amb = mix(u_amb * 0.55, u_top * 0.55 + u_amb * 0.7, up); float sun = max(dot(n, SUN), 0.0); vec3 c = base * (amb + u_sun * sun * 1.5); c += u_sun * f * max(dot(d, SUN), 0.0) * 0.035;
    c += sky(vec3(r.x, abs(r.y), r.z)) * gloss * (0.16 + 0.84 * f);
    // light of the blasts near it
#ifndef MIRROR
    for (int i = 0; i < 4; i++) { if (u_blast[i].w <= 0.0) continue; vec3 q = u_blast[i].xyz - v_p; float l2 = dot(q, q); float k = u_blast[i].w * max(dot(n, q) / sqrt(l2 + 1.0) * 0.7 + 0.3, 0.0) / (1.0 + l2 * 0.006); c += (base + 0.012) * vec3(1.0, 0.36, 0.08) * k * 2.2; }
#endif
    // where it was torn it glows in its cracks, and cools as it flies
    float hot = v_m.y + (m > 3.5 && m < 4.5 ? 0.8 : 0.0); vec4 crack = hot > 0.01 ? textureLod(u_noise, uv * 0.075 + v_m.z * 7.0, 0.0) : vec4(0.0); if (hot > 0.01) { float k = smoothstep(0.62, 0.95, crack.g * 0.75 + crack.a * 0.35 + 0.10 * hot); glow += fire(min(hot, 1.4) * (k * 1.5 + 0.05)); c *= 1.0 - 0.5 * min(hot, 1.0); }
    // the edge that will come down on you wears a line of light
    if (u_live > 0.0 && outside) { float ex = abs(abs(v_l.x - u_box.x) - u_box.z), ez = abs(abs(v_l.z) - u_box.w); float line = abs(v_ln.x) > 0.5 ? smoothstep(0.75, 0.45, ez) : smoothstep(0.75, 0.45, ex); glow += u_edge * line * u_live * 3.2; }
    c += glow; o = vec4(veil(c, v_p - vec3(0.0, u_eye.y, 0.0)), 1.0);
}
