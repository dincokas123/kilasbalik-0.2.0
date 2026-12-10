package id.kilasbalik;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

final class Editor extends Screen {
    private final KilasBalik kb;
    private Garis garis;

    Editor(KilasBalik kb) {
        super(Component.literal("Editor Replay"));
        this.kb = kb;
    }

    private static String waktu(double tick) {
        int d = (int) tick / 20;
        return String.format("%d:%02d", d / 60, d % 60);
    }

    private final class Garis extends AbstractSliderButton {
        Garis(int x, int y, int w) {
            super(x, y, w, 20, Component.empty(), 0);
            segar();
        }
        void segar() {
            value = Pemutar.posisi / (Pemutar.total - 1);
            updateMessage();
        }
        @Override protected void updateMessage() {
            setMessage(Component.literal(waktu(value * (Pemutar.total - 1)) + " / " + waktu(Pemutar.total - 1)));
        }
        @Override protected void applyValue() {
            Pemutar.lompat(Minecraft.getInstance(), kb.data, value * (Pemutar.total - 1));
        }
    }

    @Override protected void init() {
        Minecraft mc = Minecraft.getInstance();
        garis = addRenderableWidget(new Garis(10, height - 50, width - 20));
        tombol(0, Pemutar.jeda ? "\uE003" : "\uE002", () -> {
            if (Pemutar.posisi >= Pemutar.total - 1) Pemutar.lompat(mc, kb.data, 0);
            Pemutar.jeda = !Pemutar.jeda;
        });
        tombol(1, "-5s", () -> Pemutar.lompat(mc, kb.data, Pemutar.posisi - 100));
        tombol(2, "+5s", () -> Pemutar.lompat(mc, kb.data, Pemutar.posisi + 100));
        tombol(3, Pemutar.kecepatan + "x", () -> Pemutar.kecepatan = Pemutar.kecepatan >= 4 ? 0.25 : Pemutar.kecepatan * 2);
        tombol(4, Pemutar.namaPov(), () -> Pemutar.gantiPov(mc));
        tombol(5, "Freecam", () -> { Pemutar.freecam(mc); onClose(); });
        tombol(6, "+Titik " + kb.data.titik.size(), () -> Pemutar.titik(mc, kb.data.titik));
        tombol(7, "Sinema", () -> {
            int n = kb.data.titik.size();
            if (n < 2) return;
            Pemutar.sinema(KilasBalik.spline(kb.data.titik, (n - 1) * 60));
            onClose();
        });
        tombol(8, "Keluar", () -> { Pemutar.berhenti(mc); onClose(); });
    }

    private void tombol(int i, String teks, Runnable aksi) {
        int w = (width - 20) / 9;
        addRenderableWidget(Button.builder(Component.literal(teks), b -> {
            aksi.run();
            if (Pemutar.aktif) rebuildWidgets();
        }).bounds(10 + i * w, height - 26, w - 2, 20).build());
    }

    @Override public void tick() { if (Pemutar.aktif && !Pemutar.jeda) garis.segar(); }

    @Override public boolean isPauseScreen() { return false; }

    // tanpa blur supaya replay tetap terlihat
    public void extractBackground(GuiGraphicsExtractor g, int x, int y, float a) {}
}
