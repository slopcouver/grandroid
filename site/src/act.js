// The two robots play what's on the wall. The timings are read off our own game recordings, so an arm goes up when the goose's wing does.
import * as THREE from 'three';
const E3=(x,y,z)=>new THREE.Quaternion().setFromEuler(new THREE.Euler(x,y,z,'YXZ')),clamp=(v,a=-1,b=1)=>Math.max(a,Math.min(b,v));
// Value at time t of a list of [time, value], eased.
const at=(keys,t)=>{if(t<=keys[0][0])return keys[0][1];for(let i=1;i<keys.length;i++){const[a,p]=keys[i-1],[b,q]=keys[i];if(t<b){const k=(t-a)/(b-a);return p+(q-p)*k*k*(3-2*k);}}return keys.at(-1)[1];};
const goose={L:[[0,1],[.45,1],[1,0],[5.2,0],[5.7,1],[6.5,1],[7,0],[10.8,0],[11.5,1],[11.85,.9],[12.35,0]],R:[[0,1],[.45,1],[1,0],[4.2,0],[4.8,1],[5.3,1],[5.9,0],[10.8,0],[11.5,1],[11.85,.9],[12.35,0]]};
const ducks=[[0,.95],[9.3,.95],[10.4,-.35],[11.8,-.35],[12,-.2]];
const throwIt=[[0,0],[1.4,0],[2.6,-1],[3.05,-1],[3.4,1],[4.1,.9],[4.9,0]],kite={x:[[0,-.7],[1,-.35],[2,-.15],[3,-.3],[4,-.1],[5,-.05],[6,-.2],[9,-.15],[11,-.1]],y:[[0,.7],[1,.45],[2,.65],[3,.3],[4,.4],[5,.3],[7,0],[11,.1]]};
const none=()=>({k:{L:0,R:0,x:0,y:0,swing:0,sway:0,nod:0,yaw:0,tapL:0,tapR:0},w:{lean:0,fore:0,bob:0,liftL:0,liftR:0,kickL:0,kickR:0,outL:0,outR:0,arms:0,pump:0,yaw:0,nod:0}});
export function actors(root,scene){
 root.updateWorldMatrix(true,true);const j={};
 for(const who of ['Knitter','Whittler']){const me=root.getObjectByName(who).getWorldQuaternion(new THREE.Quaternion());root.getObjectByName(who).traverse(o=>{if(!o.name.startsWith(who))return;
  // to: turns "around the robot's own left, up and forward" into this joint's own axes.
  const to=o.parent.getWorldQuaternion(new THREE.Quaternion()).invert().multiply(me);j[o.name]={o,rest:o.quaternion.clone(),spot:o.position.clone(),to,un:to.clone().invert()};});}
 const turn=(n,x,y=0,z=0)=>{const q=j[n];q.o.quaternion.copy(q.to).multiply(E3(x,y,z)).multiply(q.un).multiply(q.rest);};
 // The cable between the two controllers follows the hands.
 const get=n=>root.getObjectByName(n),nun=get('Nunchuk'),wii=get('WiiRemote'),from=get('Nunchuk_CableStart'),into=get('WiiRemote_Socket'),old=get('Nunchuk_Cable');let cable=null;
 if(nun&&wii&&from&&into&&old){wii.attach(get('Nunchuk_Plug'));old.visible=false;let mat=old.material;old.traverse(o=>{mat=mat||o.material;});const a=new THREE.Vector3(),b=new THREE.Vector3(),c=new THREE.CubicBezierCurve3(a,new THREE.Vector3(),new THREE.Vector3(),b),d=new THREE.Vector3(),make=()=>new THREE.TubeGeometry(c,22,.0021,5),q=new THREE.Quaternion(),face=get('Knitter').getWorldQuaternion(new THREE.Quaternion());
  const lay=()=>{from.getWorldPosition(a);into.getWorldPosition(b);const s=clamp(Math.min(a.y,b.y)-.5,.08,.42),out=clamp(Math.max(a.y,b.y)-.7,0,.3);c.v1.copy(a).add(d.set(0,0,-.05).applyQuaternion(nun.getWorldQuaternion(q)));c.v2.copy(b).add(d.set(0,0,-.05).applyQuaternion(wii.getWorldQuaternion(q)));d.set(0,-s,out).applyQuaternion(face);c.v1.add(d);c.v2.add(d);};
  lay();const m=new THREE.Mesh(make(),mat);m.castShadow=true;m.frustumCulled=false;scene.add(m);cable=()=>{lay();const g=make();for(const n of ['position','normal']){m.geometry.attributes[n].array.set(g.attributes[n].array);m.geometry.attributes[n].needsUpdate=true;}};}
 const hip=.26,bent=.335,drop=d=>2*hip*(Math.cos(bent)-Math.cos(bent+d)),leg=2*hip*Math.cos(bent),now=none();let clock=0;
 // What each of them would be doing right now, given what the screen shows.
 const plan=(s,t)=>{const p=none(),{k,w}=p,v=s.t;k.nod=Math.sin(t*1.5)*.012;w.nod=Math.sin(t*1.3+1)*.015;k.sway=Math.sin(t*.9)*.012;w.lean=Math.sin(t*.7)*.12;
  if(!s.on)return p;
  if(s.page==='play'&&s.game==='goose'){k.L=at(goose.L,v);k.R=at(goose.R,v);k.sway=(k.R-k.L)*.05;w.bob=.12+.1*Math.cos(v*Math.PI*2/.86);w.lean=(k.R-k.L)*.5;w.arms=Math.max(k.L,k.R)*.45;}
  else if(s.page==='play'&&s.game==='ducks'){w.lean=at(ducks,v)*(.93+.07*Math.sin(v*2.4));w.bob=.14+.07*Math.sin(v*2.1);w.fore=.05*Math.sin(v*1.7);k.yaw=.12*Math.sin(v*.5);k.sway=.04*Math.sin(v*2.1);}
  else if(s.page==='play'&&s.game==='dance'){const row=Math.floor(v/3)%4,b=v%3,on=(a,z)=>clamp(Math.min((b-a)/.18,(z-b)/.18),0,1),A=on(0,1),B=on(1,1.5),C=on(1.5,2.5),D=on(2.5,3);
   if(row<2){w[row?'outR':'kickR']=A;w[row?'outL':'kickL']=C;w.lean=(C-A)*.35;}else{w.kickR=A;w.liftL=B*.7;w.kickL=-C;w.liftR=D*.7;w.fore=(A-C)*.05;}
   w.bob=.13+.09*Math.cos(v*4*Math.PI);w.pump=Math.sin(v*2*Math.PI);k.tapR=A+D*.6;k.tapL=C+B*.6;k.sway=.07*Math.sin(v*2*Math.PI);k.L=.12+.1*Math.sin(v*2*Math.PI);k.R=.12-.1*Math.sin(v*2*Math.PI);}
  else if(s.page==='play'&&s.game==='owls'){k.swing=at(throwIt,v);const hurray=v>6.3&&v<9?1:0;k.L=hurray*(.7+.2*Math.sin(v*9));k.R=hurray*(.7-.2*Math.sin(v*9));w.arms=hurray;w.bob=hurray*(.2+.16*Math.sin(v*11));w.yaw=v>6.8&&v<9.3?-.75:0;k.sway=v>3&&v<6?.04*Math.sin(v*5):0;}
  else if(s.page==='play'&&s.game==='kites'){k.x=at(kite.x,v);k.y=at(kite.y,v)+.05*Math.sin(v*3);k.sway=-k.x*.05;w.lean=-k.x*.3;w.nod=-.08;}
  else if(s.lean){const{b,over}=s.lean;w.lean=over?0:clamp(b.vx/520);w.fore=over?0:clamp(-b.vy/520)*.13;w.bob=.14;w.arms=.15;k.yaw=-.1*w.lean;}
  else if(s.page==='fire'){k.sway=.03*Math.sin(t*.8);w.lean=.22*Math.sin(t*.6);w.arms=.22+.05*Math.sin(t*2);}
  else if(s.page==='photos'){k.nod=.05*Math.sin(t*2);w.fore=.07;w.yaw=.12*Math.sin(t*.8);}
  else if(s.pick){k.x=s.pick[0];k.y=-s.pick[1];}
  return p;};
 // dt in seconds. playing=false brings them back to how they stood. Says whether anything still moves.
 return function act(dt,s,playing){clock+=dt;const p=playing?plan(s,clock):none();let moved=0;
  for(const r of ['k','w'])for(const n in p[r]){const d=((p[r][n]||0)-now[r][n])*(1-Math.exp(-dt*(playing?n==='yaw'?5:14:6)));now[r][n]+=d;moved=Math.max(moved,Math.abs(d));}
  if(!playing&&moved<1e-5)return false;const{k,w}=now;
  turn('Knitter_Body',.03*Math.abs(k.swing),0,-k.sway*-1);turn('Knitter_Head',k.nod,k.yaw,-k.sway*.6);
  turn('Knitter_UpperArm_L',-k.L*1.5,k.L*.55,k.L*.35);turn('Knitter_LowerArm_L',k.L*.5);
  turn('Knitter_UpperArm_R',-k.R*1.5-k.y*.3+(k.swing<0?-k.swing*.55:-k.swing*.75),-k.R*.55-k.x*.4,-k.R*.35);turn('Knitter_LowerArm_R',k.R*.5-k.y*.1+(k.swing<0?-k.swing*.35:0));
  turn('Knitter_Foot_L',-k.tapL*.35);turn('Knitter_Foot_R',-k.tapR*.35);
  const dx=w.lean*.1,side=Math.asin(dx/leg),h=j.Whittler_Hips;h.o.position.set(h.spot.x-dx,h.spot.y-drop(Math.max(0,w.bob)),h.spot.z);
  turn('Whittler_Body',w.fore,0,w.lean*.2);turn('Whittler_Head',w.nod-w.fore,w.yaw,-w.lean*.16);
  for(const[q,o]of[['L',1],['R',-1]]){const lift=Math.max(0,w['lift'+q])*.3+Math.abs(w['kick'+q])*.1+Math.abs(w['out'+q])*.12,d=Math.max(0,w.bob)+lift,go=w['kick'+q]*.42,out=w['out'+q]*.3*o;
   turn('Whittler_UpperLeg_'+q,-d-go,0,side+out);turn('Whittler_LowerLeg_'+q,2*d);turn('Whittler_Foot_'+q,-d+go-Math.max(0,w['kick'+q])*.45,0,-side-out);
   turn('Whittler_UpperArm_'+q,-w.arms*1.05+w.pump*.35*o,w.arms*.1*o,w.lean*.18);turn('Whittler_LowerArm_'+q,w.arms*.5);}
  root.updateWorldMatrix(false,true);cable?.();return true;};
}
// What the screen does by itself. A number waits that many seconds; a function waits until it says yes.
export function* show(tv){const go=function*(name,s=.9){tv.choose(name);yield s;tv.press('ok');};
 const game=function*(name,most){yield 1;yield*go(name,1.1);yield 2.6;yield*go('Play',.5);if(name==='Lean'){yield most;}else{const v=()=>tv.now().t;yield()=>v()>0;let last=0;yield()=>{const t=v(),end=t<last||t>most;last=t;return end;};}tv.press('back');yield .5;tv.press('back');};
 for(;;){tv.press('home');yield 2.4;yield*go('Games');yield*game('Follow the Goose',12.1);yield*game('Ducks in a Row',9);
  yield .4;tv.press('home');yield .8;yield*go('Fireplace');yield 8;tv.press('right');yield 7;
  tv.press('home');yield .8;yield*go('Games');yield*game('Boots and Feathers',11.7);yield*game('Woolly Owls',9.9);
  yield .4;tv.press('home');yield .8;yield*go('My photos');for(let i=0;i<3;i++){yield 3;tv.press('right');}yield 3;
  tv.press('home');yield .8;yield*go('Games');yield*game('Long Tails',10.7);yield*game('Lean',16);yield .6;}}
