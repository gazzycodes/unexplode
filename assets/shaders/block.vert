in vec3 a_pos; in vec3 a_nor;
uniform mat4 u_vp;
#include move
out vec3 v_p, v_n, v_l, v_ln; flat out vec4 v_m; out vec3 v_c;
void main() {
    vec3 p; float a, w, loose; place(u_t, p, a, w, loose); vec3 cut = vec3(1.0); if (i_size.w < 1.0) { vec3 k = fract(sin(dot(a_pos, vec3(1.7, 9.2, 5.3)) * 13.1 + i_more.z * vec3(97.0, 61.0, 173.0)) * 437.5); cut = 0.45 + 0.55 * k; }          // broken things have no right angles
    vec3 q = a_pos * i_size.xyz * mix(vec3(1.0), cut, step(i_home.w, 900.0)); vec3 n = a_nor; vec3 l = i_home.xyz + q;
    if (w != 0.0) { vec3 x = axis(); q = around(q, x, w); n = around(n, x, w); }
    q.xy = spin2(q.xy, a); n.xy = spin2(n.xy, a);
    if (u_kind < 8.0) q *= gone(p);
    // what is harmless stays small beside your line, so that whatever is big there is a real danger
    if (loose > 0.0 && (i_more.x < 0.5 || i_more.x > 2.5)) q *= mix(1.0, mix(min(1.0, 0.45 / max(i_size.x, i_size.y)), 1.0, smoothstep(3.0, 7.0, length(p.xy - vec2(0.0, FLY)))), 1.0 - smoothstep(24.0, 46.0, u_rel + p.z));
    vec3 g = world(p + q); v_p = g; v_n = vec3(n.x, n.y * u_flip, -n.z); v_l = l; v_ln = a_nor; v_m = vec4(floor(i_size.w), i_more.y * exp(-loose * 1.1) * step(0.001, loose), i_more.z, i_more.w); v_c = a_pos * i_size.xyz;
    gl_Position = u_vp * vec4(g, 1.0);
}
