package id.kilasbalik;

import com.mojang.authlib.GameProfile;
import id.kilasbalik.KilasBalik.Frame;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import java.util.*;

final class Pemutar {
    record Aktor(UUID id, String nama, double x, double y, double z, float yaw, float kepala, float pitch, boolean jongkok, boolean ayun) {}
    static boolean aktif, jeda, bebas;
    static double posisi, kecepatan = 1;
    static int pov, total;
    private static final Map<UUID, Hantu> hantu = new HashMap<>();
    private static final List<UUID> daftar = new ArrayList<>();
    private static final Map<UUID, String> nama = new HashMap<>();
    private static ArmorStand cam;
    private static List<Frame> sinema;
    private static int s;

    static final class Hantu extends RemotePlayer {
        private final UUID asli;
        Hantu(ClientLevel level, String nama, UUID asli) {
            super(level, new GameProfile(UUID.randomUUID(), nama));
            this.asli = asli;
        }
        @Override public PlayerInfo getPlayerInfo() {
            var c = Minecraft.getInstance().getConnection();
            return c == null ? null : c.getPlayerInfo(asli);
        }
        @Override public void pushEntities() {}
        @Override public boolean isPushable() { return false; }
    }

    static void pasang() {
        // selama replay, klik dan drop tidak boleh terkirim ke server
        ClientTickEvents.START_CLIENT_TICK.register(mc -> {
            if (!aktif) return;
            for (var k : List.of(mc.options.keyAttack, mc.options.keyUse, mc.options.keyPickItem, mc.options.keyDrop)) {
                k.setDown(false);
                while (k.consumeClick()) {}
            }
        });
    }

    static List<Aktor> potret(Minecraft mc) {
        List<Aktor> l = new ArrayList<>();
        l.add(aktor(mc.player));
        for (var p : mc.level.players()) if (p != mc.player && !(p instanceof Hantu)) l.add(aktor(p));
        return l;
    }

    private static Aktor aktor(Player p) {
        return new Aktor(p.getUUID(), p.getName().getString(), p.getX(), p.getY(), p.getZ(),
            p.getYRot(), p.yHeadRot, p.getXRot(), p.isCrouching(), p.swinging);
    }

    static void mulai(Minecraft mc, KilasBalik.Data d) {
        aktif = true; jeda = false; bebas = false; posisi = 0; pov = 0; total = d.pemain.size();
        daftar.clear();
        for (var f : d.pemain) for (Aktor a : f)
            if (nama.put(a.id(), a.nama()) == null || !daftar.contains(a.id())) daftar.add(a.id());
        cam = new ArmorStand(mc.level, mc.player.getX(), mc.player.getY(), mc.player.getZ());
        cam.setInvisible(true);
        Suara.ulang();
        tampil(mc, d);
        kamera(mc);
    }

    static void tick(Minecraft mc, KilasBalik.Data d) {
        if (!aktif) return;
        if (cam.level() != mc.level) { reset(); mc.setCameraEntity(mc.player); return; }
        if (!jeda) {
            posisi = Math.min(posisi + kecepatan, total - 1);
            if (kecepatan == 1) Suara.putar((int) posisi);
        }
        tampil(mc, d);
        if (sinema != null) {
            taruh(sinema.get(s));
            if (++s >= sinema.size()) sinema = null;
        } else if (bebas) terbang(mc);
        kamera(mc);
    }

    private static void tampil(Minecraft mc, KilasBalik.Data d) {
        int i = (int) posisi;
        var b = d.pemain.get(Math.min(i + 1, total - 1));
        float t = (float) (posisi - i);
        Set<UUID> ada = new HashSet<>();
        for (Aktor p : d.pemain.get(i)) {
            Aktor q = b.stream().filter(x -> x.id().equals(p.id())).findFirst().orElse(p);
            ada.add(p.id());
            Hantu h = hantu.get(p.id());
            boolean baru = h == null;
            if (baru) {
                h = new Hantu(mc.level, p.nama(), p.id());
                h.setId(-1000 - daftar.indexOf(p.id()));
            }
            h.setOldPosAndRot();
            h.yHeadRotO = h.yHeadRot;
            h.yBodyRotO = h.yBodyRot;
            h.setPos(Mth.lerp(t, p.x(), q.x()), Mth.lerp(t, p.y(), q.y()), Mth.lerp(t, p.z(), q.z()));
            h.setYRot(Mth.rotLerp(t, p.yaw(), q.yaw()));
            h.setXRot(Mth.lerp(t, p.pitch(), q.pitch()));
            h.yBodyRot = h.getYRot();
            h.yHeadRot = Mth.rotLerp(t, p.kepala(), q.kepala());
            h.setShiftKeyDown(p.jongkok());
            h.setPose(p.jongkok() ? Pose.CROUCHING : Pose.STANDING);
            if (p.ayun() && !h.swinging) h.swing(InteractionHand.MAIN_HAND);
            if (baru) {
                h.setOldPosAndRot();
                mc.level.addEntity(h);
                hantu.put(p.id(), h);
            } else h.calculateEntityAnimation(false);
        }
        hantu.entrySet().removeIf(e -> {
            if (ada.contains(e.getKey())) return false;
            mc.level.removeEntity(e.getValue().getId(), Entity.RemovalReason.DISCARDED);
            return true;
        });
    }

    private static void kamera(Minecraft mc) {
        Hantu h = hantu.get(daftar.get(pov));
        Entity target = bebas || h == null ? cam : h;
        if (mc.getCameraEntity() != target) mc.setCameraEntity(target);
    }

    static String namaPov() { return nama.get(daftar.get(pov)); }

    static void gantiPov(Minecraft mc) {
        pov = (pov + 1) % daftar.size();
        bebas = false; sinema = null;
        kamera(mc);
    }

    static void freecam(Minecraft mc) {
        Entity e = mc.getCameraEntity();
        var m = e.getEyePosition();
        mc.player.setYRot(e.getViewYRot(1));
        mc.player.setXRot(e.getViewXRot(1));
        taruh(new Frame(m.x, m.y, m.z, mc.player.getYRot(), mc.player.getXRot()));
        bebas = true; sinema = null;
        kamera(mc);
    }

    private static void terbang(Minecraft mc) {
        var o = mc.options;
        float yaw = mc.player.getYRot();
        double r = Math.toRadians(yaw), v = o.keySprint.isDown() ? 1.5 : 0.5;
        int maju = (o.keyUp.isDown() ? 1 : 0) - (o.keyDown.isDown() ? 1 : 0);
        int kiri = (o.keyLeft.isDown() ? 1 : 0) - (o.keyRight.isDown() ? 1 : 0);
        int naik = (o.keyJump.isDown() ? 1 : 0) - (o.keyShift.isDown() ? 1 : 0);
        var p = cam.getEyePosition();
        taruh(new Frame(p.x + (Math.cos(r) * kiri - Math.sin(r) * maju) * v, p.y + naik * v,
            p.z + (Math.cos(r) * maju + Math.sin(r) * kiri) * v, yaw, mc.player.getXRot()));
    }

    private static void taruh(Frame f) {
        cam.setOldPosAndRot();
        cam.yHeadRotO = cam.yHeadRot;
        cam.setPos(f.x(), f.y() - cam.getEyeHeight(), f.z());
        cam.setYRot(f.yaw());
        cam.setXRot(f.pitch());
        cam.yHeadRot = f.yaw();
    }

    static void titik(Minecraft mc, List<Frame> l) {
        Entity e = mc.getCameraEntity();
        var m = e.getEyePosition();
        float yaw = e.getViewYRot(1);
        if (!l.isEmpty()) yaw = l.getLast().yaw() + Mth.wrapDegrees(yaw - l.getLast().yaw());
        l.add(new Frame(m.x, m.y, m.z, yaw, e.getViewXRot(1)));
    }

    static void sinema(List<Frame> jalur) {
        if (!aktif) return;
        sinema = jalur; s = 0; bebas = true; jeda = false;
    }

    static void lompat(Minecraft mc, KilasBalik.Data d, double ke) {
        posisi = Math.clamp(ke, 0, total - 1);
        Suara.lompat((int) posisi);
        tampil(mc, d);
    }

    static void berhenti(Minecraft mc) {
        if (!aktif) return;
        for (Hantu h : hantu.values()) mc.level.removeEntity(h.getId(), Entity.RemovalReason.DISCARDED);
        mc.setCameraEntity(mc.player);
        reset();
    }

    static void reset() { aktif = false; hantu.clear(); sinema = null; cam = null; }
}
