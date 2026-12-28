// a line through time: from where a piece is to where it was a moment ago, or to where it goes when time runs back
in vec2 a_corner;
uniform mat4 u_vp; uniform float u_long, u_wide; uniform vec3 u_eye;
#include move
out vec2 v_uv; out float v_k; out vec3 v_p;
void main() {
    vec3 p, q; float a, w, l0, l1; place(u_t, p, a, w, l0); part(p, l0); place(max(u_t - u_long, 0.0), q, a, w, l1); part(q, l1); vec3 g = world(p), h = world(q); vec3 d = g - h; float len = length(d);
    vec3 at = mix(g, h, a_corner.y); vec3 s = normalize(cross(d + 1e-4, at - u_eye)); float wide = u_wide * (0.4 + 0.6 * i_more.z) * min(1.0, length(at - u_eye) * 0.02 + 0.5); at += s * a_corner.x * wide * (1.0 - 0.7 * a_corner.y);
    v_uv = a_corner; v_k = step(0.4, len) * step(0.001, l0) * clamp(len * 0.25, 0.0, 1.0) * step(i_size.x, 1.7) * step(u_smash, 0.0); v_p = at; gl_Position = v_k > 0.0 ? u_vp * vec4(at, 1.0) : vec4(2.0, 2.0, 2.0, 1.0);
}
