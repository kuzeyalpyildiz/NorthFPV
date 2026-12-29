import bpy as b,math as m,sys,os
from mathutils import Vector,Quaternion
from math import pi,sin,cos
b.ops.wm.read_factory_settings(use_empty=True)
s=b.context.scene
s.render.engine='CYCLES';s.cycles.samples=24;s.cycles.use_denoising=False
s.render.resolution_x=900;s.render.resolution_y=510;s.render.resolution_percentage=100
s.render.film_transparent=True;s.render.image_settings.file_format='PNG';s.render.image_settings.color_mode='RGBA';s.view_settings.view_transform='AgX';s.view_settings.look='AgX - Medium High Contrast'
s.world=b.data.worlds.new('studio');s.world.color=(.32,.37,.46)
s.render.use_persistent_data=True
def mat(name,rgb,met=.25,rough=.32):
 a=b.data.materials.new(name);a.use_nodes=True
 n=a.node_tree.nodes.get('Principled BSDF');n.inputs[0].default_value=(*rgb,1);n.inputs['Metallic'].default_value=met;n.inputs['Roughness'].default_value=rough
 return a
black=mat('Graphite',(.021,.026,.036),.6);rub=mat('Rubber',(.008,.01,.015),.08,.58);alu=mat('Silver',(.41,.48,.56),.88,.2)
steel=mat('Titanium',(.087,.11,.14),.82,.25);white=mat('Ice',(.77,.81,.84),.25);gold=mat('Copper',(.69,.21,.055),.84,.25)
paint=mat('Paint',(.62,1,.015),.16,.24);glass=mat('Glass',(.008,.043,.11),.48,.08);blue=mat('Coating',(.14,.39,.8),.5,.15)
wire=mat('Power',(.52,.016,.003));pcb=mat('PCB',(.005,.065,.044));amber=mat('Plug',(.95,.35,.002))
def finish(o,ma,r=0):
 o.data.materials.append(ma)
 if r:
  a=o.modifiers.new('Edge','BEVEL');a.width=r;a.segments=3
  n=o.modifiers.new('Normals','WEIGHTED_NORMAL')
 return o
def box(p,size,ma=black,r=.03,rot=(0,0,0)):
 b.ops.mesh.primitive_cube_add(size=1,location=p);o=b.context.object
 for v in o.data.vertices:
  for i in range(3):v.co[i]*=size[i]
 o.rotation_euler=rot
 return finish(o,ma,r)
def cyl(p,rad,h,ma=steel,be=.012,rot=(0,0,0),n=32):
 b.ops.mesh.primitive_cylinder_add(vertices=n,radius=rad,depth=h,location=p,rotation=rot)
 return finish(b.context.object,ma,be)
def tube(points,r,ma):
 a=b.data.curves.new('Cable','CURVE');a.dimensions='3D';a.bevel_depth=r;a.bevel_resolution=3;a.resolution_u=10
 w=a.splines.new('BEZIER');w.bezier_points.add(len(points)-1)
 for c,p in zip(w.bezier_points,points):c.co=p;c.handle_left_type=c.handle_right_type='AUTO'
 o=b.data.objects.new('Lead',a);s.collection.objects.link(o);finish(o,ma)
def ring(p,R,r,ma=black):
 b.ops.mesh.primitive_torus_add(major_segments=64,minor_segments=10,major_radius=R,minor_radius=r,location=p);finish(b.context.object,ma)
def label(t,p,size,col,rot=(pi/2,0,0)):
 b.ops.object.text_add(location=p,rotation=rot);o=b.context.object;o.data.body=t;o.data.size=size;o.data.align_x='CENTER';o.data.align_y='CENTER';o.data.extrude=.002;o.data.space_character=1.12;o.data.shear=.15;finish(o,col)
def beam(a,c,w,h,ma):
 d=Vector(c)-Vector(a);o=box((Vector(a)+Vector(c))*.5,(d.length,w,h),ma,min(w,h)*.17);o.rotation_mode='QUATERNION';o.rotation_quaternion=d.to_track_quat('X','Z')
def lens(x,y,z,k):
 for j,(rad,dep,ma) in enumerate([(.26,.126,black),(.236,.06,steel),(.216,.033,alu),(.205,.027,rub),(.17,.02,glass),(.127,.008,black),(.099,.009,glass)]):
  cyl((x,y-dep*k/2,z),rad*k,dep*k,ma,.005,(pi/2,0,0),48);y-=dep*k
 cyl((x+.035*k,y,z+.048*k),.021*k,.01*k,blue,.001,(pi/2,0,0))
def prop(p,R,a,ma,count=3):
 for j in range(count):
  ang=a+2*pi*j/count;vs=[];faces=[]
  for i,(d,w,bend) in enumerate([(.04,.036,0),(.18,.06,.012),(.36,.091,.039),(.57,.106,.058),(.78,.098,.02),(.94,.063,-.046),(.994,.026,-.098),(1,.002,-.113)]):
   for side in [-1,1]:
    u=d*R;v=(bend+side*w)*R
    vs.append((u*cos(ang)-v*sin(ang),u*sin(ang)+v*cos(ang),side*w*(.54-.36*d)*R))
   if i:faces.append((2*i-2,2*i,2*i+1,2*i-1))
  mesh=b.data.meshes.new('blade');mesh.from_pydata(vs,[],faces);o=b.data.objects.new('blade',mesh);s.collection.objects.link(o);o.location=p;o.modifiers.new('foil','SOLIDIFY').thickness=.016;finish(o,ma,.007)
def motor(x,y,z,R,a,body,blade,count=3):
 k=R/1.31
 for rad,h,ma in [(.24,.06,black),(.236,.11,gold),(.263,.04,body),(.25,.14,black),(.239,.044,body),(.17,.03,steel),(.102,.08,blade)]:
  cyl((x,y,z+h*k/2),rad*k,h*k,ma,.009);z+=h*k
 for j in range(12):
  t=j*pi/6
  cyl((x+.21*k*cos(t),y+.21*k*sin(t),z-.113*k),.019*k,.012*k,rub,.002)
 prop((x,y,z),R,a,blade,count)
 cyl((x,y,z+.06*k),.093*k,.08*k,alu,.008,n=6);cyl((x,y,z+.104*k),.049*k,.026*k,rub,.003)
def quad(t):
 micro=t==1;cam=t==2
 for i in [-1,1]:
  for j in [-1,1]:
   x=i*(1.31 if micro else 1.79);y=j*(1.29 if micro else 1.56)
   ang=.52+i*.91+j*.41
   beam((i*.26,.13*j,.04),(x,y,.06),.297,.165,white if cam else black)
   if not cam:
    for k in [-1,0,1]:beam((i*.38,.16*j+.054*k,.13),(x*.94,y*.94+.054*k,.16),.032,.041,rub)
    beam((.59*x,.59*y,.145),(.69*x,.69*y,.145),.31,.06,steel)
   cyl((x,y,.014),.292,.213,white if cam else paint)
   cyl((x,y,-.104),.235,.048,steel)
   if cam:box((x,y,-.23),(.145,.24,.46),white,.055);box((x,y,-.47),(.15,.24,.05),rub)
   if micro:
    for z in [.0,.12,.24,.36,.48]:ring((x,y,z),1.246,.073,paint if z==.48 else black)
    for k in range(3):
     q=k*pi*2/3
     beam((x,y,.04),(x+1.22*cos(q),y+1.22*sin(q),.04),.065,.065,black)
   motor(x,y,.124,1.155 if micro else 1.49,ang,steel if cam else paint,black if cam or micro else paint,2 if cam else 3)
 if cam:
  box((0,0,.155),(1.49,2.86,.83),white,.34);box((0,.2,.46),(1.34,2.11,.34),white,.16)
  box((0,-.53,.638),(1.24,.25,.019),paint,.006)
  label('NORTH',(0,.36,.639),.218,black,(0,0,0))
  box((0,-1.37,.218),(1.19,.207,.287),black,.094)
  for i in [-1,1]:
   cyl((i*.399,-1.48,.22),.095,.03,glass,.006,(pi/2,0,0));box((i*.73,.28,.15),(.1,.8,.27),steel,.04)
   for k in range(6):box((i*.79,k*.107,.155),(.018,.061,.16),rub,.006)
  box((0,-1,-.275),(.39,.46,.44),steel,.06);box((0,-1.31,-.46),(.89,.56,.62),black,.12);lens(0,-1.59,-.46,1.06)
  return
 for z in [-.051,.653]:
  box((0,0,z),(.974,2.404,.085),black,.04)
  for i in [-1,1]:
   for j in [-1,1]:
    cyl((i*.39,j*.933,z+.05),.075,.035,alu,.004,n=6)
    cyl((i*.39,j*.933,z+.07),.034,.01,rub,.002,n=6)
 for i in [-1,1]:
  for k in [-.93,-.27,.5,.93]:
   cyl((i*.39,k,.31),.053,.65,paint if k<-.9 else steel)
 for z in [.1,.266,.397]:
  box((0,.126,z),(.801,.903,.049),pcb,.01)
  for k in range(5):box((.36,.134*k-.2,z+.056),(.105,.088,.077),alu,.009)
 box((0,-.91,.339),(.63,.63,.585),steel,.088);lens(0,-1.221,.35,1.13)
 for i in [-1,1]:
  box((i*.44,-.993,.351),(.105,.61,.59),paint,.04)
  cyl((i*.504,-.955,.36),.076,.033,black,.006,(0,pi/2,0))
  tube([(0,.35,.24),(.52*i,.77,.2),(1.02*i,.83,.7)],.033,rub)
  tube([(.19*i,1,.39),(.407*i,1.31,.865),(.65*i,1.54,1.237)],.028,steel)
  cyl((.656*i,1.55,1.26),.102,.34,black,.04,(-.48,.34*i,0))
  cyl((.692*i,1.61,1.37),.104,.026,paint,.003,(-.48,.34*i,0))
 box((0,0,.98),(.806,1.75,.58),rub,.088)
 for i in [-1,1]:
  box((0,.704*i,.99),(.815,.197,.56),steel,.045)
  box((0,.539*i,.962),(.869,.225,.725),black,.031)
  box((0,.539*i,1.321),(.851,.092,.024),paint,.01)
  tube([(.03*i,.86,.98),(.117*i,1.43,.84),(.32*i,1.64,.71)],.043,wire if i==1 else rub)
  box((.32*i,1.66,.71),(.127,.225,.15),amber,.018)
 label('NORTH',(0,-.883,1.01),.157,white)
 label('N  /  6S',(.409,0,1),.156,white,(pi/2,0,pi/2))
 label('N  0 1',(0,0,1.282),.224,white,(0,0,pi/2))
def rocket():
 for a,d,r,ma in [(-2.19,.44,.364,black),(-1.94,.089,.422,paint),(-1.77,.263,.442,white),(-.64,2.0,.476,black),(.413,.11,.473,white),(.604,.285,.461,paint),(1.228,.987,.443,steel),(1.86,.302,.391,black),(2.104,.18,.296,paint)]:
  cyl((0,a,0),r,d,ma,.048,(pi/2,0,0),48)
 lens(0,-2.412,0,1.27)
 for i in [-1,1]:
  for j in [-1,1]:
   x=i*1.179;z=j*1.179
   for y,w,ma in [(.325,.16,white),(.65,.51,paint),(1.16,.526,black)]:beam((0,y,0),(x,y,z),w,.135,ma)
   for y,d,r,ma in [(.27,.72,.17,steel),(.776,.375,.195,paint),(1.24,.565,.176,black)]:
    cyl((x,y,z),r,d,ma,.026,(pi/2,0,0))
   old=set(b.data.objects);prop((0,0,0),.863,i*.5+j*.325,black)
   for blade in set(b.data.objects)-old:blade.rotation_euler[0]=pi/2;blade.location=(x,-.085,z)
   cyl((x,-.119,z),.082,.115,alu,.013,(pi/2,0,0),8)
 label('NORTH',(.481,-.704,0),.23,white,(pi/2,0,pi/2))
def point(o,t):o.rotation_euler=(Vector(t)-o.location).to_track_quat('-Z','Y').to_euler()
def soft(p,w,e,c):
 b.ops.object.light_add(type='AREA',location=p);o=b.context.object;o.data.energy=e;o.data.shape='DISK';o.data.size=w;o.data.color=c;point(o,(0,0,0))
soft((-3,-5,8),5,1010,(1,.971,.93));soft((1,6,4),3,1350,(.64,.814,1));soft((5,-4,2),4,465,(.755,.862,1));soft((-5,2,.3),2,545,(1,.77,.45))
b.ops.object.camera_add(location=(6,-10,5.3));cam=b.context.object;s.camera=cam;cam.data.type='ORTHO'
root=os.path.dirname(__file__)
args=sys.argv[sys.argv.index('--')+1:]
for t in map(int,args[0]):
 old=set(b.data.objects)
 if t==3:rocket()
 else:quad(t)
 cam.location=(8,-8,3.4) if t==3 else (6,-10,4.9 if t!=1 else 6.1)
 point(cam,(0,0,.3 if t!=3 else 0))
 cam.rotation_euler=(cam.rotation_euler.to_quaternion()@Quaternion((0,0,1),.14 if t!=3 else .21)).to_euler()
 b.context.view_layer.update()
 coords=[cam.matrix_world.inverted()@o.matrix_world@Vector(v) for o in set(b.data.objects)-old for v in o.bound_box]
 lo=[min(v[i] for v in coords) for i in range(2)];hi=[max(v[i] for v in coords) for i in range(2)]
 cam.location+=cam.matrix_world.to_quaternion()@Vector(((hi[0]+lo[0])/2,(hi[1]+lo[1])/2,0))
 cam.data.ortho_scale=max(hi[0]-lo[0],(hi[1]-lo[1])*900/510)*1.032
 cols=[(.014,.257,1),(1,.083,.007),(.012,.83,.425),(.414,.052,1),(.685,.81,.97),(.53,1,.005)]
 for k in map(int,args[1]):
  paint.node_tree.nodes.get('Principled BSDF').inputs[0].default_value=(*cols[k],1)
  s.render.filepath=os.path.join(root,'art',f'd{t}{k}.png')
  b.ops.render.render(write_still=True)
 for o in set(b.data.objects)-old:b.data.objects.remove(o,do_unlink=True)
