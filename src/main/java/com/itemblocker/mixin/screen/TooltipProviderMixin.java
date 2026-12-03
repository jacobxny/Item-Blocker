package com.itemblocker.mixin.screen;

import com.itemblocker.api.dropping.DroppingUtils;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(SlotWidget.TooltipProvider.class)
public interface TooltipProviderMixin {

    @WrapMethod(method = "forSlot")
    default Tooltip cancelTooltip(Slot slot, Operation<Tooltip> original) {
        if (DroppingUtils.shouldHide(slot)) {
            return null;
        }
        return original.call(slot);
    }

}
