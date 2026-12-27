in vec2 v_uv; flat in vec4 v_s; in vec3 v_p; out vec4 o;
#include light
uniform sampler2D u_noise;
void main() {
    float near = floor(v_s.w * 0.5) / 63.0, dust = v_s.w - 2.0 * floor(v_s.w * 0.5); float t = v_s.y, q = v_s.z; float r = dot(v_uv, v_uv);
    vec4 n = textureLod(u_noise, v_uv * 0.17 + vec2(v_s.x * 7.3, v_s.x * 3.1 - t * 0.03), 1.0); float body = n.r * 0.65 + n.g * 0.35; float a = smoothstep(1.0, 0.15, sqrt(r) + (body - 0.45) * 1.15);
    float heat = (1.0 - dust) * exp(-t * 1.9) * (0.25 + 2.0 * body * body) * a * 1.5; vec3 smoke = mix(u_amb * 0.16 + u_low * 0.03, u_low * 0.38 + u_amb * 0.3, dust * 0.7 + 0.15 * body); smoke += u_sun * 0.05 * smoothstep(0.2, 1.0, v_uv.y * 0.5 + 0.5) * body;
    float alpha = a * (1.0 - q) * min(1.0, t * 9.0) * mix(0.80, 0.45, dust) * near; vec3 c = veil(smoke, v_p) * alpha + fire(min(heat * 1.25, 1.5)) * near * (1.0 - q) * 1.3; o = vec4(c, alpha * (1.0 - 0.6 * min(heat, 1.0)));
}
