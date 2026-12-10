package id.kilasbalik;

import de.maxhenkel.voicechat.api.VoicechatClientApi;
import de.maxhenkel.voicechat.api.VoicechatPlugin;
import de.maxhenkel.voicechat.api.audiochannel.ClientStaticAudioChannel;
import de.maxhenkel.voicechat.api.events.*;

import java.util.*;

public class SuaraPlugin implements VoicechatPlugin {
    private static final UUID SAYA = UUID.randomUUID();
    private final Map<UUID, ClientStaticAudioChannel> saluran = new HashMap<>();

    @Override
    public String getPluginId() { return "kilasbalik"; }

    @Override
    public void registerEvents(EventRegistration r) {
        r.registerEvent(ClientReceiveSoundEvent.EntitySound.class, this::terima);
        r.registerEvent(ClientReceiveSoundEvent.LocationalSound.class, this::terima);
        r.registerEvent(ClientReceiveSoundEvent.StaticSound.class, this::terima);
        r.registerEvent(ClientSoundEvent.class, e -> Suara.tambah(SAYA, e.getRawAudio()));
        r.registerEvent(ClientVoicechatConnectionEvent.class, e -> {
            saluran.clear();
            VoicechatClientApi api = e.getVoicechat();
            Suara.pemutar = e.isConnected()
                ? (id, pcm) -> saluran.computeIfAbsent(id, api::createStaticAudioChannel).play(pcm)
                : null;
        });
    }

    private void terima(ClientReceiveSoundEvent e) { Suara.tambah(e.getId(), e.getRawAudio()); }
}
