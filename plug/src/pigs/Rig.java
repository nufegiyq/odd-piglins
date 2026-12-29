package pigs;
import java.util.*;
import org.joml.*;
import java.lang.Math;

/** Works out where each piece goes. Bones come from rig.txt, angles from Gait (written by motion.py). Drawn facing -z with his right at +x; turned round once here. */
public class Rig {
    public record Bone(String name, String parent, Vector3f pivot, double[] rest, boolean solid) {}
    public record Pose(Vector3f pos, Quaternionf rot) {}
    /** t seconds, step 0-1 through a stride, move, run, angry, blow, gold 0-1, bodyYaw, headYaw, headPitch. */
    public record State(double t, double step, double move, double run, double angry, double blow, double gold, double bodyYaw, double headYaw, double headPitch) {}
    public final String look, kind; public final float size; public final List<Bone> bones = new ArrayList<>(); private final Map<String, Bone> by = new HashMap<>();
    private Rig(String look, String kind, float size) { this.look = look; this.kind = kind; this.size = size; }
    public static Map<String, Rig> read(List<String> lines) {
        Map<String, Rig> all = new LinkedHashMap<>(); Rig r = null;
        for (String l : lines) {
            String[] a = l.trim().split(" ");
            if (a[0].equals("look")) all.put(a[1], r = new Rig(a[1], a[2], Float.parseFloat(a[3])));
            else { double[] v = new double[6]; for (int i = 0; i < 6; i++) v[i] = Double.parseDouble(a[i + 3]); Bone b = new Bone(a[1], a[2], new Vector3f((float) v[0], (float) v[1], (float) v[2]), new double[]{v[3], v[4], v[5]}, a[9].equals("1")); r.bones.add(b); r.by.put(b.name, b); }
        }
        return all;
    }
    /** How many blocks one whole stride covers: longer when he runs, because then both feet leave the ground. */
    public double stride(double run) { return 2 * Gait.reach(kind) / (.5 - Gait.RUN * run) * size / 16; }
    Map<String, double[]> raw(State s) { return Gait.of(look, new Gait.In(s.t, s.step, s.move, s.run, s.angry, s.blow, s.gold, s.headYaw, s.headPitch)); }
    public Map<String, Pose> pose(State s) {
        Map<String, Pose> out = new LinkedHashMap<>(); var raw = raw(s);
        for (Bone b : bones) {
            double[] a = raw.getOrDefault(b.name, new double[6]); double x = a[0] + b.rest[0], y = a[1] + b.rest[1] - (b.name.equals("root") ? s.bodyYaw : 0), z = a[2] + b.rest[2];
            Quaternionf q = new Quaternionf().rotationZYX((float) -Math.toRadians(z), (float) Math.toRadians(y), (float) -Math.toRadians(x));     // turned to face +z: x and z change sign
            Vector3f off = new Vector3f(b.pivot); Pose p = out.get(b.parent); if (p != null) off.sub(by.get(b.parent).pivot);
            off.add((float) a[3], (float) a[4], (float) a[5]).mul(-size / 16f, size / 16f, -size / 16f);
            out.put(b.name, p == null ? new Pose(off, q) : new Pose(p.rot.transform(off).add(p.pos), new Quaternionf(p.rot).mul(q)));
        }
        return out;
    }
}
