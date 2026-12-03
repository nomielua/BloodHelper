package ru.bloodhelper.client.mixin;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import ru.bloodhelper.client.modules.ChatCalculator;
import ru.bloodhelper.client.modules.ChatCalculatorPanel;
import ru.bloodhelper.client.BloodHelperClient;

@Mixin(ChatScreen.class)
public abstract class ChatCalculatorMixin {
    @Shadow protected EditBox input;
    @Unique private final ChatCalculatorPanel bloodhelper$calculator = new ChatCalculatorPanel();

    @Inject(method="init()V",at=@At("TAIL"))
    private void bloodhelper$calculatorInit(CallbackInfo callback) { bloodhelper$calculator.resized(); }

    @Inject(method="extractRenderState",at=@At("HEAD"))
    private void bloodhelper$calculatorLayout(GuiGraphicsExtractor graphics,int x,int y,float delta,CallbackInfo callback) {
        ChatScreen screen = (ChatScreen)(Object)this;
        bloodhelper$calculator.prepare(input, screen.width, screen.height, graphics);
    }
    @Inject(method="extractRenderState",at=@At("TAIL"))
    private void bloodhelper$calculatorResult(GuiGraphicsExtractor graphics,int x,int y,float delta,CallbackInfo callback) {
        bloodhelper$calculator.render(input, graphics);
    }
    @Inject(method="keyPressed",at=@At("HEAD"),cancellable=true)
    private void bloodhelper$calculatorKey(KeyEvent event,CallbackInfoReturnable<Boolean> callback) {
        if (bloodhelper$calculator.key(input, event)) callback.setReturnValue(true);
    }
    @Inject(method="mouseClicked",at=@At("HEAD"),cancellable=true)
    private void bloodhelper$calculatorClick(MouseButtonEvent event,boolean twice,CallbackInfoReturnable<Boolean> callback) {
        if (bloodhelper$calculator.click(input, event)) callback.setReturnValue(true);
    }
    @Inject(method="handleChatInput",at=@At("HEAD"),cancellable=true)
    private void bloodhelper$neverSendExpression(String message,boolean history,CallbackInfo callback) {
        if (BloodHelperClient.config().chatCalculator.enabled && ChatCalculator.isExpression(message)) callback.cancel();
    }
}
