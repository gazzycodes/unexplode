in vec2 v_uv; in float v_k; in vec3 v_p; out vec4 o;
#include light
uniform float u_amount;
void main() { float a = (1.0 - v_uv.y) * (1.0 - v_uv.x * v_uv.x) * v_k * u_amount; float d = length(v_p); a *= smoothstep(3.0, 14.0, d) * exp(-d * 0.006); o = vec4(fire(0.75) * a, 0.0); }
