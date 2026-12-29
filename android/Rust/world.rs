// NorthFPV world sampler. No allocator or OS calls. Each JNI entry uses plain
// numbers so the renderer and the collision engine can sample independently.
#![no_std]
fn mix(seed:u32,x:i32,z:i32)->u32{
    let mut h=seed.wrapping_mul(0x9e3779b9)^(x as u32).wrapping_mul(73856093)^(z as u32).wrapping_mul(19349663);
    h=(h^(h>>16)).wrapping_mul(0x7feb352d);
    h=(h^(h>>15)).wrapping_mul(0x846ca68b);
    h^(h>>16)
}
fn rnd(s:u32,x:i32,z:i32)->f64{(mix(s,x,z)>>8) as f64/16777216.0}
fn fl(x:f64)->i32{let n=x as i32;n-((n as f64>x) as i32)}
fn ease(a:f64)->f64{let x=if a<=0.0{0.0}else if a>=1.0{1.0}else{a};x*x*(3.0-2.0*x)}
fn lerp(x:f64,y:f64,p:f64)->f64{x+(y-x)*p}
fn noise(s:u32,x:f64,z:f64)->f64{
 let a=fl(x);let b=fl(z);let u=ease(x-a as f64);let v=ease(z-b as f64);
 lerp(lerp(rnd(s,a,b),rnd(s,a+1,b),u),lerp(rnd(s,a,b+1),rnd(s,a+1,b+1),u),v)
}
fn ridge(s:u32,x:f64,z:f64)->f64{
 let mut a=0.0;let mut r=1.0;let mut k=0.52;
 for i in 0..5{
  let t=1.0-(2.0*noise(s+i,x*r,z*r)-1.0).abs();
  a+=t*t*k;r*=2.11;k*=0.5;
 }
 a
}
fn modulo(x:f64,width:f64)->f64{x-fl(x/width) as f64*width}
fn terrain(s:u32,id:i32,x:f64,z:f64)->f64{
 if id==3{return 0.0;}
 if id==2{
   let port=(modulo(x-177.0+52.0*(noise(s,2.0,z/720.0)-0.5)+576.0,1152.0)-576.0).abs()-108.0;
   let dock=(modulo(z+298.0,768.0)-384.0).abs()-23.0;
   let inlet=dock.hi((modulo(x+46.0,1152.0)-280.0).abs()-196.0);
   return (2.4*(port.lo(inlet)-2.0)).hi(-14.0).lo(0.0);
 }
 if id==1{
   let center=20.0+180.0*(noise(s,75.0,z/330.0)-0.5)*ease(z.abs()/190.0)+8.0*(noise(s,12.0,z/49.0)-0.5);
   let d=(x-center).abs();let channel=((d-13.0)*0.7).hi(-14.0).lo(1.4);
   let k=ridgemap(s,x,z);
   let wall=ease((d-43.0-31.0*noise(s,z/95.0,7.0)+16.0*k)/29.0);
   let mesa=ease((noise(s,x/178.0+4.0,z/164.0)-0.49)/0.19)*ease((d-48.0)/42.0);
   let h=channel+ease((d-13.0)/29.0)*k*23.0+wall*(54.0+124.0*noise(s,x/267.0,z/238.0)+23.0*k)+mesa*106.0;
   let band=modulo(h,9.0);
   return (h+ease((h-7.0)/21.0)*(ease(band/9.0)*9.0-band))*ease((x.abs().hi(z.abs())-13.0)/21.0);
 }
 let axis=185.0+214.0*(noise(s,32.0,z/390.0)-0.5)+38.0*(noise(s,12.0,z/102.0)-0.5);
 let d=(x-axis).abs();let edge=d-70.0-54.0*noise(s,z/140.0,12.0);
 let ridge_mask=ease((d-158.0)/409.0);
 let alpine=ridge(s,x/490.0,z/490.0);
 let hills=noise(s,x/125.0,z/121.0);
 let base=(edge*0.46).lo(0.0).hi(-41.0)+ease(edge/86.0)*(hills*32.0+ridgemap(s,x,z)*11.0+ridge_mask*(48.0+alpine*498.0));
 let apron=(x.abs()-66.0).hi((z+45.0).abs()-142.0);
 base*ease(apron/60.0)
}
fn ridgemap(s:u32,x:f64,z:f64)->f64{
 0.68*noise(s,x/62.0,z/73.0)+0.24*noise(s,x/24.0,z/26.0)+0.08*noise(s,x/10.0,z/10.0)
}
#[no_mangle]
pub extern "system" fn Java_studio_north_fpv_Atlas_sample(_:usize,_:usize,s:u32,id:i32,x:f64,z:f64)->f64{
 if id==4{noise(s,x,z)}else{terrain(s,id,x,z)}
}
#[no_mangle]
pub extern "system" fn Java_studio_north_fpv_Atlas_cell(_:usize,_:usize,s:u32,x:i32,z:i32)->u32{mix(s,x,z)}
#[cfg(target_os="windows")]
#[no_mangle]
pub static _fltused:i32=0;
trait Bound{fn hi(self,b:f64)->f64;fn lo(self,b:f64)->f64;}
impl Bound for f64 {
 fn hi(self,b:f64)->f64{if self>b{self}else{b}}
 fn lo(self,b:f64)->f64{if self<b{self}else{b}}
}
