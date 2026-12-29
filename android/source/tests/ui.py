"""Smoke-test the exact packaged web assets with Chromium and Python Playwright."""
from pathlib import Path
import os
from playwright.sync_api import sync_playwright
with sync_playwright() as w:
    b=w.chromium.launch(executable_path=os.environ.get("CHROME"),args=['--enable-unsafe-swiftshader','--use-gl=angle','--use-angle=swiftshader'])
    p=b.new_page(viewport={'width':800,'height':360},has_touch=True)
    # Step rAF on demand so even a software rasterizer can exercise the full UI.
    p.add_init_script("window.requestAnimationFrame=cb=>{window.nextFrame=cb; return 1}")
    errors=[]
    p.on('pageerror',lambda m:errors.append(str(m)))
    p.goto((Path(__file__).resolve().parents[1]/'assets/index.html').as_uri())
    E=p.evaluate
    E('window.NorthAndroid={sticks:s=>window.stickNames=s, switches:()=>window.opened=true,manualArm:()=>false,started:()=>true};boot()')
    def click(id):
        p.locator('#'+id).tap(timeout=15000)
    def frame():
        E('nextFrame(performance.now()+120)')
    assert E('state==="home" && !$("home").hidden')
    click("launch")
    assert E('mode==="acro"&&state==="flying"')
    frame()
    left=p.locator('#left').bounding_box()
    p.touchscreen.tap(left['x']+left['width']/2,left['y']+left['height']*.715)
    assert abs(E('fingers.throttle')-.25)<.02
    assert E('fingers.yaw===0')
    right=p.locator('#right').bounding_box()
    cdp=p.context.new_cdp_session(p)
    points=[dict(x=left['x']+left['width']*.6,y=left['y']+left['height']*.3,id=2),dict(x=right['x']+right['width']*.8,y=right['y']+right['height']*.3,id=3)]
    cdp.send("Input.dispatchTouchEvent",dict(type='touchStart',touchPoints=points))
    assert E('fingers.throttle>.65 && fingers.roll>.4 && fingers.yaw>0 && fingers.pitch>.2')
    cdp.send("Input.dispatchTouchEvent",dict(type='touchEnd',touchPoints=[]))
    assert E('fingers.throttle>.65 && fingers.roll===0 && fingers.pitch===0 && fingers.yaw===0')
    click('restart')
    assert E('fingers.throttle===0')
    click('stop');click('leave');click('hover');click('launch')
    assert E('mode==="hover"&&fingers.throttle===.5')
    p.touchscreen.tap(left['x']+left['width']/2,left['y']+left['height']*.7)
    assert E('fingers.throttle===.5')
    E('for(let j=0;j<1400;j++) flight.step(fingers,config,world)')
    assert E('flight.pos.y>2.5&&flight.pos.y<2.7')
    click('stop');click('flightSettings')
    E('$("cfggimbal").value=-33;$("cfggimbal").dispatchEvent(new Event("input"))')
    click('done');click('resume')
    assert E('config.gimbal===-33&&state==="flying"')
    click('stop');click('leave');click('acro')
    print("PASS touch controls, two fingers, reset, pause, settings, hover takeoff")
    def packet(a=0,b=0,c=0,d=0):
        E("v=>txInput('Synthetic HID',v)",dict(X=a,Y=b,RX=c,RY=d))
    click('controls');packet();click('cal');click('capture')
    for values in [(0,0,-.89,0),(0,0,.91,0),(0,.93,0,0),(0,-.9,0,0),(0,0,0,-.94),(0,0,0,1),(1,0,0,0),(-1,0,0,0)]:
        packet(*values);E('livePanel()');click('capture')
    assert E('stickNames')=='RX,Y,RY,X'
    click('switches');assert E('opened')
    packet(0,0,.455,0);E('livePanel()')
    assert E('$("vthrottle").textContent')=='25%'
    click('useRadio');click('launch');frame()
    assert E('waiting && input==="radio" && $("left").hidden')
    packet(0,0,.91,0);frame()
    assert E('!waiting && controlsNow().throttle===0')
    packet(0,0,-.89,0)
    assert E('controlsNow().throttle===1')
    packet(0,0,.455,0)
    assert E('Math.abs(controlsNow().throttle-.25)<.001')
    E("txLost()");assert E('state==="paused"')
    click('leave');packet()
    assert E('ready()&&input==="radio"')
    click('hover');click('launch');frame()
    assert E('!waiting && controlsNow().throttle===.5')
    print("PASS simulated reversed USB axes, persistence, 0/25/50/100% throttle, start interlocks, loss of radio")
    E('radioAction(6)');assert E('state==="paused"')
    E('radioAction(7)');assert E('state==="flying"')
    E('radioAction(8)');assert E('state==="paused"')
    E('radioAction(8)');assert E('state==="flying"')
    E('radioAction(4)');assert E('mode==="acro"&&flight.mode==="acro"')
    E('radioAction(5)');assert E('mode==="hover"&&flight.mode==="hover"')
    for cmd,scale in [(10,.58),(11,1),(12,1.28)]:
        E('radioAction('+str(cmd)+')');assert E('flight.rateScale')==scale
    E('radioAction(13)');assert E('cameraNudge')==5
    E('radioAction(14);radioAction(14)');assert E('cameraNudge')==-5
    E('radioAction(15)');assert E('cameraNudge')==0
    E('radioAction(16)');assert E('$("hud").classList.contains("clean")')
    E('window.NorthAndroid.manualArm=()=>true; radioAction(9)');assert E('flight.disarmed')
    E('radioAction(1)');assert E('!flight.disarmed')
    E('radioAction(2)');assert E('flight.disarmed')
    packet(0,0,-.89,0);E('radioAction(3)');assert E('flight.disarmed')
    packet();E('radioAction(3)');assert E('!flight.disarmed')
    E('radioAction(17)');assert E('state==="home"')
    print('PASS native bridge and all 17 Alpine Lake actions')
    assert not errors,errors
    b.close()
