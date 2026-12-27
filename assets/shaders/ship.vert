in vec3 a_pos; in vec3 a_nor; in float a_mat; uniform mat4 u_vp, u_model; out vec3 v_p, v_n; flat out float v_m; out vec3 v_l;
void main() { vec4 p = u_model * vec4(a_pos, 1.0); v_p = p.xyz; v_n = mat3(u_model) * a_nor; v_m = a_mat; v_l = a_pos; gl_Position = u_vp * p; }
