# Turns models/ into one Java pack, one Bedrock pack, rig.txt (the bones the plugin moves) and Gait.java (how they move). No Mojang textures.
import json,os,shutil,zipfile
import motion,bedrock
os.chdir(os.path.dirname(os.path.abspath(__file__))); NS='oddpiglins'; n4=lambda q: round(q,4)+0
LOOKS=['vest','vest_zombie','shoulder','shoulder_zombie','belly','belly_zombie','goldtusk','goldtusk_zombie','brute','brute_zombie','hoglin_brown','hoglin_red','hoglin_grey','hoglin_black','zoglin']
shape_of=lambda l: 'hoglin' if l.startswith('hoglin') else l; M={shape_of(l):json.load(open(f'models/{shape_of(l)}.json')) for l in LOOKS}             # the four hoglins are one model in four colors
def w(p,o): os.makedirs(os.path.dirname(p),exist_ok=True); json.dump(o,open(p,'w'),indent=1)
for d in('jpack','bpack'): shutil.rmtree(d,ignore_errors=True)
J=f'jpack/assets/{NS}'; os.makedirs(J+'/textures/item'); os.makedirs('bpack/textures/entity'); os.makedirs('plug/src/pigs',exist_ok=True)
w('jpack/pack.mcmeta',{"pack":{"description":"New piglins and hoglins, regular and zombified","min_format":97,"max_format":97}})
rig=[]; geos=[]; poses={}; TINT=[{"type":"minecraft:custom_model_data","index":0,"default":16777215}]             # white until the plugin turns it red for a moment after a hit
for look in LOOKS:
    shape=shape_of(look); m=M[shape]; new=shape not in poses; rig.append(f"look {look} {m['kind']} {m['size']}"); geo=[]
    for d in(J+'/textures/item/','bpack/textures/entity/piglins_'): shutil.copy(f'models/{look}.png',d+look+'.png')
    for b in m['bones']:
        n,pv=b['name'],b['pivot']; els=[]; cubes=[]
        for c in b['boxes']:
            lo,hi,turn=c['from'],c['to'],c.get('turn')
            e={"from":[n4(8+lo[k]-pv[k]) for k in range(3)],"to":[n4(8+hi[k]-pv[k]) for k in range(3)],"faces":{}}; q={"origin":[n4(-hi[0]),n4(lo[1]),n4(lo[2])],"size":[n4(hi[k]-lo[k]) for k in range(3)],"uv":{}}
            for k,(u,v,fw,fh) in c['faces'].items():
                a1,b1,a2,b2=(u,v+fh,u+fw,v) if k=='down' else (u,v,u+fw,v+fh)
                e["faces"][k]={"uv":[a1/8,b1/8,a2/8,b2/8],"texture":"#skin","tintindex":0}; q["uv"][k]={"uv":[a2,b2],"uv_size":[a1-a2,b1-b2]} if k in('up','down') else {"uv":[a1,b1],"uv_size":[a2-a1,b2-b1]}
            if turn: a=c['around']; ax=[k for k in range(3) if turn[k]]; assert len(ax)==1; e["rotation"]={"origin":[n4(8+a[k]-pv[k]) for k in range(3)],"axis":'xyz'[ax[0]],"angle":turn[ax[0]]}; q["pivot"]=[n4(-a[0]),n4(a[1]),n4(a[2])]; q["rotation"]=[-turn[0]+0,-turn[1]+0,turn[2]]
            assert all(-16<=x<=32 for x in e["from"]+e["to"]),(look,n,e["from"],e["to"]); els.append(e); cubes.append(q)
        if els:
            if new: w(f'{J}/models/item/shape_{shape}_{n}.json',{"elements":els})
            w(f'{J}/models/item/{look}_{n}.json',{"parent":f"{NS}:item/shape_{shape}_{n}","textures":{"skin":f"{NS}:item/{look}","particle":f"{NS}:item/{look}"}}); w(f'{J}/items/{look}_{n}.json',{"model":{"type":"minecraft:model","model":f"{NS}:item/{look}_{n}","tints":TINT}})
        rig.append(' '.join(map(str,['bone',n,b['parent'] or '-',*map(n4,pv),*map(n4,b['rot']),1 if els else 0])))
        g={"name":n,"pivot":[-pv[0]+0,pv[1],pv[2]]}
        if b['parent']: g["parent"]=b['parent']
        if any(b['rot']): g["rotation"]=[-b['rot'][0]+0,-b['rot'][1]+0,b['rot'][2]]
        if cubes: g["cubes"]=cubes
        geo.append(g)
    if new: poses[shape]=(m['kind'],m['stands'],{b['name'] for b in m['bones']}); geos.append({"description":{"identifier":f"geometry.oddpiglins.{shape}","texture_width":128,"texture_height":128,"visible_bounds_width":5,"visible_bounds_height":4,"visible_bounds_offset":[0,1,0]},"bones":geo})
open('rig.txt','w').write('\n'.join(rig)+'\n'); w('bpack/models/entity/oddpiglins.geo.json',{"format_version":"1.12.0","minecraft:geometry":geos})
kinds=[(l,M[shape_of(l)]['kind']) for l in LOOKS]; bedrock.write(w,kinds,poses,{m['kind']:m['size'] for m in M.values()}); open('plug/src/pigs/Gait.java','w').write(motion.java(kinds,{l:poses[shape_of(l)][1] for l in LOOKS}))
shutil.copy('models/icon.png','jpack/pack.png'); shutil.copy('models/icon.png','bpack/pack_icon.png')
def pack(d,out): # fixed dates, so the same model always gives the same file
    with zipfile.ZipFile(out,'w',zipfile.ZIP_DEFLATED) as z:
        for r,ds,fs in os.walk(d):
            ds.sort()
            for f in sorted(fs): i=zipfile.ZipInfo(os.path.relpath(os.path.join(r,f),d),(2026,1,1,0,0,0)); i.compress_type=zipfile.ZIP_DEFLATED; z.writestr(i,open(os.path.join(r,f),'rb').read())
pack('jpack',f'{NS}-java.zip'); pack('bpack',f'{NS}.mcpack'); print(len(LOOKS),'looks, java',os.path.getsize(f'{NS}-java.zip'),'bedrock',os.path.getsize(f'{NS}.mcpack'))
