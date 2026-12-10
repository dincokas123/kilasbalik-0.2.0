package id.kilasbalik;

import com.google.gson.Gson;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

public class KilasBalik implements ClientModInitializer {
    record Frame(double x, double y, double z, float yaw, float pitch) {}
    static class Data {
        List<Frame> rekaman = new ArrayList<>();
        List<Frame> titik = new ArrayList<>();
        List<List<Pemutar.Aktor>> pemain = new ArrayList<>();
    }

    Data data = new Data();
    boolean merekam, jeda;
    private Level duniaRekam;
    ArmorStand kamera;
    private List<Frame> jalur;
    private double posisi, langkah;

    @Override
    public void onInitializeClient() {
        Menu.pasang(this);
        Pemutar.pasang();
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, context) -> dispatcher.register(literal("kb")
            .then(literal("rekam").executes(c -> {
                mulaiRekam();
                return pesan(c.getSource(), "Mulai merekam. /kb stop untuk selesai.");
            }))
            .then(literal("stop").executes(c -> {
                berhenti(Minecraft.getInstance());
                return pesan(c.getSource(), "Berhenti. Rekaman: " + data.rekaman.size() / 20 + " detik.");
            }))
            .then(literal("putar")
                .executes(c -> mulai(c.getSource(), data.rekaman, 1))
                .then(argument("kecepatan", FloatArgumentType.floatArg(0.1f, 4f))
                    .executes(c -> mulai(c.getSource(), data.rekaman, FloatArgumentType.getFloat(c, "kecepatan")))))
            .then(literal("titik").executes(c -> {
                Frame f = sekarang(Minecraft.getInstance());
                if (!data.titik.isEmpty()) {
                    // pilih arah putar yang paling pendek dari titik sebelumnya
                    float lalu = data.titik.getLast().yaw();
                    float selisih = ((f.yaw() - lalu) % 360 + 540) % 360 - 180;
                    f = new Frame(f.x(), f.y(), f.z(), lalu + selisih, f.pitch());
                }
                data.titik.add(f);
                return pesan(c.getSource(), "Titik kamera ke-" + data.titik.size() + " ditambahkan.");
            }))
            .then(literal("sinema").then(argument("detik", IntegerArgumentType.integer(1, 600)).executes(c -> {
                if (data.titik.size() < 2) return pesan(c.getSource(), "Butuh minimal 2 titik (/kb titik).");
                Pemutar.sinema(spline(data.titik, IntegerArgumentType.getInteger(c, "detik") * 20));
                return 1;
            })))
            .then(literal("hapus").executes(c -> {
                data.titik.clear();
                return pesan(c.getSource(), "Semua titik kamera dihapus.");
            }))
            .then(literal("simpan").then(argument("nama", StringArgumentType.word())
                .executes(c -> berkas(c.getSource(), StringArgumentType.getString(c, "nama"), true))))
            .then(literal("muat").then(argument("nama", StringArgumentType.word())
                .executes(c -> berkas(c.getSource(), StringArgumentType.getString(c, "nama"), false))))
        ));
    }

    void mulaiRekam() {
        Minecraft mc = Minecraft.getInstance();
        berhenti(mc);
        data.rekaman = new ArrayList<>();
        data.pemain = new ArrayList<>();
        Suara.data.clear();
        duniaRekam = mc.level;
        merekam = true;
    }

    private void tick(Minecraft mc) {
        if (mc.level == null || mc.player == null) {
            merekam = false;
            Pemutar.reset();
            Suara.waktu = -1;
            return;
        }
        Suara.waktu = merekam && !jeda && !mc.isPaused() ? data.rekaman.size() : -1;
        if (mc.isPaused()) return;
        if (merekam) {
            if (mc.level != duniaRekam) merekam = false;
            else if (!jeda) {
                data.rekaman.add(sekarang(mc));
                data.pemain.add(Pemutar.potret(mc));
            }
        }
        Pemutar.tick(mc, data);
    }

    int mulai(FabricClientCommandSource src, List<Frame> abaikan, double kec) {
        Minecraft mc = Minecraft.getInstance();
        berhenti(mc);
        if (data.pemain.size() < 2) return pesan(src, "Belum ada rekaman.");
        Pemutar.mulai(mc, data);
        Pemutar.kecepatan = kec;
        return pesan(src, "Memutar. Esc > ikon kamera untuk editor.");
    }

    void berhenti(Minecraft mc) {
        merekam = false;
        jeda = false;
        Suara.waktu = -1;
        Pemutar.berhenti(mc);
    }

    private static Frame sekarang(Minecraft mc) {
        Vec3 mata = mc.player.getEyePosition();
        return new Frame(mata.x, mata.y, mata.z, mc.player.getYRot(), mc.player.getXRot());
    }

    // Kurva Catmull-Rom supaya gerakan antar titik halus
    static List<Frame> spline(List<Frame> p, int total) {
        List<Frame> hasil = new ArrayList<>();
        int n = p.size();
        for (int k = 0; k <= total; k++) {
            double u = (double) k / total * (n - 1);
            int i = Math.min((int) u, n - 2);
            double t = u - i;
            Frame a = p.get(Math.max(i - 1, 0)), b = p.get(i), c = p.get(i + 1), d = p.get(Math.min(i + 2, n - 1));
            hasil.add(new Frame(
                cr(a.x(), b.x(), c.x(), d.x(), t),
                cr(a.y(), b.y(), c.y(), d.y(), t),
                cr(a.z(), b.z(), c.z(), d.z(), t),
                (float) cr(a.yaw(), b.yaw(), c.yaw(), d.yaw(), t),
                (float) Math.clamp(cr(a.pitch(), b.pitch(), c.pitch(), d.pitch(), t), -90, 90)));
        }
        return hasil;
    }

    private static double cr(double a, double b, double c, double d, double t) {
        return 0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t);
    }

    int berkas(FabricClientCommandSource src, String nama, boolean simpan) {
        Path folder = FabricLoader.getInstance().getConfigDir().resolve("kilasbalik");
        Path file = folder.resolve(nama + ".json");
        try {
            if (simpan) {
                Files.createDirectories(folder);
                Files.writeString(file, new Gson().toJson(data));
                Suara.simpan(folder.resolve(nama + ".suara"));
            } else {
                Data baru = new Gson().fromJson(Files.readString(file), Data.class);
                berhenti(Minecraft.getInstance());
                data = baru;
                Suara.muat(folder.resolve(nama + ".suara"));
            }
            return pesan(src, (simpan ? "Disimpan: " : "Dimuat: ") + nama);
        } catch (Exception e) {
            return pesan(src, "Gagal: " + e.getMessage());
        }
    }

    private static int pesan(FabricClientCommandSource src, String teks) {
        if (src != null) src.sendFeedback(Component.literal("[KilasBalik] " + teks));
        return 1;
    }
}
