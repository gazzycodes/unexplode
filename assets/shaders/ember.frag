in vec2 v_uv; in float v_k; out vec4 o;
#include light
void main() { float a = max(1.0 - dot(v_uv, v_uv), 0.0); o = vec4(fire(a * max(v_k, 0.0)) * 1.6, 0.0); }
