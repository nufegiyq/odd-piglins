package pigs;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.InetSocketAddress;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import io.papermc.paper.event.player.*;
import net.kyori.adventure.util.TriState;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.syncher.*;
import org.bukkit.*;
import org.bukkit.command.*;
import org.bukkit.craftbukkit.entity.*;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.inventory.*;
import org.bukkit.plugin.java.JavaPlugin;
import org.geysermc.geyser.api.GeyserApi;
import org.geysermc.geyser.api.entity.data.GeyserEntityDataTypes;
import org.geysermc.geyser.api.entity.property.type.*;

/** The new piglins, brute, hoglins and zoglin. Each is the game's own mob, made invisible, wearing a body of its own; the game decides how he fights, barters and turns. */
public class PigsPlugin extends JavaPlugin implements Listener {
    private static final UUID PACK = UUID.fromString("4c9e2f16-83ab-4d57-b0e1-6a5d3c7f9b28");
    private static final int PORT = Integer.getInteger("oddpiglins.port", 8791);           // only reachable from this computer
    private static final String TAG = "oddpiglin";
    private static final class One { Mob mob; Body body; String look; byte flags; boolean mad, bar, blow; final Map<UUID, Integer> plain = new HashMap<>(), fresh = new HashMap<>(); }
    private final Map<UUID, One> all = new LinkedHashMap<>(); private final List<Body> heaps = new ArrayList<>(); private final Map<UUID, int[]> ids = new ConcurrentHashMap<>();      // the Geyser extension reads this
    private final Set<UUID> hasPack = new HashSet<>(); private final Random r = new Random(); private Map<String, Rig> rigs; private List<String> looks; private HttpServer web; private byte[] pack, hash; private volatile String packUrl; private EntityDataAccessor<Byte> flagSlot;

    @Override public void onEnable() {
        try (var in = new BufferedReader(new InputStreamReader(getResource("rig.txt"))); var z = getResource("oddpiglins-java.zip")) {
            rigs = Rig.read(in.lines().toList()); looks = List.copyOf(rigs.keySet()); pack = z.readAllBytes(); hash = MessageDigest.getInstance("SHA-1").digest(pack);
            var f = net.minecraft.world.entity.Entity.class.getDeclaredField("DATA_SHARED_FLAGS_ID"); f.setAccessible(true);
            @SuppressWarnings("unchecked") var slot = (EntityDataAccessor<Byte>) f.get(null); flagSlot = slot;
        } catch (Exception e) { throw new IllegalStateException(e); }
        System.getProperties().put("oddpiglins.ids", ids);
        for (World w : getServer().getWorlds()) for (Entity e : w.getEntities()) if (e.getScoreboardTags().contains(TAG) || e.getScoreboardTags().contains(Body.TAG)) e.remove();
        getServer().getPluginManager().registerEvents(this, this); getServer().getScheduler().runTaskTimer(this, this::tick, 1, 1); saveDefaultConfig(); checkPack();
    }
    @Override public void onDisable() { if (web != null) web.stop(0); for (One g : List.copyOf(all.values())) { if (g.body != null) g.body.remove(); g.mob.remove(); } all.clear(); ids.clear(); heaps.forEach(Body::remove); System.getProperties().remove("oddpiglins.ids"); }

    private static Class<? extends Mob> under(String look) { return look.equals("zoglin") ? Zoglin.class : look.startsWith("hoglin") ? Hoglin.class : look.endsWith("_zombie") ? PigZombie.class : look.equals("brute") ? PiglinBrute.class : Piglin.class; }
    /** What the drawing holds, he really holds; the ones drawn empty-handed fight with their fists. */
    private static Material weapon(String look) { return look.startsWith("brute") ? Material.GOLDEN_AXE : look.equals("vest") || look.endsWith("_zombie") ? Material.GOLDEN_SWORD : Material.AIR; }
    private void dress(Mob z, String look) {
        z.setPersistent(false); z.addScoreboardTag(TAG); z.setInvisible(true); z.setRemoveWhenFarAway(false); z.setDespawnInPeacefulOverride(TriState.FALSE);
        if (z instanceof Ageable a) a.setAdult();
        if (!(z instanceof Hoglin) && !(z instanceof Zoglin)) { z.getEquipment().clear(); z.getEquipment().setItemInMainHand(new ItemStack(weapon(look))); }
        if (z instanceof PiglinAbstract p) p.setImmuneToZombification(true);                    // or he would turn 15 seconds after arriving outside the Nether
        if (z instanceof Hoglin h) h.setImmuneToZombification(true);
    }
    private One make(Location at, String look) {
        One g = new One(); g.look = look;
        at.getWorld().spawn(at, under(look), z -> { dress(z, look); ids.put(z.getUniqueId(), new int[]{looks.indexOf(look)}); g.mob = z; all.put(z.getUniqueId(), g); });
        if (!g.mob.isValid()) { forget(g); return null; }
        clothe(g); return g;
    }
    private void clothe(One g) { g.body = new Body(this, g.mob, rigs.get(g.look)); for (Player p : getServer().getOnlinePlayers()) if (pieces(p)) g.body.show(p); }
    private void forget(One g) { all.remove(g.mob.getUniqueId()); ids.remove(g.mob.getUniqueId()); }

    private void tick() {
        heaps.removeIf(h -> !h.tick(false, false));
        for (One g : List.copyOf(all.values())) {
            if (g.body == null) continue;
            if (!g.mob.isValid()) { if (all.containsKey(g.mob.getUniqueId())) { g.body.remove(); forget(g); } continue; }
            if (!g.mob.isInvisible()) g.mob.setInvisible(true);
            boolean mad = g.mob.getTarget() != null, bar = g.mob instanceof Piglin && !g.mob.getEquipment().getItemInOffHand().isEmpty(); if (bar != g.bar) for (Player p : g.mob.getTrackedBy()) if (pieces(p)) g.fresh.put(p.getUniqueId(), 3);
            g.body.tick(mad, bar); boolean blow = g.body.striking(); byte f = flags(g.mob); boolean news = f != g.flags || mad != g.mad || bar != g.bar || blow != g.blow; g.flags = f; g.mad = mad; g.bar = bar; g.blow = blow;
            for (var it = g.plain.entrySet().iterator(); it.hasNext(); ) {                      // players without the pieces are told he is not invisible
                var e = it.next(); Player p = Bukkit.getPlayer(e.getKey()); if (p == null) { it.remove(); continue; }
                int wait = e.getValue(); if (wait > 0) e.setValue(wait - 1);
                if (news || wait == 9 || wait == 5 || wait == 1) tell(g, p);
            }
        }
    }
    /** Players with the pieces are told his hands are empty, or a second sword would hang in the air. This goes out last in the same tick. */
    @EventHandler public void onTickEnd(com.destroystokyo.paper.event.server.ServerTickEndEvent e) {
        for (One g : all.values()) for (var it = g.fresh.entrySet().iterator(); it.hasNext(); ) {
            var f = it.next(); Player p = Bukkit.getPlayer(f.getKey()); if (p != null && g.mob.isValid()) p.sendEquipmentChange(g.mob, Map.of(EquipmentSlot.HAND, ItemStack.empty(), EquipmentSlot.OFF_HAND, ItemStack.empty(), EquipmentSlot.HEAD, ItemStack.empty(), EquipmentSlot.CHEST, ItemStack.empty(), EquipmentSlot.LEGS, ItemStack.empty(), EquipmentSlot.FEET, ItemStack.empty()));
            if (p == null || f.setValue(f.getValue() - 1) <= 0) it.remove();
        }
    }
    @EventHandler public void onGear(io.papermc.paper.event.entity.EntityEquipmentChangedEvent e) { One g = all.get(e.getEntity().getUniqueId()); if (g != null) for (Player p : g.mob.getTrackedBy()) if (pieces(p)) g.fresh.put(p.getUniqueId(), 3); }
    private byte flags(Entity e) { return ((CraftEntity) e).getHandle().getEntityData().get(flagSlot); }
    private void flag(One g, Player p, byte b) { ((CraftPlayer) p).getHandle().connection.send(new ClientboundSetEntityDataPacket(g.mob.getEntityId(), List.of(SynchedEntityData.DataValue.create(flagSlot, b)))); }
    private void tell(One g, Player p) { flag(g, p, (byte) (g.flags & ~0x20)); if (bedrock(p)) Phone.tell(p, g, looks.indexOf(g.look)); }
    private static boolean bedrock(Player p) { return Bukkit.getPluginManager().isPluginEnabled("Geyser-Spigot") && Phone.uses(p); }
    private static final class Phone {
        static boolean uses(Player p) { return GeyserApi.api().connectionByUuid(p.getUniqueId()) != null; }
        static void tell(Player p, One g, int look) {
            var c = GeyserApi.api().connectionByUuid(p.getUniqueId()); if (c == null) return; var z = c.entities().byJavaId(g.mob.getEntityId()); if (z == null) return; var q = System.getProperties(); String kind = PigsPlugin.kind(g.look);
            z.updatePropertiesBatched(u -> {
                if (q.get("oddpiglins." + kind + ".look") instanceof GeyserIntEntityProperty k) u.update(k, look);
                boolean[] v = {g.mad, g.blow, g.bar}; String[] n = {"angry", "blow", "gold"}; for (int i = 0; i < 3; i++) if (q.get("oddpiglins." + kind + "." + n[i]) instanceof GeyserBooleanEntityProperty k) u.update(k, v[i]);
            });
            z.override(GeyserEntityDataTypes.SCALE, 1f);
        }
    }
    private static String kind(String look) { return look.startsWith("brute") ? "brute" : look.contains("oglin") ? "hoglin" : "piglin"; }
    private boolean pieces(Player p) { return hasPack.contains(p.getUniqueId()) && !bedrock(p); }
    @EventHandler public void onTrack(PlayerTrackEntityEvent e) { One g = all.get(e.getEntity().getUniqueId()); if (g != null) (pieces(e.getPlayer()) ? g.fresh : g.plain).put(e.getPlayer().getUniqueId(), 10); }
    @EventHandler public void onUntrack(PlayerUntrackEntityEvent e) { One g = all.get(e.getEntity().getUniqueId()); if (g != null) { g.plain.remove(e.getPlayer().getUniqueId()); g.fresh.remove(e.getPlayer().getUniqueId()); } }
    @EventHandler public void onJoin(PlayerJoinEvent e) { hasPack.remove(e.getPlayer().getUniqueId()); offerPack(e.getPlayer()); }
    private void offerPack(Player p) { String url = packUrl; if (url != null && !bedrock(p)) p.addResourcePack(PACK, url, hash, "This lets you see the odd piglins properly.", false); }
    /** Java players are only sent to the address if it holds exactly the pack this plugin was built with. Until then they see the game's own piglins and hoglins. */
    private void checkPack() {
        String set = getConfig().getString("java-pack-url"), url = set == null ? "" : set.trim(); packUrl = null;
        if (web != null) { web.stop(0); web = null; }
        if (url.isEmpty()) { getLogger().info("No java-pack-url, so Java players see the game's own piglins and hoglins"); return; }
        if (url.equals("local")) try {
            web = HttpServer.create(new InetSocketAddress("127.0.0.1", PORT), 0);
            web.createContext("/oddpiglins.zip", x -> { x.getResponseHeaders().set("Content-Type", "application/zip"); x.sendResponseHeaders(200, pack.length); try (OutputStream o = x.getResponseBody()) { o.write(pack); } }); web.start();
            url = "http://127.0.0.1:" + PORT + "/oddpiglins.zip";
        } catch (IOException e) { getLogger().warning("Could not serve the Java pack: " + e.getMessage()); return; }
        String at = url;
        getServer().getScheduler().runTaskAsynchronously(this, () -> {
            String wrong;
            try (var http = java.net.http.HttpClient.newBuilder().followRedirects(java.net.http.HttpClient.Redirect.NORMAL).connectTimeout(java.time.Duration.ofSeconds(15)).build()) {
                var r = http.send(java.net.http.HttpRequest.newBuilder(java.net.URI.create(at)).timeout(java.time.Duration.ofSeconds(30)).build(), java.net.http.HttpResponse.BodyHandlers.ofByteArray());
                wrong = r.statusCode() != 200 ? "it answered " + r.statusCode() : Arrays.equals(r.body(), pack) ? null : "it holds a different file";
            } catch (Exception e) { wrong = e.getClass().getSimpleName() + " " + e.getMessage(); }
            String why = wrong; if (!isEnabled()) return;
            getServer().getScheduler().runTask(this, () -> {
                if (why == null) { packUrl = at; getLogger().info("Java pack checked and ready"); Bukkit.getOnlinePlayers().stream().filter(p -> !hasPack.contains(p.getUniqueId())).forEach(this::offerPack); }
                else getLogger().warning("Java pack not used: " + why + ". Java players see the game's own piglins and hoglins. Fix it, then type: piglins pack");
            });
        });
    }
    @EventHandler public void onPack(PlayerResourcePackStatusEvent e) {
        if (!PACK.equals(e.getID())) return;
        Player p = e.getPlayer(); getLogger().info("Java pack: " + e.getStatus());
        if (e.getStatus() != PlayerResourcePackStatusEvent.Status.SUCCESSFULLY_LOADED) return;
        hasPack.add(p.getUniqueId());
        for (One g : all.values()) if (g.body != null) { if (g.plain.remove(p.getUniqueId()) != null) { flag(g, p, flags(g.mob)); g.fresh.put(p.getUniqueId(), 2); } g.body.show(p); }
    }
    @EventHandler public void onQuit(PlayerQuitEvent e) { UUID u = e.getPlayer().getUniqueId(); hasPack.remove(u); for (One g : all.values()) { g.plain.remove(u); g.fresh.remove(u); if (g.body != null) g.body.hide(e.getPlayer()); } }

    // ---- fighting: the game itself decides hits and damage
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onHurt(EntityDamageEvent e) {
        One g = all.get(e.getEntity().getUniqueId()); if (g != null && g.body != null) g.body.hurt();
        if (e instanceof EntityDamageByEntityEvent b) { g = all.get(b.getDamager().getUniqueId()); if (g != null && g.body != null) g.body.hit(); }
    }
    @EventHandler(priority = EventPriority.MONITOR) public void onDeath(EntityDeathEvent e) {
        One g = all.get(e.getEntity().getUniqueId()); if (g == null || e.isCancelled()) return;
        forget(g); if (g.body != null) { g.body.collapse(); heaps.add(g.body); }
        for (UUID u : g.plain.keySet()) if (Bukkit.getPlayer(u) instanceof Player p) { g.flags = flags(g.mob); tell(g, p); }
    }
    /** When the game turns one into a zombie he becomes his own zombie half: Vest stays Vest. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true) public void onTurn(EntityTransformEvent e) {
        One old = all.get(e.getEntity().getUniqueId()); if (old == null || !(e.getTransformedEntity() instanceof Mob z)) return;
        One g = new One(); g.look = z instanceof Zoglin ? "zoglin" : old.look + "_zombie"; g.mob = z; if (!rigs.containsKey(g.look)) return;
        ids.put(z.getUniqueId(), new int[]{looks.indexOf(g.look)}); all.put(z.getUniqueId(), g); dress(z, g.look);
        getServer().getScheduler().runTask(this, () -> { if (all.get(old.mob.getUniqueId()) == old) { if (old.body != null) old.body.remove(); forget(old); } if (g.mob.isValid()) clothe(g); else forget(g); });
    }

    // ---- for operators
    private List<String> match(String x) { return looks.stream().filter(l -> switch (x) { case "hoglin" -> l.startsWith("hoglin"); case "zombie" -> l.endsWith("_zombie"); case "piglin" -> under(l) == Piglin.class; default -> l.equals(x); }).toList(); }
    private static String nice(String look) { String s = look.replace("goldtusk", "gold tusk").replace("shoulder", "one shoulder").replace("belly", "big belly"); return look.startsWith("hoglin_") ? look.substring(7) + " hoglin" : s.endsWith("_zombie") ? "zombie " + s.substring(0, s.length() - 7) : s; }
    @Override public boolean onCommand(CommandSender s, Command c, String label, String[] a) {
        String w = a.length == 0 ? "come" : a[0].toLowerCase(Locale.ROOT); List<String> from = looks; int n = 1; Player p = s instanceof Player q ? q : null;
        for (int i = 1; i < a.length; i++) { String x = a[i].toLowerCase(Locale.ROOT); if (!match(x).isEmpty()) from = match(x); else if (x.matches("\\d{1,2}")) n = Integer.parseInt(x); else if (Bukkit.getPlayerExact(a[i]) instanceof Player q) p = q; else { s.sendMessage("I don't know \"" + a[i] + "\". Try: " + String.join(", ", looks) + ". Or: piglin, zombie, hoglin."); return true; } }
        switch (w) {
            case "come", "crowd", "show" -> {
                if (p == null) { s.sendMessage("Say who for: piglins crowd 1 NAME"); return true; }
                boolean show = w.equals("show"); n = w.equals("come") ? 1 : show ? looks.size() : Math.clamp(n, 1, 30); int made = 0; Location l = p.getLocation(); double yaw = Math.toRadians(l.getYaw()); One one = null;
                for (int i = 0; i < n && all.size() < 40; i++) {
                    int row = show ? new int[]{1, 2, 0}[i < 10 ? i % 2 : 2] : i / 6, col = show ? i < 10 ? i / 2 : i - 10 : i % 6;          // hoglins in front, then the regular ones, then their zombies
                    double side = n == 1 ? 0 : show ? (col - 2) * 2.8 : (col - 2.5) * 2.2, far = show ? 6 + row * 3.4 : 8 + row * 2.4; Location ok = ground(l.clone().add(-Math.sin(yaw) * far - Math.cos(yaw) * side, 0, Math.cos(yaw) * far - Math.sin(yaw) * side));
                    if (ok == null) continue; ok.setYaw(l.getYaw() + 180); ok.setPitch(0); One g = make(ok, show ? looks.get(i) : from.get(r.nextInt(from.size()))); if (g != null) { made++; one = g; if (show) g.mob.setAware(false); }
                }
                s.sendMessage(made == 0 ? "No room here. Try somewhere more open." : show ? "All " + made + ", standing still. /piglins walk lets them go." : made == 1 ? "Here comes: " + nice(one.look) + "." : made + " of them.");
                if (made > 0 && p.getWorld().getDifficulty() == Difficulty.PEACEFUL) s.sendMessage("It is peaceful, so they can't hurt anyone.");
                else if (made > 0 && p.getGameMode() == GameMode.CREATIVE) s.sendMessage("They ignore you in creative. For a fight: /gamemode survival");
            }
            case "stay", "walk" -> { boolean go = w.equals("walk"); for (One g : all.values()) { g.mob.setAware(go); if (!go) { g.mob.getPathfinder().stopPathfinding(); var h = ((CraftMob) g.mob).getHandle(); h.xxa = 0; h.zza = 0; } } s.sendMessage(go ? "Off they go." : "Standing still."); }
            case "turn" -> { int k = 0; for (One g : List.copyOf(all.values())) { if (g.mob instanceof PiglinAbstract q) { q.setAware(true); q.setImmuneToZombification(false); q.setConversionTime(240); k++; } else if (g.mob instanceof Hoglin q) { q.setAware(true); q.setImmuneToZombification(false); q.setConversionTime(240); k++; } } s.sendMessage(k == 0 ? "Nobody here can turn." : p != null && p.getWorld().isPiglinSafe() ? "They don't turn in the Nether." : k + " will turn into zombies in a moment."); }
            case "mad" -> { if (p == null) { s.sendMessage("Say who at: piglins mad NAME"); return true; } int k = 0; for (One g : all.values()) if (g.mob instanceof PigZombie q) { q.setAngry(true); q.setTarget(p); k++; } s.sendMessage(k == 0 ? "No zombie piglins here. The others get mad by themselves." : k + " zombie piglins are now after " + p.getName() + "."); }
            case "remove" -> { int k = all.size(); for (One g : List.copyOf(all.values())) { if (g.body != null) g.body.remove(); g.mob.remove(); forget(g); } s.sendMessage("Removed " + k + "."); }
            case "pack" -> { reloadConfig(); checkPack(); s.sendMessage("Checking the Java pack. The console says how it went."); }
            default -> { return false; }
        }
        return true;
    }
    @Override public List<String> onTabComplete(CommandSender s, Command c, String label, String[] a) {
        List<String> o = new ArrayList<>(a.length < 2 ? List.of("come", "crowd", "show", "stay", "walk", "turn", "mad", "remove", "pack") : looks); if (a.length > 1) o.addAll(List.of("piglin", "zombie", "hoglin")); o.removeIf(x -> !x.startsWith(a[a.length - 1].toLowerCase(Locale.ROOT))); return o;
    }
    private static Location ground(Location at) {
        for (int d : new int[]{0, 1, -1, 2, -2, 3, -3}) { Location q = at.clone().add(0, d, 0); if (q.getBlock().isPassable() && !q.getBlock().isLiquid() && q.clone().add(0, 1, 0).getBlock().isPassable() && q.clone().add(0, -1, 0).getBlock().isSolid()) { q.setY(q.getBlockY()); return q; } }
        return null;
    }
}
