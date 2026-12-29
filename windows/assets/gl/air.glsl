#version 300 es
precision highp float;
precision highp int;
uniform sampler2D sky,grass,rocks,asphalt,concrete,gravel;
uniform int region;
uniform vec3 eye,sun,haze;
uniform float offset,fogEnd;
out vec4 frag;
vec3 skyAt(vec3 d){
    float u=atan(d.x,-d.z+.000001)*.159154943+offset;
    float v=.5-asin(clamp(d.y,0.,1.))*.318309886;
    vec3 c=textureLod(sky,vec2(u,v),0.).rgb;
    float s=max(0.,dot(d,sun));
    return mix(haze,c,smoothstep(-.014,.18,d.y))+.13*pow(s,88.)+.23*pow(s,2000.);
}
vec3 distanceColor(vec3 d) {
    if(d.y>=0.)return skyAt(d);
    vec2 p=eye.xz+d.xz*max(eye.y,0.)/max(.0001,-d.y);
    vec3 g=textureLod(grass,p/768.,3.).rgb;
    if(region==0)g=mix(g,vec3(.22,.4,.42),.22);
    else if(region==1)g=g*.63+vec3(.48,.27,.15);
    else{
        vec2 b=abs(fract(p/192.+.5)-.5);
        float street=smoothstep(.035,.07,min(b.x,b.y));
        g=vec3(.37,.39,.41)+.3*g*street;
        if(region==2&&abs(mod(p.x+399.,1152.)-576.)<108.)g=vec3(.12,.34,.44);
    }
    return mix(haze,g,smoothstep(.04,.7,-d.y)*.73);
}
float shrub(vec2 p, bool pine){
    float y=p.y,x=abs(p.x-.5)*2.;
    float noise=textureLod(grass,p*vec2(1.9,3.2),1.8).r-.45;
    float b=pine?min(.86,(1.-y)*1.18)-.18*fract(y*7.+x*.65):
        .79*sqrt(max(0.,1.-pow(abs((y-.59)*2.5),2.)));
    if(y<.17)b=.02;
    return b-x+noise*(pine?.58:.85);
}
