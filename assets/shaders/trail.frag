in vec4 v_c; in float v_x; out vec4 o;
void main() { float k = 1.0 - v_x * v_x; o = vec4(v_c.rgb * v_c.a * k * k + vec3(v_c.a) * pow(max(k, 0.0), 14.0) * 0.5, 0.0); }
