// the doorway under it: barred by a curtain of light while the way is shut, clear when it is open
in vec2 v_uv; out vec4 o; uniform vec3 u_color; uniform float u_shut, u_time, u_power; uniform vec2 u_size;
void main() {
    vec2 p = v_uv * u_size; vec2 e = u_size - abs(p); float edge = exp(-min(e.x, e.y) * 1.1) * 0.55; float bar = abs(fract((p.y + abs(p.x) * 0.55) * 0.30 - u_time * 0.8) - 0.5) * 2.0; float w = fwidth(p.y) * 0.6 + 0.10; float v = smoothstep(0.62 - w, 0.62 + w, bar); float line = 0.75 + 0.25 * sin(p.y * 16.0);
    float a = edge * (0.20 + 0.80 * u_shut) + u_shut * (0.05 + 0.20 * v * line); o = vec4(u_color * a * u_power, 0.0);
}
