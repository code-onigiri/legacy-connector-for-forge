package dev.modding.legacyconnector.loader.transform;

import java.io.IOException;
import java.io.InputStream;

/**
 * A decoder for the LZMA "alone" format (13-byte header: properties, dictionary size, unpacked size), the compression of Forge's
 * {@code binpatches.pack.lzma}. The game ships no LZMA library; this follows the format's reference decoder (LzmaSpec).
 */
final class Lzma {
    private static final int PROB_INIT = 1024;

    private final InputStream in;
    private int range = 0xFFFFFFFF;
    private int code;
    private byte[] out;
    private int pos;

    private Lzma(InputStream in) {
        this.in = in;
    }

    /** The whole decompressed stream. */
    static byte[] decode(InputStream in) throws IOException {
        return new Lzma(in).run();
    }

    private int next() throws IOException {
        int b = in.read();
        if (b < 0) throw new IOException("LZMA stream ends early");
        return b;
    }

    private void normalize() throws IOException {
        if (Integer.compareUnsigned(range, 1 << 24) < 0) {
            range <<= 8;
            code = (code << 8) | next();
        }
    }

    private int bit(short[] probs, int index) throws IOException {
        int p = probs[index];
        int bound = (range >>> 11) * p;
        int result;
        if (Integer.compareUnsigned(code, bound) < 0) {
            probs[index] = (short) (p + ((2048 - p) >>> 5));
            range = bound;
            result = 0;
        } else {
            probs[index] = (short) (p - (p >>> 5));
            code -= bound;
            range -= bound;
            result = 1;
        }
        normalize();
        return result;
    }

    private int direct(int count) throws IOException {
        int result = 0;
        for (int i = 0; i < count; i++) {
            range >>>= 1;
            code -= range;
            int t = -(code >>> 31);
            code += range & t;
            normalize();
            result = (result << 1) + (t + 1);
        }
        return result;
    }

    private int tree(short[] probs, int offset, int bits) throws IOException {
        int m = 1;
        for (int i = 0; i < bits; i++) m = (m << 1) + bit(probs, offset + m);
        return m - (1 << bits);
    }

    private int reverse(short[] probs, int offset, int bits) throws IOException {
        int m = 1;
        int symbol = 0;
        for (int i = 0; i < bits; i++) {
            int b = bit(probs, offset + m);
            m = (m << 1) + b;
            symbol |= b << i;
        }
        return symbol;
    }

    /** Length decoder: choice, choice2, low[16] and mid[16] (3-bit trees of 8 probs), high (8-bit tree). */
    private static short[] lengthProbs() {
        short[] p = new short[2 + 16 * 8 + 16 * 8 + 256];
        java.util.Arrays.fill(p, (short) PROB_INIT);
        return p;
    }

    private int length(short[] p, int posState) throws IOException {
        if (bit(p, 0) == 0) return tree(p, 2 + posState * 8, 3);
        if (bit(p, 1) == 0) return 8 + tree(p, 2 + 128 + posState * 8, 3);
        return 16 + tree(p, 2 + 256, 8);
    }

    private void put(int b) {
        if (pos == out.length) out = java.util.Arrays.copyOf(out, Math.max(16, out.length * 2));
        out[pos++] = (byte) b;
    }

    private int back(int distance) {
        return out[pos - distance] & 0xFF;
    }

    private byte[] run() throws IOException {
        int d = next();
        if (d >= 9 * 5 * 5) throw new IOException("bad LZMA properties");
        int lc = d % 9;
        d /= 9;
        int lp = d % 5;
        int pb = d / 5;
        for (int i = 0; i < 4; i++) next(); // dictionary size: the whole output is kept, so it bounds nothing here
        long size = 0;
        for (int i = 0; i < 8; i++) size |= (long) next() << (8 * i);
        boolean sized = size != -1L;
        if (sized && (size < 0 || size > Integer.MAX_VALUE - 16)) throw new IOException("LZMA stream too large");
        out = new byte[sized ? (int) size : 1 << 20];
        if (next() != 0) throw new IOException("bad LZMA range coder start");
        for (int i = 0; i < 4; i++) code = (code << 8) | next();

        short[] literals = new short[0x300 << (lc + lp)];
        short[] isMatch = new short[12 << 4];
        short[] isRep = new short[12];
        short[] isRepG0 = new short[12];
        short[] isRepG1 = new short[12];
        short[] isRepG2 = new short[12];
        short[] isRep0Long = new short[12 << 4];
        short[] posSlot = new short[4 << 6];
        short[] posDecoders = new short[1 + 128 - 14];
        short[] align = new short[1 << 4];
        for (short[] a : new short[][] {literals, isMatch, isRep, isRepG0, isRepG1, isRepG2, isRep0Long, posSlot, posDecoders, align})
            java.util.Arrays.fill(a, (short) PROB_INIT);
        short[] lenProbs = lengthProbs();
        short[] repLenProbs = lengthProbs();

        int state = 0;
        int rep0 = 0, rep1 = 0, rep2 = 0, rep3 = 0;
        int pbMask = (1 << pb) - 1;
        int lpMask = (1 << lp) - 1;
        while (!sized || pos < size) {
            int posState = pos & pbMask;
            if (bit(isMatch, (state << 4) + posState) == 0) {
                int prev = pos == 0 ? 0 : back(1);
                int base = 0x300 * (((pos & lpMask) << lc) + (prev >>> (8 - lc)));
                int symbol = 1;
                if (state >= 7) {
                    int matchByte = back(rep0 + 1);
                    do {
                        int matchBit = (matchByte >>> 7) & 1;
                        matchByte <<= 1;
                        int b = bit(literals, base + ((1 + matchBit) << 8) + symbol);
                        symbol = (symbol << 1) | b;
                        if (matchBit != b) break;
                    } while (symbol < 0x100);
                }
                while (symbol < 0x100) symbol = (symbol << 1) | bit(literals, base + symbol);
                put(symbol - 0x100);
                state = state < 4 ? 0 : state < 10 ? state - 3 : state - 6;
                continue;
            }
            int len;
            if (bit(isRep, state) != 0) {
                if (pos == 0) throw new IOException("corrupt LZMA stream");
                if (bit(isRepG0, state) == 0) {
                    if (bit(isRep0Long, (state << 4) + posState) == 0) {
                        state = state < 7 ? 9 : 11;
                        put(back(rep0 + 1));
                        continue;
                    }
                } else {
                    int dist;
                    if (bit(isRepG1, state) == 0) {
                        dist = rep1;
                    } else {
                        if (bit(isRepG2, state) == 0) {
                            dist = rep2;
                        } else {
                            dist = rep3;
                            rep3 = rep2;
                        }
                        rep2 = rep1;
                    }
                    rep1 = rep0;
                    rep0 = dist;
                }
                len = length(repLenProbs, posState);
                state = state < 7 ? 8 : 11;
            } else {
                rep3 = rep2;
                rep2 = rep1;
                rep1 = rep0;
                len = length(lenProbs, posState);
                state = state < 7 ? 7 : 10;
                int slot = tree(posSlot, Math.min(len, 3) << 6, 6);
                if (slot < 4) {
                    rep0 = slot;
                } else {
                    int directBits = (slot >>> 1) - 1;
                    int dist = (2 | (slot & 1)) << directBits;
                    if (slot < 14) dist += reverse(posDecoders, dist - slot, directBits);
                    else dist += (direct(directBits - 4) << 4) + reverse(align, 0, 4);
                    rep0 = dist;
                }
                if (rep0 == 0xFFFFFFFF) break; // end marker
                if (Integer.compareUnsigned(rep0, pos) >= 0) throw new IOException("corrupt LZMA stream (distance)");
            }
            len += 2;
            for (int i = 0; i < len && (!sized || pos < size); i++) put(back(rep0 + 1));
        }
        return pos == out.length ? out : java.util.Arrays.copyOf(out, pos);
    }
}
