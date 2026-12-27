in vec2 a_cell; uniform mat4 u_vp; uniform vec2 u_bend; uniform float u_z; out vec3 v_p; out vec2 v_w; out vec4 v_s;
void main() { vec3 g = vec3(a_cell.x, 0.0, -a_cell.y); v_w = vec2(a_cell.x, a_cell.y + u_z); float d = max(a_cell.y, 0.0); g.xy += u_bend * d * d; v_p = g; v_s = u_vp * vec4(g, 1.0); gl_Position = v_s; }
