package com.cooktoolong.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.cooktoolong.command.CookingTooLongCommand;
import com.cooktoolong.config.ServerConfig;
import net.minecraft.server.MinecraftServer;

@Mixin(MinecraftServer.class)
abstract class MinecraftServerMixin {
    @Inject(method = "runServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/MinecraftServer;initServer()Z"))
    private void cooktoolong$loadConfigAndCommands(CallbackInfo ci) {
        ServerConfig.load();
        CookingTooLongCommand.register(((MinecraftServer) (Object) this).getCommands().getDispatcher());
    }
}
