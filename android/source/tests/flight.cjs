const assert=require('node:assert/strict'),fs=require('fs'),vm=require('vm');
const ctx={THREE:require('../assets/three.min.js')};
const Flight=vm.runInNewContext(fs.readFileSync(__dirname+'/../assets/flight.js','utf8')+';Flight',ctx);
const set={wind:0,rate:650,expo:.45},world={floor:()=>0,hit:()=>false,water:-1};
let f=new Flight(),c={throttle:.5,pitch:0,roll:0,yaw:0};
function run(s){for(let i=0;i<s*240;i++)f.step(c,set,world); console.log(f.time.toFixed(2),f.pos.toArray().map(x=>x.toFixed(3)),f.vel.length().toFixed(3),f.crash)}
f.reset('hover');run(6);assert(Math.abs(f.pos.y-2.6)<.05);
c.pitch=1;run(3);c.pitch=0;run(5);let hold=f.pos.clone();assert(f.vel.length()<.05);run(8);assert(f.pos.distanceTo(hold)<.05);
c.throttle=1;run(2);c.throttle=.5;run(4);assert(f.pos.y>10&&f.vel.length()<.1);
set.wind=4;run(10);assert(f.vel.length()<.25 && f.pos.distanceTo(f.lock)<.65);
for(let wind of [4,9]){
  set.wind=wind;c.pitch=.5;run(3);c.pitch=0;run(6);
  let station=f.pos.clone();run(18);assert(!f.braking&&f.pos.distanceTo(station)<.4);
}
set.wind=0;f.reset('acro');c.throttle=0;run(3);assert.equal(f.pos.y,.16);c.throttle=.53;run(1.4);assert(f.pos.y>5);
c.throttle=0;let climb=f.pos.y;run(.3);assert(f.pos.y>climb);
run(6);assert.equal(f.crash,'Hard landing');
f.reset('acro');f.pos.y=80;c.roll=1;run(.28);assert(f.up.y<-.9);c.roll=0;run(.3);assert(f.up.y<-.9);
console.log('Flight tests passed');
