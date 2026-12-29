// A single, seeded alpine training ground. Geometry is built locally, with no downloads.
const T=THREE, C=T.Color;
function rng(seed){return ()=>((seed=(Math.imul(seed,1664525)+1013904223)>>>0)/4294967296)}
function makeWorld(scene,renderer,quality){
  let random=rng(817),between=(a,b)=>mix(a,b,random()),pick=arr=>arr[Math.floor(random()*arr.length)];
  const world={water:-2.6,turbines:[]},buckets=new Map();
  const key=(x,z)=>Math.floor(x/20)*200+Math.floor(z/20);
  function collider(x,y,z,rx,ry,rz,round=false){
    rx+=.135;ry+=.135;rz+=.135;
    const obstacle={x,y,z,rx,ry,rz,round};
    for(let a=Math.floor((x-rx)/20);a<=Math.floor((x+rx)/20);a++)
      for(let b=Math.floor((z-rz)/20);b<=Math.floor((z+rz)/20);b++){
        let id=a*200+b;if(!buckets.has(id))buckets.set(id,[]);buckets.get(id).push(obstacle);
      }
  }
  world.hit=pos=>{
    for(let wheel of world.turbines){
      const p=wheel.position,dx=pos.x-p.x,dy=pos.y-p.y;
      if(Math.abs(pos.z-p.z)>.6||dx*dx+dy*dy>wheel.userData.radius**2)continue;
      for(let j=0;j<3;j++){
        let angle=wheel.rotation.z+j*2*Math.PI/3;
        if(Math.abs(Math.cos(angle)*dx+Math.sin(angle)*dy)<.71 && dy*Math.cos(angle)-dx*Math.sin(angle)>0)return true;
      }
    }
    let list=buckets.get(key(pos.x,pos.z));if(!list)return false;
    for(let o of list){
      if(Math.abs(pos.y-o.y)>o.ry)continue;
      let x=pos.x-o.x,z=pos.z-o.z;
      if(o.round?x*x+z*z<o.rx*o.rx:(Math.abs(x)<o.rx&&Math.abs(z)<o.rz))return true;
    }
    return false;
  };
  const haze=0xc1e1f2;
  scene.background=new C(haze);scene.fog=new T.FogExp2(haze,.00179);
  let hemi=new T.HemisphereLight(0xe1f1ff,0x918e77,1.52);scene.add(hemi);
  let sun=new T.DirectionalLight(0xffedd1,2.62);sun.position.set(140,195,85);scene.add(sun,sun.target);
  sun.castShadow=true;Object.assign(sun.shadow.camera,{left:-142,right:142,bottom:-142,top:142,near:1,far:560});
  sun.shadow.camera.updateProjectionMatrix();sun.shadow.mapSize.set(2048,2048);sun.shadow.bias=-.00024;sun.shadow.normalBias=.068;
  renderer.shadowMap.enabled=quality!=='low';renderer.shadowMap.type=T.PCFShadowMap;renderer.shadowMap.autoUpdate=false;renderer.shadowMap.needsUpdate=true;
  // Sky and cloud bands stay at optical infinity.
  let sky=new T.Mesh(new T.SphereGeometry(1500,32,18),new T.ShaderMaterial({
    depthWrite:false,side:T.BackSide,vertexShader:`varying vec3 rd;
    void main(){rd=position;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);}`,
    fragmentShader:`varying vec3 rd;
    float hash(vec2 p){p=fract(p*vec2(.1031,.11369));p+=dot(p,p.yx+19.19);return fract((p.x+p.y)*p.x);}
    float noise(vec2 p){vec2 a=floor(p),f=fract(p);f=f*f*(3.-2.*f);
    return mix(mix(hash(a),hash(a+vec2(1,0)),f.x),mix(hash(a+vec2(0,1)),hash(a+1.),f.x),f.y);}
    void main(){vec3 d=normalize(rd);float y=max(d.y,0.);
    vec3 clr=mix(vec3(.78,.897,.956),vec3(.17,.57,.866),smoothstep(0.,.42,y));
    clr=mix(clr,vec3(.065,.268,.62),smoothstep(.23,1.,y));
    vec2 p=d.xz*2.8/(y+.02);
    float c=noise(p)*.52+noise(p*2.55)*.27+noise(p*6.1)*.14+noise(p*16.1)*.07;
    clr=mix(clr,vec3(1.,.993,.98),.83*smoothstep(.54,.73,c)*smoothstep(.03,.29,y));
    float h=max(0.,dot(d,normalize(vec3(.72,1.,.436))));
    clr+=vec3(.3,.26,.17)*pow(h,14.)+vec3(.72)*smoothstep(.9993,.9996,h);
    gl_FragColor=vec4(clr,1.);}`
  }));sky.renderOrder=-1;scene.add(sky);world.sky=sky;
  const batches=new Map(),mat=new T.MeshLambertMaterial({flatShading:true}),base=new T.Object3D();
  function batch(tag,geo,x,y,z,sx,sy,sz,color,ax=0,ay=0,az=0){
    if(!batches.has(tag))batches.set(tag,{geo:geo(),data:[]});
    base.position.set(x,y,z);base.scale.set(sx,sy,sz);base.rotation.set(ax,ay,az);base.updateMatrix();
    batches.get(tag).data.push([base.matrix.clone(),color]);
  }
  function box(x,y,z,w,h,l,col,solid=false,ax=0,ay=0,az=0){
    batch('box',()=>new T.BoxGeometry(),x,y,z,w,h,l,col,ax,ay,az);
    if(solid)collider(x,y,z,w/2,h/2,l/2);
  }
  function pole(x,y,z,r,h,col,solid=false,ax=0,az=0){
    batch('pole',()=>new T.CylinderGeometry(1,1,1,10),x,y,z,r,h,r,col,ax,0,az);
    if(solid)collider(x,y,z,r,h/2,r,true);
  }
  function rock(x,y,z,r,h,col,solid=false){
    batch('rock',()=>new T.DodecahedronGeometry(1),x,y,z,r,h,r,col,random(),random(),random());
    if(solid)collider(x,y,z,r*.93,h*.86,r*.93,true);
  }
  const N=160,D=7.5,L=N*D/2,heights=new Float32Array((N+1)**2);
  function shelf(z){return 59+Math.sin(z*.043)*6+Math.sin(z*.011)*17}
  function terrain(x,z){
    let west=Math.max(0,-x-69),north=Math.max(0,-z-123),south=Math.max(0,z-145);
    let shore=x-shelf(z),lake=Math.min(shore,357-x,z+418,220-z);
    let t=Math.min(1,(west+north+south+Math.max(0,x-329))*.011);
    let y=t*(23+11*Math.sin(.026*x+.009*z)+8*Math.sin(.045*z)+3*Math.cos(.11*x-.09*z))
      +Math.max(0,Math.hypot(x,z)-362)*(.37+.09*Math.sin(.05*z)*Math.cos(.042*x));
    if(lake>0)y=Math.min(y,Math.max(-14,-lake*.59)+Math.max(0,15-Math.hypot(x-205,z+89)*.35)*2);
    return y;
  }
  function grain(){
    let can=document.createElement('canvas');can.width=can.height=512;
    let g=can.getContext('2d');g.fillStyle='#ededed';g.fillRect(0,0,512,512);
    for(let i=0;i<36000;i++){
      g.fillStyle='rgba(70,74,61,'+between(.02,.25)+')';
      g.fillRect(random()*512,random()*512,between(.3,2.3),between(1,7));
    }
    let tex=new T.CanvasTexture(can);tex.wrapS=tex.wrapT=T.RepeatWrapping;tex.repeat.set(200,200);tex.anisotropy=4;tex.colorSpace=T.SRGBColorSpace;return tex;
  }
  let ground=new T.PlaneGeometry(2*L,2*L,N,N);ground.rotateX(-Math.PI/2);
  let pos=ground.attributes.position,cols=[];
  for(let i=0;i<pos.count;i++){
    let x=pos.getX(i),z=pos.getZ(i),y=terrain(x,z);pos.setY(i,y);heights[i]=y;
    let strip=(Math.floor((x+3)/12)%2===0&&Math.abs(x)<55&&Math.abs(z)<130);
    let tint=new C(y<-.1?0xe9c791:y>75?0x777870:y>6?0x699248:strip?0x95bf58:0x8ab451);
    tint.multiplyScalar(between(.91,1.1)+.09*Math.sin(.19*x+.09*z));
    cols.push(tint.r,tint.g,tint.b);
  }
  ground.setAttribute('color',new T.Float32BufferAttribute(cols,3));ground.computeVertexNormals();
  let land=new T.Mesh(ground,new T.MeshLambertMaterial({vertexColors:true,map:grain()}));land.receiveShadow=true;scene.add(land);
  function height(x,z){
    let u=clamp((x+L)/D,0,N-.001),v=clamp((z+L)/D,0,N-.001),i=Math.floor(u),j=Math.floor(v),idx=j*(N+1)+i;
    let a=u-i,b=v-j,h=heights;
    if(a+b<1)return h[idx]*(1-a-b)+a*h[idx+1]+b*h[idx+N+1];
    return h[idx+N+2]*(a+b-1)+(1-a)*h[idx+N+1]+(1-b)*h[idx+1];
  }
  world.floor=(x,z)=>Math.max(height(x,z),world.water);
  // Layered ridges and broken snow line.
  for(let layer=0;layer<2;layer++){
    let count=196,levels=10,verts=[],indices=[],colors=[];
    for(let i=0;i<count;i++){
      let angle=2*Math.PI*i/count;
      let spike=(.54+.22*Math.cos(11*angle+layer)+.14*Math.sin(23*angle)+.1*Math.cos(6*angle)+between(-.1,.1));
      let tall=layer?155+spike*246:82+spike*170;
      for(let j=0;j<=levels;j++){
        let t=j/levels,y=-50+(tall+50)*t+between(-13,13),r=(layer?630:520)+t*(layer?415:358)+35*Math.cos(angle*31)+between(-22,20);
        verts.push(r*Math.sin(angle),y,r*Math.cos(angle));
        let snow=y>196+between(-26,26),col=new C(snow?0xf5faff:y>125?0x758496:y>66?0x4e675c:0x385947);
        col.multiplyScalar(between(.86,1.09));colors.push(col.r,col.g,col.b);
        if(j<levels){
          let p=i*(levels+1)+j,q=((i+1)%count)*(levels+1)+j;
          indices.push(p,p+1,q,q,p+1,q+1);
        }
      }
    }
    let geo=new T.BufferGeometry();
    geo.setAttribute('position',new T.Float32BufferAttribute(verts,3));geo.setAttribute('color',new T.Float32BufferAttribute(colors,3));geo.setIndex(indices);
    let g=geo.toNonIndexed();g.computeVertexNormals();
    let ridge=new T.Mesh(g,new T.MeshBasicMaterial({vertexColors:true,side:T.DoubleSide,fog:false}));
    let a=ridge.geometry.attributes.color;
    // Distant atmospheric wash is independent of the near ground fog.
    for(let j=0;j<a.count;j++){
      let n=new V().fromBufferAttribute(g.attributes.normal,j);
      let c=new C().fromBufferAttribute(a,j).multiplyScalar(.54+.59*Math.max(0,n.dot(sun.position.clone().normalize()))).lerp(new C(0x98c6e5),layer?.55:.32);a.setXYZ(j,c.r,c.g,c.b);
    }
    scene.add(ridge);
  }
  let waterMat=new T.ShaderMaterial({uniforms:{uTime:{value:0}},vertexShader:`varying vec3 pt;
    void main(){pt=(modelMatrix*vec4(position,1.)).xyz;gl_Position=projectionMatrix*viewMatrix*vec4(pt,1.);}`,
    fragmentShader:`varying vec3 pt;uniform float uTime;
    void main(){
    vec3 dir=pt-cameraPosition;float dist=length(dir);dir/=dist;
    vec2 p=pt.xz;
    float w=sin(2.1*p.x+6.*p.y+1.3*uTime+3.*sin(p.x*1.3+p.y))*.6+sin(p.y*7.-2.*p.x-uTime)*.4;
    vec3 base=mix(vec3(.21,.75,.74),vec3(.04,.49,.64),smoothstep(4.,43.,p.x-60.));
    base=mix(base,vec3(.43,.74,.86),pow(1.-abs(dir.y),4.));
    base+=.17*smoothstep(.76,.98,w)*max(0.,1.-dist/205.);
    base=mix(base,vec3(.76,.88,.95),smoothstep(45.,760.,dist)*.8);
    gl_FragColor=vec4(base,1.);}`});
  let lake=new T.Mesh(new T.PlaneGeometry(1160,1160),waterMat);lake.rotation.x=-Math.PI/2;lake.position.y=world.water;scene.add(lake);world.waterMat=waterMat;
  function tree(x,z,size){
    let y=height(x,z);if(y<-.25)return;
    let near=Math.abs(x)<160&&Math.abs(z)<209;
    let green=pick([0x1c5943,0x24654b,0x25634a,0x356b48,0x377552,0x3c7852]);
    if(near)pole(x,y+.2*size,z,size*.031,.42*size,0x64503d);
    let count=near?3:1;
    for(let j=0;j<count;j++){
      let r=size*((near?.245:.31)-j*.046),h=size*(near?.52:1.1);
      batch('fir',()=>new T.ConeGeometry(1,1,7,1,true),x,y+size*((near?.395:.41)+.186*j),z,r,h,r,new C(green).multiplyScalar(1+j*.14),0,random()*6,0);
    }
    // Trunk and tapered foliage collision volumes
    collider(x,y+size*.25,z,size*.037,size*.33,size*.037,true);
    collider(x,y+size*.34,z,size*.20,size*.19,size*.20,true);
    collider(x,y+size*.68,z,size*.135,size*.19,size*.135,true);
    collider(x,y+size*.91,z,size*.06,size*.11,size*.06,true);
  }
  for(let j=0;j<112;j++){
    let x=between(-430,430),z=between(-436,432);
    for(let k=0;k<29;k++){
      let a=x+between(-38,38),b=z+between(-38,38);
      if((Math.abs(a)<89&&Math.abs(b)<154)||(Math.abs(b+113)<14&&a>0))continue;
      tree(a,b,between(6,23));
    }
  }
  for(let i=0;i<76;i++){
    let z=between(-136,143),x=between(-69,-52);
    tree(x,z,between(6,18));
  }
  for(let z of [-89,-72,-55,-16,16,93,123]){
    for(let i=0;i<5;i++)tree(shelf(z)-between(5,14),z+between(-6,6),between(4,12));
  }
  for(let i=0;i<123;i++){
    let z=between(-146,157),x=shelf(z)+between(1,8),y=height(x,z);
    rock(x,y,z,between(.7,3.1),between(.6,3),pick([0x95948b,0xb0afa2,0xa39e8f]),true);
  }
  // Field runway, distance marks and pad.
  const white=0xfaf7eb,ink=0x263347,red=0xff5727,teal=0x008f9b,lime=0xc6ff43;
  box(0,-.06,0,12,.14,190,0x586369);
  for(let s of [-1,1]){
    box(5.68*s,.015,0,.11,.012,188,white);
    for(let i=0;i<5;i++)box(s*(.85+i),.022,-89,.5,.01,6,white);
    for(let i=-4;i<=4;i++){
      let z=i*20+3;
      pole(6.28*s,.21,z,.083,.42,ink,true);pole(6.28*s,.46,z,.13,.1,0xffbd42);
    }
  }
  for(let i=-76;i<93;i+=9)if(Math.abs(i-64)>6)box(0,.018,i,.27,.014,3,white);
  for(let [r,col,y] of [[4.9,0x1d293b,.028],[4.5,white,.04],[4.26,0x34485a,.052]])pole(0,y,64,r,.013,col);
  for(let s of [-1,1])box(s*1.2,.065,64,.6,.014,4,lime);
  box(0,.065,64,2.6,.014,.6,lime);
  // Optional gate line. No timer or route restrictions.
  function gate(x,z,w,h,col){
    for(let s of [-1,1]){
      box(x+s*w/2,h/2,z,.37,h,.48,col,true);
      box(x+s*w/2,.22,z,.95,.44,1.4,ink,true);
      for(let a of [.18,.76,.87])box(x+s*w/2,h*a,z,.39,.32,.5,white);
    }
    box(x,h,z,w+.38,.54,.5,col,true);
    for(let j=-1;j<=1;j++)box(x+j*.84,h,z,.39,.55,.53,white);
  }
  [[0,29,8,6],[0,-4,7,5],[-6,-36,7,5],[-15,-62,8,7],[-21,-10,6,5],[-21,25,6,5],[24,-32,7,7],[26,27,7,5]].forEach((g,i)=>gate(...g,i<4?red:teal));
  // Container stacks and open hangars have fly-through gaps.
  function container(x,y,z,col){
    box(x,y+1.33,z,2.6,2.66,9,col,true);
    for(let k of [-1,1]){
      for(let a=0;a<13;a++)box(x+k*1.31,y+1.33,z-4.16+.693*a,.083,2.43,.24,new C(col).multiplyScalar(.76));
      for(let j of [-1,1])box(x+j*.82,y+1.33,z+k*4.51,.065,2.52,.04,0xd4d2cb);
    }
  }
  for(let [x,z] of [[-36,55],[-32,55],[-36,40],[20,6],[33,-67],[29,-67],[-36,-15]]){
    container(x,0,z,pick([red,teal,ink,0xe9a837]));if(x===-36||x===33)container(x,2.66,z,pick([teal,red,ink]));
  }
  for(let z of [-86,5,87]){
    let x=-36;
    for(let j of [-1,1]){
      for(let i=-1;i<=1;i++)box(x+j*7,4,z+i*9,.43,8,.48,ink,true);
      box(x+j*7,7.3,z,.48,1.5,18,white,true);
      box(x+j*7,6.5,z,.49,.34,18,red);
      box(x+j*3.5,8.55,z,7.4,.26,19,0x8c99a2,false,0,0,-j*.175);
      collider(x+j*3.5,8.6,z,3.68,.54,9.5);
    }
    box(x,-.06,z,15,.16,19,0xa4a497);
    for(let j of [-1,1])box(x,7.83,z+j*9,14.4,.54,.46,ink,true);
  }
  // Long concrete viaduct over the inlet.
  for(let j=0;j<13;j++){
    let x=24+j*27;
    box(x,13,-113,27.04,1.45,9.8,0xa8a89d,true);
    box(x,13.76,-113,27.04,.1,8.65,0x49555e);
    for(let s of [-1,1]){
      box(x,14.19,-113+s*4.7,27.04,1,.35,white,true);
      box(x,5,-113+s*3,2.2,17,1.55,0xb5b3a5,true);
      box(x,11.6,-113+s*3,6,1.6,1.6,0x9c9b91,true);
    }
    for(let k of [-9,0,9])box(x+k,13.83,-113,3,.025,.18,white);
  }
  // Jetty
  for(let x=47;x<92;x+=1.6)box(x,.23,35,1.54,.44,5,0xb27e51,true);
  for(let x=47;x<92;x+=6.4)for(let s of [-1,1])pole(x,-1.44,35+s*2.36,.19,4.4,0x63432b,true);
  // Turbine rotors are animated in the same scene as the flight.
  for(let [x,z,h] of [[-110,-125,48],[42,-188,54],[125,-442,57],[-131,42,42],[201,-90,42],[81,262,45]]){
    let y=height(x,z);
    pole(x,y+h*.5,z,1.15,h,white,true);
    box(x,y+h,z,3,3,6,white,true);
    let wheel=new T.Group();wheel.position.set(x,y+h,z+3.25);scene.add(wheel);wheel.rotation.z=random()*3;wheel.userData.radius=h*.4;
    for(let j=0;j<3;j++){
      let blade=new T.Mesh(new T.CylinderGeometry(.15,.98,h*.393,4),new T.MeshLambertMaterial({color:white}));
      let ang=2*Math.PI*j/3;blade.position.set(-Math.sin(ang)*h*.2,Math.cos(ang)*h*.2,0);
      blade.rotation.z=ang;wheel.add(blade);
    }
    rock(x,y+h,z+3.25,1.56,1.56,white);world.turbines.push(wheel);
  }
  // Low field detail creates useful speed cues near the ground.
  for(let i=0;i<3200;i++){
    let x=between(-58,57),z=between(-110,106);
    if(Math.abs(x)<6.6||x>shelf(z)-2)continue;
    let r=between(.05,.22);
    batch('grass',()=>new T.ConeGeometry(1,1,3,1,true),x,r*.33,z,r*.62,r,r*.47,pick([0x799441,0x9ec858,0xe3ca68,0x4f8d4e]));
  }
  for(let [tag,b] of batches){
    let mesh=new T.InstancedMesh(b.geo,mat,b.data.length);
    b.data.forEach(([matrix,color],i)=>{mesh.setMatrixAt(i,matrix);mesh.setColorAt(i,new C(color))});
    mesh.receiveShadow=mesh.castShadow=tag!=='grass';mesh.frustumCulled=false;scene.add(mesh);
  }
  return world;
}
