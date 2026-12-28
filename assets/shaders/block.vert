in vec3 a_pos; in vec3 a_nor;
uniform mat4 u_vp;
#include move
out vec3 v_p, v_n, v_l, v_ln; flat out vec4 v_m; out vec3 v_c, v_a;
void main() {
    vec3 p; float a, w, loose; place(u_t, p, a, w, loose); part(p, loose); if (u_smash > 0.0) { blow(p, w); loose = u_smash; } vec3 cut = vec3(1.0); if (i_size.w < 1.0) { vec3 k = fract(sin(dot(a_pos, vec3(1.7, 9.2, 5.3)) * 13.1 + i_more.z * vec3(97.0, 61.0, 173.0)) * 437.5); cut = 0.45 + 0.55 * k; }          // broken things have no right angles
    float shard = step(7.9, i_size.w) * step(i_size.w, 8.9); vec3 thin = vec3(1.0, vec2(mix(1.0, mix(1.0, 0.04, a_pos.x * -sign(i_home.x) * 0.5 + 0.5), shard)));          // a crystal runs out into a point
    vec3 q = a_pos * i_size.xyz * thin * mix(vec3(1.0), cut, step(i_home.w, 900.0)); vec3 n = a_nor; vec3 l = i_home.xyz + q;
    if (w != 0.0) { vec3 x = axis(); q = around(q, x, w); n = around(n, x, w); }
    q.xy = spin2(q.xy, a); n.xy = spin2(n.xy, a);
    if (u_kind < 90.0) q *= gone(p); if (u_smash > 0.0) q *= exp(-u_smash * 1.3) * 0.8;
    // what is harmless stays small beside your line, so that whatever is big there is a real danger
    if (u_smash <= 0.0 && loose > 0.0 && (i_more.x < 0.5 || i_more.x > 2.5)) q *= mix(1.0, mix(min(1.0, 0.45 / max(i_size.x, i_size.y)), 1.0, smoothstep(6.0, 13.0, length(p.xy - vec2(0.0, FLY)))), 1.0 - smoothstep(24.0, 46.0, u_rel + p.z)) * (u_kind > 97.5 && u_kind < 98.5 ? 1.0 : smoothstep(-8.0, -1.0, u_rel + p.z));
    vec3 g = world(p + q); v_p = g; v_n = vec3(n.x, n.y * u_flip, -n.z); v_l = l; v_ln = a_nor; v_m = vec4(floor(i_size.w), max(i_more.y, u_smash > 0.0 ? 1.0 : 0.0) * exp(-loose * 1.1) * step(0.001, loose), i_more.z, i_more.w); v_c = a_pos * i_size.xyz; v_a = a_pos;
    gl_Position = u_vp * vec4(g, 1.0);
}
