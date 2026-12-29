const $=s=>document.getElementById(s);
function load(key,def){try{return JSON.parse(localStorage.getItem('nf-'+key))??def}catch(e){return def}}
function save(key,value){try{localStorage.setItem('nf-'+key,JSON.stringify(value))}catch(e){}}
let raw={},radio='',calibration=null,wizard=null,input='touch',nativeActive=false;
const axes=['throttle','yaw','pitch','roll'];
const fingers={throttle:0,yaw:0,roll:0,pitch:0};
const cmdInput={...fingers};
const pads=[$('left'),$('right')];
let owners=[null,null];
function recenter(i){
  if(i===0){fingers.yaw=0;if(mode==='hover')fingers.throttle=.5}
  else {fingers.roll=0;fingers.pitch=0}
  owners[i]=null;
}
function neutralize(all=false){
  recenter(0);recenter(1);
  if(all)fingers.throttle=mode==='hover'?.5:0;
  updateSticks();
}
function updateSticks(){
  for(let k=0;k<2;k++){
    let p=pads[k].firstElementChild;
    p.style.left=(50+(k?fingers.roll:fingers.yaw)*43)+'%';
    p.style.top=(50-(k?fingers.pitch:2*fingers.throttle-1)*43)+'%';
  }
}
function deadband(v,d=.028){return Math.sign(v)*Math.max(0,(Math.abs(v)-d)/(1-d))}
pads.forEach((pad,k)=>{
  function move(e){
    if(owners[k]!==e.pointerId)return;
    let b=pad.getBoundingClientRect(),x=clamp(((e.clientX-b.left)/b.width-.5)/.43,-1,1),
        y=clamp((.5-(e.clientY-b.top)/b.height)/.43,-1,1);
    if(k){fingers.roll=deadband(x,.054);fingers.pitch=deadband(y,.054)}
    else{fingers.throttle=(1+y)*.5;fingers.yaw=deadband(x,.079)}
    updateSticks();
  }
  pad.onpointerdown=e=>{
    if(owners[k]!=null||state!=='flying'||input!=='touch')return;
    pad.setPointerCapture(e.pointerId);owners[k]=e.pointerId;move(e);
  };
  pad.onpointermove=move;
  pad.onpointerup=pad.onpointercancel=pad.onlostpointercapture=e=>{
    if(owners[k]===e.pointerId){recenter(k);updateSticks()}
  };
});
function mappedAxis(a,profile,values){
  let m=profile[a],u=values[m.id];
  if(u===undefined)return 0;
  let diff=u-m.mid;
  let norm=diff*(m.pos-m.mid)>=0?diff/(m.pos-m.mid):-diff/(m.neg-m.mid);
  norm=clamp(norm,-1,1);
  return a==='throttle'?(norm+1)/2:deadband(norm);
}
function ready(){return !!radio&&!!calibration&&axes.every(a=>Number.isFinite(raw[calibration[a].id]))}
function controlsNow(){
  if(input==='radio'&&ready()){
    for(let a of axes)cmdInput[a]=mappedAxis(a,calibration,raw);
    return cmdInput;
  }
  return fingers;
}
function syncSticks(){
  if(window.NorthAndroid&&window.NorthAndroid.sticks)
    window.NorthAndroid.sticks(ready()?axes.map(a=>calibration[a].id).join(','):'');
}
function received(name,values){
  if(name!==radio){
    if(state==='flying'&&input==='radio')pauseFlight('Radio changed. Check the controller before resuming.');
    radio=name;wizard=null;calibration=radio?load('map-'+name,null):null;
    if(!radio)input='touch';
    else if(load('preferred','touch')==='radio'&&calibration&&state==='home')input='radio';
    raw=values;syncSticks();refreshControl();
    if(panelType==='radio'||panelType==='wizard')radioPanel();
  }
  raw=values;
}
window.txInput=(name,values)=>{nativeActive=true;received(name,values)};
window.txLost=()=>{received('',{});nativeActive=false};
// The APK delivers Android MotionEvent axes. Standard Gamepad API is a fallback in a browser.
function sampleGamepads(){
  if(nativeActive||window.NorthAndroid||!navigator.getGamepads)return;
  let pad;try{pad=Array.from(navigator.getGamepads()).find(p=>p&&p.axes.length>=4)}catch(e){return}
  if(!pad){if(radio)received('',{});return}
  let values={};pad.axes.forEach((v,i)=>values['A'+i]=v);received(pad.id,values);
}
function refreshControl(){
  $('controlName').textContent=input==='radio'?'Radio':radio?'Touch · Radio detected':'Touch controls';
  $('controls').querySelector('i').style.background=input==='radio'&&!ready()?'#ff9554':'var(--lime)';
}
function meterMarkup(){
  return axes.map(a=>'<div class="meter">'+a[0].toUpperCase()+a.slice(1)+'<div><span id="m'+a+'"></span></div><b id="v'+a+'"></b></div>').join('');
}
function radioPanel(){
  wizard=null;
  openPanel('radio','Controls',
    '<p>Touch uses Mode 2. Left controls throttle and yaw. Right controls pitch and roll. In Acro, lifting your thumb leaves the throttle where you set it.</p>'+
    '<div id="device"></div>'+
    (ready()?meterMarkup():'<p>Power on the TX12, connect its USB data port to the phone via USB OTG and select <strong>USB Joystick (HID)</strong>. Move both sticks to detect the radio.</p>')+
    (radio?'<button style="width:100%;margin-top:.6rem" id="cal">'+(ready()?'Recalibrate':'Calibrate sticks')+'</button>':'')+
    (window.NorthAndroid?'<button class="switchBtn" id="switches">Switch bindings &nbsp; · &nbsp; TX12</button>':'')+
    '<div class="buttons"><button id="useTouch">Use touch</button><button class="cta" id="useRadio" '+(ready()?'':'disabled')+'>Use radio</button></div>');
  $('device').textContent=radio||'Waiting for joystick input';
  if(radio)$('cal').onclick=()=>{wizard={step:0,map:{}};showStep()};
  if($('switches'))$('switches').onclick=()=>{syncSticks();window.NorthAndroid.switches()};
  $('useTouch').onclick=()=>chooseInput('touch');
  $('useRadio').onclick=()=>chooseInput('radio');
  livePanel();
}
function chooseInput(value){
  input=value;save('preferred',input);refreshControl();neutralize(true);closePanel();
}
const directions=['Throttle fully up','Throttle fully down','Yaw fully right','Yaw fully left','Pitch fully forward','Pitch fully back','Roll fully right','Roll fully left'];
function showStep(){
  let n=wizard.step;
  openPanel('wizard','Calibrate · '+(n+1)+'/9',
    '<h3>'+(n?directions[n-1]:'Center both sticks, including throttle')+'</h3><p>'+
    (n?'Hold this position and keep every other axis centered.':'Place throttle halfway up by hand. Leave all switches alone through calibration.')+'</p>'+
    '<div id="raw"></div><small id="learnHint"></small>'+
    '<div class="buttons"><button id="abort">Cancel</button><button class="cta" id="capture">'+(n===8?'Save':'Capture')+'</button></div>');
  $('abort').onclick=radioPanel;
  $('capture').onclick=()=>{
    if(n===0)wizard.base={...raw};
    else{
      let m=candidate();
      if(!m)return;
      let axis=axes[Math.floor((n-1)/2)];
      if(n%2)wizard.map[axis]={id:m,mid:wizard.base[m],pos:raw[m]};
      else wizard.map[axis].neg=raw[m];
    }
    if(n===8){
      calibration=wizard.map;save('map-'+radio,calibration);syncSticks();
      radioPanel();return;
    }
    wizard.step++;showStep();
  };
  livePanel();
}
function candidate(){
  let n=wizard.step;
  if(!n)return Object.keys(raw).length>=4;
  if(n%2===0){
    let a=wizard.map[axes[(n-2)/2]];
    return (raw[a.id]-a.mid)*Math.sign(a.pos-a.mid)<-.23?a.id:null;
  }
  let used=Object.values(wizard.map).map(x=>x.id),best=null,d=.23;
  for(let k in raw){
    let change=Math.abs(raw[k]-wizard.base[k]);
    if(!used.includes(k)&&change>d){best=k;d=change}
  }
  return best;
}
function livePanel(){
  if(panelType==='wizard'&&wizard){
    let id=candidate();$('capture').disabled=!id;
    $('learnHint').textContent=!wizard.step?(id?'Tap Capture when both sticks are centered.':'Need four independent axes. Check USB joystick mode.'):id?'Detected '+id+' · tap Capture':'Move the requested stick to its endpoint.';
    let display=Object.keys(raw).slice(0,16).map(k=>{
      let node=document.createElement('span');node.textContent=k+' '+Math.round(raw[k]*100);
      if(k===id)node.style.color='var(--lime)';return node;
    });
    $('raw').replaceChildren(...display);
  }else if(panelType==='radio'&&ready()&&$('mroll')){
    for(let a of axes){
      let value=mappedAxis(a,calibration,raw);
      $('m'+a).style.width=(a==='throttle'?value*100:50+50*value)+'%';
      $('v'+a).textContent=Math.round(value*100)+'%';
    }
  }
}
