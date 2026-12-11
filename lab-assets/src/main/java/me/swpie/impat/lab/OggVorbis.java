package me.swpie.impat.lab;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Reads the Ogg Vorbis identification header (channel count, sample rate) and the stream length, without
 * external tools.
 *
 * <p>Layout (Ogg RFC 3533, Vorbis I spec section 4.2.2): a page starts with {@code "OggS"}; byte 26 is the segment
 * count, followed by the segment table and the packet data. The first packet of a Vorbis stream is the
 * identification header: packet type {@code 0x01}, {@code "vorbis"}, a 32-bit version, an 8-bit channel count and a
 * 32-bit little-endian sample rate. The granule position (bytes 6..13) of the last page is the total sample count.
 */
public record OggVorbis(int channels, long sampleRate, long samples) {
    public double seconds() {
        return sampleRate == 0 ? 0 : (double) samples / sampleRate;
    }

    public static OggVorbis read(Path file) throws IOException {
        return parse(Files.readAllBytes(file));
    }

    public static OggVorbis parse(byte[] b) throws IOException {
        if (b.length < 28 || !(b[0] == 'O' && b[1] == 'g' && b[2] == 'g' && b[3] == 'S')) {
            throw new IOException("not an Ogg stream (missing OggS capture pattern)");
        }
        int segments = b[26] & 0xFF;
        int packet = 27 + segments;
        if (b.length < packet + 16) {
            throw new IOException("truncated first Ogg page");
        }
        if (b[packet] != 0x01 || !new String(b, packet + 1, 6, java.nio.charset.StandardCharsets.US_ASCII).equals("vorbis")) {
            throw new IOException("first packet is not a Vorbis identification header (Opus or FLAC in Ogg?)");
        }
        int channels = b[packet + 11] & 0xFF;
        long rate = le32(b, packet + 12);

        long samples = 0;
        for (int i = b.length - 27; i >= 0; i--) {
            if (b[i] == 'O' && b[i + 1] == 'g' && b[i + 2] == 'g' && b[i + 3] == 'S') {
                samples = le32(b, i + 6) | (le32(b, i + 10) << 32);
                break;
            }
        }
        return new OggVorbis(channels, rate, samples);
    }

    private static long le32(byte[] b, int o) {
        return (b[o] & 0xFFL) | (b[o + 1] & 0xFFL) << 8 | (b[o + 2] & 0xFFL) << 16 | (b[o + 3] & 0xFFL) << 24;
    }
}
