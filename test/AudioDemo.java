import com.yousef.treasurehunt.core.*;

import java.io.*;
import java.nio.file.Files;

/** Renders 12 seconds of the real mixer using Treasure Hunt's recordings. */
public class AudioDemo {
    public static void main(String[] a) throws Exception {
        final File dir = new File("assets/sounds");
        String[] files = dir.list((d, n) -> n.endsWith(".wav"));
        final String[] names = new String[files.length];
        for (int i = 0; i < files.length; i++) names[i] = files[i].substring(0, files[i].length() - 4);
        SoundBank bank = new SoundBank(new SoundBank.Loader() {
            public byte[] read(String n) {
                File f = new File(dir, n);
                if (!f.isFile()) return null;
                try { return Files.readAllBytes(f.toPath()); } catch (Exception e) { return null; }
            }
        }, names, 1f);

        AudioScene sc = new AudioScene(2, 32);
        Mixer mx = new Mixer(2, 32);
        int rate = Sound.RATE;
        double seconds = 12.0;
        int total = (int) (rate * seconds);
        float[] out = new float[1024 * 2];
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        DataOutputStream dos = new DataOutputStream(bos);
        double[] L = new double[12], R = new double[12];
        boolean[] done = new boolean[12];

        for (int i = 0; i < total; i += 1024) {
            double t = (double) i / rate;
            if (t > 0.3 && !done[0]) { done[0] = true; sc.play(bank.get("footstep"), 0, 0, 0.7f, 1f); }
            if (t > 0.8 && !done[1]) { done[1] = true; sc.play(bank.get("challstep"), -6, 1, 1f, 1f); }
            if (t > 1.6 && !done[2]) { done[2] = true; sc.play(bank.get("challgrunt"), -6, 1, 0.9f, 1f); }
            if (t > 2.4 && !done[3]) { done[3] = true; sc.play(bank.get("challgun"), -6, 1, 1f, 1f); }
            if (t > 3.4 && !done[4]) { done[4] = true; sc.play(bank.get("gun"), 0, 0, 1f, 1f); }
            if (t > 4.2 && !done[5]) { done[5] = true; sc.play(bank.get("challdie"), -6, 1, 1f, 1f); }
            if (t > 5.6 && !done[6]) { done[6] = true; sc.play(bank.get("challstep"), 6, 2, 1f, 0.42f); }  // behind a wall
            if (t > 6.4 && !done[7]) { done[7] = true; sc.play(bank.get("gun"), 0, 0, 1f, 1f); }
            if (t > 7.2 && !done[8]) { done[8] = true; sc.play(bank.get("energy"), 0, 0, 1f, 1f); }
            if (t > 8.6 && !done[9]) { done[9] = true; sc.play(bank.get("brutus1"), 3, 4, 1f, 1f); }
            if (t > 10.4 && !done[10]) { done[10] = true; sc.play(bank.get("launch"), 0, 0, 1f, 1f); }
            if (t > 10.9 && !done[11]) { done[11] = true; sc.play(bank.get("bigblast"), 4, 5, 1f, 1f); }

            mx.mix(out, 1024, sc);
            int sec = (int) Math.min(11, t);
            for (int k = 0; k < out.length; k += 2) {
                L[sec] += out[k] * out[k];
                R[sec] += out[k + 1] * out[k + 1];
                short l = (short) (Math.max(-1f, Math.min(1f, out[k])) * 32000);
                short r = (short) (Math.max(-1f, Math.min(1f, out[k + 1])) * 32000);
                dos.writeShort(Short.reverseBytes(l));
                dos.writeShort(Short.reverseBytes(r));
            }
        }
        byte[] pcm = bos.toByteArray();
        float peak = 0f;
        for (int i = 0; i < pcm.length; i += 2) {
            int v = (short) ((pcm[i] & 0xff) | (pcm[i + 1] << 8));
            peak = Math.max(peak, Math.abs(v));
        }
        float k = peak > 0 ? (0.9f * 32767f) / peak : 1f;
        for (int i = 0; i < pcm.length; i += 2) {
            int v = (short) ((pcm[i] & 0xff) | (pcm[i + 1] << 8));
            int s2 = (int) (v * k);
            if (s2 > 32767) s2 = 32767;
            if (s2 < -32768) s2 = -32768;
            pcm[i] = (byte) (s2 & 0xff);
            pcm[i + 1] = (byte) ((s2 >> 8) & 0xff);
        }
        File f = new File("/downloads/treasure-hunt-audio-demo.wav");
        DataOutputStream w = new DataOutputStream(new FileOutputStream(f));
        w.writeBytes("RIFF"); writeLE(w, 36 + pcm.length);
        w.writeBytes("WAVEfmt "); writeLE(w, 16); writeLE16(w, 1); writeLE16(w, 2);
        writeLE(w, rate); writeLE(w, rate * 4); writeLE16(w, 4); writeLE16(w, 16);
        w.writeBytes("data"); writeLE(w, pcm.length); w.write(pcm); w.close();
        System.out.println("wrote " + f + " " + f.length() + " bytes");
        for (int s = 0; s < 12; s++) {
            double l = Math.sqrt(L[s] / rate), r = Math.sqrt(R[s] / rate);
            System.out.printf("second %2d: left %.3f  right %.3f  %s%n", s, l, r,
                    l > r * 1.2 ? "LEFT" : r > l * 1.2 ? "RIGHT" : "centred");
        }
    }

    static void writeLE16(DataOutputStream d, int v) throws IOException { d.write(v & 0xff); d.write((v >> 8) & 0xff); }
    static void writeLE(DataOutputStream d, int v) throws IOException {
        d.write(v & 0xff); d.write((v >> 8) & 0xff); d.write((v >> 16) & 0xff); d.write((v >> 24) & 0xff);
    }
}
