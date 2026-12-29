// Two original hangar models. +Z is toward the viewer in the showcase.
function quad(acro){
  let obj=new T.Group(),props=[],mats={};
  const black=0x18202e,dark=0x323d4d,alloy=0x8895a3,signal=0xccff35,white=0xedf3f7,orange=0xff6023;
  function part(parent,geo,color,x,y,z,rx=0,ry=0,rz=0){
    if(!mats[color])mats[color]=new T.MeshPhongMaterial({color,shininess:40,specular:0x313843});
    let m=new T.Mesh(geo,mats[color]);m.position.set(x,y,z);m.rotation.set(rx,ry,rz);parent.add(m);return m;
  }
  function cub(p,x,y,z,w,h,l,c,ry=0){return part(p,new T.BoxGeometry(w,h,l),c,x,y,z,0,ry)}
  function rounded(p,x,y,z,w,h,l,c,r=.045){
    let a=w/2-r,b=h/2-r,shape=new T.Shape();
    shape.moveTo(-a,-b);shape.lineTo(a,-b);shape.lineTo(a,b);shape.lineTo(-a,b);shape.closePath();
    let geo=new T.ExtrudeGeometry(shape,{depth:l-r*2,bevelSegments:3,bevelThickness:r,bevelSize:r});
    geo.center();return part(p,geo,c,x,y,z);
  }
  function cyl(p,x,y,z,r,h,c,ax=0,points=20){return part(p,new T.CylinderGeometry(r,r,h,points),c,x,y,z,ax)}
  function wire(points,r,c){
    part(obj,new T.TubeGeometry(new T.CatmullRomCurve3(points.map(a=>new V(...a))),16,r,7,false),c,0,0,0);
  }
  const front=acro?.77:.87;
  if(acro){
    rounded(obj,0,-.09,0,.49,.1,1.56,black,.023);
    rounded(obj,0,.21,0,.51,.065,1.62,dark,.02);
    rounded(obj,0,.44,-.07,.45,.39,1.2,black,.055);
    for(let j=0;j<5;j++)rounded(obj,0,.31+j*.058,-.07,.456,.038,1.06,dark,.01);
    for(let z of [-.44,.26]){
      rounded(obj,0,.44,z,.50,.455,.202,signal,.038);
      cub(obj,-.26,.46,z,.034,.13,.225,black);
      cub(obj,0,.674,z,.26,.019,.076,black);
    }
    for(let s of [-1,1]){
      for(let z of [-.69,-.24,.22,.66]){
        cyl(obj,.191*s,.065,z,.038,.34,orange);
        cyl(obj,.191*s,.25,z,.037,.034,alloy,0,6);
      }
      wire([[s*.152,.485,-.61],[s*.19,.69,-.88],[s*.134,.193,-1.01],[s*.08,.08,-.34]],.026,s===1?0xea3221:black);
    }
    for(let k=0;k<3;k++)cub(obj,0,.01+k*.06,0,.435,.043,.56,k===1?alloy:black);
    cyl(obj,0,.32,-.96,.022,.69,black,-.68);
    cyl(obj,0,.62,-1.2,.09,.15,signal,-.68);
    rounded(obj,0,.062,.596,.421,.334,.38,black);
    for(let s of [-1,1])rounded(obj,s*.235,.056,.63,.089,.36,.33,orange,.02);
  }else{
    rounded(obj,0,0,0,.78,.48,1.69,dark,.13);
    rounded(obj,0,.145,0,.832,.412,1.79,white,.13);
    rounded(obj,0,.322,-.23,.646,.088,.996,0xc9d2db,.031);
    for(let i=0;i<4;i++)cub(obj,.078*i-.12,.37,-.43,.05,.015,.03,0x33bb7c);
    for(let s of [-1,1]){
      cyl(obj,s*.245,.13,.855,.08,.068,black,Math.PI/2);
      cyl(obj,s*.245,.13,.894,.046,.014,0x425783,Math.PI/2);
      for(let j=0;j<7;j++)cub(obj,.415*s,.065,-.668+j*.07,.02,.1,.032,dark);
    }
    rounded(obj,0,-.205,.689,.411,.36,.438,black,.09);
  }
  let lens=new T.Group();obj.add(lens);lens.position.set(0,acro?.067:-.211,front);lens.rotation.x=acro?-.21:.1;
  for(let [z,r,h,c] of [[0,.158,.125,dark],[.062,.146,.061,black],[.101,.125,.019,alloy],[.115,.115,.026,black],[.135,.075,.014,0x31487a],[.143,.046,.008,0x131c30]])cyl(lens,0,0,z,r,h,c,Math.PI/2);
  cyl(lens,-.029,.032,.15,.015,.009,0xb1e6ff,Math.PI/2);
  for(let sx of [-1,1])for(let sz of [-1,1]){
    let x=sx*(acro?1:1.08),z=sz*(acro?.88:.95),ay=Math.atan2(x,z);
    let arm=rounded(obj,x*.51,-.04,z*.51,acro?.166:.21,acro?.117:.175,Math.hypot(x,z)+.069,acro?black:white,.036);arm.rotation.y=ay;
    if(acro){
      wire([[0,0,0],[x*.35,.038,z*.35],[x*.84,.028,z*.84],[x,.022,z]],.025,dark);
      for(let f of [.45,.69])cub(obj,x*f,-.022,z*f,.181,.15,.091,0x252930,ay);
    }else{
      cub(obj,x*.83,-.038,z*.83,.215,.178,.051,orange,ay);
      if(sz>0)cyl(obj,x,-.24,z,.071,.375,alloy);
    }
    cyl(obj,x,-.073,z,.157,.14,acro?orange:white);
    cyl(obj,x,.042,z,.151,.116,black);
    cyl(obj,x,.11,z,.154,.045,acro?orange:dark);
    cyl(obj,x,.16,z,.14,.071,dark);
    cyl(obj,x,.208,z,.096,.035,alloy);
    let hub=new T.Group();obj.add(hub);props.push(hub);hub.position.set(x,.246,z);hub.rotation.y=sx*sz*1.1;hub.userData.direction=sx*sz;
    cyl(hub,0,0,0,.106,.059,acro?signal:black);
    cyl(hub,0,.045,0,.055,.045,black,0,6);
    let n=acro?3:2;
    for(let i=0;i<n;i++){
      let a=Math.PI*2*i/n;
      let blade=rounded(hub,.44*Math.sin(a),.002,.44*Math.cos(a),.119,.036,.763,acro?signal:dark,.015);
      blade.rotation.set(.03,a,.19,'YXZ');
      if(!acro)cub(hub,.799*Math.sin(a),0,.799*Math.cos(a),.11,.036,.063,orange,a);
    }
  }
  obj.userData.props=props;return obj;
}
function displayStand(){
  let stage=new T.Scene(),cam=new T.PerspectiveCamera(31,1,.05,30);
  let light=new T.DirectionalLight(0xffedde,2.27);light.position.set(4,5,2);
  let rim=new T.DirectionalLight(0x98dbff,3.25);rim.position.set(-3,2,-4);
  stage.add(new T.HemisphereLight(0xffffff,0x8da3bb,1.52),light,rim);
  let rigs={acro:quad(true),hover:quad(false)};stage.add(rigs.acro,rigs.hover);
  cam.position.set(0,2.92,8.26);cam.lookAt(0,0,0);
  return function(renderer,mode,t){
    let model=rigs[mode];
    rigs.acro.visible=mode==='acro';rigs.hover.visible=!rigs.acro.visible;
    model.rotation.set(-.05,-.62+.15*Math.sin(t*.47),-.115+.028*Math.cos(t*1.1));
    model.position.y=.084*Math.sin(t*1.2);
    for(let p of model.userData.props)p.rotation.y=p.userData.direction*t*.59+p.position.x;
    let w=renderer.domElement.width,h=renderer.domElement.height,r=Math.min(w*.49,h*1.07);
    renderer.clearDepth();renderer.setViewport((.732*w-r/2)/renderer.getPixelRatio(),(.495*h-r/2)/renderer.getPixelRatio(),r/renderer.getPixelRatio(),r/renderer.getPixelRatio());
    renderer.render(stage,cam);renderer.setViewport(0,0,w/renderer.getPixelRatio(),h/renderer.getPixelRatio());
  }
}
