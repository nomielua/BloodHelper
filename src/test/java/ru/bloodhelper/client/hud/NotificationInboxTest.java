package ru.bloodhelper.client.hud;
import java.nio.file.Path;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;
class NotificationInboxTest {
 @TempDir Path dir;
 @Test void snoozedNoticesAreStillPersistedAndBounded(){
  NotificationInbox.initialize(dir);NotificationInbox.snooze(15);
  for(int i=0;i<205;i++)NotificationInbox.record("test","Notice "+i,"body");
  assertTrue(NotificationInbox.snoozed());assertEquals(200,NotificationInbox.unread());assertEquals("Notice 204",NotificationInbox.entries().getFirst().title());
  NotificationInbox.flush();NotificationInbox.initialize(dir);assertEquals(200,NotificationInbox.entries().size());assertTrue(NotificationInbox.snoozed());
  NotificationInbox.markRead();assertEquals(0,NotificationInbox.unread());NotificationInbox.snooze(0);assertFalse(NotificationInbox.snoozed());NotificationInbox.flush();
 }
}
