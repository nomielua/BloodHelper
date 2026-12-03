package ru.bloodhelper.client.modules;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
class ScreenshotImagesTest {
    @TempDir Path directory;
    private BufferedImage fixture(){var image=new BufferedImage(80,50,BufferedImage.TYPE_INT_ARGB);for(int y=0;y<50;y++)for(int x=0;x<80;x++)image.setRGB(x,y,0xFF000000|(x*3<<16)|(y*4));return image;}
    @Test void cropNormalizesReverseDragAndDoesNotChangeSource(){
        var source=fixture();var cropped=ScreenshotImages.edit(source,ScreenshotImages.Tool.CROP,30,20,10,5);
        assertEquals(21,cropped.getWidth());assertEquals(16,cropped.getHeight());assertEquals(source.getRGB(10,5),cropped.getRGB(0,0));
        cropped.setRGB(0,0,0);assertNotEquals(0,source.getRGB(10,5));
    }
    @Test void redactionReplacesPixelsCompletelyAndKeepsOutsideIntact(){
        var source=fixture();var edited=ScreenshotImages.edit(source,ScreenshotImages.Tool.REDACT,10,5,30,20);
        assertEquals(0xFF14161C,edited.getRGB(15,15));assertEquals(0xFF14161C,edited.getRGB(30,20));
        assertEquals(source.getRGB(9,15),edited.getRGB(9,15));assertNotEquals(edited.getRGB(15,15),source.getRGB(15,15));
    }
    @Test void arrowChangesPixelsAndKeepsOriginal(){
        var source=fixture();var edited=ScreenshotImages.edit(source,ScreenshotImages.Tool.ARROW,5,5,60,40);
        assertNotEquals(source.getRGB(60,40),edited.getRGB(60,40));assertEquals(source.getRGB(79,0),edited.getRGB(79,0));
    }
    @Test void savedCopiesAreIndependentPngsAndNeverOverwriteOriginal()throws Exception{
        var source=fixture();Path original=directory.resolve("test.png");Files.write(original,ScreenshotImages.png(source));byte[] before=Files.readAllBytes(original);
        var edit=ScreenshotImages.edit(source,ScreenshotImages.Tool.REDACT,0,0,79,49);
        Path first=ScreenshotImages.saveCopy(original,edit),second=ScreenshotImages.saveCopy(original,source);
        assertNotEquals(first,second);assertArrayEquals(before,Files.readAllBytes(original));assertEquals(0xFF14161C,ScreenshotImages.read(first).getRGB(4,4));
        assertEquals(source.getRGB(4,4),ScreenshotImages.read(second).getRGB(4,4));
    }
    @Test void rejectsUnsupportedOrMissingFiles()throws Exception{
        Path bad=directory.resolve("bad.png");Files.writeString(bad,"not an image");
        assertThrows(java.io.IOException.class,()->ScreenshotImages.read(bad));
        assertThrows(java.io.IOException.class,()->ScreenshotImages.read(directory.resolve("missing.png")));
    }
}
