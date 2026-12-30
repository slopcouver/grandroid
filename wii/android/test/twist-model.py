import numpy as np
# A seated or standing arm: swings in a plane that may lean outwards; the remote sits at "grip" degrees to the forearm (0 in line, 90 pointing forward when the arm hangs).
'''Could a wrist twist be felt? A made-up arm, not a recording. See lab/games/BOWLING.md.'''
rng=np.random.default_rng(3); h=1/100; ZERR=.04   # what is left of the zero after learning, g
def jerk(x): x=np.clip(x,0,1); return x**3*(10-15*x+6*x*x)
def R(ax,a):
    c,s=np.cos(a),np.sin(a); K={'x':[[0,0,0],[0,0,-1],[0,1,0]],'y':[[0,0,1],[0,0,0],[-1,0,0]],'z':[[0,-1,0],[1,0,0],[0,0,0]]}[ax]; K=np.array(K,float); return np.eye(3)+s*K+(1-c)*K@K
def swing(grip,twist,natural,lean,r=.6,back=30,front=55,tb=.7,tf=.7,start=0.):
    t=np.arange(0,1+tb+tf+1.6,h); th=np.where(t<1+tb,-back*jerk((t-1)/tb),-back+(front+back)*jerk((t-1-tb)/tf)); T0=1+tb+tf
    th=np.radians(np.where(t>T0+.5,front*(1-jerk((t-T0-.5)/.9)),th)); ro=np.radians(start+(twist+natural)*jerk((t-T0+.45)/.5))
    P=np.stack([0*t,r*np.sin(th),-r*np.cos(th)],1)@R('y',np.radians(lean)).T; A=np.gradient(np.gradient(P,h,axis=0),h,axis=0)/9.81+[0,0,1]
    o=[]
    for i in range(len(t)):                       # remote axes: y its length, z up through the buttons
        M=R('y',np.radians(lean))@R('x',th[i]-np.pi/2+np.radians(grip))@R('y',ro[i]); o.append(M.T@A[i])
    o=np.array(o)+rng.normal(0,.012,(len(t),3))+rng.normal(0,ZERR,3); return t,np.clip(o,-3.6,3.6),T0
def calm(t,o,a,b):                                # the stillest 0.2 s between a and b: roll, how much gravity lies across, how still
    best=None
    for s in np.arange(a,b-.2,.03):
        w=o[(t>=s)&(t<s+.2)]; m=w.mean(0); q=w.std(0).max()+abs(np.linalg.norm(m)-1)
        if best is None or q<best[2]: best=(np.degrees(np.arctan2(m[0],m[2])),np.hypot(m[0],m[2]),q)
    return best
print('grip  | gravity across the remote: before, after | reads, for a real twist of 0 / 45 degrees (middle, and 5-95%) | natural turn of 0-25 added')
for grip in (0,20,40,60,90):
    row=[]
    for tw in (0,45):
        e=[];g=[]
        for k in range(150):
            t,o,T0=swing(grip,tw,0,rng.normal(0,10),back=rng.uniform(15,45),front=rng.uniform(30,75),tf=rng.uniform(.5,.9),start=rng.normal(0,15)); b=calm(t,o,.2,1); a=calm(t,o,T0,T0+.7); e.append((a[0]-b[0]+180)%360-180); g.append((b[1],a[1]))
        row.append((np.percentile(e,[50,5,95]),np.mean(g,0)))
    print(f'{grip:3d}   |  {row[0][1][0]:.2f} {row[0][1][1]:.2f}  |', *[f'{r[0][0]:5.0f} ({r[0][1]:4.0f} to {r[0][2]:4.0f})' for r in row])
