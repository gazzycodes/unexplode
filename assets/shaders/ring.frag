in vec2 v_uv; out vec4 o; uniform vec3 u_color; uniform float u_wide, u_star, u_spin, u_soft;      // wide: how thick, against its size
void main() {
    float r = length(v_uv); float a = 0.0;
    if (u_star > 0.5) { float c = cos(u_spin), s = sin(u_spin); vec2 q = abs(vec2(v_uv.x * c - v_uv.y * s, v_uv.x * s + v_uv.y * c)); float arm = max(0.0, 1.0 - r); a = 0.030 / (0.012 + q.x * q.y * 9.0 + r * r * 0.35) * arm * arm * 0.55 + exp(-r * r * 26.0) * 1.6; }
    else { float e = (r - 0.90) / u_wide; a = exp(-e * e) + u_soft * smoothstep(0.90, 0.35, r) * step(r, 0.90) * 0.0; float t = atan(v_uv.y, v_uv.x); a *= 0.82 + 0.18 * sin(t * 24.0 + u_spin * 6.0); if (r < 0.90) a += u_soft * r * r * 0.35; }
    o = vec4(u_color * a, 0.0);
}
