package ru.bloodhelper.client.mixin;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.state.GameRenderState;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(GameRenderer.class)
public abstract class WaypointCameraMixin {
 @Inject(method="extractCamera",at=@At("HEAD"))
 private void bloodhelper$beginNames(CallbackInfo ci){ru.bloodhelper.client.modules.LunarNameTags.beginFrame();}
 @Shadow @Final private GameRenderState gameRenderState;
 @Inject(method="extractCamera",at=@At("TAIL"))
 private void bloodhelper$currentCamera(CallbackInfo ci){
  var source=gameRenderState.levelRenderState.cameraRenderState;
  if(source!=null)ru.bloodhelper.client.hud.WorldWaypoints.capture(source,source.viewRotationMatrix,source.projectionMatrix);
 }
}
