package ru.bloodhelper.client.music;

import java.io.*;
import java.nio.file.*;
import java.util.LinkedHashMap;
import javazoom.jl.decoder.Bitstream;
import javazoom.jl.decoder.BitstreamException;

/** Count actual MPEG frames: an Info/Xing header can use a different bitrate from the audio. */
final class Mp3Duration {
    private record FileKey(Path path,long size,long modified) {}
    private static final LinkedHashMap<FileKey,Long> CACHE=new LinkedHashMap<>(32,.75f,true);
    private Mp3Duration() {}
    static long milliseconds(File file) throws IOException {
        Path path=file.toPath().toRealPath();
        var key=new FileKey(path,Files.size(path),Files.getLastModifiedTime(path).toMillis());
        synchronized(CACHE) { var cached=CACHE.get(key);if(cached!=null)return cached; }
        double duration=0;
        try(var input=new BufferedInputStream(Files.newInputStream(path),65536)) {
            var stream=new Bitstream(input);
            try {
                for(var header=stream.readFrame();header!=null;header=stream.readFrame()) {
                    if(Thread.currentThread().isInterrupted())throw new InterruptedIOException("MP3 scan interrupted");
                    duration+=header.ms_per_frame();stream.closeFrame();
                }
            } catch(BitstreamException invalid) {throw new IOException("Invalid MP3 frame",invalid);}
            finally {try{stream.close();}catch(BitstreamException ignored){}}
        }
        long result=Math.round(duration);
        if(result<=0)throw new IOException("MP3 contains no audio frames");
        synchronized(CACHE) {CACHE.put(key,result);while(CACHE.size()>32)CACHE.remove(CACHE.keySet().iterator().next());}
        return result;
    }
}
