package ru.bloodhelper.client.discord;
import java.util.Objects;
/** Slow metadata refresh; config, UID and connection changes bypass the timer. */
final class PresenceCaptureGate {
 private long next,revision=Long.MIN_VALUE;private String uid;private boolean invalid=true;
 boolean due(long now,long revision,String uid){
  if(!invalid&&now<next&&this.revision==revision&&Objects.equals(this.uid,uid))return false;
  invalid=false;this.revision=revision;this.uid=uid;next=now+500_000_000L;return true;
 }
 void invalidate(){invalid=true;}
}
