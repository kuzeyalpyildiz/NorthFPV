in vec3 rel,nrm,tint;
in vec2 uv;
flat in int mat;

uniform highp sampler2D shade;
uniform mat4 light;
uniform int shadows,reflectionMode;
uniform sampler2D mirrorView;
vec3 mirrorColor(vec3 fallback,vec2 delta){
    vec2 q=gl_FragCoord.xy/screenSize+delta;
    vec4 ref=texture(mirrorView,q);
    float edge=max(abs(q.x-.5),abs(q.y-.5));
    return mix(fallback,ref.rgb,ref.a*(1.-smoothstep(.47,.5,edge)));
}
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
    float density=weather==2?.0105:weather==3?.0019:weather==4?.00455:weather==5?.0054:weather==1?.0015:.001;
    float mist=1.-exp(-depth*density*(.73+.45*exp(-max(0.,p.y)*.011)));
    vec3 geo=n;
    bool solidSurface=mat==1||mat==2||mat==3||mat==10;
    if(quality>0&&solidSurface&&depth<160.){
        vec2 at=p.xz/3.6+vec2(p.y*.113);
        float h=texture(gravel,at).r;
        vec2 slopes=vec2(h-texture(gravel,at+vec2(.002,0.)).r,h-texture(gravel,at+vec2(0.,.002)).r);
        n=normalize(n+vec3(slopes.x,0.,slopes.y)*(.84-.76*smoothstep(5.,145.,depth)));
    }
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
            vec3 field=turf*vec3(.78,.95,.78)*(.57+detail*.91);
            field=mix(field,field*vec3(.67,.88,.92),smoothstep(.25,.63,grit.r)*.5);
            field*=.86+.3*texture(grass,p.xz/97.3).r;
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
        base*=texture(asphalt,uv/6.).rgb*2.17+.10;
        base*=.85+texture(gravel,p.xz/28.).g*.32;
        if(region==3){
            vec2 tire=abs(mod(p.xz+96.,192.)-96.);
            float wear=min(abs(tire.x-4.4),abs(tire.y-4.4));
            base*=.84+.16*smoothstep(.2,.95,wear);
        }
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
        float shades=step(.61,r)*step(cell.y,.19+.56*r);
        window=mix(window,window*.52,shades);
        window*=.78+.21*smoothstep(.0,3.6,p.y)+.11*cell.y;
        if(region==3&&r>(weather==1?.76:.966))window=mix(window,vec3(1.,.78,.41),.82);
        if(quality==2)window+=vec3(.10,.11,.14)*smoothstep(.89,.93,cell.y);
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
        vec2 t=p.xz/27.;
        float calm=1.-smoothstep(30.,250.,depth);
        vec2 ripples=texture(gravel,t+seconds*vec2(.023,.01)).rg+
            texture(gravel,t.yx*2.-seconds*.021).gr-vec2(.925);
        vec2 swell=texture(gravel,p.xz/73.+seconds*vec2(-.009,.006)).gr-.45;
        vec2 incline=clamp(ripples*.135+swell*.15,vec2(-.12),vec2(.12))*(.28+calm);
        vec3 normal=normalize(vec3(incline.x,1.,incline.y));
        vec3 r=reflect(d,normal);
        float fresnel=pow(1.-abs(dot(normal,d)),3.);
        vec3 skyRef=skyAt(r);
        if(reflectionMode==1)skyRef=mirrorColor(skyRef,incline*.28);
        base=mix(tint*vec3(.41,.58,.66),skyRef,.19+.75*fresnel);
        ambient=.84;lit=.24;
        extra=vec3(1.,.89,.66)*1.6*pow(max(dot(r,sun),0.),320.);
    }else if(mat==8||mat==11){
        float b=shrub(uv,mat==8);
        if(b<0.) discard;
        float leaf=texture(grass,uv*1.43).g;
        base*=.18+uv.y*.88+leaf*.86;
        base+=vec3(.06,.085,.018)*pow(max(0.,dot(d,sun)),5.)*leaf;
        if(weather==5)base=mix(base,vec3(.89,.93,.98),smoothstep(.36,.61,leaf)*uv.y);
        lit=.3+.39*uv.y;ambient=.48;
    }else if(mat==12||mat==13||mat==16){
        // World-space stains stay continuous across stacked slabs and separate braces.
        vec2 plane=abs(geo.y)>.7?p.xz:(abs(geo.x)>.7?p.zy:p.xy);
        vec3 stain=texture(concrete,plane*.16).rgb;
        vec3 grit=texture(gravel,plane*.064).rgb;
        float weathering=.68+stain.r*.5+grit.g*.15;
        base*=weathering;
        if(mat==12){
            vec2 tile=fract(plane/vec2(3.,2.));
            float seam=min(min(tile.x,1.-tile.x),min(tile.y,1.-tile.y));
            float bolt=length(abs(tile-.5)-vec2(.42,.38));
            base*=.86+.14*smoothstep(.001,.008,seam);
            base*=.72+.28*smoothstep(.005,.013,bolt);
            base*=.69+.31*smoothstep(.0,2.6,p.y);
        }else if(mat==13){
            float oxide=smoothstep(.48,.77,stain.g+grit.r*.21);
            base=mix(base,base*vec3(.65,.49,.44),oxide*.8);
            shine=.28;
        }else{
            vec2 wall=plane*vec2(2.,5.);
            wall.x+=.5*mod(floor(wall.y),2.);
            vec2 f=fract(wall);
            base*=.86+.22*jitter(floor(wall));
            float mortar=1.-smoothstep(.015,.068,min(f.x,f.y));
            base=mix(base,vec3(.59,.53,.45),mortar*(1.-smoothstep(12.,55.,depth)));
        }
    }else if(mat==15){
        float stripe=fract((uv.x+uv.y*.73)*1.32);
        base=mix(vec3(.055,.068,.083),tint,smoothstep(.48,.52,stripe));
    }else if(mat==10){
        vec3 c=texture(concrete,uv/6.).rgb;
        base*=vec3(.47)+.69*c;
    }
    float lightAmount=shadow(geo);
    bool wet=weather==4;
    bool cloud=weather>=2;
    vec3 sunlight=weather==1?vec3(1.65,.89,.44):region==2?vec3(1.34,.88,.54):vec3(1.14,1.05,.91);
    if(cloud)sunlight=vec3(.32,.33,.36);
    if(weather==5&&solidSurface)base=mix(base,vec3(.87,.922,.97),smoothstep(.40,.87,n.y)*(.5+.47*texture(gravel,p.xz*.13).r));
    if(wet&&solidSurface){
        float mask=smoothstep(.3,.54,texture(gravel,p.xz/14.).g)*smoothstep(.66,.96,geo.y);
        float edge=pow(1.-abs(dot(n,d)),3.);
        base*=.62;
        vec3 refl=skyAt(reflect(d,normalize(mix(geo,n,.36))));
        if(abs(p.y)<.17&&(reflectionMode==2||region==2&&reflectionMode==1)&&mat==3){
            if(reflectionMode==2)refl=mirrorColor(refl,n.xz*.052);
            mask=max(.33,mask);
        }
        extra+=refl*mask*(.14+.69*edge);
        shine+=mask;
    }
    vec3 hemi=mix(vec3(.38,.34,.32),vec3(.79,.92,1.08),geo.y*.43+.55);
    if(weather==1)hemi*=vec3(.87,.88,1.08);
    if(wet)hemi*=.79;
    if(mat==4||mat==9)hemi+=vec3(.13);
    vec3 color=base*(ambient*hemi+lightAmount*lit*sunlight*.76);
    color+=lightAmount*(extra+shine*pow(max(0.,dot(reflect(d,n),sun)),54.)*sunlight);
    if(!cloud)color+=sunlight*pow(max(dot(d,sun),0.),9.)*.24*(mist+.06);
    if(mat==14)color=mix(tint*1.19,vec3(1.),.14);
    if(region>=4&&geo.y<-.7&&mat!=14)color+=base*.16;
    color=mix(color,airTint(),mist*(cloud?.99:.87));
    color=mix(color,distanceColor(d),fog);
    frag=vec4(finishLight(color,depth),1.);
}
