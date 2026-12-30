// The 3D room. Bundled with three.js (MIT licence, threejs.org) by build-room.sh.
import * as THREE from 'three';
import {GLTFLoader} from 'three/addons/loaders/GLTFLoader.js';
import {OrbitControls} from 'three/addons/controls/OrbitControls.js';
import {RoomEnvironment} from 'three/addons/environments/RoomEnvironment.js';
const stage=document.getElementById('stage'),wait=document.getElementById('wait'),bar=wait.querySelector('progress');
const calm=matchMedia('(prefers-reduced-motion: reduce)').matches;
const fail=t=>{wait.hidden=false;wait.textContent=t;};
try{
 const r=new THREE.WebGLRenderer({antialias:true});r.setPixelRatio(Math.min(devicePixelRatio,2));r.toneMapping=THREE.ACESFilmicToneMapping;r.toneMappingExposure=1.05;r.shadowMap.enabled=true;r.shadowMap.type=THREE.PCFSoftShadowMap;
 const el=r.domElement;el.tabIndex=0;el.setAttribute('role','img');el.setAttribute('aria-label','A 3D living room with the projector, the controllers and two old robots. Use the menus to change the view.');stage.prepend(el);
 const scene=new THREE.Scene();scene.background=new THREE.Color('#dcebe4');
 const pm=new THREE.PMREMGenerator(r);scene.environment=pm.fromScene(new RoomEnvironment(),.04).texture;scene.environmentIntensity=.8;
 const sun=new THREE.DirectionalLight('#fff1da',2.1);sun.castShadow=true;sun.shadow.mapSize.set(2048,2048);sun.shadow.bias=-.0004;sun.shadow.normalBias=.02;scene.add(sun,sun.target);const fill=new THREE.DirectionalLight('#e8f3ff',1.1);fill.position.set(-1.5,2.2,-3);scene.add(fill);
 const cam=new THREE.PerspectiveCamera(42,1,.02,60),ctl=new OrbitControls(cam,el);ctl.enablePan=false;ctl.touches.TWO=THREE.TOUCH.DOLLY_ROTATE;ctl.enableDamping=!calm;ctl.zoomSpeed=.8;ctl.maxPolarAngle=Math.PI*.495;ctl.minPolarAngle=.35;
 let need=true;const ask=()=>{need=true;};
 const size=()=>{const w=stage.clientWidth,h=stage.clientHeight;r.setSize(w,h,false);cam.aspect=w/h;cam.updateProjectionMatrix();ctl.rotateSpeed=.7*Math.min(1,h/576);ask();};new ResizeObserver(size).observe(stage);
 let views={},now='room',from=null,back=-Infinity,side=Infinity,far=12;
 // The room turns all the way round, like a doll's house: a wall, and what hangs on it, goes away while you look from behind it.
 const hung=[[],[]],peek=()=>{for(const [k,out] of [[0,cam.position.z<back],[1,cam.position.x>side]])for(const o of hung[k])if(o.visible===out){o.visible=!out;need=true;}};
 const goTo=(name,quick)=>{const v=views[name];if(!v)return;now=name;const wide=cam.aspect<1?1+(1-cam.aspect)*1.5:1;const to=v.at.clone().sub(v.look).multiplyScalar(wide).add(v.look);
  if(quick||calm){cam.position.copy(to);ctl.target.copy(v.look);ctl.update();ask();from=null;}else from={p:cam.position.clone(),t:ctl.target.clone(),to,look:v.look,s:performance.now()};};
 ctl.addEventListener('change',()=>{ask();});const hint=document.getElementById('hint');ctl.addEventListener('start',()=>{hint.hidden=true;from=null;});
 let screen=null,video=null;const loader=new THREE.TextureLoader();
 const put=t=>{t.colorSpace=THREE.SRGBColorSpace;t.flipY=screen.userData.flip;const m=screen.material;m.map?.dispose?.();m.map=t;m.needsUpdate=true;ask();};
 const show=(src,moving)=>{if(!screen)return;if(video){video.pause();video.removeAttribute('src');video.load();video=null;}
  if(moving){video=document.createElement('video');Object.assign(video,{src,muted:true,loop:true,playsInline:true});const v=video;v.addEventListener('loadeddata',()=>{if(v===video)put(new THREE.VideoTexture(v));},{once:true});v.play().catch(()=>{});}
  else loader.load(src,put);};
 new GLTFLoader().load('/room.glb',g=>{
  const root=g.scene;scene.add(root);root.traverse(o=>{if(o.isMesh){o.castShadow=o.receiveShadow=true;if(/beam/i.test(o.name)){o.castShadow=o.receiveShadow=false;}if(/wall/i.test(o.name)||/wall/i.test(o.parent?.name||''))o.castShadow=false;if(/^screen/i.test(o.name))screen=o;}});
  if(screen){screen.castShadow=screen.receiveShadow=false;screen.userData.flip=false;screen.material=new THREE.MeshBasicMaterial({map:screen.material.emissiveMap||screen.material.map,toneMapped:false});}
  const V=(x,y,z)=>new THREE.Vector3(x,y,z),at=n=>{const o=root.getObjectByName(n);return o?new THREE.Box3().setFromObject(o).getCenter(V(0,0,0)):V(0,1,0);};
  const near=(n,dx,dy,dz,up=0)=>{const look=at(n);look.y+=up;return{look,at:look.clone().add(V(dx,dy,dz))};};
  views={room:{look:V(.15,.95,-.7),at:V(-.55,1.75,3.9)},projector:near('Projector_Body',.42,.22,-.5),board:near('BalanceBoard',1.15,.45,1.75,.72),chair:near('Knitter',-1.0,.3,-1.35,.05),wall:{look:at('Screen'),at:at('Screen').add(V(0,.05,3))}};
  const b=new THREE.Box3().setFromObject(root),c=b.getCenter(new THREE.Vector3()),R=b.getSize(new THREE.Vector3()).length();
  sun.position.set(-2.2,4.6,3.8);sun.target.position.copy(c);Object.assign(sun.shadow.camera,{left:-R/2,right:R/2,top:R/2,bottom:-R/2,near:.1,far:R*2.5});
  ctl.minDistance=.3;far=Math.max(R,12);for(const n of ['WallBack_Surface','WallSide_Surface']){const o=root.getObjectByName(n);if(!o)continue;const w=new THREE.Box3().setFromObject(o);if(n==='WallBack_Surface')back=w.max.z;else side=w.min.x;}ctl.maxDistance=far;
  for(const o of root.children){const w=new THREE.Box3().setFromObject(o),m=w.getCenter(V(0,0,0));if(/^(WallBack|Screen|LightBeam|Light_beam|Beam)/i.test(o.name)||w.min.y>.3&&m.z<back+.15)hung[0].push(o);else if(/^WallSide/i.test(o.name)||w.min.y>.3&&m.x>side-.15)hung[1].push(o);}size();goTo('room',true);wait.hidden=true;for(const x of document.querySelectorAll('.ctl,.zoom'))x.hidden=false;document.querySelector('.poster').hidden=true;hint.hidden=false;setTimeout(()=>hint.hidden=true,7000);window.roomReady={cam,ctl,walls:()=>[side,back],hung};
 },e=>{if(e.total)bar.value=e.loaded/e.total;},()=>fail('The room didn’t load. This is a picture of it. Please try again later.'));
 for(const [id,fn] of [['views',goTo],['wall',v=>show(v,v.endsWith('.mp4'))]]){const x=document.getElementById(id);x.selectedIndex=0;x.addEventListener('change',()=>fn(x.value));}
 document.getElementById('reset').onclick=()=>{document.getElementById('views').selectedIndex=0;goTo('room');};
 document.getElementById('in').onclick=()=>zoom(.8);document.getElementById('out').onclick=()=>zoom(1.25);
 const zoom=k=>{from=null;const d=cam.position.clone().sub(ctl.target),n=Math.min(ctl.maxDistance,Math.max(.3,d.length()*k));cam.position.copy(ctl.target).add(d.setLength(n));ctl.update();ask();};
 el.addEventListener('keydown',e=>{const a={ArrowLeft:[-.12,0],ArrowRight:[.12,0],ArrowUp:[0,-.08],ArrowDown:[0,.08]}[e.key];if(e.key==='+'||e.key==='=')zoom(.9);else if(e.key==='-')zoom(1.1);else if(e.key==='0')document.getElementById('reset').click();else if(a){const s=new THREE.Spherical().setFromVector3(cam.position.clone().sub(ctl.target));s.theta+=a[0];s.phi=Math.min(ctl.maxPolarAngle,Math.max(ctl.minPolarAngle,s.phi+a[1]));cam.position.setFromSpherical(s).add(ctl.target);ctl.update();ask();}else return;e.preventDefault();});
 let seen=true;new IntersectionObserver(e=>{seen=e[0].isIntersecting;if(video)seen?video.play().catch(()=>{}):video.pause();}).observe(stage);
 r.setAnimationLoop(t=>{if(!seen)return;if(from){const k=Math.min(1,(performance.now()-from.s)/1100),e=k<.5?4*k**3:1-((-2*k+2)**3)/2;cam.position.lerpVectors(from.p,from.to,e);ctl.target.lerpVectors(from.t,from.look,e);need=true;if(k===1)from=null;}
  if(ctl.update())need=true;if(video)need=true;peek();if(need){need=false;r.render(scene,cam);}});
}catch(e){console.warn(e);fail('This browser can’t show 3D, so here’s a picture of the room.');}
