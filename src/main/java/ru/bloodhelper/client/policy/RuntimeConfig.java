package ru.bloodhelper.client.policy;

import java.lang.reflect.Modifier;
import ru.bloodhelper.client.config.ClientConfig;

/** A cached runtime view. The saved config and shared profiles always retain the player's choices. */
public final class RuntimeConfig {
    private RuntimeConfig() {}
    public static ClientConfig restrict(ClientConfig saved, ModulePolicy policy, boolean fallback) {
        ClientConfig view = new ClientConfig();
        refresh(view, saved, policy, fallback);
        return view;
    }
    /** Keep the view identity across local edits so HUD drag/undo context remains valid. */
    public static void refresh(ClientConfig view, ClientConfig saved, ModulePolicy policy, boolean fallback) {
        refresh(view, saved, policy, fallback, null, java.util.Map.of());
    }
    public static void refresh(ClientConfig view, ClientConfig saved, ModulePolicy policy, boolean fallback,
                               String serverAddress, java.util.Map<String, ServerModuleRule> serverRules) {
        refresh(view, saved, policy, fallback, serverAddress, serverRules, id -> true, false);
    }
    public static void refresh(ClientConfig view, ClientConfig saved, ModulePolicy policy, boolean fallback,
                               String serverAddress, java.util.Map<String, ServerModuleRule> serverRules,
                               java.util.function.Predicate<String> ownerAllows, boolean clientDisabled) {
        copyFields(saved, view);
        view.serverSafeMode = saved.serverSafeMode || fallback || policy != null && policy.safeMode();
        try {
            for (String id : ModulePolicy.MODULES) {
                boolean allowed = policy == null ? !(view.serverSafeMode && ModulePolicy.SAFE_BLOCKS.contains(id))
                        : policy.allows(id, saved.serverSafeMode);
                allowed &= ServerModuleRule.allows(serverRules, id, serverAddress) && !clientDisabled && ownerAllows.test(id);
                if (allowed) continue;
                String path = ModulePolicy.settingPath(id);
                if (path.contains(".")) {
                    disablePath(view, path.split("\\."), 0);
                    continue;
                }
                var field = ClientConfig.class.getField(id);
                if (field.getType() == boolean.class) field.setBoolean(view, false);
                else {
                    Object settings = shallowCopy(field.get(saved));
                    settings.getClass().getField("enabled").setBoolean(settings, false);
                    field.set(view, settings);
                }
            }
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Module catalog/config mismatch", error); }
        if (clientDisabled) {
            view.reglassEnabled = false; view.reglassFullGui = false; view.glassBlur = 0;
            view.surfaceStyle = "MATTE"; view.hudMenuEffects = false;
            view.hudEditor = shallowCopy(saved.hudEditor);
            view.hudEditor.showChatEditor = false; view.hudEditor.chatEditingEnabled = false;
            view.combatTimeline = shallowCopy(saved.combatTimeline); view.combatTimeline.enabled = false;
        }
        // Legacy auto-copy is retired; only a local copy button may write an image.
        view.screenshotAutoCopy = false;
    }
    /** Copy each owner on the path, retaining restrictions already applied to sibling settings. */
    private static void disablePath(Object owner, String[] path, int index) throws ReflectiveOperationException {
        var field = owner.getClass().getField(path[index]);
        if (index == path.length - 1) { field.setBoolean(owner, false); return; }
        Object copy = shallowCopy(field.get(owner));
        field.set(owner, copy);
        disablePath(copy, path, index + 1);
    }
    static void disableOffline(ClientConfig view, ClientConfig saved, java.util.Set<String> modules) {
        try {
            for (String id : modules) {
                if (!ModulePolicy.MODULES.contains(id)) continue;
                String path = ModulePolicy.settingPath(id);
                if (path.contains(".")) {
                    disablePath(view, path.split("\\."), 0);
                    continue;
                }
                var field = ClientConfig.class.getField(id);
                if (field.getType() == boolean.class) field.setBoolean(view, false);
                else {
                    Object settings = shallowCopy(field.get(saved));
                    settings.getClass().getField("enabled").setBoolean(settings, false);
                    field.set(view, settings);
                }
            }
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException("Module catalog/config mismatch", error);
        }
        view.music = shallowCopy(view.music);
    }

    private static void copyFields(Object source, Object target) {
        try {
            for (var field : source.getClass().getFields())
                if (!Modifier.isStatic(field.getModifiers()) && !Modifier.isFinal(field.getModifiers())) field.set(target, field.get(source));
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot refresh runtime settings", error); }
    }
    @SuppressWarnings("unchecked")
    private static <T> T shallowCopy(T source) {
        try {
            T copy = (T) source.getClass().getDeclaredConstructor().newInstance();
            copyFields(source, copy);
            return copy;
        } catch (ReflectiveOperationException error) { throw new IllegalStateException("Cannot create runtime settings", error); }
    }
}
