in vec4 v_box; in vec4 v_fill; in vec4 v_line; flat in vec4 v_style; out vec4 o;
void main() {
    // a corner above 0 is round; below 0, two opposite corners are cut off
    float c0 = max(v_style.x, 0.0), cut = max(-v_style.x, 0.0); vec2 q = abs(v_box.xy) - v_box.zw + c0;
    float d = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - c0; if (cut > 0.0) { float side = v_box.x * v_box.y; vec2 m = abs(v_box.xy) - v_box.zw; if (side < 0.0) d = max(d, (m.x + m.y + cut) * 0.7071); }
    float in1 = 1.0 - smoothstep(-0.75, 0.75, d);
    float line = v_style.y > 0.0 ? 1.0 - smoothstep(-0.75, 0.75, abs(d + v_style.y * 0.5) - v_style.y * 0.5) : 0.0;
    float glow = v_style.z > 0.0 ? exp(-max(d, 0.0) / v_style.z * 2.6) * step(0.0, d) * v_line.a * 0.42 : 0.0;
    vec4 f = v_fill;
    f.rgb += v_style.w * smoothstep(-1.0, 1.0, v_box.y / v_box.w) * 0.16;
    vec4 c = vec4(f.rgb * f.a, f.a) * in1;
    c = mix(c, vec4(v_line.rgb, 1.0), line * v_line.a);
    c += vec4(v_line.rgb * glow, 0.0);
    o = c;
}
