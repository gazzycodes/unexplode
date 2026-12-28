// a flat thing of light that faces you: the ring that closes, or the star of a shard
in vec2 a_corner; uniform mat4 u_vp; uniform vec3 u_right, u_up; uniform vec4 u_at; out vec2 v_uv;
void main() { v_uv = a_corner; vec3 g = u_at.xyz + (u_right * a_corner.x + u_up * a_corner.y) * u_at.w; gl_Position = u_vp * vec4(g, 1.0); }
