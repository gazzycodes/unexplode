// Where every piece is at time t. Nothing is stored between frames, so time can run either way.
in vec4 i_home, i_size, i_vel, i_more;     // home + when it comes loose; half sizes + material; speed + spin; how it moves, heat, seed, extra
uniform float u_t, u_kind, u_side, u_at, u_rel, u_flip; uniform vec4 u_p; uniform float u_thick, u_smash; uniform vec2 u_bend;
vec2 spin2(vec2 v, float a) { float c = cos(a), s = sin(a); return vec2(v.x * c - v.y * s, v.x * s + v.y * c); }
vec3 around(vec3 v, vec3 a, float r) { float c = cos(r), s = sin(r); return v * c + cross(a, v) * s + a * dot(a, v) * (1.0 - c); }
float lean(float t) { if (t <= 0.0) return 0.0; float k = 1.6 / u_at; return min(REST, CRIT * (cosh(k * min(t, u_at * 2.2)) - 1.0) / 1.577464); }
float hole(float t) { return t <= u_p.x ? 0.0 : u_p.y * (1.0 - exp(-u_p.z * (t - u_p.x))); }
float ballR(float t) { return 4.5 + u_p.y * t + u_p.x * t * t; }
void pose(float t, out vec2 c, out float a) {
    c = vec2(0.0); a = 0.0;
    if (u_kind < 0.5) { c = vec2(u_side * STREET, 0.0); a = u_side * lean(t); }
    else if (u_kind < 1.5) {}
    else if (u_kind < 2.5) { c = vec2(u_side * (u_p.x - u_p.y * t), FLY + 0.4); a = u_p.z * (t - (u_p.x / u_p.y)); }
    else if (u_kind < 3.5) { c = vec2(0.0, max(u_thick * 0.5 + 0.4, u_p.x - 0.5 * G * t * t)); a = u_p.z * sin(t * 1.7); }
    else if (u_kind > 5.5 && u_kind < 6.5) { c = vec2(sign(i_home.x) * u_p.x * (1.0 - t), 0.0); }
    else if (u_kind > 6.5 && u_kind < 7.5) { c = vec2(0.0, HUB); a = u_p.x + u_p.y * t; }
    else if (u_kind > 9.5 && u_kind < 10.5) { c = vec2(u_side * (u_p.x - u_p.y * t), FLY + u_p.z * (t - u_at)); a = u_side * t * 2.6; }
    else if (u_kind < 4.5) { c = vec2(0.0, max(-u_thick, -u_thick + u_p.y * t - 0.5 * G * t * t)); a = u_p.z * sin(t * 1.7); }
}
void fall(inout vec3 p, vec3 v, float d, float s, out float air) {
    float a = max(p.y - s, 0.0); float tl = (v.y + sqrt(max(v.y * v.y + 2.0 * G * a, 0.0))) / G; float d1 = min(d, tl); p += v * d1; p.y -= 0.5 * G * d1 * d1; air = d1;
    if (d > tl) { float vy = (G * tl - v.y) * 0.30; float d2 = min(d - tl, 2.0 * vy / G); p.xz += v.xz * 0.4 * d2; p.y += vy * d2 - 0.5 * G * d2 * d2; air += d2; }
}
// p: middle; a: turn with its group; w: its own spin; loose: time since it broke away
void place(float t, out vec3 p, out float a, out float w, out float loose) {
    vec2 c; float mode = i_more.x; w = 0.0; loose = max(t - i_home.w, 0.0);
    if (mode < 0.5) { pose(min(t, i_home.w), c, a); p = vec3(c + spin2(i_home.xy, a), i_home.z); if (loose > 0.0) { float air; fall(p, i_vel.xyz, loose, min(i_size.y, i_size.x), air); w = i_vel.w * air; } }
    else if (mode < 1.5) {         // blown open in a ring around your line
        a = 0.0; float h = hole(t); float k = h > 0.0 ? h + 1.9 * min(1.0, (t - u_p.x) * 5.0) : 0.0; vec2 q = i_home.xy - vec2(0.0, FLY); float r = length(q) + 0.01; vec2 dir = q / r;
        p = vec3(vec2(0.0, FLY) + dir * (r + k * i_vel.x), i_home.z + h * i_vel.z); p.y = max(p.y, i_size.y * 0.6); loose = max(t - u_p.x, 0.0); w = i_vel.w * h * 0.09; }
    else if (mode > 2.5) { a = 0.0; p = i_home.xyz; if (loose > 0.0) { float air; fall(p, i_vel.xyz, loose, min(i_size.y, i_size.x), air); w = i_vel.w * air; } }
    else {                         // the shell of the core
        a = 0.0; float r = ballR(t); vec3 dir = i_home.xyz; p = vec3(0.0, 36.0, 0.0) + dir * vec3(vec2(r * i_vel.x - i_vel.y), min(r, 8.5)); p.y = max(p.y, i_size.y); loose = t; w = i_vel.w * t; }
}
// what is harmless makes way for you: loose pieces stream round your line and never touch it
void part(inout vec3 p, float loose) {
    if (loose <= 0.0 || u_smash > 0.0 || u_kind > 97.5 && u_kind < 98.5 || i_more.x > 0.5 && i_more.x < 2.5) return;
    float z = u_rel + p.z; float k = smoothstep(46.0, 16.0, z); vec2 o = p.xy - vec2(0.0, FLY + 1.5); float l = length(o) + 0.01; if (l < 11.0) { p.xy += o / l * (6.6 + 0.4 * l - l) * k; p.y = max(p.y, 0.15); }
}
vec3 axis() { float s = i_more.z * 6.2831853; return normalize(vec3(sin(s * 7.0), cos(s * 5.0), sin(s * 3.0 + 1.0))); }
// you flew right through it: all of it leaves along with you, away from your line
void blow(inout vec3 p, inout float w) {
    vec3 d = p - vec3(0.0, FLY - 1.0, 0.0); d.z *= 0.3; d = normalize(d + axis() * 1.6); float k = (1.0 - exp(-1.9 * u_smash)) / 1.9; float s = fract(i_more.z * 7.31);
    p += d * (26.0 + 46.0 * s) * k; p.z += (30.0 + 60.0 * fract(i_more.z * 13.7)) * k; p.y -= 5.0 * u_smash * u_smash; w += (i_more.z - 0.5) * 16.0 * k;
}
vec3 world(vec3 p) { p.y *= u_flip; vec3 g = vec3(p.x, p.y, -(u_rel + p.z)); float d = max(-g.z, 0.0); g.xy += u_bend * d * d; return g; }
// what is already behind you gets out of the way of your eyes
float gone(vec3 p) { return smoothstep(-7.0, -1.0, u_rel + p.z); }
