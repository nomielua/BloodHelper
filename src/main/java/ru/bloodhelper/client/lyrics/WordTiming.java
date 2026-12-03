package ru.bloodhelper.client.lyrics;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.Inflater;

/** Bounded parsers for enhanced LRC, KuGou KRC and provider YRC word cues. */
public final class WordTiming {
    private static final Pattern ENHANCED=Pattern.compile("<(\\d{1,3}):([0-5]\\d)(?:[.:](\\d{1,3}))?>");
    private static final Pattern LINE=Pattern.compile("^\\[(\\d{1,9}),(\\d{1,7})](.*)$");
    private static final Pattern KRC_WORD=Pattern.compile("<(\\d{1,9}),(\\d{1,7}),\\d{1,5}>");
    private static final Pattern YRC_WORD=Pattern.compile("\\((\\d{1,9}),(\\d{1,7}),\\d{1,5}\\)");
    private static final byte[] KEY={64,71,97,119,94,50,116,71,81,54,49,45,(byte)206,(byte)210,110,105};
    private WordTiming() {}
    private static String clean(String s){return s.replaceAll("§.","").replaceAll("[\\p{Cntrl}]"," ");}
    public static LyricLine enhanced(String raw,long lineStart,long shift) {
        var matches=ENHANCED.matcher(raw).results().limit(512).toList();
        if(matches.isEmpty())return new LyricLine(lineStart,clean(raw).strip());
        long lastStamp=Long.MIN_VALUE;
        for(var mark:matches) {
            long at=stamp(mark);
            if(at<lastStamp)return new LyricLine(lineStart,clean(ENHANCED.matcher(raw).replaceAll("")).strip());
            lastStamp=at;
        }
        var text=new StringBuilder(clean(raw.substring(0,matches.getFirst().start())));
        var words=new ArrayList<LyricLine.Word>();
        for(int i=0;i<matches.size();i++) {
            var m=matches.get(i);String fragment=clean(raw.substring(m.end(),i+1<matches.size()?matches.get(i+1).start():raw.length()));
            int start=text.length();text.append(fragment);
            long at=stamp(m)+shift;
            long until=i+1<matches.size()?stamp(matches.get(i+1))+shift:Long.MAX_VALUE;
            int end=text.length();while(start<end&&Character.isWhitespace(text.charAt(start)))start++;
            while(end>start&&Character.isWhitespace(text.charAt(end-1)))end--;
            if(start<end&&until>=at)words.add(new LyricLine.Word(start,end,at,Math.max(at+1,until)));
        }
        int leading=text.length()-text.toString().stripLeading().length();String value=text.toString().strip();
        if(value.length()>1024)return new LyricLine(lineStart,value.substring(0,Math.min(512,value.length())));
        var result=new ArrayList<LyricLine.Word>();long last=Long.MIN_VALUE;
        for(var word:words) {
            if(word.startMs()<last)return new LyricLine(lineStart,value);
            result.add(new LyricLine.Word(word.start()-leading,word.end()-leading,word.startMs(),word.endMs()));last=word.startMs();
        }
        return new LyricLine(lineStart,value,result);
    }
    private static long stamp(java.util.regex.MatchResult m) {
        return Long.parseLong(m.group(1))*60000+Long.parseLong(m.group(2))*1000+
                (m.group(3)==null?0:Long.parseLong((m.group(3)+"000").substring(0,3)));
    }
    public static List<LyricLine> provider(String source,boolean relative) {
        if(source==null||source.length()>1_048_576)return List.of();
        long offset=0;var off=Pattern.compile("(?m)^\\[offset:([+-]?\\d{1,7})]$").matcher(source);
        while(off.find())offset=Long.parseLong(off.group(1));
        var lines=new ArrayList<LyricLine>();
        for(String row:source.split("\\R")) {
            var line=LINE.matcher(row);if(!line.matches())continue;
            long start=Long.parseLong(line.group(1)),end=start+Long.parseLong(line.group(2));
            String raw=line.group(3);var marks=(relative?KRC_WORD:YRC_WORD).matcher(raw).results().limit(512).toList();
            if(marks.isEmpty())continue;
            var text=new StringBuilder();var words=new ArrayList<LyricLine.Word>();long previous=Long.MIN_VALUE;boolean valid=true;
            for(int i=0;i<marks.size();i++) {
                var m=marks.get(i);long at=Long.parseLong(m.group(1))+(relative?start:0),until=at+Long.parseLong(m.group(2));
                String fragment=clean(raw.substring(m.end(),i+1<marks.size()?marks.get(i+1).start():raw.length()));
                int from=text.length();text.append(fragment);int to=text.length();
                while(from<to&&Character.isWhitespace(text.charAt(from)))from++;
                while(to>from&&Character.isWhitespace(text.charAt(to-1)))to--;
                if(at<start||at<previous||until>end+100||until<at||text.length()>1024){valid=false;break;}
                if(from<to)words.add(new LyricLine.Word(from,to,at-offset,Math.max(at+1,until)-offset));previous=at;
            }
            if(valid&&!words.isEmpty())lines.add(new LyricLine(start-offset,text.toString(),words));
            if(lines.size()>=8192)break;
        }
        lines.sort(Comparator.comparingLong(LyricLine::timestampMs));return List.copyOf(lines);
    }
    public static List<LyricLine> decodeKrc(byte[] data) {
        if(data.length<6||data.length>1_048_576||data[0]!='k'||data[1]!='r'||data[2]!='c'||data[3]!='1')return List.of();
        byte[] compressed=Arrays.copyOfRange(data,4,data.length);
        for(int i=0;i<compressed.length;i++)compressed[i]^=KEY[i%KEY.length];
        Inflater inflater=new Inflater();
        try {
            inflater.setInput(compressed);var result=new ByteArrayOutputStream();byte[] block=new byte[4096];
            while(!inflater.finished()) {
                int n=inflater.inflate(block);if(n==0||result.size()+n>1_048_576)return List.of();result.write(block,0,n);
            }
            return provider(result.toString(StandardCharsets.UTF_8),true);
        }catch(java.util.zip.DataFormatException invalid){return List.of();}finally{inflater.end();}
    }
    /** Returns the currently sung span; gaps between words remain gaps. */
    public static LyricLine.Word active(LyricLine line,long time) {
        for(var word:line.words())if(time>=word.startMs()&&time<word.endMs())return word;
        return null;
    }
}
