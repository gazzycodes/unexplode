// the core and the void: one smooth solid. A dome that bulges towards you, and behind its lip the barrel that you fly under. The barrel is exactly the place where it kills
in vec2 a_cell; uniform mat4 u_vp; uniform float u_rel, u_flip, u_r, u_half; uniform vec2 u_bend;      // along the shape from its middle, and round it
out vec3 v_p, v_n, v_l; out float v_s;
void main() {
    float a = a_cell.y * 6.2831853 + 1.5707963; vec2 dir = vec2(cos(a), sin(a)); float s = a_cell.x; float bulge = min(u_r * 0.55, 11.0); vec3 l, n;
    if (s <= 0.6) { float f = s / 0.6 * 1.5707963; l = vec3(dir * sin(f) * u_r, -u_half - bulge * cos(f)); n = normalize(vec3(dir * sin(f) / u_r, -cos(f) / bulge)); }
    else { l = vec3(dir * u_r, mix(-u_half, u_half, (s - 0.6) / 0.4)); n = vec3(dir, 0.0); }
    v_l = vec3(l.xy, l.z); v_n = vec3(n.x, n.y * u_flip, -n.z); v_s = a_cell.y; vec3 g = vec3(l.x, (36.0 + l.y) * u_flip, -(u_rel + l.z)); float d = max(-g.z, 0.0); g.xy += u_bend * d * d; v_p = g; gl_Position = u_vp * vec4(g, 1.0);
}
