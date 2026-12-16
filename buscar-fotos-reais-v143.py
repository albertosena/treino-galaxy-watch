#!/usr/bin/env python3
import json, subprocess, os, re, io, sys
from PIL import Image
BASE=os.path.expanduser("~/workspace/galaxy-watch-treino")
IMG=os.path.join(BASE,"phone/assets/img")
RAW="/tmp/fotos-v143"; os.makedirs(RAW,exist_ok=True)
Q={
1:"abdominal crunch machine gym equipment product photo",2:"parallel dip bars station gym equipment",
3:"roman chair hyperextension bench gym equipment",4:"cable crossover machine gym equipment",
5:"smith machine gym equipment product photo",6:"assisted pull up dip machine gravitron gym",
7:"power rack squat rack barbell gym equipment",8:"hip abductor machine gym equipment",
9:"hip adductor machine gym equipment",11:"seated leg curl machine gym equipment",
12:"adjustable weight bench gym equipment product",13:"decline bench press station gym",
14:"pec deck fly machine gym equipment",15:"plate loaded shoulder press machine gym",
16:"barbell overhead press rack gym equipment",17:"selectorized shoulder press machine gym",
18:"hack squat machine gym equipment",19:"leg press 45 degree machine gym",
20:"vertical leg press machine gym equipment",21:"horizontal leg press machine gym",
22:"lying leg curl machine gym equipment",23:"standing calf raise machine gym",
24:"seated calf raise machine gym equipment",25:"lat pulldown machine gym equipment",
26:"cable pulley lat pulldown station gym",27:"plate loaded chest supported row machine gym",
28:"seated cable row machine gym equipment",30:"preacher curl machine gym equipment",
31:"preacher bench EZ curl bar gym",32:"incline chest press machine plate loaded gym",
33:"incline bench press station gym equipment",34:"flat bench press station gym equipment",
35:"vertical chest press machine gym equipment",36:"hip thrust machine gym equipment",
37:"glute kickback machine gym equipment",38:"supported squat machine gym equipment",
40:"articulated pulley machine gym equipment",43:"abdominal crunch bench gym equipment",
44:"low cable pulley ankle strap gym machine",45:"lateral raise machine gym equipment",
"halteres":"dumbbell rack gym equipment product photo","esteira":"treadmill gym equipment product photo"}
def fname(k): return f"maquina-{k:02d}.webp" if isinstance(k,int) else f"{k}.webp"
def score(d):
    d=(d or "").lower(); s=0
    for w,p in [("no people",5),("no person",5),("product photograph",4),("product photo",4),("white background",3),("isolated",3),("machine",2),("gym",1)]:
        if w in d: s+=p
    for w,p in [("watermark",-20),("a man",-6),("a woman",-6),("person using",-6),("illustration",-8),("diagram",-4),("logo",-1)]:
        if w in d: s+=p
    return s
def fetch(url,dest):
    # preflight HEAD cross-origin referer
    r=subprocess.run(["curl","-fsSLI","--connect-timeout","10","--max-time","30","-A","Mozilla/5.0",
      "-H","Accept: image/png,image/jpeg,image/gif,image/webp,image/*;q=0.5","-H","Referer: https://example.com/",url],
      capture_output=True,text=True)
    if r.returncode!=0: return False
    ct=[l for l in r.stdout.splitlines() if l.lower().startswith("content-type:")]
    if ct and "image" not in ct[-1].lower(): return False
    r=subprocess.run(["curl","-fsSL","--connect-timeout","10","--max-time","60","-A","Mozilla/5.0",
      "-H","Accept: image/png,image/jpeg,image/gif,image/webp,image/*;q=0.5","-o",dest,url],capture_output=True)
    if r.returncode!=0 or not os.path.exists(dest) or os.path.getsize(dest)<8000: return False
    try:
        im=Image.open(dest); im.verify()
        im=Image.open(dest)
        return im.width>=300 and im.height>=300
    except Exception: return False
results={}
for k,q in Q.items():
    got=None
    for attempt,query in enumerate([q,q+" product photo white background"]):
        if got: break
        try:
            out=subprocess.run(["/opt/hatch/bin/image-search",query,"--max-results","5"],capture_output=True,text=True,timeout=60)
            data=json.loads(out.stdout)
        except Exception as e:
            print(k,"search fail",e); continue
        cands=sorted(data.get("results",[]),key=lambda r:-score(r.get("description","")))
        for c in cands:
            url=c.get("media_url")
            if not url or not url.startswith("https://"): continue
            dest=os.path.join(RAW,f"{k}-{attempt}.img")
            if fetch(url,dest):
                got={"file":dest,"page":c.get("page_url",""),"media":url,"desc":(c.get("description") or "")[:160],"score":score(c.get("description",""))}
                break
    results[str(k)]=got
    print(k, "OK" if got else "FAIL", got["page"][:80] if got else "")
json.dump(results,open("/tmp/fotos-v143/results.json","w"),indent=1)
# crop successes
for k,g in results.items():
    if not g: continue
    key=int(k) if k.isdigit() else k
    im=Image.open(g["file"]).convert("RGB")
    w,h=im.size; target=4/5
    if w/h>target:
        nw=int(h*target); x=(w-nw)//2; im=im.crop((x,0,x+nw,h))
    else:
        nh=int(w/target); y=max(0,(h-nh)//2); im=im.crop((0,y,w,y+nh))
    im=im.resize((480,600),Image.LANCZOS)
    im.save(os.path.join(IMG,fname(key)),"WEBP",quality=72)
print("real:",sum(1 for v in results.values() if v),"/",len(results))
print("kept generated:",[k for k,v in results.items() if not v])
