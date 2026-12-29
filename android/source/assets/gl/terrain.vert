#version 300 es
layout(location=0) in vec3 point;
layout(location=1) in vec3 normal;
layout(location=2) in vec4 info;
layout(location=3) in vec2 tex;
uniform vec3 origin;
uniform mat4 vp;
out vec3 rel,nrm,tint;
out vec2 uv;
flat out int mat;
void main(){
    rel=point+origin;
    nrm=normal;tint=info.xyz;
    mat=int(info.w*255.+.5);uv=tex;
    gl_Position=vp*vec4(rel,1.);
}
