in vec3 rel,nrm,tint;
in vec2 uv;
flat in int mat;
uniform float seconds;
uniform highp sampler2D shade;
uniform mat4 light;
uniform int shadows;
float jitter(vec2 p){
    vec3 p3=fract(vec3(p.xyx)*.1031);
    p3+=dot(p3,p3.yzx+33.33);
    return fract((p3.x+p3.y)*p3.z);
}
float shadow(vec3 n){
    if(shadows==0)return 1.;
    vec3 s=(light*vec4(rel+n*.095,1.)).xyz*.5+.5;
    float edge=max(abs(s.x-.5),abs(s.y-.5));
    if(edge>=.5||s.z>=1.||s.z<=0.)return 1.;
    vec2 texel=1./vec2(textureSize(shade,0));
    float v=0.;
    float z=s.z-(.00025+.00032*(1.-max(0.,dot(n,sun))));
    for(int j=-1;j<=1;j+=2)for(int i=-1;i<=1;i+=2)
        v+=step(z,textureLod(shade,s.xy+vec2(i,j)*texel*.49,0.).r);
    return mix(.25*v,1.,smoothstep(.41,.495,edge));
}
void main(){
    vec3 p=rel+eye,n=normalize(nrm),d=normalize(rel);
    float dist=length(rel.xz),depth=length(rel);
    float fog=smoothstep(.52*fogEnd,fogEnd,dist);
    float mist=1.-exp(-depth*(region==3?.00128:.00092));
    vec3 base=tint;
    float shine=0.,lit=max(0.,dot(n,sun)),ambient=.54+.11*n.y;
    vec3 extra=vec3(0.);
    if(mat==1||mat==2){
        vec3 w=pow(abs(n),vec3(4.));w/=w.x+w.y+w.z;
        vec3 stone=w.x*texture(rocks,p.zy/16.).rgb+w.z*texture(rocks,p.xy/16.).rgb+w.y*texture(rocks,p.xz/16.).rgb;
        vec3 grit=texture(gravel,p.xz/6.).rgb;
        if(mat==1){
            vec3 turf=texture(grass,p.xz/12.).rgb;
            vec3 detail=texture(grass,p.zx/48.).rgb;
            vec3 field=turf*vec3(.80,1.14,.82)*(.58+detail*.95);
            float slope=1.-smoothstep(.47,.83,n.y+.24*(turf.r-.49));
            base=mix(field,stone*.84+vec3(.098,.083,.127),slope);
            base=mix(base,vec3(.89,.92,.98)*(.65+.69*stone.g),
                smoothstep(165.,228.,p.y+55.*(detail.r-.5))*smoothstep(.32,.74,n.y));
        }else{
            float bands=.94+.062*sin(p.y*1.33)+.056*sin(p.y*4.+stone.g*2.)+.06*sin(p.y*.37);
            base=tint*(.52+stone.r*.92+grit.g*.17)*bands;
            base=mix(base,vec3(.91,.72,.48)*(.63+grit.r*.78),smoothstep(.8,.99,n.y)*.66);
        }
        base*=mix(.58,1.,smoothstep(-3.2,-1.,p.y));
    }else if(mat==3){
        base*=texture(asphalt,uv/6.).rgb*2.76+.14;
    }else if(mat==4||mat==9){
        vec2 scale=(mat==4)?vec2(1.65,3.35):vec2(3.2,3.35);
        vec2 st=uv/scale,cell=fract(st);
        float r=jitter(floor(st)+floor(tint.r*200.));
        vec2 gap=min(cell,1.-cell);
        vec2 border=(mat==4)?vec2(.036,.055):vec2(.18,.14);
        vec2 aa=min(fwidth(st),vec2(.2))+.001;
        vec2 inside=smoothstep(border-aa*.5,border+aa*.5,gap);
        vec3 skyRef=skyAt(reflect(d,n));
        vec3 window=tint*(.28+r*.31)+skyRef*(.25+pow(1.-abs(dot(d,n)),3.)*.5);
        window*=.72+.28*smoothstep(.12,.18,cell.y);
        if(region==3&&r>.91)window=mix(window,vec3(1.,.82,.49),.54);
        vec3 frame=(mat==4)?tint*.58:vec3(.7,.67,.58)*(.66+texture(concrete,uv*.25).rgb*.46);
        float glass=inside.x*inside.y;
        base=mix(frame,window,glass);ambient+=glass*.14;shine=.16*glass;
    }else if(mat==5||mat==6){
        float rate=(mat==6)?4.2:1.95;
        float wave=fract(uv.x*rate);
        float ribs=(.83+.16*smoothstep(.16,.26,wave)+.13*smoothstep(.6,.69,wave)-.23*smoothstep(.72,.8,wave));
        base*=mix(ribs,.95,smoothstep(.17,.8,fwidth(uv.x*rate)));
        base*=.68+.43*texture(concrete,uv*.28).rgb;
        shine=.19;
    }else if(mat==7){
        vec2 t=p.xz/24.;
        vec2 ripples=texture(gravel,t+seconds*vec2(.023,.01)).rg+
            texture(gravel,t.yx*2.-seconds*.021).gr-vec2(.85);
        vec3 normal=normalize(vec3(ripples.x*.31,1.,ripples.y*.4));
        vec3 r=reflect(d,normal);
        float fresnel=pow(1.-abs(dot(normal,d)),3.);
        vec3 skyRef=skyAt(r);
        base=mix(tint,skyRef,.18+.71*fresnel);
        ambient=.84;lit=.24;
        extra=vec3(1.,.89,.66)*1.6*pow(max(dot(r,sun),0.),320.);
    }else if(mat==8||mat==11){
        float b=shrub(uv,mat==8);
        if(b<0.) discard;
        base*=.22+uv.y*.62+texture(grass,uv*2.).r;
        lit=.3+.39*uv.y;ambient=.48;
    }else if(mat==10){
        vec3 c=texture(concrete,uv/6.).rgb;
        base*=vec3(.47)+.69*c;
    }
    float lightAmount=shadow(n);
    vec3 sunlight=(region==2)?vec3(1.34,.88,.54):vec3(1.05,.98,.84);
    vec3 color=base*(ambient*vec3(.81,.91,1.06)+lightAmount*lit*sunlight*.65);
    color+=lightAmount*(extra+shine*pow(max(0.,dot(reflect(d,n),sun)),54.)*sunlight);
    color=mix(color,haze,mist*.79);
    if(fog>.0)color=mix(color,distanceColor(d),fog);
    frag=vec4(color,1.);
}
