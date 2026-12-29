# How they move, written ONCE. bedrock.py puts it in the Bedrock pack, java() writes it out as plug/src/pigs/Gait.java. Change it here only.
# Angles are as in the drawings: positive x swings a limb forward and tips a head up; front is -z, his right is +x.
# Inputs: t seconds, p how far through a stride (0-1), m walking (0-1), u running (0-1), w angry (0-1), k a blow landing (0-1), g looking at gold (0-1), hy/hp where he looks.
KIND=dict(piglin=dict(R=2.9,drop=.6,lift=1.3),brute=dict(R=2.9,drop=.6,lift=1.2),hog=dict(R=4,drop=.95,lift=1.7))
RUN=.28     # how much less of the stride each foot spends on the ground at a full run
ARMED=('vest','vest_zombie','shoulder_zombie','belly_zombie','goldtusk_zombie','brute','brute_zombie')
S=lambda q: f'math.sin({q})'
C=lambda q: f'math.cos({q})'
mix=lambda a,b,by: f'({a:g} + ({b-a:g}) * {by})'
def legs(kind):
    k=KIND[kind]; out=[('drop',f"0.15 + m * ({k['drop']} + 0.15 * {C('p * 720')})"),('d',f'0.5 - {RUN} * u')]
    for q,ph,a,b,H,st in(((n,ph,5.5,5,10.5,.8*s) if n[0]=='f' else (n,ph,6.8,5.2,12,.8*s) for n,ph,s in(('fr',0,1),('bl',0,1),('fl',.5,-1),('br',.5,-1))) if kind=='hog' else (('l',0,4,4,8,1),('r',.5,4,4,8,-1))):
        out+=[(f'q{q}',f'math.mod(p + {ph}, 1)'),(f'f{q}',f"q{q} < d ? 1 - 2 * q{q} / d : 0 - {C(f'(q{q} - d) / (1 - d) * 180')}"),(f'l{q}',f"q{q} < d ? 0 : {k['lift']} * m * {S(f'(q{q} - d) / (1 - d) * 180')}"),
          (f'x{q}',f"{k['R']} * f{q} * m + ({st}) * (1 - m)"),(f'y{q}',f'{H} - drop - l{q}'),(f'n{q}',f'math.min({a+b-.02:g}, math.sqrt(x{q} * x{q} + y{q} * y{q}))'),
          (f'h{q}',f'math.atan2(x{q}, y{q}) + math.acos(math.clamp(({a*a-b*b:g} + n{q} * n{q}) / ({2*a:g} * n{q}), -1, 1))'),(f'b{q}',f'180 - math.acos(math.clamp(({a*a+b*b:g} - n{q} * n{q}) / {2*a*b:g}, -1, 1))')]
    return out
def angles(kind,look,I): # bone -> [x,y,z, shift x,y,z]; I: how he stands in the drawing
    A={'root':[0,0,0,0,'0 - drop',0]}; c=C('p * 360'); c2=C('p * 720')
    for q in(('fr','fl','br','bl') if kind=='hog' else 'rl'): A['leg_'+q]=[f'h{q}',0,0]; A['shin_'+q]=[f'0 - b{q}',0,0]; A['foot_'+q]=[f'b{q} - h{q}',0,0]
    if kind=='hog':
        A['body']=[f"{S('p * 720 + 40')} * 2.5 * u * m",0,f'{c} * 1.5 * m']; hx,_,hz=I['head']
        A['head']=[f"{hx:g} - hp * 0.6 - 7 * w + 30 * k + {c2} * 2 * m + {S('t * 60')} * 1.2",'0 - hy',f'{hz:g} * (1 - w)']
        for q,s in(('r',1),('l',-1)): A['ear_'+q]=[f'12 * w + {c2} * 5 * m',0,f"{s} * (3 * {S('t * 47')} + 14 * w)"]
        x,_,z=I['tail']; A['tail']=[f"{x:g} + {S('t * 100')} * 5",0,f"{z:g} + {S('t * 70')} * 9"]; return A
    big=kind=='brute'; arm=look in ARMED; b,hd=I['body'],I['head']; twist=f"{c} * {3 if big else 5} * m"
    A['body']=[f"{b[0]:g} - 4 * w - 5 * u * m - {12 if arm else 7} * k + {S('t * 70')} * 0.7",f"{twist} + {14 if arm else 10} * k",f"{b[2]:g} * (1 - 0.5 * m) + {c} * 2.5 * m"]
    A['head']=[f"{hd[0]:g} + 3 * w + 4 * u * m + {9 if arm else 5} * k - hp * 0.7 - 16 * g",f"0 - hy - ({twist}) - {14 if arm else 10} * k + 12 * g",f"{hd[2]:g} * (1 - w) + {S('t * 40')} * 1.2"]
    for q,s in(('r',1),('l',-1)): A['ear_'+q]=[0,0,f"{I.get('ear_'+q,(0,0,0))[2]:g} + {s} * ({S('t * 53')} * 2.5 + {5 if big else 10} * m * (0.5 - 0.5 * {c2}) + 8 * k)"]
    a,f=I['arm_r'],I['fore_r']; up=((96,-30,-8) if big else (100,-24,-8)) if arm else (48,0,8); fo=((40,0,0) if big else (44,0,0)) if arm else (62,0,-10); free='(1 - 0.7 * w)'
    A['arm_r']=[f"{mix(a[0],up[0],'w')} + {c} * 16 * m * {free} + {-78 if arm else 24} * k",mix(a[1],up[1],'w')+(f' + {-up[1]+12} * k' if arm else ''),mix(a[2],up[2],'w')]; A['fore_r']=[f"{mix(f[0],fo[0],'w')} - {18 if arm else 48} * k",mix(f[1],fo[1],'w'),mix(f[2],fo[2],'w')]
    a,f=I['arm_l'],I['fore_l']; up=(22,0,-14) if arm else (50,0,-6); fo=(44,0,0) if arm else (66,0,8); G=(46,0,-4); Gf=(74,0,14)
    A['arm_l']=[f"({mix(a[0],up[0],'w')} - {c} * 16 * m * {free} - 10 * k) * (1 - g) + {G[0]} * g",0,f"{mix(a[2],up[2],'w')} * (1 - g) + ({G[2]}) * g"]
    A['fore_l']=[f"{mix(f[0],fo[0],'w')} * (1 - g) + ({Gf[0]} + {S('t * 160')} * 5) * g",0,f"{mix(f[2],fo[2],'w')} * (1 - g) + {Gf[2]} * g"]
    if look.startswith(('shoulder','brute')): A['flap_f']=['math.max(0, math.max(hr, hl) - 12 * m) * 0.8',0,0]; A['flap_b']=['math.min(0, math.min(hr, hl) + 4 * m) * 0.8 - 4 * u * m',0,0]
    if look in('vest','brute'): A['grip']=['0 - 62 * k',0,0]                           # held upright, so the blade has to come down with the blow
    return A
def java(looks,poses): # looks: (name, kind); poses: name -> resting angles
    import re
    j=lambda e: re.sub(r'(?<![\w.])(\d+)(?![\w.])',r'\1d',str(e)).replace('math.','M.')
    o=['package pigs;','import java.util.*;','/** WRITTEN BY motion.py. Do not edit: change motion.py and run build.sh. */',f'final class Gait {{ static final double RUN = {RUN};','    record In(double t, double p, double m, double u, double w, double k, double g, double hy, double hp) {}',
       '    private static final class M { static double sin(double a) { return Math.sin(Math.toRadians(a)); } static double cos(double a) { return Math.cos(Math.toRadians(a)); } static double acos(double a) { return Math.toDegrees(Math.acos(a)); } static double atan2(double a, double b) { return Math.toDegrees(Math.atan2(a, b)); } static double sqrt(double a) { return Math.sqrt(a); } static double min(double a, double b) { return Math.min(a, b); } static double max(double a, double b) { return Math.max(a, b); } static double clamp(double a, double l, double h) { return Math.max(l, Math.min(h, a)); } static double mod(double a, double b) { return a % b; } }',
       '    static double reach(String kind) { return switch (kind) { '+' '.join(f'case "{k}" -> {q["R"]};' for k,q in KIND.items())+' default -> 1; }; }','    static Map<String, double[]> of(String look, In s) { return switch (look) { '+' '.join(f'case "{l}" -> {l}(s);' for l,_ in looks)+' default -> throw new IllegalArgumentException(look); }; }']
    for l,k in looks:
        o.append(f'    private static Map<String, double[]> {l}(In s) {{\n        double t = s.t, p = s.p, m = s.m, u = s.u, w = s.w, k = s.k, g = s.g, hy = s.hy, hp = s.hp; Map<String, double[]> o = new HashMap<>();'); [o.append(f'        double {n} = {j(e)};') for n,e in legs(k)]
        for b,a in angles(k,l,poses[l]).items(): o.append(f'        o.put("{b}", new double[]{{{", ".join(j(q) for q in (list(a)+[0]*6)[:6])}}});')
        o.append('        return o;\n    }')
    return '\n'.join(o)+'\n}\n'
