package com.itemblocker.mixin.screen;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.gui.components.SplashRenderer;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(TitleScreen.class)
public class TittleScreenMixin {

    @ModifyExpressionValue(
            method = "init",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/resources/SplashManager;getSplash()Lnet/minecraft/client/gui/components/SplashRenderer;"
            )
    )
    private SplashRenderer setSplash(SplashRenderer original) {
        // I'm sorry... that's the only 67 joke in this mod.
        if (Mth.randomBetween(RandomSource.create(), 0, 10000) == 67) {
            return new SplashRenderer(Component.literal("Item Blocker for the win!").withStyle(Style.EMPTY.withColor(-256)));
        }
        return original;
    }
}
