'use strict';
const defaults={grams:680,newtons:40.8,rate:640,expo:.53,tilt:15,gimbal:-12,fov:112,wind:0,volume:22,quality:'auto',size:100};
const config=Object.assign({},defaults,load('settings',{}));
let mode=load('mode','acro'),state='home',panelType='',renderer,scene,camera,world,showcase;
let last=0,lag=0,uiTime=-1000,prevGuide='',lastFrame=0,ratio=1,homeTime=0,dirty=true;
const flight=new Flight(),tiltQ=new Q(),xAxis=new V(1,0,0);
let audioCtx,gain,voices=[];
function soundInit(){
  if(!config.volume||!window.AudioContext)return;
  try{
    if(!audioCtx){
      audioCtx=new AudioContext();gain=audioCtx.createGain();gain.gain.value=0;gain.connect(audioCtx.destination);
      let filter=audioCtx.createBiquadFilter();filter.type='lowpass';filter.frequency.value=1750;filter.connect(gain);
      for(let j=0;j<4;j++){let o=audioCtx.createOscillator();o.type='sawtooth';o.connect(filter);o.start();voices.push(o)}
    }
    audioCtx.resume();
  }catch(e){}
}
function motorSound(){
  if(!gain)return;
  let t=audioCtx.currentTime;
  gain.gain.setTargetAtTime(state==='flying'&&!flight.disarmed&&!waiting?(.012+.057*flight.thrust)*config.volume/100:0,t,.038);
  for(let j=0;j<4;j++)voices[j].frequency.setTargetAtTime(56+(mode==='acro'?665:337)*flight.rpm[j]+j*1.1,t,.022);
}
function changeMode(value){
  mode=value;save('mode',mode);
  for(let m of ['acro','hover']){$(m).classList.toggle('active',m===mode);$(m).setAttribute('aria-pressed',String(m===mode))}
  $('craftText').textContent=mode==='acro'?'5″ FREESTYLE   /   6S':'CAMERA QUAD   /   STABILIZED';
  dirty=true;
}
function openPanel(type,title,html,narrow=false){
  panelType=type;$('title').textContent=title;$('content').innerHTML=html;
  $('panel').classList.toggle('narrow',narrow);
  $('dismiss').hidden=type==='crash';$('dialog').hidden=false;$('content').scrollTop=0;
}
function clearPanel(){panelType='';$('dialog').hidden=true;$('content').innerHTML='';wizard=null;dirty=true}
function closePanel(){
  if(panelType==='wizard'){radioPanel();return}
  if(panelType==='crash'){home();return}
  if(panelType==='pause'){resume();return}
  clearPanel();
  if(state==='paused')pausePanel();
}
const settingsList=[
  ['tilt','FPV camera tilt',0,50,1,'°'],

  ['rate','Acro rotation rate',180,1000,10,'°/s'],
  ['expo','Acro stick expo',0,.85,.01,''],
  ['grams','Flying weight',450,950,10,' g'],
  ['newtons','Total peak thrust',24,52,.2,' N'],
  ['gimbal','Hover camera tilt',-90,15,1,'°'],
  ['fov','Horizontal view',78,130,1,'°'],
  ['wind','Crosswind',0,9,.5,' m/s'],
  ['size','Touch stick size',78,112,1,'%'],
  ['volume','Motor volume',0,100,1,'%']
];
function settings(){
  let html='<label class="row"><span>Graphics</span><select id="quality"><option value="auto">Balanced</option><option value="high">Sharp</option><option value="low">Performance</option></select></label>';
  for(let [k,label,min,max,step,unit] of settingsList){
    if(k==='tilt')html+='<div class="group">FPV ACRO</div>';
    if(k==='gimbal')html+='<div class="group">CAMERA QUAD</div>';
    if(k==='fov')html+='<div class="group">BOTH MODES</div>';
    html+='<label class="row"><span>'+label+'</span><input type="range" id="cfg'+k+'" min="'+min+'" max="'+max+'" value="'+config[k]+'" step="'+step+'"><output id="out'+k+'">'+config[k]+unit+'</output></label>';
  }
  html+='<div class="buttons"><button id="restore">Defaults</button><button class="cta" id="done">Done</button></div>';
  if(window.NorthAndroid)html+='<div class="buttons"><button id="liteField">Open Lite practice field</button></div>';
  openPanel('settings','Flight settings',html);
  if($('liteField'))$('liteField').onclick=()=>{motorSound();window.NorthAndroid.lite()};
  for(let [k,label,min,max,step,unit] of settingsList)$('cfg'+k).oninput=e=>{
    config[k]=Number(e.target.value);$('out'+k).textContent=config[k]+unit;save('settings',config);dirty=true;
  };
  $('quality').value=config.quality;
  $('quality').onchange=e=>{config.quality=e.target.value;save('settings',config);resize()};
  $('restore').onclick=()=>{Object.assign(config,defaults);save('settings',config);resize();settings()};
  $('done').onclick=closePanel;
}
function liftOff(){
  return Math.ceil(100*(Math.sqrt(.18**2+4*.812*(config.grams*.001*G/config.newtons-.008))-.18)/1.624);
}
function pausePanel(note=''){
  const desc=mode==='acro'?'Throttle stays where you leave it. Ease up to about '+liftOff()+'% to lift off. Counter-steer to level the quad.':'Center the left stick to hold altitude. Release pitch and roll to brake and hold position.';
  openPanel('pause','Flight paused','<p>'+(note||desc)+'</p><div class="stack"><button class="cta" id="resume">Resume</button><button id="resetPaused">Restart flight</button><button id="flightSettings">Flight settings</button><button id="leave">Back to airfield</button></div>',true);
  $('resume').onclick=resume;$('resetPaused').onclick=start;$('flightSettings').onclick=settings;$('leave').onclick=home;
}
function pauseFlight(note){
  if(state!=='flying')return;
  state='paused';neutralize();motorSound();pausePanel(note);
}
function resume(){
  if(state!=='paused')return;
  if(startedWith!==input||input==='radio'&&!ready()){
    pausePanel('Radio unavailable. Restart to use touch or return to the airfield to reconnect.');$('resume').disabled=true;return;
  }
  resize();clearPanel();soundInit();state='flying';last=performance.now();lag=0;
}
function home(){
  state='home';clearPanel();$('home').hidden=false;$('hud').hidden=true;
  neutralize(true);motorSound();changeMode(mode);refreshControl();resize();
}
let startedWith='touch',cameraNudge=0,radioMsg='',radioUntil=0;
function showNotice(txt){radioMsg=txt;radioUntil=performance.now()+1650;telemetry()}
function inStartRange(){let t=controlsNow().throttle;return mode==='acro'?t<=.055:Math.abs(t-.5)<.052}
window.radioAction=a=>{
  if(input!=='radio'||!ready()||state==='home'||(panelType&&panelType!=='pause'&&panelType!=='crash'))return;
  if(a===17){home();return}
  if(a===9){start();return}
  if(state==='crashed')return;
  if(a===8||a===6||a===7){
    if(state==='flying'&&a!==7)pauseFlight();
    else if(state==='paused'&&a!==6)resume();
    return;
  }
  if(state!=='flying')return;
  let f=flight;
  if(a>=1&&a<=3){
    let arm=a===1||a===3&&f.disarmed;
    if(arm&&!f.disarmed)return;
    if(arm&&!inStartRange()){showNotice(mode==='acro'?'Lower throttle and arm again':'Center throttle and arm again');return}
    f.disarmed=!arm;
    if(arm){waiting=false;if(mode==='hover')f.selectMode('hover')}
    showNotice(arm?'Armed':'Disarmed');return;
  }
  if(a===4||a===5){
    let next=a===4?'acro':'hover';if(mode===next)return;
    changeMode(next);f.selectMode(mode);cameraNudge=0;
    if(!f.airborne)waiting=true;
    $('flightmode').textContent=mode==='acro'?'ACRO':'HOVER';
    $('thrLabel').textContent=mode==='acro'?'THR':'LIFT';
    showNotice(mode==='acro'?'FPV Acro · manual throttle':'Hover · center throttle to hold');return;
  }
  if(a>=10&&a<=12){
    f.rateScale=[.58,1,1.28][a-10];showNotice(['Slow rates','Normal rates','Fast rates'][a-10]);return;
  }
  if(a>=13&&a<=15){
    let base=mode==='acro'?config.tilt:config.gimbal;
    cameraNudge=a===15?0:clamp(base+cameraNudge+(a===13?5:-5),-90,60)-base;
    showNotice('Camera tilt '+(base+cameraNudge)+'°');return;
  }
  if(a===16)$('hud').classList.toggle('clean');
};
function start(){
  if(input==='radio'&&!ready()){home();radioPanel();return}
  clearPanel();soundInit();flight.reset(mode);state='flying';startedWith=input;
  $('home').hidden=true;$('hud').hidden=false;$('hud').classList.remove('clean');
  cameraNudge=0;radioUntil=0;
  flight.disarmed=!!(input==='radio'&&window.NorthAndroid&&window.NorthAndroid.manualArm&&window.NorthAndroid.manualArm());
  for(let p of pads)p.hidden=input==='radio';
  $('flightmode').textContent=mode==='acro'?'ACRO':'HOVER';
  $('thrLabel').textContent=mode==='acro'?'THR':'LIFT';
  neutralize(true);prevGuide='';$('guide').textContent='';last=performance.now();uiTime=-1000;lag=0;
  waiting=input==='radio';resize();telemetry();
}
function crash(){
  state='crashed';motorSound();neutralize();
  openPanel('crash',flight.crash,'<p>Flight time '+clock(flight.time)+' &nbsp; · &nbsp; '+Math.round(flight.speed*3.6)+' km/h</p><div class="stack"><button class="cta" id="again">Fly again</button><button id="leave">Back to airfield</button></div>',true);
  $('again').onclick=start;$('leave').onclick=home;
}
function clock(s){return String(Math.floor(s/60)).padStart(2,'0')+':'+String(Math.floor(s%60)).padStart(2,'0')}
function telemetry(){
  const f=flight,v=controlsNow(),acro=mode==='acro';
  let agl=Math.max(0,f.pos.y-world.floor(f.pos.x,f.pos.z)-.16);
  $('thr').textContent=Math.round(acro?100*v.throttle:200*v.throttle-100);
  $('alt').textContent=agl<10?agl.toFixed(1):Math.round(agl);
  $('speed').textContent=Math.round(f.speed*3.6);
  $('clock').textContent=clock(f.time);
  let q=f.rot,hdg=(360+Math.round(-(acro?Math.atan2(2*(q.w*q.y+q.x*q.z),1-2*(q.y*q.y+q.x*q.x)):f.heading)/RAD)%360)%360;
  $('compass').textContent=['N','NE','E','SE','S','SW','W','NW'][Math.round(hdg/45)%8]+'  '+String(hdg).padStart(3,'0')+'°';
  let distance=Math.hypot(f.pos.x,f.pos.z-64);
  $('homeVec').hidden=distance<6;
  if(distance>=6){
    let bearing=Math.atan2(-f.pos.x,f.pos.z-64)/RAD-hdg;
    $('homeVec').querySelector('svg').style.transform='rotate('+bearing+'deg)';
    $('homeVec').querySelector('span').textContent='H '+Math.round(distance)+' m';
  }
  let guide='';
  if(radioUntil>performance.now())guide=radioMsg;
  else if(f.disarmed)guide=waiting?(acro?'Lower throttle and arm':'Center throttle and arm'):'Disarmed · use your arm switch';
  else if(waiting)guide=acro?'Lower throttle fully to start':'Center throttle to start hovering';
  else if(Math.hypot(f.pos.x,f.pos.z)>500||f.pos.y>298)guide='Flight boundary · turn back';
  else if(acro&&f.time<12&&agl<.1&&v.throttle<liftOff()/100)guide='Raise throttle gently to about '+liftOff()+'%';
  else if(!acro&&f.time<4)guide='Auto takeoff · center sticks to hold';
  if(guide!==prevGuide){$('guide').textContent=guide;prevGuide=guide}
}
function resize(){
  if(!renderer)return;
  const w=innerWidth,h=innerHeight,quality=config.quality;
  ratio=Math.min(devicePixelRatio,(quality==='high'?1920:quality==='low'?960:1440)/Math.max(w,h));
  renderer.setPixelRatio(ratio);renderer.setSize(w,h,false);
  renderer.shadowMap.enabled=quality!=='low';renderer.shadowMap.needsUpdate=true;
  camera.aspect=w/h;camera.fov=state==='home'?57:2*Math.atan(Math.tan(.5*config.fov*RAD)/camera.aspect)/RAD;
  camera.updateProjectionMatrix();
  document.documentElement.style.setProperty('--pad',11.5*config.size/100+'rem');dirty=true;
}
let waiting=false;
function animate(now){
  requestAnimationFrame(animate);
  let dt=clamp((now-last)/1000,0,.1);last=now;
  sampleGamepads();
  if(panelType&&now-uiTime>65){livePanel();uiTime=now}
  if(!dirty&&((state==='home'&&now-lastFrame<40)||state==='paused'||state==='crashed'||(panelType&&state==='home')))return;
  lastFrame=now;dirty=false;
  if(state==='home'){
    homeTime=now/1000;camera.position.set(12+3*Math.sin(homeTime*.14),17,101);
    camera.lookAt(18,21,-40);showWorld(homeTime);
    showcase(renderer,mode,homeTime);return;
  }
  let f=flight,c=controlsNow();
  if(state==='flying'){
    if(input==='radio'&&!ready()){pauseFlight('Radio signal lost.');return}
    if(waiting&&inStartRange())waiting=false;
    if(!waiting){
      lag+=dt;
      while(lag>=STEP){f.step(c,config,world);lag-=STEP}
    }
    motorSound();
    if(now-uiTime>67){telemetry();uiTime=now}
  }
  camera.position.copy(f.pos);camera.position.y+=.048;
  if(mode==='acro')camera.quaternion.copy(f.rot);else camera.quaternion.setFromAxisAngle(tempUp,f.heading);
  camera.quaternion.multiply(tiltQ.setFromAxisAngle(xAxis,((mode==='acro'?config.tilt:config.gimbal)+cameraNudge)*RAD));
  showWorld(f.time);if(f.crash&&state==='flying')crash();
}
function showWorld(t){
  world.sky.position.copy(camera.position);world.waterMat.uniforms.uTime.value=t;
  for(let wheel of world.turbines)wheel.rotation.z=wheel.position.x+.56*t;
  renderer.clear();renderer.render(scene,camera);
}
function back(){
  if(panelType)closePanel();else if(state==='flying')pauseFlight();
  else if(window.NorthAndroid)window.NorthAndroid.finishApp();
}
window.goBack=back;
window.sleepFlight=()=>{pauseFlight();if(audioCtx)audioCtx.suspend()};
window.addEventListener('blur',()=>pauseFlight());
document.addEventListener('visibilitychange',()=>{if(document.hidden)window.sleepFlight()});
window.addEventListener('keydown',e=>{if(e.key==='Escape')back();else if(e.key==='r'&&state==='flying')start()});
window.addEventListener('resize',resize);
$('acro').onclick=()=>changeMode('acro');$('hover').onclick=()=>changeMode('hover');
$('launch').onclick=start;$('tune').onclick=settings;$('controls').onclick=radioPanel;
$('stop').onclick=()=>pauseFlight();$('restart').onclick=start;$('dismiss').onclick=closePanel;
$('view').addEventListener('webglcontextlost',e=>{e.preventDefault();window.sleepFlight();$('load').hidden=false;$('notice').textContent='Graphics interrupted. Restoring…'});
$('view').addEventListener('webglcontextrestored',()=>location.reload());
function boot(){
  try{
    renderer=new T.WebGLRenderer({canvas:$('view'),antialias:config.quality!=='low',powerPreference:'high-performance',alpha:false});
    renderer.autoClear=false;scene=new T.Scene();camera=new T.PerspectiveCamera(57,innerWidth/innerHeight,.046,2060);
    world=makeWorld(scene,renderer,config.quality);showcase=displayStand();home();
    animate(performance.now());$('load').hidden=true;if(window.NorthAndroid)window.NorthAndroid.started();
  }catch(err){
    $('notice').textContent='3D unavailable. Update Android System WebView and reopen. '+err.message;console.error(err);
  }
}
requestAnimationFrame(boot);
