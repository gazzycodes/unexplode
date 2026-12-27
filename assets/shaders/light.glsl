uniform vec3 u_top, u_low, u_sun, u_amb, u_hot, u_neon; uniform float u_back, u_time, u_tint; uniform vec4 u_blast[4];
float hash(vec2 p) { vec3 q = fract(vec3(p.xyx) * 0.1031); q += dot(q, q.yzx + 33.33); return fract((q.x + q.y) * q.z); }
// the sun stands low at the end of the street: everything is seen against it
const vec3 SUN = vec3(0.0, 0.105, -0.9945);
vec3 sky(vec3 d) { float h = clamp(d.y, 0.0, 1.0); vec3 c = mix(u_low, u_top, 1.0 - exp(-h * 3.2)); float s = max(dot(d, SUN), 0.0); c += u_sun * (0.05 * pow(s, 5.0) + 0.16 * pow(s, 40.0)); return c; }
vec3 veil(vec3 c, vec3 p) { float d = length(p); float m = 1.0 - exp(-d * d * 0.0000100 - d * 0.0006); return mix(c, u_low + u_sun * 0.10 * pow(max(dot(p / d, SUN), 0.0), 6.0), m); }
// fire is orange while time runs on and electric blue while it runs back
vec3 fire(float k) { vec3 a = vec3(1.0, 0.20, 0.022) * k * 1.5 + vec3(1.0, 0.50, 0.10) * k * k * 1.2 + vec3(0.7, 0.7, 0.5) * k * k * k * k * 0.5, b = vec3(0.03, 0.34, 1.0) * k * 1.5 + vec3(0.16, 0.80, 1.0) * k * k * 1.2 + vec3(0.8) * k * k * k * k * 0.5; vec3 f = mix(a, b, u_back);
    // 1: what does not obey your finger burns violet, whichever way time runs. 2: you, when nothing can stop you
    if (u_tint > 1.5) f = vec3(1.0, 0.52, 0.06) * k * 1.5 + vec3(1.0, 0.85, 0.35) * k * k * 1.3 + vec3(1.0, 0.95, 0.8) * k * k * k * k; else if (u_tint > 0.5) f = vec3(0.42, 0.0, 1.0) * k * 1.5 + vec3(0.95, 0.16, 1.0) * k * k * 1.1 + vec3(0.9, 0.7, 1.0) * k * k * k * k * 0.6;
    return f; }
