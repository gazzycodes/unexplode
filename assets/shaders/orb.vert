in vec2 a_corner; uniform mat4 u_vp; uniform vec3 u_right, u_up; uniform vec4 u_at; out vec2 v_uv; out vec3 v_p;
void main() { v_uv = a_corner * 1.5; v_p = u_at.xyz + (u_right * a_corner.x + u_up * a_corner.y) * u_at.w * 1.5; gl_Position = u_vp * vec4(v_p, 1.0); }
