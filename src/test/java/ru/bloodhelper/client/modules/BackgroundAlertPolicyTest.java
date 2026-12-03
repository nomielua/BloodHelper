package ru.bloodhelper.client.modules;

import org.junit.jupiter.api.Test;
import ru.bloodhelper.client.config.BackgroundAlertsSettings;
import static org.junit.jupiter.api.Assertions.*;
import static ru.bloodhelper.client.modules.BackgroundAlertPolicy.Event.*;

class BackgroundAlertPolicyTest {
    @Test void disabledByDefaultAndEachTypeHasAnIndependentSwitch() {
        var settings = new BackgroundAlertsSettings();
        var policy = new BackgroundAlertPolicy();
        assertFalse(settings.enabled); assertFalse(settings.sound);
        assertTrue(settings.mentions && settings.combat && settings.disconnect);
        assertFalse(policy.acquire(MENTION, settings, false, 0));
        settings.enabled = true; settings.mentions = false;
        assertFalse(policy.acquire(MENTION, settings, false, 0));
        assertTrue(policy.acquire(COMBAT, settings, false, 0));
        settings.combat = false;
        assertFalse(policy.acquire(COMBAT, settings, false, 30_000));
        settings.disconnect = false;
        assertFalse(policy.acquire(DISCONNECT, settings, false, 30_000));
    }

    @Test void foregroundDoesNotSendOrConsumeBackgroundCooldown() {
        var settings = new BackgroundAlertsSettings(); settings.enabled = true;
        var policy = new BackgroundAlertPolicy();
        assertFalse(policy.acquire(MENTION, settings, true, 0));
        assertTrue(policy.acquire(MENTION, settings, false, 1));
        assertFalse(policy.acquire(MENTION, settings, false, 2));
        assertFalse(policy.acquire(MENTION, settings, false, 10_000));
        assertTrue(policy.acquire(MENTION, settings, false, 10_001));
    }

    @Test void differentKindsDoNotLoseCombatEdgesAndSessionResetClearsThrottle() {
        var settings = new BackgroundAlertsSettings(); settings.enabled = true;
        var policy = new BackgroundAlertPolicy();
        assertTrue(policy.acquire(MENTION, settings, false, 0));
        assertTrue(policy.acquire(COMBAT, settings, false, 500));
        assertFalse(policy.acquire(COMBAT, settings, false, 2000));
        policy.reset();
        assertTrue(policy.acquire(MENTION, settings, false, 2001));
        settings.cooldownSeconds = Integer.MIN_VALUE; settings.sanitize(); assertEquals(3, settings.cooldownSeconds);
        settings.cooldownSeconds = Integer.MAX_VALUE; settings.sanitize(); assertEquals(60, settings.cooldownSeconds);
    }

    @Test void combatOnlySignalsObservedFalseToTrueAndNeverEnableOrRefresh() {
        var policy = new BackgroundAlertPolicy();
        assertFalse(policy.combatStarted(true)); // enabling in an existing fight
        assertFalse(policy.combatStarted(true)); // refresh of the server's 30-second cooldown
        assertFalse(policy.combatStarted(false));
        assertTrue(policy.combatStarted(true));
        assertFalse(policy.combatStarted(true));
        policy.reset();
        assertFalse(policy.combatStarted(false));
        assertTrue(policy.combatStarted(true));
    }

    @Test void foregroundCombatStartIsNotReplayedWhenTheWindowLosesFocus() {
        var policy = new BackgroundAlertPolicy();
        var settings = new BackgroundAlertsSettings(); settings.enabled = true;
        assertFalse(policy.combatStarted(false));
        assertTrue(policy.combatStarted(true));
        assertFalse(policy.acquire(COMBAT, settings, true, 0));
        assertFalse(policy.combatStarted(true));
    }
}
