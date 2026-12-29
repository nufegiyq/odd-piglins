package pigs;
import java.util.*;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.*;
import java.lang.Math;

/** What Java players see: small pieces riding one invisible anchor that follows the real, invisible mob. Grown out of the odd zombies' and skeletons' Body.java. */
public class Body {
    static final String TAG = "oddpiglin_part", NS = "oddpiglins";
    /** Private tests only (-Doddpiglins.trace=FILE): writes down every pose sent to players. */
    private static final java.io.PrintStream TRACE = open(System.getProperty("oddpiglins.trace"));
    private static java.io.PrintStream open(String f) { try { return f == null ? null : new java.io.PrintStream(new java.io.FileOutputStream(f), true); } catch (java.io.IOException e) { return null; } }
    private record Loose(ItemDisplay piece, Vector3f end, Quaternionf turn, int from) {}
    private final Rig rig; private final Mob mob; private final ItemDisplay anchor; private final Plugin plugin;
    private final Map<String, ItemDisplay> parts = new LinkedHashMap<>(); private final List<Loose> loose = new ArrayList<>(); private final Set<UUID> viewers = new HashSet<>(); private final java.util.Random r = new java.util.Random();
    private Location last, shown; private double step = r.nextDouble(), move, run, body, headYaw, headPitch, angry, blow, gold, vx, vz; private int age, red, strike; private boolean over, walking, bar;

    public Body(Plugin plugin, Mob mob, Rig rig) {
        this.plugin = plugin; this.mob = mob; this.rig = rig; age = r.nextInt(400) * 2;
        last = mob.getLocation(); body = last.getYaw(); Location at = flat(last); shown = at.clone();
        anchor = at.getWorld().spawn(at, ItemDisplay.class, d -> { base(d); d.setShadowRadius(rig.kind.equals("piglin") ? .5f : .75f); d.setShadowStrength(1); });
        for (Rig.Bone b : rig.bones) if (b.solid()) {
            ItemDisplay part = at.getWorld().spawn(at, ItemDisplay.class, d -> { base(d); d.setItemStack(item(b.name(), false)); d.setItemDisplayTransform(ItemDisplay.ItemDisplayTransform.NONE); });
            parts.put(b.name(), part); anchor.addPassenger(part);
        }
        pose(0);
    }
    private ItemStack item(String n, boolean red) {
        if (n.equals("gold") && !bar) return new ItemStack(Material.AIR);
        ItemStack i = new ItemStack(Material.PAPER);
        i.editMeta(m -> { m.setItemModel(new NamespacedKey(NS, rig.look + "_" + n)); if (red && !held(n)) { var c = m.getCustomModelDataComponent(); c.setColors(List.of(Color.fromRGB(255, 110, 100))); m.setCustomModelDataComponent(c); } });
        return i;
    }
    private static boolean held(String n) { return n.equals("weapon") || n.equals("gold"); }
    private static void base(ItemDisplay d) { d.setVisibleByDefault(false); d.setPersistent(false); d.setTeleportDuration(2); d.setInterpolationDuration(2); d.setViewRange(.9f); d.addScoreboardTag(TAG); }
    private static Location flat(Location l) { l = l.clone(); l.setYaw(0); l.setPitch(0); return l; }
    private static double wrap(double d) { return ((d % 360) + 540) % 360 - 180; }
    public boolean striking() { return strike > 0; }
    public void hit() { strike = 4; }

    public void show(Player p) { if (viewers.add(p.getUniqueId())) { p.showEntity(plugin, anchor); parts.values().forEach(d -> p.showEntity(plugin, d)); loose.forEach(l -> p.showEntity(plugin, l.piece)); } }
    public void hide(Player p) { if (viewers.remove(p.getUniqueId())) { parts.values().forEach(d -> p.hideEntity(plugin, d)); loose.forEach(l -> p.hideEntity(plugin, l.piece)); p.hideEntity(plugin, anchor); } }
    public void remove() { over = true; parts.values().forEach(Entity::remove); loose.forEach(l -> l.piece.remove()); loose.clear(); parts.clear(); anchor.remove(); }
    public void hurt() { if (red == 0) parts.forEach((n, d) -> { if (!held(n)) d.setItemStack(item(n, true)); }); red = 10; }
    /** Everything falls in a heap. */
    public void collapse() {
        over = true; ItemDisplay g = parts.remove("gold"); if (g != null) { anchor.removePassenger(g); g.remove(); }
        for (String n : List.copyOf(parts.keySet())) {
            ItemDisplay d = parts.remove(n); Transformation t = d.getTransformation(); if (red > 0) d.setItemStack(item(n, false));
            double w = r.nextDouble() * Math.PI * 2, far = .15 + r.nextDouble() * .4; Vector3f from = t.getTranslation(); boolean lump = n.equals("head") || n.equals("body");
            Vector3f end = new Vector3f((float) (from.x * 1.2 + Math.cos(w) * far), lump ? .02f : .15f * rig.size, (float) (from.z * 1.2 + Math.sin(w) * far));
            Quaternionf turn = new Quaternionf().rotationY((float) (r.nextDouble() * Math.PI * 2)); if (!lump && !n.startsWith("foot")) turn.rotateX((float) Math.toRadians(r.nextBoolean() ? 90 : -90));
            if (rig.kind.equals("hog") && n.equals("body")) end.y = -.4f;                          // his body is drawn well above its hinge
            Vector3f up = new Vector3f(from).lerp(end, .4f); up.y = from.y + .12f;               // first a small hop, then down
            anchor.removePassenger(d); move(d, up, new Quaternionf(t.getLeftRotation()).slerp(turn, .35f), rig.size, 3); loose.add(new Loose(d, end, turn, age));
        }
    }
    private static void move(ItemDisplay d, Vector3f p, Quaternionf q, float size, int ticks) { d.setInterpolationDuration(ticks); d.setInterpolationDelay(0); d.setTransformation(new Transformation(p, q, new Vector3f(size), new Quaternionf())); }

    /** Returns false once he is gone and the last piece has been swept up. */
    public boolean tick(boolean mad, boolean bar) {
        age++;
        for (var it = loose.iterator(); it.hasNext(); ) {
            Loose l = it.next(); int old = age - l.from;
            if (old == 3) move(l.piece, l.end, l.turn, rig.size, 5); else if (old == 60) move(l.piece, l.end, l.turn, .01f, 10); else if (old > 70) { l.piece.remove(); it.remove(); }
        }
        if (over) { if (loose.isEmpty()) { anchor.remove(); return false; } return true; }
        if (red > 0 && --red == 0) parts.forEach((n, d) -> { if (!held(n)) d.setItemStack(item(n, false)); });
        if (bar != this.bar) { this.bar = bar; if (parts.get("gold") != null) parts.get("gold").setItemStack(item("gold", false)); }
        Location now = mob.getLocation(); double dx = now.getX() - last.getX(), dz = now.getZ() - last.getZ();
        // Only movement that gets somewhere counts as walking, or his legs would tremble (learned on the zombies, 0.3.3).
        vx += (dx - vx) * .3; vz += (dz - vz) * .3; double speed = Math.hypot(vx, vz); walking = speed > (walking ? .018 : .03);
        move += ((walking ? Math.min(1, speed * 16) : 0) - move) * .35; if (move < .02) move = 0;
        run += (Math.clamp((speed - .11) * 10, 0, 1) - run) * .2; if (run < .01) run = 0;
        body = wrap(body + wrap(mob.getBodyYaw() - body) * .5);
        if (move > 0) step += Math.min(speed / Math.max(.15, rig.stride(run)), .2); step -= Math.floor(step);
        angry += ((mad ? 1 : 0) - angry) * .25; if (angry < .01) angry = 0; if (angry > .99) angry = 1;
        blow += ((strike > 0 ? 1 : 0) - blow) * (strike > 0 ? .6 : .35); if (blow < .01) blow = 0; if (strike > 0) strike--;
        gold += ((bar ? 1 : 0) - gold) * .25; if (gold < .01) gold = 0;
        headYaw += (Math.clamp(wrap(now.getYaw() - body), -45, 45) - headYaw) * .5; headPitch += (Math.clamp(now.getPitch(), -35, 35) - headPitch) * .5;
        double ox = now.getX() - shown.getX(), oz = now.getZ() - shown.getZ(), off = Math.hypot(ox, oz); boolean moved = false;
        if (off > 2 || !now.getWorld().equals(shown.getWorld())) { shown = flat(now); moved = true; }
        else if (off > .001 && (walking || off > .15)) { shown.add(ox * .5, 0, oz * .5); moved = true; }
        if (now.getY() != shown.getY()) { shown.setY(now.getY()); moved = true; }
        if (moved) anchor.teleport(shown);
        last = now; if (TRACE != null) TRACE.println(Bukkit.getCurrentTick() + " anchor 2 " + shown.getX() + " " + shown.getY() + " " + shown.getZ() + " " + move + " " + run + " " + speed + " " + angry + " " + blow + " " + rig.look);
        boolean busy = move > 0 || angry > 0 && angry < 1 || blow > 0 || gold > 0;            // busy: a fresh pose every tick, each eased over two, so a late message doesn't show
        if (!viewers.isEmpty() && (busy || age % 4 == 0)) pose(busy ? 2 : 4);
        return true;
    }
    /** The game replays a piece's last move if it is sent the same pose twice, so still legs would jiggle. */
    private final Map<String, Rig.Pose> sent = new HashMap<>();
    private void pose(int ticks) {
        var p = rig.pose(new Rig.State(age / 20.0, step, move, run, angry, blow, gold, body, headYaw, headPitch));
        for (var e : parts.entrySet()) { Rig.Pose q = p.get(e.getKey()); if (q.equals(sent.put(e.getKey(), q))) continue; move(e.getValue(), q.pos(), q.rot(), rig.size, ticks); if (TRACE != null) TRACE.println(Bukkit.getCurrentTick() + " " + e.getKey() + " " + ticks + " " + q.pos().x + " " + q.pos().y + " " + q.pos().z + " " + q.rot().x + " " + q.rot().y + " " + q.rot().z + " " + q.rot().w); }
    }
}
