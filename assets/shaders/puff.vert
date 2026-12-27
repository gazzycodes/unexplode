// fire, smoke and dust, all worked out from the time, so smoke can go back into the fire
in vec2 a_corner; in vec4 i_from, i_go, i_kind;        // where, when; which way, size; seed, life, dust, rise
uniform mat4 u_vp; uniform vec3 u_right, u_up, u_eye; uniform float u_t, u_rel, u_flip; uniform vec2 u_bend;
out vec2 v_uv; flat out vec4 v_s; out vec3 v_p;
void main() {
    float t = u_t - i_from.w; float q = t / i_kind.y; if (t <= 0.0 || q >= 1.0) { gl_Position = vec4(2.0, 2.0, 2.0, 1.0); v_uv = vec2(0.0); v_s = vec4(0.0); v_p = vec3(0.0); return; }
    vec3 p = i_from.xyz + i_go.xyz * (1.0 - exp(-2.4 * t)) / 2.4; p.y += i_kind.w * t; float s = i_go.w * (0.30 + 0.95 * pow(q, 0.42)); p.y = max(p.y, s * 0.25);
    vec3 g = vec3(p.xy, -(u_rel + p.z)); float d = max(-g.z, 0.0); g.xy += u_bend * d * d; float r = i_kind.x * 6.283 + (i_kind.x - 0.5) * t * 1.2; vec2 c = vec2(a_corner.x * cos(r) - a_corner.y * sin(r), a_corner.x * sin(r) + a_corner.y * cos(r));
    g += (u_right * c.x + u_up * c.y) * s; v_uv = a_corner; float near = smoothstep(6.0, 26.0, -g.z + 4.0); v_s = vec4(i_kind.x, t, q, i_kind.z + 2.0 * floor(near * 63.0)); v_p = g; gl_Position = u_vp * vec4(g, 1.0);
}
