in vec3 a_pos; in vec4 a_col; in float a_x; uniform mat4 u_vp; out vec4 v_c; out float v_x;
void main() { v_c = a_col; v_x = a_x; gl_Position = u_vp * vec4(a_pos, 1.0); }
