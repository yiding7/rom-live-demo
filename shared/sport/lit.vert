#version 300 es
layout(location=0) in vec3 pos;
layout(location=1) in vec3 n;
layout(location=2) in vec3 skin;
uniform highp int material;
uniform mat4 transform, model;
uniform vec3 eye;
out vec3 N, V, local;
out float depth;
void main() {
    gl_Position=transform*vec4(pos,1.);
    local=material==3?skin:pos;
    // Rigid transforms with per-axis stretch. Correct the normals on ellipsoids.
    mat3 m=mat3(model);
    vec3 squared=vec3(dot(m[0],m[0]),dot(m[1],m[1]),dot(m[2],m[2]));
    N=normalize(m*(n/max(squared,vec3(0.000001))));
    V=eye-(model*vec4(pos,1.)).xyz;
    depth=gl_Position.w;
}
