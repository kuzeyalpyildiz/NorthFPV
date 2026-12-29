// SI units, right handed, Y up. Nose faces -Z. Positive pitch command = nose down.
const V=THREE.Vector3,Q=THREE.Quaternion, RAD=Math.PI/180;
const clamp=(x,a,b)=>Math.max(a,Math.min(x,b)), mix=(a,b,t)=>a+(b-a)*t;
const G=9.80665, STEP=1/240;
const craft={
  acro:{mass:.68,arm:.084,I:new V(.0031,.0053,.0034),max:10.2,delay:.021,k:.016,cd:[.018,.047,.016],damping:.125},
  hover:{mass:.91,arm:.116,I:new V(.007,.011,.007),max:6.3,delay:.049,k:.022,cd:[.034,.063,.032],damping:.24}
};
class Flight {
  constructor(){this.pos=new V();this.vel=new V();this.rot=new Q();this.omega=new V();
    this.up=new V();this.temp=new V();this.target=new V();this.goal=new Q();this.inv=new Q();
    this.err=new Q();this.lock=new V();this.rpm=new Float64Array(4);this.cmd=new Float64Array(4);
    this.reset('acro');
  }
  reset(mode){
    this.disarmed=false;this.rateScale=1;this.mode=mode;this.p={...craft[mode],I:craft[mode].I.clone()};this.pos.set(0,.16,64);this.rot.identity();
    this.vel.set(0,0,0);this.omega.set(0,0,0);this.rpm.fill(0);this.cmd.fill(0);
    this.heading=0;this.lock.copy(this.pos);this.lock.y=2.6;this.braking=false;this.brakeTime=0;
    this.time=0;this.airborne=false;this.crash='';this.speed=0;this.thrust=0;
  }
  selectMode(mode){
    // Preserve position, heading, momentum and elapsed time when the pilot changes mode.
    this.mode=mode;this.p={...craft[mode],I:craft[mode].I.clone()};
    let q=this.rot;
    this.heading=Math.atan2(2*(q.w*q.y+q.x*q.z),1-2*(q.y*q.y+q.x*q.x));
    this.lock.copy(this.pos);if(!this.airborne)this.lock.y+=2.44;
    this.braking=false;this.brakeTime=0;
    if(this.airborne&&!this.disarmed)this.rpm.fill(Math.sqrt(this.p.mass*G/(4*this.p.max)));
  }
  // Cascaded position, velocity and attitude loops for the camera quad.
  autopilot(c,dt){
    let {pos,vel,lock,target,up,temp,goal,rot,err,p}=this;
    this.heading-=c.yaw*this.rateScale*1.85*dt;
    let sn=Math.sin(this.heading),cs=Math.cos(this.heading),x=c.roll,z=-c.pitch;
    let mag=Math.hypot(x,z),vx=0,vz=0;
    if(mag>.06){
      let s=11*this.rateScale*Math.min(1,(mag-.06)/.94)/mag;
      vx=s*(x*cs+z*sn);vz=s*(z*cs-x*sn);this.braking=true;this.brakeTime=0;
    } else {
      if(this.braking && (Math.hypot(vel.x,vel.z)<.33 || (this.brakeTime+=dt)>2.8)){
        this.braking=false;lock.x=pos.x;lock.z=pos.z;
      }
      if(!this.braking){
        vx=clamp((lock.x-pos.x)*1.25,-4,4);
        vz=clamp((lock.z-pos.z)*1.25,-4,4);
      }
    }
    let y=2*c.throttle-1;
    if(Math.abs(y)>.105) lock.y+=Math.sign(y)*(Math.abs(y)-.105)/.895*(y>0?4.5:3.4)*dt;
    lock.y=clamp(lock.y,Math.max(.16,this.floor+.16,pos.y-3),Math.max(this.floor+.16,Math.min(260,pos.y+3)));
    let ay=G+clamp(3.5*(clamp((lock.y-pos.y)*2,-3.4,4.5)-vel.y),-5,6);
    // Feed forward the drag needed to maintain a position in crosswind.
    let relX=vx-this.windX,relZ=vz-this.windZ;
    let drag=(p.damping*1.28+.6125*p.cd[0]*Math.hypot(relX,relZ))/p.mass;
    let ax=2.15*(vx-vel.x)+drag*relX,az=2.15*(vz-vel.z)+drag*relZ,scale=Math.min(1,5.9/(Math.hypot(ax,az)+1e-7));
    // Find the shortest rotation from world up to the target thrust direction.
    temp.set(ax*scale,ay,az*scale).normalize();
    goal.setFromUnitVectors(tempUp,temp);
    err.setFromAxisAngle(tempUp,this.heading);goal.multiply(err);
    err.copy(rot).conjugate().multiply(goal);
    target.set(err.x,err.y,err.z).multiplyScalar(err.w<0?-14:14).clampLength(0,3.4);
    target.y-=c.yaw*this.rateScale*1.85;
    return p.mass*ay/Math.max(.68,up.y)/4;
  }
  step(c,set,world,dt=STEP){
    if(this.crash)return;
    let {p,pos,vel,rot,omega:w,up,temp,target,inv,rpm,cmd}=this;
    let i=p.I,acro=this.mode==='acro';
    if(acro){
      let mass=(set.grams||680)*.001;
      if(p.mass!==mass){p.mass=mass;i.copy(craft.acro.I).multiplyScalar(mass/craft.acro.mass)}
      p.max=(set.newtons||40.8)/4;
    }
    this.time+=dt;
    this.windX=set.wind*(.8+.2*Math.sin(.83*this.time));
    this.windZ=set.wind*.29*Math.cos(this.time*.65);
    this.floor=world.floor(pos.x,pos.z);
    up.set(0,1,0).applyQuaternion(rot);
    let collective;
    if(this.disarmed){target.set(0,0,0);collective=0}
    else if(acro){
      let e=set.expo,k=RAD*set.rate*this.rateScale;
      target.set(-c.pitch*k*(1-e+e*c.pitch*c.pitch),-c.yaw*k*.78*(1-e+e*c.yaw*c.yaw),-c.roll*k*(1-e+e*c.roll*c.roll));
      let t=c.throttle;collective=p.max*(.008+.18*t+.812*t*t);
    }else collective=this.autopilot(c,dt);
    // Body rate feedback + gyroscopic decoupling. X mixer preserves torque at idle.
    let gain=acro?34:16;
    let mx=((target.x-w.x)*gain*i.x+(i.z-i.y)*w.y*w.z)/(4*p.arm);
    let my=((target.y-w.y)*gain*i.y+(i.x-i.z)*w.x*w.z)/(4*p.k);
    let mz=((target.z-w.z)*gain*i.z+(i.y-i.x)*w.x*w.y)/(4*p.arm);
    cmd[0]=mx+my-mz;cmd[1]=mx-my+mz;cmd[2]=-mx+my+mz;cmd[3]=-mx-my-mz;
    let high=Math.max(cmd[0],cmd[1],cmd[2],cmd[3]),low=Math.min(cmd[0],cmd[1],cmd[2],cmd[3]);
    let s=Math.min(1,(p.max-.035)/(high-low+1e-9));
    collective=clamp(collective,.035-s*low,p.max-s*high);
    let total=0;
    for(let n=0;n<4;n++){
      let goal=this.disarmed?0:Math.sqrt(Math.max(0,collective+cmd[n]*s)/p.max);
      rpm[n]+=(goal-rpm[n])*(1-Math.exp(-dt/(p.delay*(goal>rpm[n]?1:1.28))));
      cmd[n]=p.max*rpm[n]*rpm[n];total+=cmd[n];
    }
    let a=cmd[0],b=cmd[1],d=cmd[2],f=cmd[3];
    let wx=w.x,wy=w.y,wz=w.z;
    w.x+=dt*((p.arm*(a+b-d-f)-(i.z-i.y)*wy*wz)/i.x-.48*wx);
    w.y+=dt*((p.k*(a-b+d-f)-(i.x-i.z)*wx*wz)/i.y-.62*wy);
    w.z+=dt*((p.arm*(-a+b+d-f)-(i.y-i.x)*wx*wy)/i.z-.48*wz);
    let rate=w.length();
    if(rate>1e-7){
      temp.copy(w).multiplyScalar(1/rate);
      rot.multiply(this.err.setFromAxisAngle(temp,dt*rate)).normalize();
    }
    // Air-relative, body-axis drag and a small near-surface induced lift term.
    let agl=pos.y-this.floor;
    temp.copy(vel);
    temp.x-=this.windX;temp.z-=this.windZ;
    temp.applyQuaternion(inv.copy(rot).conjugate());
    let speed=temp.length(),drag=p.damping*(.28+Math.sqrt(total/(G*p.mass)));
    temp.x*=-(.6125*p.cd[0]*speed+drag);
    temp.y*=-(.6125*p.cd[1]*speed+.35*drag);
    temp.z*=-(.6125*p.cd[2]*speed+drag);
    temp.y+=total*(1+.055*Math.exp(-Math.max(0,agl-.16)*5));
    vel.addScaledVector(temp.applyQuaternion(rot),dt/p.mass);vel.y-=G*dt;
    pos.addScaledVector(vel,dt);this.thrust=total/(4*p.max);
    this.speed=vel.length();
    if(pos.y<this.floor+.16){
      if(this.floor<=world.water+.001)this.crash='Water landing';
      else if(this.airborne&&(vel.y< -4.3||up.y<.72||Math.hypot(vel.x,vel.z)>7))this.crash='Hard landing';
      pos.y=this.floor+.16;vel.y=Math.max(0,vel.y);
      vel.x*=.92;vel.z*=.92;this.airborne=false;
      if(acro){w.set(0,0,0);this.heading=Math.atan2(2*(rot.w*rot.y+rot.x*rot.z),1-2*(rot.y**2+rot.x**2))}
      rot.setFromAxisAngle(tempUp,this.heading);
    }else if(agl>.24)this.airborne=true;
    if(pos.y>330||Math.hypot(pos.x,pos.z)>565)this.crash='Outside flight area';
    else if(world.hit(pos))this.crash='Obstacle strike';
  }
}
const tempUp=new V(0,1,0);
