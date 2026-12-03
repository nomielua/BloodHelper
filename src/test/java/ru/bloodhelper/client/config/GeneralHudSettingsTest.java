package ru.bloodhelper.client.config;
import com.google.gson.Gson;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import ru.bloodhelper.client.config.GeneralHudSettings.Metric;
import ru.bloodhelper.client.hud.HudWidgets;
class GeneralHudSettingsTest {
    @Test void importRepairsMissingAndMalformedWidgets() {var c=new Gson().fromJson("{\"generalHud\":{\"enabled\":true,\"widgets\":{\"fps\":null,\"unknown\":{}}},\"freeLook\":null}",ClientConfig.class);c.sanitize();assertEquals(8,c.generalHud.widgets.size());assertNotNull(c.freeLook);assertNotNull(c.generalHud.get(Metric.FPS).position);assertFalse(c.generalHud.widgets.containsKey("unknown"));}
    @Test void widgetsRemainIndependentAndParentGateIsRespected() {var c=new ClientConfig();HudWidgets.setEnabled("generalHud.cps",c,true);assertTrue(c.generalHud.enabled);assertTrue(HudWidgets.enabled("generalHud.cps",c));assertFalse(HudWidgets.enabled("generalHud.ram",c));c.generalHud.enabled=false;assertFalse(HudWidgets.enabled("generalHud.cps",c));assertTrue(c.generalHud.get(Metric.CPS).enabled);}
    @Test void profileRoundTripRetainsSeparatePositions() {var c=new ClientConfig();c.generalHud.get(Metric.CPS).position.x=.78;c.generalHud.get(Metric.RAM).position.x=.21;var g=new Gson();var copy=g.fromJson(g.toJson(c),ClientConfig.class);copy.sanitize();assertEquals(.78,copy.generalHud.get(Metric.CPS).position.x);assertEquals(.21,copy.generalHud.get(Metric.RAM).position.x);}
}
