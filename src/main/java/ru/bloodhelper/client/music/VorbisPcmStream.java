package ru.bloodhelper.client.music;

import com.jcraft.jogg.Packet;
import com.jcraft.jogg.Page;
import com.jcraft.jogg.StreamState;
import com.jcraft.jogg.SyncState;
import com.jcraft.jorbis.Block;
import com.jcraft.jorbis.Comment;
import com.jcraft.jorbis.DspState;
import com.jcraft.jorbis.Info;
import java.io.*;
import javax.sound.sampled.*;

/** Bounded streaming Vorbis decoding. Buffered packets are drained before requesting more input. */
final class VorbisPcmStream extends InputStream {
    private final InputStream input;
    private final SyncState sync = new SyncState();
    private final StreamState stream = new StreamState();
    private final Page page = new Page();
    private final Packet packet = new Packet();
    private final Info info = new Info();
    private final Comment comment = new Comment();
    private final DspState dsp = new DspState();
    private final Block block = new Block(dsp);
    private final float[][][] samples = new float[1][][];
    private int[] offsets;
    private byte[] decoded;
    private int cursor, length, serial;
    private boolean eof, closed, endPage;
    private VorbisPcmStream(File file) throws IOException {
        input = new BufferedInputStream(new FileInputStream(file));
        try {
            sync.init(); info.init(); comment.init();
            if (!nextPage()) throw new IOException("Missing Ogg header");
            serial = page.serialno(); stream.init(serial);
            if (stream.pagein(page) < 0) throw new IOException("Invalid Ogg page");
            for (int h = 0; h < 3; h++) {
                if (!nextPacket() || info.synthesis_headerin(comment, packet) < 0) throw new IOException("Invalid Vorbis header");
            }
            if (info.channels < 1 || info.channels > 2 || info.rate < 8000 || info.rate > 192000)
                throw new IOException("Unsupported Vorbis format");
            if (dsp.synthesis_init(info) != 0) throw new IOException("Invalid Vorbis setup");
            block.init(dsp); offsets = new int[info.channels]; decoded = new byte[4096 * info.channels * 2];
        } catch (IOException | RuntimeException failure) { input.close(); throw failure; }
    }
    static AudioInputStream open(File file, long durationMs) throws IOException {
        var decoder = new VorbisPcmStream(file);
        var format = new AudioFormat(decoder.info.rate,16,decoder.info.channels,true,false);
        long frames = durationMs > 0 ? durationMs * decoder.info.rate / 1000 : AudioSystem.NOT_SPECIFIED;
        return new AudioInputStream(decoder, format, frames);
    }
    private boolean nextPage() throws IOException {
        while (true) {
            int found = sync.pageout(page);
            if (found == 1) return true;
            if (found < 0) throw new IOException("Corrupt Ogg stream");
            if (eof) return false;
            int at = sync.buffer(4096), read = input.read(sync.data, at, 4096);
            if (read < 0) eof = true;
            else sync.wrote(read);
        }
    }
    private boolean nextPacket() throws IOException {
        while (true) {
            int result = stream.packetout(packet);
            if (result == 1) return true;
            if (result < 0) throw new IOException("Corrupt Vorbis packet");
            if (endPage || !nextPage()) return false;
            if (page.serialno() != serial) throw new IOException("Chained Vorbis streams are not supported");
            endPage = page.eos() != 0;
            if (stream.pagein(page) < 0) throw new IOException("Invalid Vorbis page");
        }
    }
    private boolean fill() throws IOException {
        while (!closed) {
            int count = dsp.synthesis_pcmout(samples, offsets);
            if (count > 0) {
                count = Math.min(count, decoded.length / (info.channels * 2));
                for (int frame = 0; frame < count; frame++) for (int channel = 0; channel < info.channels; channel++) {
                    int value = Math.clamp((int)(samples[0][channel][offsets[channel] + frame] * 32767), -32768, 32767);
                    int index = (frame * info.channels + channel) * 2;
                    decoded[index] = (byte)value; decoded[index + 1] = (byte)(value >>> 8);
                }
                dsp.synthesis_read(count); cursor = 0; length = count * info.channels * 2; return true;
            }
            if (!nextPacket()) return false;
            if (block.synthesis(packet) != 0) throw new IOException("Invalid Vorbis audio packet");
            dsp.synthesis_blockin(block);
        }
        return false;
    }
    @Override public int read() throws IOException {
        if (cursor == length && !fill()) return -1;
        return decoded[cursor++] & 255;
    }
    @Override public int read(byte[] bytes, int offset, int count) throws IOException {
        java.util.Objects.checkFromIndexSize(offset,count,bytes.length);
        if (count == 0) return 0;
        if (cursor == length && !fill()) return -1;
        int copied = Math.min(count, length - cursor);
        System.arraycopy(decoded,cursor,bytes,offset,copied); cursor += copied; return copied;
    }
    @Override public void close() throws IOException {
        if (closed) return; closed = true;
        try { input.close(); } finally { block.clear(); dsp.clear(); info.clear(); stream.clear(); sync.clear(); }
    }
}
