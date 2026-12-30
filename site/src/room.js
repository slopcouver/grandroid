// The 3D room. Bundled with three.js (MIT licence, threejs.org) by build-room.sh.
import * as THREE from 'three';
import {GLTFLoader} from 'three/addons/loaders/GLTFLoader.js';
import {OrbitControls} from 'three/addons/controls/OrbitControls.js';
import {CSS3DRenderer,CSS3DObject} from 'three/addons/renderers/CSS3DRenderer.js';
import {RoomEnvironment} from 'three/addons/environments/RoomEnvironment.js';
import {actors,show} from './act.js';
const stage=document.getElementById('stage'),wait=document.getElementById('wait'),bar=wait.querySelector('progress');
const calm=matchMedia('(prefers-reduced-motion: reduce)').matches;
const fail=t=>{wait.hidden=false;wait.textContent=t;};
try{
 const r=new THREE.WebGLRenderer({antialias:true,alpha:true});r.setPixelRatio(Math.min(devicePixelRatio,2));r.toneMapping=THREE.ACESFilmicToneMapping;r.toneMappingExposure=1.05;r.shadowMap.enabled=true;r.shadowMap.type=THREE.PCFSoftShadowMap;
 const el=r.domElement;el.tabIndex=0;el.setAttribute('role','img');el.setAttribute('aria-label','A 3D living room with the projector, the controllers and two old robots. Use the menus to change the view.');stage.prepend(el);
 // The wall's picture is the real page element of the pretend screen (try.js), lying under this canvas and seen through a hole in it.
 const under=new CSS3DRenderer(),wallScene=new THREE.Scene(),tv=document.getElementById('tv');under.domElement.className='under3d';stage.prepend(under.domElement);
 const scene=new THREE.Scene();scene.background=new THREE.Color('#dcebe4');
 const pm=new THREE.PMREMGenerator(r);scene.environment=pm.fromScene(new RoomEnvironment(),.04).texture;scene.environmentIntensity=.8;
 const sun=new THREE.DirectionalLight('#fff1da',2.1);sun.castShadow=true;sun.shadow.mapSize.set(2048,2048);sun.shadow.bias=-.0004;sun.shadow.normalBias=.02;scene.add(sun,sun.target);const fill=new THREE.DirectionalLight('#e8f3ff',1.1);fill.position.set(-1.5,2.2,-3);scene.add(fill);
 const cam=new THREE.PerspectiveCamera(42,1,.02,60),ctl=new OrbitControls(cam,el);ctl.enablePan=false;ctl.touches.TWO=THREE.TOUCH.DOLLY_ROTATE;ctl.enableDamping=!calm;ctl.zoomSpeed=.8;ctl.maxPolarAngle=Math.PI*.495;ctl.minPolarAngle=.35;
 let need=true;const ask=()=>{need=true;};
 const size=()=>{const w=stage.clientWidth,h=stage.clientHeight;r.setSize(w,h,false);under.setSize(w,h);cam.aspect=w/h;cam.updateProjectionMatrix();ctl.rotateSpeed=.7*Math.min(1,h/576);ask();};new ResizeObserver(size).observe(stage);
 let views={},now='room',from=null,back=-Infinity,side=Infinity,far=12;
 // The room turns all the way round, like a doll's house: a wall, and what hangs on it, goes away while you look from behind it.
 const hung=[[],[]],peek=()=>{for(const [k,out] of [[0,cam.position.z<back],[1,cam.position.x>side]])for(const o of hung[k])if(o.visible===out){o.visible=!out;need=true;}};
 const goTo=(name,quick)=>{const v=views[name];if(!v)return;now=name;const wide=cam.aspect<1?1+(1-cam.aspect)*1.5:1;const to=v.at.clone().sub(v.look).multiplyScalar(wide).add(v.look);if(v.fit){const t=2*Math.tan(cam.fov*Math.PI/360);to.copy(v.look);to.z+=Math.max(v.fit.x*1.1/(t*cam.aspect),v.fit.y*1.5/t);}
  if(quick||calm){cam.position.copy(to);ctl.target.copy(v.look);ctl.update();ask();from=null;}else from={p:cam.position.clone(),t:ctl.target.clone(),to,look:v.look,s:performance.now()};};
 ctl.addEventListener('change',()=>{ask();});const hint=document.getElementById('hint');ctl.addEventListener('start',()=>{from=null;});
 let screen=null,table=null,act=null;
 new GLTFLoader().load('/room.glb',g=>{
  const root=g.scene;scene.add(root);root.traverse(o=>{if(o.isMesh){o.castShadow=o.receiveShadow=true;if(/beam/i.test(o.name)){o.castShadow=o.receiveShadow=false;}if(/wall/i.test(o.name)||/wall/i.test(o.parent?.name||''))o.castShadow=false;if(/^screen/i.test(o.name))screen=o;}});
  table=root.getObjectByName('ProjectorRemote');
  if(screen){screen.castShadow=screen.receiveShadow=false;screen.material=new THREE.MeshBasicMaterial({color:0,opacity:0,transparent:true,blending:THREE.NoBlending});screen.renderOrder=-1;
   screen.updateWorldMatrix(true,false);const b=new THREE.Box3().setFromObject(screen),o=new CSS3DObject(tv);b.getCenter(o.position);o.scale.setScalar((b.max.x-b.min.x)/1280);wallScene.add(o);tv.style.pointerEvents='none';}
  const V=(x,y,z)=>new THREE.Vector3(x,y,z),at=n=>{const o=root.getObjectByName(n);return o?new THREE.Box3().setFromObject(o).getCenter(V(0,0,0)):V(0,1,0);};
  const near=(n,dx,dy,dz,up=0)=>{const look=at(n);look.y+=up;return{look,at:look.clone().add(V(dx,dy,dz))};};
  views={room:{look:V(.15,.95,-.7),at:V(-.55,1.75,3.9)},projector:near('Projector_Body',.42,.22,-.5),board:near('BalanceBoard',1.15,.45,1.75,.72),chair:near('Knitter',-1.0,.3,-1.35,.05),wall:{look:at('Screen').add(V(0,-.07,0)),at:at('Screen').add(V(0,.05,3)),fit:screen&&new THREE.Box3().setFromObject(screen).getSize(V(0,0,0))}};
  const b=new THREE.Box3().setFromObject(root),c=b.getCenter(new THREE.Vector3()),R=b.getSize(new THREE.Vector3()).length();
  sun.position.set(-2.2,4.6,3.8);sun.target.position.copy(c);Object.assign(sun.shadow.camera,{left:-R/2,right:R/2,top:R/2,bottom:-R/2,near:.1,far:R*2.5});
  ctl.minDistance=.3;far=Math.max(R,12);for(const n of ['WallBack_Surface','WallSide_Surface']){const o=root.getObjectByName(n);if(!o)continue;const w=new THREE.Box3().setFromObject(o);if(n==='WallBack_Surface')back=w.max.z;else side=w.min.x;}ctl.maxDistance=far;
  for(const o of root.children){const w=new THREE.Box3().setFromObject(o),m=w.getCenter(V(0,0,0));if(/^(WallBack|Screen|LightBeam|Light_beam|Beam)/i.test(o.name)||w.min.y>.3&&m.z<back+.15)hung[0].push(o);else if(/^WallSide/i.test(o.name)||w.min.y>.3&&m.x>side-.15)hung[1].push(o);}size();goTo('room',true);wait.hidden=true;for(const x of document.querySelectorAll('.ctl,.zoom'))x.hidden=false;document.querySelector('.poster').hidden=true;hint.hidden=false;setTimeout(()=>hint.hidden=true,9000);act=actors(root,scene);document.getElementById('self').hidden=false;if(!calm)play(true);window.roomReady={cam,ctl,screen,table,walls:()=>[side,back],hung};
 },e=>{if(e.total)bar.value=e.loaded/e.total;},()=>fail('The room didn’t load. This is a picture of it. Please try again later.'));
 const pick=document.getElementById('views');pick.selectedIndex=0;pick.addEventListener('change',()=>goTo(pick.value));
 // The remote: a button, or the little one on the side table. While it's out, the keys work the screen and not the room.
 const deck=document.getElementById('deck'),hold=document.getElementById('hold'),take=out=>{if(out===!deck.hidden)return;if(out)halt();deck.hidden=!out;hold.setAttribute('aria-expanded',out);hold.textContent=out?'Put it away':'Remote';hint.hidden=true;label();if(out){pick.value='wall';size();goTo('wall');}};hold.onclick=()=>take(deck.hidden);
 const ray=new THREE.Raycaster(),hits=(e,things)=>{const b=el.getBoundingClientRect();ray.setFromCamera(new THREE.Vector2((e.clientX-b.left)/b.width*2-1,1-(e.clientY-b.top)/b.height*2),cam);return ray.intersectObjects(things,true).filter(h=>!/beam/i.test(h.object.name)&&shown(h.object));},shown=o=>{for(;o;o=o.parent)if(!o.visible)return false;return true;},ours=h=>{for(let o=h?.object;o;o=o.parent)if(o===screen||o===table)return o;};
 // A fingertip's width around the little remote counts as on it.
 const pad=e=>{const b=el.getBoundingClientRect(),v=new THREE.Box3().setFromObject(table).getCenter(new THREE.Vector3()).project(cam);return !(v.z<1&&Math.hypot((v.x+1)/2*b.width+b.left-e.clientX,(1-v.y)/2*b.height+b.top-e.clientY)<20);};
 // Left alone, the screen shows itself off and the robots play along. Taking the remote or tapping the screen takes over; the robots then follow what you open.
 const self=document.getElementById('self'),auto=document.getElementById('auto'),noise=document.getElementById('noise');let running=false,moving=false,script=null,wait2=0,sound=false;
 const label=()=>{auto.textContent=running?'Pause autoplay':'Start autoplay';noise.textContent=sound?'Sound off':'Sound on';noise.hidden=!deck.hidden;},hear=s=>{sound=s;tv.quiet(!s);label();};
 const play=go=>{if(go){if(!deck.hidden){take(false);pick.value='room';goTo('room');}script=script||show(tv);tv.freeze(false);}else tv.freeze(true);running=moving=go;label();},halt=()=>{if(running||script){running=false;script=null;wait2=0;}tv.freeze(false);hear(true);};
 auto.onclick=()=>play(!running);noise.onclick=()=>hear(!sound);tv.quiet(true);label();
 const step=dt=>{if(running){if(typeof wait2==='function'?wait2():(wait2-=dt)<=0)wait2=script.next().value;const s=tv.now().lean;if(s&&!s.over){const f=v=>Math.max(-1,Math.min(1,v/230));tv.lean.hold?.(f(s.t.x-s.b.x),f(s.t.y-s.b.y));}}return act(dt,tv.now(),moving);};
 let press=null;el.addEventListener('pointerdown',e=>{press=e.isPrimary?{x:e.clientX,y:e.clientY,t:performance.now()}:null;});
 // On click, not on pointerup: a button that slides under the finger must not get the same tap.
 el.addEventListener('click',e=>{if(!press||!screen||Math.hypot(e.clientX-press.x,e.clientY-press.y)>8||performance.now()-press.t>600)return;const h=hits(e,scene.children)[0],o=ours(h);if(o===screen){hint.hidden=true;halt();tv.tap(h.uv.x*1280,h.uv.y*720);}else if(o===table||table&&!pad(e))take(true);});
 el.addEventListener('pointermove',e=>{if(e.buttons||!screen||e.pointerType==='touch')return;el.style.cursor=hits(e,[screen,table].filter(Boolean)).length?'pointer':'';});
 document.getElementById('reset').onclick=()=>{pick.selectedIndex=0;goTo('room');};
 document.getElementById('in').onclick=()=>zoom(.8);document.getElementById('out').onclick=()=>zoom(1.25);
 const zoom=k=>{from=null;const d=cam.position.clone().sub(ctl.target),n=Math.min(ctl.maxDistance,Math.max(.3,d.length()*k));cam.position.copy(ctl.target).add(d.setLength(n));ctl.update();ask();};
 el.addEventListener('keydown',e=>{if(!deck.hidden&&!/^[-+=0]$/.test(e.key))return tv.keys(e);const a={ArrowLeft:[-.12,0],ArrowRight:[.12,0],ArrowUp:[0,-.08],ArrowDown:[0,.08]}[e.key];if(e.key==='+'||e.key==='=')zoom(.9);else if(e.key==='-')zoom(1.1);else if(e.key==='0')document.getElementById('reset').click();else if(a){const s=new THREE.Spherical().setFromVector3(cam.position.clone().sub(ctl.target));s.theta+=a[0];s.phi=Math.min(ctl.maxPolarAngle,Math.max(ctl.minPolarAngle,s.phi+a[1]));cam.position.setFromSpherical(s).add(ctl.target);ctl.update();ask();}else return;e.preventDefault();});
 let seen=true;new IntersectionObserver(e=>{seen=e[0].isIntersecting;}).observe(stage);
 const touch=matchMedia('(pointer: coarse)').matches;let then=0,odd=false;
 r.setAnimationLoop(t=>{if(!seen)return;if(from){const k=Math.min(1,(performance.now()-from.s)/1100),e=k<.5?4*k**3:1-((-2*k+2)**3)/2;cam.position.lerpVectors(from.p,from.to,e);ctl.target.lerpVectors(from.t,from.look,e);need=true;if(k===1)from=null;}
  if(ctl.update())need=true;peek();if(act&&t-then>(touch?30:12)){const dt=Math.min(.1,(t-then)/1000);then=t;if(step(dt)){need=true;odd=!odd;if(touch)r.shadowMap.needsUpdate=odd;}r.shadowMap.autoUpdate=!(touch&&moving);}if(need){need=false;r.render(scene,cam);under.render(wallScene,cam);}});
}catch(e){console.warn(e);fail('This browser can’t show 3D, so here’s a picture of the room.');}
