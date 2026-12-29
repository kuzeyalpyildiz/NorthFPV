#version 300 es
precision highp float;
precision highp int;
uniform sampler2D sky,grass,rocks,asphalt,concrete,gravel;
uniform int region;
uniform vec3 eye,sun,haze;
uniform float offset,fogEnd;
uniform int weather,quality;
uniform float seconds;
uniform vec2 screenSize;
out vec4 frag;
float hash21(vec2 p){
    vec3 q=fract(p.xyx*vec3(.1031,.1099,.0973));
    q+=dot(q,q.yzx+33.33);
    return fract((q.x+q.y)*q.z);
}
vec3 airTint(){
    if(weather==1)return vec3(.99,.656,.417);
    if(weather==2)return vec3(.699,.766,.798);
    if(weather==3)return vec3(.55,.627,.72);
    if(weather==4)return vec3(.402,.491,.583);
    if(weather==5)return vec3(.722,.792,.87);
    return haze;
}
float drops(vec2 pos,float layer){
    bool snow=weather==5;
    float rate=snow?.16:2.5;
    vec2 st=pos;
    st.x+=st.y*(snow?.19:.24);
    st.y+=seconds*rate*(.6+layer*.27);
    if(snow)st.x+=.023*sin(seconds*1.65+st.y*6.+layer);
    st*=snow?vec2(22.,17.)*layer:vec2(113.,8.)*layer;
    float speed=hash21(vec2(floor(st.x),layer));
    st.y+=speed*(71.+seconds*(snow?.65:6.));
    vec2 cell=floor(st);
    float id=hash21(cell+layer*15.);
    vec2 local=fract(st)-.5;
    local.x+=.66*(hash21(cell+49.)-.5);
    if(snow)return smoothstep(.53,.8,id)*(1.-smoothstep(.012,.052,length(local)))*.55;
    return smoothstep(.78,.99,id)*(1.-smoothstep(.008,.087,abs(local.x)))*(1.-smoothstep(.04,.32,abs(local.y)))*.32;
}
vec3 finishLight(vec3 col,float depth){
    vec2 uv=gl_FragCoord.xy/screenSize;
    if(weather>=4){
        vec2 p=gl_FragCoord.xy/screenSize.y;
        float streak=drops(p,1.)+drops(p,1.6);
        if(quality==2)streak+=drops(p,2.35);
        col=mix(col,vec3(.94,.967,1.),min(.72,streak)*smoothstep(.25,4.,depth));
    }
    col=clamp(col,0.,1.45);
    col=col*(1.13-.16*col)+.024*col;
    col*=1.-.10*dot(uv-.5,uv-.5);
    return col;
}
vec3 skyAt(vec3 d){
    float u=atan(d.x,-d.z+.000001)*.159154943+offset;
    float v=.5-asin(clamp(d.y,0.,1.))*.318309886;
    vec3 c=textureLod(sky,vec2(u,v),0.).rgb;
    float s=max(0.,dot(d,sun));
    if(weather==1){
        c=mix(c*vec3(1.25,.91,.82),vec3(.25,.39,.59),.44*smoothstep(.12,.87,d.y));
        c+=vec3(1.,.48,.12)*(.7*pow(s,23.)+.8*pow(s,270.));
    }
    if(weather>=2){
        float cloud=textureLod(sky,vec2(u+seconds*.0012,v),1.).g;
        c=mix(airTint(),vec3(.20,.275,.375)+.47*cloud,.84);
        if(weather==2||weather==5)c+=.19;
        if(weather==4)c*=.65;
        return mix(airTint(),c,smoothstep(.012,.45,d.y));
    }
    return mix(airTint(),c,smoothstep(-.014,.18,d.y))+vec3(1.,.85,.62)*(.17*pow(s,55.)+.46*pow(s,2000.));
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
    return mix(airTint(),g,smoothstep(.04,.7,-d.y)*(weather>=2?.06:.64));
}
float shrub(vec2 p, bool pine){
    float y=p.y,x=abs(p.x-.5)*2.;
    float noise=textureLod(grass,p*vec2(1.9,3.2),1.8).r-.45;
    float leaf=textureLod(rocks,p*vec2(.48,.81),1.1).g-.42;
    noise+=leaf*.51+.061*sin(y*126.+sin(x*27.)*1.95);
    float b=pine?min(.88,(1.-y)*1.18)-.19*fract(y*10.+x*.46):
        .79*sqrt(max(0.,1.-pow(abs((y-.59)*2.5),2.)));
    if(y<.17)b=.02;
    return b-x+noise*(pine?.58:.85);
}
