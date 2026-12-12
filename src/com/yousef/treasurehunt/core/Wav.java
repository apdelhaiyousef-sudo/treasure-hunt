package com.yousef.treasurehunt.core;

/**
 * Minimal RIFF/WAVE reader: 16-bit PCM, mono or stereo, any rate (resampled
 * linearly to Sound.RATE). Returns null rather than throwing on anything odd,
 * so one bad file cannot stop the game from starting.
 */
public final class Wav {

    public static Sound parse(String name, byte[] b, float gain) {
        try {
            if (b == null || b.length < 44) return null;
            if (!(b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F')) return null;
            if (!(b[8] == 'W' && b[9] == 'A' && b[10] == 'V' && b[11] == 'E')) return null;
            int pos = 12;
            int channels = 1, bits = 16, rate = Sound.RATE;
            int dataOff = -1, dataLen = 0;
            while (pos + 8 <= b.length) {
                int id0 = b[pos] & 0xff, id1 = b[pos + 1] & 0xff, id2 = b[pos + 2] & 0xff, id3 = b[pos + 3] & 0xff;
                int size = le32(b, pos + 4);
                int body = pos + 8;
                if (id0 == 'f' && id1 == 'm' && id2 == 't' && id3 == ' ') {
                    channels = Math.max(1, le16(b, body + 2));
                    rate = le32(b, body + 4);
                    bits = le16(b, body + 14);
                } else if (id0 == 'd' && id1 == 'a' && id2 == 't' && id3 == 'a') {
                    dataOff = body;
                    dataLen = Math.min(size, b.length - body);
                }
                if (size <= 0) break;
                pos = body + size + (size & 1);
            }
            if (dataOff < 0 || dataLen <= 0 || bits != 16) return null;
            int frames = dataLen / (2 * channels);
            if (frames <= 0) return null;
            float[] mono = new float[frames];
            for (int i = 0; i < frames; i++) {
                int sum = 0;
                for (int c = 0; c < channels; c++) {
                    int o = dataOff + (i * channels + c) * 2;
                    sum += (short) ((b[o] & 0xff) | (b[o + 1] << 8));
                }
                mono[i] = (sum / (float) channels) / 32768f;
            }
            if (rate != Sound.RATE && rate > 0) mono = resample(mono, rate, Sound.RATE);
            return new Sound(name, mono, gain);
        } catch (Throwable t) {
            return null;
        }
    }

    private static float[] resample(float[] in, int from, int to) {
        int n = (int) ((long) in.length * to / from);
        float[] out = new float[n];
        for (int i = 0; i < n; i++) {
            float src = i * (float) from / to;
            int i0 = (int) src;
            int i1 = Math.min(in.length - 1, i0 + 1);
            float f = src - i0;
            out[i] = in[i0] * (1 - f) + in[i1] * f;
        }
        return out;
    }

    private static int le16(byte[] b, int o) {
        return (b[o] & 0xff) | ((b[o + 1] & 0xff) << 8);
    }

    private static int le32(byte[] b, int o) {
        return (b[o] & 0xff) | ((b[o + 1] & 0xff) << 8) | ((b[o + 2] & 0xff) << 16) | ((b[o + 3] & 0xff) << 24);
    }
}
