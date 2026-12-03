package ru.bloodhelper.client.hud;
import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.ClientConfig;
import static org.junit.jupiter.api.Assertions.*;
class HudDisableTest {
    @Test void allWidgetsAndSeparatePartsDisableOwnerWithoutResettingPositions() {
        var c = new ClientConfig(); c.armor.layout = "SEPARATE"; c.itemCounter.layout = "SEPARATE";
        for (var widget : HudWidgets.all(c)) {
            var position = widget.position(); position.x = .42; position.scale = .55;
            HudWidgets.setEnabled(widget.key(), c, true); assertTrue(HudWidgets.enabled(widget.key(),c));
            HudWidgets.setEnabled(widget.key(), c, false); assertFalse(HudWidgets.enabled(widget.key(),c));
            assertSame(position, HudWidgets.get(widget.key(),c).position()); assertEquals(.42,position.x); assertEquals(.55,position.scale);
        }
        c.armor.enabled = true; HudWidgets.setEnabled("armor.head",c,false); assertFalse(c.armor.enabled);
        assertFalse(HudWidgets.enabled("missing",c)); HudWidgets.setEnabled("missing",c,true);
    }
    @Test void featureOnlyNotificationsCanBeRemovedAndRestoredWithoutDisablingTheirModulesOrSounds() {
        var c = new ClientConfig();
        c.notifications.enabled = false;
        c.chatMentions.enabled = true;
        c.chatMentions.notification = true;
        c.chatMentions.sound = true;
        c.cooldownReady.enabled = true;
        c.cooldownReady.notify = true;
        c.cooldownReady.sound = true;
        var before = HudWidgets.activation("notifications", c);
        assertTrue(HudWidgets.enabled("notifications", c));

        HudWidgets.setEnabled("notifications", c, false);
        var after = HudWidgets.activation("notifications", c);
        assertFalse(HudWidgets.enabled("notifications", c));
        assertFalse(FeatureAlerts.enabled(c));
        assertTrue(c.chatMentions.enabled);
        assertTrue(c.chatMentions.sound);
        assertTrue(c.cooldownReady.enabled);
        assertTrue(c.cooldownReady.sound);

        HudWidgets.restoreActivation("notifications", c, before);
        assertFalse(c.notifications.enabled);
        assertTrue(c.chatMentions.notification);
        assertTrue(c.cooldownReady.notify);
        assertTrue(HudWidgets.enabled("notifications", c));

        HudWidgets.restoreActivation("notifications", c, after);
        assertFalse(HudWidgets.enabled("notifications", c));
    }
    @Test void notificationHistoryPreservesIndependentSourceChoices() {
        var c = new ClientConfig();
        c.notifications.enabled = true;
        c.chatMentions.enabled = true;
        c.chatMentions.notification = false;
        c.cooldownReady.enabled = true;
        c.cooldownReady.notify = true;
        var before = HudWidgets.activation("notifications", c);
        HudWidgets.setEnabled("notifications", c, false);
        HudWidgets.restoreActivation("notifications", c, before);
        assertTrue(c.notifications.enabled);
        assertFalse(c.chatMentions.notification);
        assertTrue(c.cooldownReady.notify);
    }
}
