# The Bedrock half of the pack. The movement itself comes from motion.py.
import re,motion
IN='t p m u w k g hy hp'.split()
def molang(e,names): # t -> query.life_time, everything else -> variable.name
    e=str(e); return re.sub(r'(?<![\w.])([a-z]\w*)(?![\w.(])',lambda q: 'query.life_time' if q[1]=='t' else 'variable.'+q[1] if q[1] in names else q[1],e)
def write(w,looks,poses,SIZE):
    P=lambda n: f"query.property('piglins:{n}')"; ents={'piglin':'piglin','brute':'brute','hog':'hoglin'}; anims={}; all_=[l for l,_ in looks]
    for kind,en in ents.items():
        mine=[l for l,k in looks if k==kind]; names=set(IN)|{n for n,_ in motion.legs(kind)}; tx=lambda e: molang(e,names); shapes=[]
        for l in mine:
            s='hoglin' if l.startswith('hoglin') else l
            if s in shapes: continue
            shapes.append(s); bones={}
            for b,a in motion.angles(kind,l,poses[s][1]).items():
                if b not in poses[s][2]: continue
                a=(list(a)+[0]*6)[:6]; neg=lambda q: 0 if q==0 else f'0 - ({tx(q)})'; b_={"rotation":[neg(a[0]),neg(a[1]),tx(a[2]) if a[2]!=0 else 0]}
                if any(q!=0 for q in a[3:]): b_["position"]=[0,f"({tx(a[4])}) * {SIZE[kind]}",0]
                if b=='root' and SIZE[kind]!=1: b_["scale"]=SIZE[kind]
                bones[b]=b_
            anims[f'animation.oddpiglins.{s}']={"loop":True,"bones":bones}
        ease=lambda n,to,by: f"variable.{n} = variable.{n} + ({to} - variable.{n}) * math.min(1, query.delta_time * {by});"; R=motion.KIND[kind]['R']; look=P('look'); first=all_.index(mine[0])
        pre=[ease('w',P('angry'),6),ease('k',P('blow'),16),ease('g',P('gold'),6),"variable.hy = math.clamp(query.target_y_rotation, -45, 45);","variable.hp = math.clamp(query.target_x_rotation, -35, 35);",
             "variable.m = math.min(query.modified_move_speed * 8.0, 1.0);",ease('u',"math.clamp((query.modified_move_speed - 0.45) * 2.5, 0, 1)",6),
             f"variable.p = math.mod(variable.p + math.max(0, query.modified_distance_moved - variable.was) * (0.5 - {motion.RUN} * variable.u) * {2/R/SIZE[kind]:.4f}, 1);","variable.was = query.modified_distance_moved;"]
        pre+=[f"variable.{n} = {tx(e)};" for n,e in motion.legs(kind)]
        shape_of=lambda s: ' || '.join(f"{look} == {all_.index(l)}" for l in mine if l==s or s=='hoglin' and l.startswith('hoglin'))
        w(f'bpack/entity/{en}.entity.json',{"format_version":"1.10.0","minecraft:client_entity":{"description":{"identifier":f"oddpiglins:{en}","materials":{"default":"entity_alphatest"},
          "textures":{l:f"textures/entity/piglins_{l}" for l in mine},"geometry":{l:"geometry.oddpiglins."+('hoglin' if l.startswith('hoglin') else l) for l in mine},
          "scripts":{"initialize":[f"variable.{n} = 0;" for n in ['was',*IN[1:],*(n for n,_ in motion.legs(kind))]],"pre_animation":pre,"animate":[{s:shape_of(s)} for s in shapes]},
          "animations":{s:f"animation.oddpiglins.{s}" for s in shapes},"render_controllers":[f"controller.render.oddpiglins.{en}"]}}})
        w(f'bpack/render_controllers/{en}.json',{"format_version":"1.8.0","render_controllers":{f"controller.render.oddpiglins.{en}":{"arrays":{"textures":{"Array.skins":[f"Texture.{l}" for l in mine]},"geometries":{"Array.shapes":[f"Geometry.{l}" for l in mine]}},
          "geometry":f"Array.shapes[{look} - {first}]","materials":[{"*":"Material.default"}],"textures":[f"Array.skins[{look} - {first}]"],**({"part_visibility":[{"*":True},{"gold":P('gold')}]} if kind=='piglin' else {})}}})
        assert [all_.index(l) for l in mine]==list(range(first,first+len(mine)))
    w('bpack/animations/oddpiglins.json',{"format_version":"1.8.0","animations":anims})
    w('bpack/manifest.json',{"format_version":2,"header":{"name":"New piglins and hoglins","description":"Regular and zombified","uuid":"8d3e5a60-41c7-4f0b-9b52-0c6f7e21ad34","version":[0,1,2],"min_engine_version":[1,21,0]},"modules":[{"type":"resources","uuid":"2fa9b7c8-6d15-4e3a-8c40-95d1e07b3f66","version":[0,1,2]}]})
    w('bpack/textures/textures_list.json',[f"textures/entity/piglins_{l}" for l in all_])
