package id.kilasbalik;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;

final class Menu {
    static void pasang(KilasBalik kb) {
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof PauseScreen)) return;
            Button[] b = new Button[4];
            Runnable segar = () -> {
                b[1].visible = kb.merekam;
                b[2].visible = kb.merekam || Pemutar.aktif;
                b[3].visible = !kb.merekam && !Pemutar.aktif;
                b[1].setMessage(Component.literal(kb.jeda ? "\uE003" : "\uE002"));
            };
            b[0] = tombol("\uE000", "Rekam / buka editor", w - 24, x -> { if (Pemutar.aktif) { mc.gui.setScreen(new Editor(kb)); return; } if (!kb.merekam) kb.mulaiRekam(); segar.run(); });
            b[1] = tombol("\uE002", "Jeda / lanjutkan", w - 48, x -> { kb.jeda = !kb.jeda; segar.run(); });
            b[2] = tombol("\uE001", "Stop", w - 72, x -> { boolean simpan = kb.merekam; kb.berhenti(mc); if (simpan) kb.berkas(null, "terakhir", true); segar.run(); });
            b[3] = tombol("\uE003", "Putar rekaman", w - 48, x -> { if (kb.data.pemain.size() < 2) kb.berkas(null, "terakhir", false); kb.mulai(null, null, 1); if (Pemutar.aktif) mc.gui.setScreen(new Editor(kb)); });
            for (Button tombol : b) Screens.getWidgets(screen).add(tombol);
            segar.run();
        });
    }

    private static Button tombol(String ikon, String info, int x, Button.OnPress aksi) {
        return Button.builder(Component.literal(ikon), aksi).bounds(x, 4, 20, 20)
            .tooltip(Tooltip.create(Component.literal(info))).build();
    }
}
