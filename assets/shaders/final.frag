in vec2 v_uv; out vec4 o;
uniform sampler2D u_tex, u_bloom, u_white, u_rays; uniform float u_bloomAmt, u_time, u_fringe, u_flash, u_back, u_aspect, u_dim, u_grey, u_low, u_sweep; uniform vec3 u_flashColor; uniform vec4 u_shock[3]; uniform vec2 u_mid;
vec3 film(vec3 x) { x = x * 0.80; x = x * x / (x + 0.11); return clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0); }
void main() {
    vec2 uv = v_uv; vec2 c = v_uv - u_mid; float away = length(c * vec2(u_aspect, 1.0)); float near_ = min(away, 0.55); float split = u_fringe * near_ * near_ * 0.8; vec2 dir = c;
    for (int i = 0; i < 3; i++) { if (u_shock[i].w <= 0.0) continue; vec2 d = (v_uv - u_shock[i].xy) * vec2(u_aspect, 1.0); float r = length(d) + 1e-4; float e = (r - u_shock[i].z) / 0.06; float g = exp(-e * e) * u_shock[i].w * smoothstep(0.05, 0.22, u_shock[i].z); vec2 w = d / r / vec2(u_aspect, 1.0); uv -= w * g * 0.045; split += abs(g) * 0.010; }
    vec3 col = textureLod(u_tex, uv, 0.0).rgb; if (split > 0.0007) { vec2 k = normalize(dir + 1e-5) * split; col.r = textureLod(u_tex, uv + k, 0.0).r; col.b = textureLod(u_tex, uv - k, 0.0).b; }
    vec3 b = textureLod(u_bloom, uv, 0.0).rgb; col += b * u_bloomAmt; col += textureLod(u_rays, uv, 0.0).rgb * 0.16; col += u_flashColor * u_flash; 
    // running back, the world turns to the cold side of the light, with a front that sweeps out from you
    if (u_back > 0.004) { float q = u_back * smoothstep(u_sweep + 0.10, u_sweep - 0.10, away) ; float lum = dot(col, vec3(0.25, 0.60, 0.15)); vec3 cold = mix(vec3(lum), col.bgr * vec3(0.85, 0.95, 1.1), 0.42) * vec3(0.42, 0.86, 1.45); col = mix(col, cold, q * 0.88); float edge = smoothstep(0.10, 0.0, abs(away - u_sweep)) * u_back * step(u_sweep, 1.3); col += vec3(0.25, 0.8, 1.0) * edge * 0.5; }
    col *= 1.0 - 0.42 * smoothstep(0.35, 1.0, away); col += vec3(1.0, 0.05, 0.02) * u_low * smoothstep(0.35, 0.75, away) * 0.45; col *= u_dim; float g2 = dot(col, vec3(0.3, 0.55, 0.15)); col = mix(vec3(g2), col, 1.12 - u_grey); col = film(max(col, 0.0)); vec3 s1 = sqrt(col), s2 = sqrt(s1); col = max(0.585122381 * s1 + 0.783140355 * s2 - 0.368262736 * sqrt(s2), 0.0);
    ivec2 pix = ivec2(gl_FragCoord.xy) + ivec2(int(u_time * 60.0) * 7, int(u_time * 60.0) * 13); col += (texelFetch(u_white, pix & 63, 0).r - 0.5) * 0.016; o = vec4(col, 1.0);
}
