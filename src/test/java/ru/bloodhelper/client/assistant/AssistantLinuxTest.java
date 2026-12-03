package ru.bloodhelper.client.assistant;

import java.io.*;
import java.nio.file.*;
import org.apache.commons.compress.archivers.tar.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class AssistantLinuxTest {
 @TempDir Path dir;
 @Test void selectsPinnedEngineByPlatformWithoutConfusingWindowsAndLinux() {
  var linux=AssistantAssets.engine("Linux","amd64");assertNotNull(linux);assertTrue(linux.linux());assertTrue(linux.file().endsWith(".tar.gz"));assertEquals(17968546L,linux.bytes());assertEquals(64,linux.sha().length());
  var windows=AssistantAssets.engine("Windows 11","x86_64");assertFalse(windows.linux());assertTrue(windows.file().endsWith(".zip"));
  assertNull(AssistantAssets.engine("Mac OS X","aarch64"));assertNull(AssistantAssets.engine("Linux","x86"));assertNull(AssistantAssets.engine("Darwin","amd64"));
 }
 private static byte[] tar(String[][] entries) throws Exception {
  var out=new ByteArrayOutputStream();try(var tar=new TarArchiveOutputStream(out)) {
   for(var spec:entries){boolean link=spec.length==3;var e=new TarArchiveEntry(spec[0],link?TarConstants.LF_SYMLINK:TarConstants.LF_NORMAL,true);
    if(link)e.setLinkName(spec[1]);else e.setSize(spec[1].getBytes(java.nio.charset.StandardCharsets.UTF_8).length);
    tar.putArchiveEntry(e);if(!link)tar.write(spec[1].getBytes(java.nio.charset.StandardCharsets.UTF_8));tar.closeArchiveEntry();}
  }return out.toByteArray();
 }
 @Test void extractsRequiredSharedLibrariesAndResolvesAliasesWithoutSymlinks() throws Exception {
  byte[] input=tar(new String[][]{{"root/libllama.so","libllama.so.0","link"},{"root/libllama.so.0","libllama.so.0.7.0","link"},{"root/libllama.so.0.7.0","library"},{"root/llama-server","engine"},{"root/setup.sh","ignored"}});
  AssistantAssets.extractLinux(new ByteArrayInputStream(input),dir,()->false);
  assertEquals("engine",Files.readString(dir.resolve("llama-server")));assertEquals("library",Files.readString(dir.resolve("libllama.so")));assertFalse(Files.isSymbolicLink(dir.resolve("libllama.so")));assertFalse(Files.exists(dir.resolve("setup.sh")));
 }
 @Test void traversalAndExternalLinkTargetsAreRejected() throws Exception {
  for(String name:new String[]{"../llama-server","/llama-server","C:/llama-server"}){
   byte[] input=tar(new String[][]{{name,"bad"}});assertThrows(IOException.class,()->AssistantAssets.extractLinux(new ByteArrayInputStream(input),dir,()->false));}
  byte[] input=tar(new String[][]{{"libllama.so","../../outside","link"}});assertThrows(IOException.class,()->AssistantAssets.extractLinux(new ByteArrayInputStream(input),dir,()->false));
 }
 @Test void missingEngineAndCyclicAliasesFailInsteadOfExecuting() throws Exception {
  byte[] input=tar(new String[][]{{"libllama.so","libllama.so.0","link"},{"libllama.so.0","libllama.so","link"}});assertThrows(IOException.class,()->AssistantAssets.extractLinux(new ByteArrayInputStream(input),dir,()->false));
  assertThrows(IOException.class,()->AssistantAssets.extractLinux(new ByteArrayInputStream(new byte[1024]),dir,()->false));
 }
 @Test void cancelledExtractionStopsWithoutRunningAnything() throws Exception {
  byte[] input=tar(new String[][]{{"llama-server","engine"}});assertThrows(InterruptedIOException.class,()->AssistantAssets.extractLinux(new ByteArrayInputStream(input),dir,()->true));assertFalse(Files.exists(dir.resolve("llama-server")));
 }
}
