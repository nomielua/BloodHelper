package ru.bloodhelper.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import ru.bloodhelper.client.BloodHelperClient;
import ru.bloodhelper.client.modules.VisualHitboxes;
import net.minecraft.client.gui.components.debug.DebugScreenEntries;
import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.resources.Identifier;

/** F3+B changes visibility only; the saved module switch is never changed. */
@Mixin(KeyboardHandler.class)
abstract class HitboxesKeyboardMixin {
    @WrapOperation(method = "handleDebugKeys", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/debug/DebugScreenEntryList;toggleStatus(Lnet/minecraft/resources/Identifier;)Z"))
    private boolean bloodhelper$toggleHitboxes(DebugScreenEntryList entries, Identifier entry, Operation<Boolean> original) {
        if (DebugScreenEntries.ENTITY_HITBOXES.equals(entry) && BloodHelperClient.config().hitboxes.enabled) {
            entries.setStatus(entry, DebugScreenEntryStatus.NEVER);
            return VisualHitboxes.toggleVisibility(); // Native feedback reports the custom visibility.
        }
        return original.call(entries, entry);
    }
}
