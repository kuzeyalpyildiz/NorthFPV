#version 300 es
uniform mat3 basis;
uniform vec2 extent;
out vec3 ray;
void main(){
    vec2 p=vec2((gl_VertexID==1)?3.:-1., (gl_VertexID==2)?3.:-1.);
    ray=basis*vec3(p*extent,-1.);
    gl_Position=vec4(p,1.,1.);
}
