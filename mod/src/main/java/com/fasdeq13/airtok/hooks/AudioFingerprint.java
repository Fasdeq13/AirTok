package com.fasdeq13.airtok.hooks;

import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ShortBuffer;
import java.util.ArrayList;
import java.util.List;

public final class AudioFingerprint {

    public static final int RATE = 11025;
    private static final int WINDOW = 1024;
    private static final int HOP = 512;
    private static final int[] BANDS = {10, 20, 40, 80, 160, 300};

    private AudioFingerprint() {}

    public static short[] extractPcm(String path, long maxMs) throws Exception {
        MediaExtractor extractor = new MediaExtractor();
        MediaCodec codec = null;
        try {
            extractor.setDataSource(path);
            int track = -1;
            MediaFormat format = null;
            for (int i = 0; i < extractor.getTrackCount(); i++) {
                MediaFormat f = extractor.getTrackFormat(i);
                String mime = f.getString(MediaFormat.KEY_MIME);
                if (mime != null && mime.startsWith("audio/")) {
                    track = i;
                    format = f;
                    break;
                }
            }
            if (track < 0) return new short[0];
            extractor.selectTrack(track);
            int rate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            int ch = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
            codec = MediaCodec.createDecoderByType(format.getString(MediaFormat.KEY_MIME));
            codec.configure(format, null, null, 0);
            codec.start();

            int limit = (int) Math.min(Integer.MAX_VALUE / 2, maxMs * RATE / 1000L);
            Resampler out = new Resampler(rate, limit);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean inDone = false, outDone = false;

            while (!outDone && !out.full()) {
                if (!inDone) {
                    int inIdx = codec.dequeueInputBuffer(10000);
                    if (inIdx >= 0) {
                        ByteBuffer buf = codec.getInputBuffer(inIdx);
                        int sz = extractor.readSampleData(buf, 0);
                        if (sz < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inDone = true;
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sz, extractor.getSampleTime(), 0);
                            extractor.advance();
                        }
                    }
                }
                int outIdx = codec.dequeueOutputBuffer(info, 10000);
                if (outIdx >= 0) {
                    ByteBuffer buf = codec.getOutputBuffer(outIdx);
                    if (buf != null && info.size > 0) {
                        buf.position(info.offset);
                        buf.limit(info.offset + info.size);
                        ShortBuffer sb = buf.order(ByteOrder.nativeOrder()).asShortBuffer();
                        int frames = sb.remaining() / Math.max(1, ch);
                        for (int f = 0; f < frames; f++) {
                            int sum = 0;
                            for (int c = 0; c < ch; c++) sum += sb.get(f * ch + c);
                            out.add(sum / (float) ch);
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true;
                } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    MediaFormat nf = codec.getOutputFormat();
                    if (nf.containsKey(MediaFormat.KEY_SAMPLE_RATE)) out.from(nf.getInteger(MediaFormat.KEY_SAMPLE_RATE));
                    if (nf.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) ch = nf.getInteger(MediaFormat.KEY_CHANNEL_COUNT);
                }
            }
            return out.done();
        } finally {
            try {
                if (codec != null) {
                    codec.stop();
                    codec.release();
                }
            } catch (Throwable ignored) {}
            extractor.release();
        }
    }

    public static long[] fingerprint(short[] pcm) {
        if (pcm == null || pcm.length < WINDOW) return new long[0];
        double[] hann = new double[WINDOW];
        for (int i = 0; i < WINDOW; i++) {
            hann[i] = 0.5 * (1.0 - Math.cos(2.0 * Math.PI * i / (WINDOW - 1)));
        }
        int frames = (pcm.length - WINDOW) / HOP + 1;
        int[][] peaks = new int[frames][BANDS.length - 1];
        double[] re = new double[WINDOW];
        double[] im = new double[WINDOW];

        for (int f = 0; f < frames; f++) {
            int start = f * HOP;
            for (int i = 0; i < WINDOW; i++) {
                re[i] = pcm[start + i] * hann[i];
                im[i] = 0.0;
            }
            fft(re, im);
            for (int b = 0; b < BANDS.length - 1; b++) {
                double bestMag = -1.0;
                int bestBin = 0;
                for (int bin = BANDS[b]; bin < BANDS[b + 1]; bin++) {
                    double mag = re[bin] * re[bin] + im[bin] * im[bin];
                    if (mag > bestMag) {
                        bestMag = mag;
                        bestBin = bin;
                    }
                }
                peaks[f][b] = bestBin;
            }
        }

        List<Long> hashes = new ArrayList<>();
        for (int f = 0; f < frames; f++) {
            for (int b = 0; b < BANDS.length - 1; b++) {
                int f1 = peaks[f][b];
                if (f1 == 0) continue;
                int limit = Math.min(frames, f + 30);
                int fan = 0;
                for (int t = f + 2; t < limit && fan < 3; t++) {
                    int f2 = peaks[t][b];
                    if (f2 > 0) {
                        long h = ((long) (f1 & 0x3FF) << 20) | ((long) (f2 & 0x3FF) << 10) | (long) ((t - f) & 0x3FF);
                        hashes.add(h);
                        fan++;
                    }
                }
            }
        }
        long[] res = new long[hashes.size()];
        for (int i = 0; i < res.length; i++) res[i] = hashes.get(i);
        return res;
    }

    private static void fft(double[] re, double[] im) {
        int n = re.length;
        for (int i = 1, j = 0; i < n; i++) {
            int bit = n >> 1;
            for (; (j & bit) != 0; bit >>= 1) j ^= bit;
            j ^= bit;
            if (i < j) {
                double tr = re[i]; re[i] = re[j]; re[j] = tr;
                double ti = im[i]; im[i] = im[j]; im[j] = ti;
            }
        }
        for (int len = 2; len <= n; len <<= 1) {
            double ang = -2.0 * Math.PI / len;
            double wlenR = Math.cos(ang), wlenI = Math.sin(ang);
            for (int i = 0; i < n; i += len) {
                double wR = 1.0, wI = 0.0;
                for (int j = 0; j < len / 2; j++) {
                    double uR = re[i + j], uI = im[i + j];
                    double vR = re[i + j + len / 2] * wR - im[i + j + len / 2] * wI;
                    double vI = re[i + j + len / 2] * wI + im[i + j + len / 2] * wR;
                    re[i + j] = uR + vR; im[i + j] = uI + vI;
                    re[i + j + len / 2] = uR - vR; im[i + j + len / 2] = uI - vI;
                    double nwR = wR * wlenR - wI * wlenI;
                    wI = wR * wlenI + wI * wlenR;
                    wR = nwR;
                }
            }
        }
    }

    private static final class Resampler {
        private float step, carried, sum;
        private int counted, size;
        private short[] kept = new short[RATE * 15];
        private final int most;

        Resampler(int fromRate, int limit) {
            this.most = Math.max(1, limit);
            from(fromRate);
        }

        void from(int fromRate) {
            this.step = Math.max(1f, (float) fromRate / RATE);
        }

        boolean full() { return size >= most; }

        void add(float sample) {
            if (size >= most) return;
            sum += sample;
            counted++;
            carried += 1f;
            if (carried >= step) {
                carried -= step;
                if (size >= kept.length) {
                    short[] bigger = new short[Math.min(most, kept.length * 2)];
                    System.arraycopy(kept, 0, bigger, 0, size);
                    kept = bigger;
                }
                kept[size++] = (short) Math.max(-32768, Math.min(32767, sum / Math.max(1, counted)));
                sum = 0f;
                counted = 0;
            }
        }

        short[] done() {
            short[] out = new short[size];
            System.arraycopy(kept, 0, out, 0, size);
            return out;
        }
    }
}
