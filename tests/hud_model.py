"""Independent model of the shared Kotlin HUD layout."""
def hud(w,h,il,it,ir,ib):
    il=min(max(0,il),w*.2); ir=min(max(0,ir),w*.2)
    it=min(max(0,it),h*.2); ib=min(max(0,ib),h*.2)
    m=min(max(h/12*.18,h*.02),(w-ir-il)*.035)
    l,r,t=il+m,w-ir-m,it+m
    span=r-l;u=min(h/12,span/9.4,(h-ib-t)/3)
    ph=u*.86;gap=u*.19
    pause=(r-ph,t,r,t+ph)
    rings=(pause[0]-gap-u*2.24,t,pause[0]-gap,t+ph)
    life=(l,t,l+u*1.76,t+ph)
    cx=(l+r)/2;half=min(u*1.48,cx-life[2]-gap,rings[0]-gap-cx)
    level=(cx-half,t,cx+half,t+ph)
    fps=(l,t+ph+u*.10,life[2],t+ph+u*.46)
    return life,level,rings,pause,fps,u
