package ru.bloodhelper.client.modules;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class LoginGuardTest {
 @Test void masksExactLoginAliasesAndNamespaces(){for(String command:new String[]{"l","login","LOGIN","reg","register","authme:login","changepassword","cp"}){String s="/"+command+" private-test";assertEquals(s.indexOf(' ')+1,LoginGuard.secretStart(s));}}
 @Test void leavesOrdinaryChatAndSimilarCommandsAlone(){for(String s:new String[]{"hello","/list a","/lobby a","/locate village","/login"," /l pass","/say /l pass","/loginx pass"})assertEquals(-1,LoginGuard.secretStart(s),s);}
 @Test void neverDependsOnPasswordLengthOrContents(){assertEquals(3,LoginGuard.secretStart("/l "));assertEquals(3,LoginGuard.secretStart("/l very-long-\u043f\u0430\u0440\u043e\u043b\u044c"));assertEquals(3,LoginGuard.secretStart("/l 	 a b c"));}
}
