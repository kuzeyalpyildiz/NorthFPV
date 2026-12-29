in vec3 rel,nrm,tint;
in vec2 uv;
flat in int mat;
uniform float plane;
void main(){
    vec3 p=rel+eye;
    if(p.y<plane+.048||mat==7)discard;
    float dist=length(rel);
    vec3 n=normalize(nrm);
    vec3 c=tint;
    if(mat==8||mat==11){
        if(shrub(uv,mat==8)<0.)discard;
        c*=.52+uv.y*.61;
    }
    if(mat==1)c=mix(texture(rocks,p.xy/16.).rgb,texture(grass,p.xz/17.).rgb,smoothstep(.43,.86,n.y))*.73;
    if(mat==2)c*=.6+.85*texture(rocks,p.zy/18.).g;
    if(mat==4||mat==9){
        vec2 tiles=fract(uv/vec2(1.65,3.35));
        c=mix(c*.62,c+.16,step(.06,tiles.x)*step(.095,tiles.y));
    }
    if(weather==5&&mat==1)c=mix(c,vec3(.83,.9,.99),smoothstep(.33,.93,n.y)*.84);
    vec3 light=weather>=2?vec3(.26,.29,.32):weather==1?vec3(1.30,.69,.34):vec3(.85,.79,.69);
    c*=vec3(.39,.46,.56)+max(dot(n,sun),0.)*light;
    frag=vec4(mix(c,airTint(),1.-exp(-dist*(weather>=2?.005:.0018))),1.-smoothstep(350.,610.,dist));
}
