in vec2 a_position; uniform mat4 u_inv; out vec3 v_d;
void main() { gl_Position = vec4(a_position, 0.99999, 1.0); vec4 p = u_inv * vec4(a_position, 1.0, 1.0); vec4 q = u_inv * vec4(a_position, -1.0, 1.0); v_d = p.xyz / p.w - q.xyz / q.w; }
