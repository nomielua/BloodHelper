package ru.bloodhelper.client.modules;

import java.awt.*;
import java.awt.datatransfer.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/** Called off the render thread and only for an explicit local Copy action. */
public final class ImageClipboard {
    private ImageClipboard() {}
    public static void copy(BufferedImage image) throws Exception {
        if(System.getProperty("os.name","").toLowerCase(Locale.ROOT).contains("win")) {
            Path png=Files.createTempFile("bloodhelper-clipboard-",".png");
            Path script=Files.createTempFile("bloodhelper-clipboard-",".ps1");
            try {
                Files.write(png,ScreenshotImages.png(image));
                try(var input=ImageClipboard.class.getResourceAsStream("/assets/bloodhelper/native/image-clipboard.ps1")) {
                    if(input==null)throw new IOException("Clipboard helper missing");Files.copy(input,script,StandardCopyOption.REPLACE_EXISTING);
                }
                String systemRoot=System.getenv("SystemRoot");
                if(systemRoot==null)throw new IOException("Windows directory unavailable");
                String shell=Path.of(systemRoot,"System32","WindowsPowerShell","v1.0","powershell.exe").toString();
                Process process=new ProcessBuilder(shell,"-NoProfile","-NonInteractive","-STA","-WindowStyle","Hidden",
                        "-ExecutionPolicy","Bypass","-File",script.toString(),"-ImagePath",png.toString())
                        .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
                if(!process.waitFor(12,TimeUnit.SECONDS)){process.destroyForcibly();process.waitFor(2,TimeUnit.SECONDS);throw new IOException("Clipboard timed out");}
                if(process.exitValue()!=0)throw new IOException("Clipboard is unavailable");
            } finally {Files.deleteIfExists(png);Files.deleteIfExists(script);}
        } else {
            if(GraphicsEnvironment.isHeadless())throw new IOException("Desktop clipboard unavailable");
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new Transferable() {
                public DataFlavor[] getTransferDataFlavors(){return new DataFlavor[]{DataFlavor.imageFlavor};}
                public boolean isDataFlavorSupported(DataFlavor flavor){return DataFlavor.imageFlavor.equals(flavor);}
                public Object getTransferData(DataFlavor flavor)throws UnsupportedFlavorException {
                    if(!isDataFlavorSupported(flavor))throw new UnsupportedFlavorException(flavor);return image;
                }
            },null);
        }
    }
}
