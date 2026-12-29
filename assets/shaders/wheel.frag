// the light of a turbine: what burns in its middle, and what its tips draw behind them, so that you see which way it turns
in vec2 v_uv; out vec4 o;
#include light
uniform sampler2D u_noise; uniform float u_turn, u_way, u_age, u_power; uniform vec3 u_color;      // way: +1 or -1, as it turns right now, 0 when it stands
void main() {
    float r = length(v_uv) * 15.0; if (r > 14.6) discard; float a = atan(v_uv.y, v_uv.x) - u_turn; float k = fract(-a * u_way / 1.5707963);          // 0 at a blade, growing behind it
    float n = textureLod(u_noise, vec2(r * 0.05, k * 0.35 - u_age * 0.2), 0.0).g; float tip = exp(-pow((r - 13.45) * 2.6, 2.0)) * exp(-k * 3.2) * 1.3 + exp(-pow((r - 11.0) * 0.9, 2.0)) * exp(-k * 7.0) * 0.28 * (0.4 + n); tip *= abs(u_way);
    float t = atan(v_uv.y, v_uv.x) / 6.2831853; float f = textureLod(u_noise, vec2(t * 3.0 + u_age * 0.15, r * 0.12 - u_age * 0.5), 0.0).g; float ring = exp(-pow((r - 1.45) * 4.5, 2.0)) * (0.9 + 0.8 * f); float core = exp(-r * r * 0.55) * 0.9 + smoothstep(3.6, 1.4, r) * smoothstep(0.35, 0.8, f) * 0.6;
    // the hub: a smooth disc of dark steel, bolted, with fire in it
    float w = fwidth(r) + 0.01; float disc = 1.0 - smoothstep(2.75 - w, 2.75 + w, r); float g = fract((atan(v_uv.y, v_uv.x) - u_turn) / 6.2831853 * 12.0); float bolt = 1.0 - smoothstep(0.13, 0.13 + w, length(vec2((g - 0.5) * r * 0.5236, r - 2.25))); float rim = 1.0 - smoothstep(0.09, 0.09 + w, abs(r - 2.66)); vec3 steel = (u_amb * 0.05 + u_top * 0.04 * (0.6 + 0.4 * v_uv.y / max(length(v_uv), 1e-3))) * (0.7 + 0.5 * smoothstep(1.7, 2.7, r)); vec3 hub = steel * disc + u_color * (bolt * 0.9 + rim * 1.2) * disc;
    o = vec4(hub * u_power + (u_color * (tip + ring) + mix(u_color, vec3(1.0), 0.35) * core) * u_power, disc * u_power);
}
