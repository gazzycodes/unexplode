// ash and embers in the air. They hang on the clock of the world, so they fly backwards with everything else
in vec2 a_corner; in vec4 i_seed; uniform mat4 u_vp; uniform vec3 u_right, u_up; uniform float u_world, u_z, u_streak; out vec2 v_uv; out float v_k;
void main() {
    vec3 p = vec3(i_seed.xy, i_seed.z * 120.0) ; p.x = (p.x - 0.5) * 34.0; p.y = p.y * 30.0; p += vec3(sin(u_world * 0.9 + i_seed.w * 30.0) * 1.2 + u_world * (i_seed.w - 0.5) * 2.0, u_world * (1.0 + 2.5 * i_seed.w), 0.0);
    p.x = mod(p.x + 17.0, 34.0) - 17.0; p.y = mod(p.y, 30.0); float z = mod(p.z - u_z, 120.0) - 6.0; vec3 g = vec3(p.x, p.y, -z); float s = 0.035 + 0.06 * i_seed.w; g += u_right * a_corner.x * s + u_up * a_corner.y * s; g.z -= a_corner.y * u_streak;
    v_uv = a_corner; v_k = (0.4 + 0.6 * sin(u_world * 7.0 + i_seed.w * 90.0)) * smoothstep(114.0, 60.0, z) * smoothstep(-6.0, 6.0, z); gl_Position = u_vp * vec4(g, 1.0);
}
