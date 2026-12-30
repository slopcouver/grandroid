import os,subprocess,sys,re,time
A=os.path.expanduser('~')+'/Library/Android/sdk/platform-tools/adb'; P='com.android.tv.settings/.device.displaysound.aw_displaysound.PictureSettingsActivity'
ROW={'contrast':(2,2),'brightness':(3,1),'colour':(5,3)}   # downs, type number in the log
ip=sys.argv[1]+':5555'
def sh(c): return subprocess.run([A,'-s',ip,'shell',c],capture_output=True,text=True,timeout=25).stdout
def last():
    m=re.findall(r'setBasicControl type=(\d+) value=(\d+)',sh('logcat -d')); return tuple(map(int,m[-1])) if m else None
for a in sys.argv[2:]:
    name,want=a.split('='); want=int(want); d,t=ROW[name]
    for off in (0,1,-1):
        sh(f'logcat -c; am start -n {P} >/dev/null; sleep 2; '+'input keyevent 20; sleep 0.12; '*(d+off)+'sleep 0.3; input keyevent 23; sleep 0.7; input keyevent 21; sleep 0.4')
        g=last()
        if g and g[0]==t: break
        sh('input keyevent 22; sleep 0.3; input keyevent 4; sleep 0.5; input keyevent 4; sleep 0.5'); g=None   # wrong row: put the one step back
    if not g: print(name,'row not found'); continue
    n=want-g[1]; k='22' if n>0 else '21'; n=abs(n)
    while n>0: m=min(n,12); sh('input keyevent '+' '.join([k]*m)); n-=m
    time.sleep(.4); print(name,last()); sh('input keyevent 4; sleep 0.5; input keyevent 4; sleep 0.5')
