package id.kilasbalik;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.BiConsumer;

// Penyimpanan suara; sengaja tanpa import voice chat agar mod tetap jalan tanpanya
final class Suara {
    record Potongan(int waktu, UUID id, short[] pcm) {}
    static final List<Potongan> data = Collections.synchronizedList(new ArrayList<>());
    static volatile int waktu = -1;
    static volatile BiConsumer<UUID, short[]> pemutar;
    private static int indeks;

    static void tambah(UUID id, short[] pcm) {
        int w = waktu;
        if (w >= 0 && pcm != null && pcm.length > 0) data.add(new Potongan(w, id, pcm.clone()));
    }

    static void ulang() { indeks = 0; }

    static void lompat(int t) {
        indeks = 0;
        while (indeks < data.size() && data.get(indeks).waktu() < t) indeks++;
    }

    static void putar(int sampai) {
        while (indeks < data.size() && data.get(indeks).waktu() <= sampai) {
            Potongan p = data.get(indeks++);
            if (pemutar != null) pemutar.accept(p.id(), p.pcm());
        }
    }

    static void simpan(Path file) throws IOException {
        try (var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(file)))) {
            synchronized (data) {
                for (Potongan p : data) {
                    out.writeInt(p.waktu());
                    out.writeLong(p.id().getMostSignificantBits());
                    out.writeLong(p.id().getLeastSignificantBits());
                    out.writeInt(p.pcm().length);
                    for (short s : p.pcm()) out.writeShort(s);
                }
            }
        }
    }

    static void muat(Path file) throws IOException {
        data.clear();
        if (!Files.exists(file)) return;
        try (var in = new DataInputStream(new BufferedInputStream(Files.newInputStream(file)))) {
            while (in.available() > 0) {
                int w = in.readInt();
                UUID id = new UUID(in.readLong(), in.readLong());
                short[] pcm = new short[in.readInt()];
                for (int i = 0; i < pcm.length; i++) pcm[i] = in.readShort();
                data.add(new Potongan(w, id, pcm));
            }
        }
    }
}
