// Four fires, drawn by our own code: no film and no pictures. fireplace(canvas, which) gives {draw(seconds), end()}, or null if the browser can't.
// The projector plays filmed fires instead. Those came with a licence for use at home only, so they can't be shown here.
{
const code=`precision highp float;uniform vec2 R;uniform float T;uniform int K;
float h(vec2 p){p=fract(p*vec2(.1031,.1030)+.013);p+=dot(p,p.yx+33.33);return fract((p.x+p.y)*p.x*37.);}
float n(vec2 p){vec2 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);return mix(mix(h(i),h(i+vec2(1,0)),f.x),mix(h(i+vec2(0,1)),h(i+1.),f.x),f.y);}
float f4(vec2 p){float a=.5,s=0.;for(int i=0;i<4;i++){s+=a*n(p);p=p*2.03+vec2(17.1,9.7);a*=.5;}return s;}
float f3(vec2 p){float a=.54,s=0.;for(int i=0;i<3;i++){s+=a*n(p);p=p*2.07+vec2(5.3,31.1);a*=.5;}return s;}
// Heat to colour: deep orange, amber, then pale. And the redder glow of wood.
vec3 hot(float v){v=max(v,0.);return vec3(1.-exp(-3.4*v),1.-exp(-1.15*pow(v,1.45)),1.-exp(-.34*pow(v,2.6)))*vec3(1.12,1.06,1.);}
vec3 ember(float v){v=max(v,0.);return vec3(1.-exp(-2.6*v),1.-exp(-.62*v*v),1.-exp(-.10*v*v*v));}
// One sheet of flame standing on the line y=0. H how tall, s how fast, z how fine.
float flame(vec2 p,float H,float s,float z,float seed){float t=T*s,y=p.y/H;if(p.y<-.06||y>1.9)return 0.;
 float bend=(f3(vec2(p.x*1.6*z+seed,p.y*1.5*z-t*.8))-.5)*.62*H*smoothstep(0.,1.,y)+(n(vec2(p.x*5.*z-seed,p.y*4.*z-t*2.))-.5)*.10*H*smoothstep(0.,.5,y);
 float x=p.x+bend,c=n(vec2(x*3.1*z+seed*7.,t*.42))*.62+n(vec2(x*7.7*z-seed*3.,t*.75+4.))*.38,tall=mix(.18,1.45,smoothstep(.22,.80,c));
 float a=f4(vec2(x*7.*z+seed,p.y*1.7*z-t*2.1)),b=n(vec2(x*19.*z-seed,p.y*3.6*z-t*3.1));
 float edge=1.-y/tall,body=smoothstep(0.,.62,edge+(a-.5)*1.25);
 float r1=1.-abs(2.*a-1.),r2=1.-abs(2.*n(vec2(x*12.*z+seed*2.,p.y*1.5*z-t*2.3))-1.);float rib=pow(r1,4.)*.75+pow(r2,5.)*.55;
 float root=smoothstep(-.03,.10+.16*c,p.y+.05*(n(vec2(p.x*14.*z,seed+t*.8))-.5));
 return body*(.16+.95*rib+.22*b*b)*root*(1.-.45*smoothstep(.25,1.3,y))*(.55+.45*smoothstep(0.,.35,edge));}
// A log from a to b. Gives distance inside it (above 0 is wood), along, and across from -1 to 1.
vec3 wood(vec2 p,vec2 a,vec2 b,float r){vec2 d=b-a,q=p-a;float l=length(d);d/=l;float u=dot(q,d),v=dot(q,vec2(-d.y,d.x));float rr=r*(1.+.10*(n(vec2(u*9.,r*90.))-.5)+.05*(n(vec2(u*40.,3.))-.5));float e=min(min(u,l-u)+r*.12*(n(vec2(v*60.,a.x*9.))),rr-abs(v));return vec3(e,u,v/rr);}
// Bark, charred, glowing where it has split. up: light from the fire, g: how much it glows.
vec3 bark(vec3 w,float up,float g,float seed){float c=w.z,round=sqrt(max(0.,1.-c*c));vec2 q=vec2(w.y*7.+seed,c*2.4);q+=vec2(f3(q*2.1)-.5,f3(q*2.1+9.)-.5)*.9;float k=f4(q*vec2(1.,2.6)),fine=f3(vec2(w.y*30.+seed,c*13.));
 float gr=abs(n(q*vec2(1.9,1.1))-.5)*2.,gr2=abs(n(q*vec2(4.3,1.7)+5.)-.5)*2.,split=exp(-gr*13.)+.55*exp(-gr2*16.);
 float where=smoothstep(.40,.72,n(vec2(w.y*3.1-seed,c*1.2+T*.05))),beat=.62+.38*n(vec2(w.y*5.+seed,T*.9+c*2.));
 vec3 o=mix(vec3(.018,.011,.009),vec3(.115,.062,.036),smoothstep(.3,.75,k)*(.4+.8*fine))*(.12+.88*round)*(.35+up*.8);
 o+=vec3(1.,.42,.11)*up*(.05+.55*smoothstep(.35,.8,k*.7+fine*.4))*pow(max(0.,.5+.5*c),2.2)*.42;
 float hotp=split*where*beat*g;o+=ember(hotp*1.5)*(.35+.65*round)+vec3(.55,.10,.012)*where*g*beat*.22*round;return o*smoothstep(-.001,.010,w.x);}
vec3 over(vec3 o,vec3 w,float up,float g,float s){return mix(o,bark(w,up,g,s),smoothstep(0.,.004,w.x));}
float sparks(vec2 p,float many){float s=0.;for(int i=0;i<7;i++){float k=float(i),c=T*(.16+.05*h(vec2(k,2.)))+k*.37,j=floor(c),f=fract(c);if(h(vec2(j,k))>many)continue;vec2 q=vec2((h(vec2(j,k+9.))-.5)*1.1+.10*sin(f*9.+k*4.)*f,-.10+f*.95);s+=smoothstep(.0034,.0006,length(p-q))*(1.-f)*1.6;}return s;}
// Coals: lumps with ash on top, glowing from underneath, each breathing by itself.
vec3 coals(vec2 p,float z,float s){vec2 q=p*z+s;q+=vec2(f3(q*1.3)-.5,f3(q*1.3+7.)-.5)*.85;vec2 i=floor(q),f=fract(q),to=vec2(0.);float a=9.,b=9.,id=0.;for(int y=-1;y<2;y++)for(int x=-1;x<2;x++){vec2 g=vec2(x,y),r=g+vec2(h(i+g+s),h(i+g+s+7.7))-f;float d=dot(r,r);if(d<a){b=a;a=d;to=r;id=h(i+g+s+3.1);}else if(d<b)b=d;}
 float e=sqrt(b)-sqrt(a),br=.45+.55*n(vec2(id*37.,T*(.35+.5*id))),ash=f4(p*z*2.7+s),fine=f3(p*z*8.);float top=smoothstep(-.35,.5,-to.y),lump=smoothstep(.02,.35,e);
 float glow=exp(-e*5.5)*.55+(1.-top)*.62*smoothstep(.25,.8,id+.35*br)+.35*smoothstep(.55,.78,fine)*(1.-top);
 vec3 c=mix(vec3(.022,.012,.010),vec3(.17,.135,.12),smoothstep(.42,.72,ash)*top)*(.25+.75*lump)*(.6+.8*fine);return c+ember((glow*br*1.55+.10*br)*(.55+.9*fine));}
void main(){vec2 u=gl_FragCoord.xy/R,p=vec2((u.x-.5)*R.x/R.y,u.y-.5);vec3 o=vec3(.012,.005,.003);float fl=.86+.14*n(vec2(T*3.1,2.))+.08*(n(vec2(T*9.,5.))-.5);
 if(K==0){ // Tall flames, close to the logs
  o+=vec3(.20,.045,.010)*fl*(.7-u.y*.6)*(.5+.7*f4(p*6.));
  o=over(o,wood(p,vec2(-1.0,-.02),vec2(.52,-.10),.135),.9*fl,.55,1.);float a=flame(p+vec2(0.,.20),.62,.82,.9,3.);o=o*(1.-.55*min(1.,a))+hot(a*1.12)*1.05;
  o=over(o,wood(p,vec2(.30,.30),vec2(1.02,-.34),.12),.6*fl,.9,7.);o=over(o,wood(p,vec2(-1.05,-.47),vec2(1.05,-.36),.15),1.*fl,.75,4.);
  float b=flame(p+vec2(.05,.44),.52,1.,1.15,11.);o=o*(1.-.5*min(1.,b))+hot(b*1.1);}
 else if(K==1){ // Embers, with a little blue
  float d=smoothstep(.36,-.22,p.y+.24*abs(p.x)*abs(p.x)-.07*(f4(p*4.)-.5)*4.);o+=vec3(.22,.035,.008)*fl*smoothstep(.75,-.2,p.y)*smoothstep(1.1,.0,abs(p.x));
  float m=.22+1.03*smoothstep(.62,.0,length(p*vec2(.75,1.)+vec2(.05,.22)));vec3 c=coals(vec2(p.x,p.y*1.35),6.5,2.)*m*vec3(1.,min(1.,.38+.62*m),min(1.,.25+.7*m));o=mix(o,c,d);
  o=over(o,wood(p,vec2(-.50,-.20),vec2(.16,.02),.040),.7*fl,1.5,2.);o=over(o,wood(p,vec2(-.28,-.24),vec2(-.10,.23),.036),.6*fl,1.3,5.);o=over(o,wood(p,vec2(-.02,.02),vec2(.52,-.24),.042),.7*fl,1.5,8.);o=over(o,wood(p,vec2(-.02,.05),vec2(.17,.34),.030),.5*fl,1.1,9.);o=over(o,wood(p,vec2(.10,-.33),vec2(.72,-.15),.050),.6*fl,1.4,3.);
  float w=flame(p+vec2(0.,.17),.40,.55,.9,5.)*smoothstep(.85,.2,abs(p.x));o+=vec3(.16,.15,.42)*w*.62+vec3(.9,.30,.05)*w*w*.30;float a=flame(p+vec2(.42,.33),.24,.8,1.5,2.)*smoothstep(.30,.05,abs(p.x+.42));o+=hot(a)*.9;}
 else if(K==2){ // A stone hearth across the room
  float wall=smoothstep(.605,.612,abs(p.x)+.012*(f3(vec2(p.y*7.,p.x>0.?1.:5.))-.5)*3.),lintel=smoothstep(.375,.382,p.y+.02*(f3(vec2(p.x*6.,2.))-.5));float glow=exp(-2.6*length((p-vec2(.0,-.16))*vec2(.8,1.)));
  vec2 bq=vec2(p.x*7.+.5*mod(floor(p.y*13.),2.),p.y*13.),bf=abs(fract(bq)-.5);float mort=smoothstep(.40,.48,max(bf.x*1.0,bf.y));float bt=f4(p*18.);o=mix(vec3(.10,.050,.034)*(.5+bt),vec3(.035,.022,.018),mort)*(.25+3.4*glow*fl)+vec3(.50,.13,.02)*glow*glow*fl*.55;
  o*=smoothstep(.62,.40,abs(p.x))*.8+.2;float floorr=smoothstep(-.335,-.345,p.y);vec3 ash=mix(vec3(.10,.085,.078),vec3(.36,.33,.31),f4(p*vec2(16.,42.)))*(.22+2.*glow*fl);o=mix(o,ash,floorr);
  float bed=smoothstep(.035,-.02,length((p-vec2(0.,-.315))*vec2(.30,1.))-.105-.03*(f3(p*13.)-.5));o=mix(o,coals(vec2(p.x,p.y*1.5),15.,4.),bed);
  float a=flame(p+vec2(0.,.27),.40,.95,1.5,3.)*smoothstep(.36,.12,abs(p.x));o=o*(1.-.4*min(1.,a))+hot(a*1.12);
  o=over(o,wood(p,vec2(-.34,-.27),vec2(.32,-.235),.052),.9*fl,.8,1.);o=over(o,wood(p,vec2(-.27,-.19),vec2(.14,-.09),.047),.9*fl,.7,6.);o=over(o,wood(p,vec2(-.03,-.17),vec2(.33,-.15),.044),.8*fl,.7,9.);
  float b=flame(p+vec2(.02,.235),.27,1.1,2.0,13.)*smoothstep(.30,.08,abs(p.x));o=o*(1.-.4*min(1.,b))+hot(b*1.1);
  float bar=min(smoothstep(.010,.006,abs(p.y+.245+.02*cos(p.x*6.))),step(abs(p.x),.45));for(int i=0;i<2;i++){float s=i==0?-1.:1.;bar=max(bar,smoothstep(.011,.007,abs(p.x-s*.40))*step(-.37,p.y)*step(p.y,-.20));}o=mix(o,vec3(.020,.014,.012)+vec3(.5,.18,.04)*glow*.20,bar);
  float st=max(wall,lintel);vec2 sq=vec2(p.x*3.1+(floor(p.y*4.6)*.37),p.y*4.6),sf=abs(fract(sq)-.5);float sm=smoothstep(.44,.485,max(sf.x,sf.y+.01)-.02*f3(p*22.)),sid=h(floor(sq));vec3 s=mix(vec3(.46,.41,.36),vec3(.66,.61,.55),sid)*(.72+.5*f4(p*vec2(13.,15.))-.14*f3(p*50.));s=mix(s,vec3(.17,.14,.12),sm);
  float side=abs(p.x)-.61,near=exp(-4.5*max(0.,max(side,p.y-.38)));s*=.20+.10*u.y+vec3(1.05,.55,.24)*near*fl*.62;o=mix(o,s,st);}
 else{ // A wide row of flames on black
  o*=.4;float a=flame(p+vec2(.3,.33),.58,.92,1.0,17.);o+=hot(a*1.02)*.9;o=over(o,wood(p,vec2(-1.1,-.42),vec2(1.1,-.38),.125),.8*fl,1.1,6.);float b=flame(p+vec2(0.,.34),.44,1.15,1.35,23.);o=o*(1.-.5*min(1.,b))+hot(b*1.15);}
 if(K!=2)o+=vec3(1.4,.62,.16)*sparks(p,.75);else o+=vec3(1.4,.62,.16)*sparks(p*2.1+vec2(0.,.36),.5)*step(abs(p.x),.55);
 o=o/(1.+.28*max(o.r,max(o.g,o.b)));o*=1.18;o=pow(max(o,0.),vec3(.90))*(1.-.30*dot(p*vec2(.62,.9),p*vec2(.62,.9))*2.);o+=(h(gl_FragCoord.xy+fract(T)*61.)-.5)/200.;gl_FragColor=vec4(o,1.);}`;
window.fireplace=(canvas,which)=>{const g=canvas.getContext('webgl',{alpha:false,antialias:false,preserveDrawingBuffer:true});if(!g)return null;const s=(t,c)=>{const x=g.createShader(t);g.shaderSource(x,c);g.compileShader(x);return x;},q=g.createProgram(),f=s(g.FRAGMENT_SHADER,code);g.attachShader(q,s(g.VERTEX_SHADER,'attribute vec2 a;void main(){gl_Position=vec4(a,0,1);}'));g.attachShader(q,f);g.linkProgram(q);
 if(!g.getProgramParameter(q,g.LINK_STATUS)){console.warn(g.getShaderInfoLog(f));return null;}g.useProgram(q);g.bindBuffer(g.ARRAY_BUFFER,g.createBuffer());g.bufferData(g.ARRAY_BUFFER,new Float32Array([-1,-1,3,-1,-1,3]),g.STATIC_DRAW);const a=g.getAttribLocation(q,'a');g.enableVertexAttribArray(a);g.vertexAttribPointer(a,2,g.FLOAT,false,0,0);
 const U=n=>g.getUniformLocation(q,n);g.uniform2f(U('R'),canvas.width,canvas.height);g.uniform1i(U('K'),which);g.viewport(0,0,canvas.width,canvas.height);const T=U('T');
 return{size(w,h){canvas.width=w;canvas.height=h;g.viewport(0,0,w,h);g.uniform2f(U('R'),w,h);},draw(t){g.uniform1f(T,t+20);g.drawArrays(g.TRIANGLES,0,3);},end(){g.getExtension('WEBGL_lose_context')?.loseContext();}};};
}
