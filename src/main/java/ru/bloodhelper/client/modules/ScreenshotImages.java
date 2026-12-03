package ru.bloodhelper.client.modules;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import javax.imageio.ImageIO;

/** Bounded local PNG operations. Saving never replaces an existing screenshot. */
public final class ScreenshotImages {
    public enum Tool { CROP, REDACT, ARROW }
    public static final int MAX_PIXELS = 16_777_216;
    private ScreenshotImages() {}
    public static BufferedImage read(Path path) throws IOException {
        if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS)||Files.size(path)>64L*1024*1024)throw new IOException("Invalid image");
        try(var input=ImageIO.createImageInputStream(path.toFile())) {
            var readers=ImageIO.getImageReaders(input);
            if(!readers.hasNext())throw new IOException("Unknown image format");
            var reader=readers.next();
            try {
                reader.setInput(input,true,true);
                int w=reader.getWidth(0),h=reader.getHeight(0);
                if(w<1||h<1||(long)w*h>MAX_PIXELS)throw new IOException("Image is too large");
                return reader.read(0);
            } finally {reader.dispose();}
        }
    }
    public static BufferedImage copy(BufferedImage image) {
        BufferedImage result=new BufferedImage(image.getWidth(),image.getHeight(),BufferedImage.TYPE_INT_ARGB);
        var g=result.createGraphics();try{g.drawImage(image,0,0,null);}finally{g.dispose();}return result;
    }
    public static BufferedImage edit(BufferedImage source, Tool tool, int x1,int y1,int x2,int y2) {
        x1=Math.clamp(x1,0,source.getWidth()-1);x2=Math.clamp(x2,0,source.getWidth()-1);
        y1=Math.clamp(y1,0,source.getHeight()-1);y2=Math.clamp(y2,0,source.getHeight()-1);
        int left=Math.min(x1,x2),top=Math.min(y1,y2),width=Math.abs(x2-x1)+1,height=Math.abs(y2-y1)+1;
        if(tool==Tool.CROP)return copy(source.getSubimage(left,top,width,height));
        var result=copy(source);var g=result.createGraphics();
        try {
            if(tool==Tool.REDACT){g.setColor(new Color(20,22,28));g.fillRect(left,top,width,height);}
            else {
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                float stroke=Math.max(3,source.getWidth()/500f);
                g.setStroke(new BasicStroke(stroke,BasicStroke.CAP_ROUND,BasicStroke.JOIN_ROUND));
                g.setColor(new Color(255,72,92));g.drawLine(x1,y1,x2,y2);
                double angle=Math.atan2(y2-y1,x2-x1);double head=Math.max(12,stroke*4);
                for(double shift:new double[]{-.55,.55})g.drawLine(x2,y2,x2-(int)(Math.cos(angle+shift)*head),y2-(int)(Math.sin(angle+shift)*head));
            }
        } finally {g.dispose();}
        return result;
    }
    public static byte[] png(BufferedImage image)throws IOException {
        var bytes=new ByteArrayOutputStream();if(!ImageIO.write(image,"PNG",bytes))throw new IOException("PNG encoder unavailable");return bytes.toByteArray();
    }
    public static Path saveCopy(Path original, BufferedImage image)throws IOException {
        String name=original.getFileName().toString().replaceFirst("(?i)\\.png$","");
        Path destination=original.resolveSibling(name+"-edited-"+java.util.UUID.randomUUID().toString().substring(0,8)+".png");
        try(var out=Files.newOutputStream(destination,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)) {
            if(!ImageIO.write(image,"PNG",out))throw new IOException("PNG encoder unavailable");
        }
        return destination;
    }
}
