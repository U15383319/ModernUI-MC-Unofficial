/*
 * Modern UI.
 * Copyright (C) 2019-2026 BloCamLimb. All rights reserved.
 *
 * Modern UI is free software; you can redistribute it and/or
 * modify it under the terms of the GNU Lesser General Public
 * License as published by the Free Software Foundation; either
 * version 3 of the License, or (at your option) any later version.
 *
 * Modern UI is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU
 * Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public
 * License along with Modern UI. If not, see <https://www.gnu.org/licenses/>.
 */

package icyllis.modernui.mc.mixin;

import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.client.BlurHandler;
import icyllis.modernui.mc.client.GTNHLibIntegration;
import icyllis.modernui.mc.client.TooltipRenderer;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.item.ItemStack;
import org.lwjgl.input.Keyboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * Hooks GuiScreen for blurred animated backgrounds, Modern UI tooltips, and arrow-key tooltip scrolling.
 */
@Mixin(GuiScreen.class)
public abstract class MixinGuiScreen {

    @Shadow
    public int width;

    @Shadow
    public int height;

    @Redirect(
            method = "drawWorldBackground",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiScreen;drawGradientRect(IIIIII)V"
            )
    )
    private void onDrawWorldBackground(GuiScreen screen, int left, int top, int right, int bottom,
                                       int startColor, int endColor) {
        BlurHandler.INSTANCE.drawScreenBackground(screen, left, top, right, bottom);
    }

    @Inject(method = "renderToolTip", at = @At("HEAD"))
    private void onRenderToolTipHead(ItemStack itemIn, int x, int y, CallbackInfo ci) {
        TooltipRenderer.INSTANCE.setActiveStack(itemIn);
    }

    @Inject(method = "renderToolTip", at = @At("RETURN"))
    private void onRenderToolTipReturn(ItemStack itemIn, int x, int y, CallbackInfo ci) {
        TooltipRenderer.INSTANCE.setActiveStack(null);
    }

    @SuppressWarnings("unchecked")
    @Inject(method = "drawHoveringText(Ljava/util/List;IILnet/minecraft/client/gui/FontRenderer;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private void onDrawHoveringText(List textLines, int x, int y, FontRenderer font, CallbackInfo ci) {
        if (TooltipRenderer.sTooltip && textLines != null && !textLines.isEmpty() && font != null) {
            ItemStack activeStack = TooltipRenderer.INSTANCE.getActiveStack();
            List<String> lines = (List<String>) textLines;
            int drawX = x;
            int drawY = y;
            FontRenderer drawFont = font;
            boolean hasCustomBorder = false;
            int borderStart = 0;
            int borderEnd = 0;
            GTNHLibIntegration.TooltipEventResult eventRes = GTNHLibIntegration.postTooltipEvent(
                    activeStack, (GuiScreen) (Object) this, lines, x, y, font);
            if (eventRes != null) {
                if (eventRes.handledOrCanceled) {
                    ci.cancel();
                    return;
                }
                drawX = eventRes.x;
                drawY = eventRes.y;
                if (eventRes.font != null) {
                    drawFont = eventRes.font;
                }
                hasCustomBorder = eventRes.hasCustomBorder;
                borderStart = eventRes.borderStart;
                borderEnd = eventRes.borderEnd;
            }
            TooltipRenderer.INSTANCE.drawTooltip(
                    activeStack,
                    lines,
                    drawX, drawY, width, height, -1, drawFont,
                    null, hasCustomBorder, borderStart, borderEnd);
            ci.cancel();
        }
    }

    @Inject(method = "handleKeyboardInput", at = @At("HEAD"))
    private void onHandleKeyboardInput(CallbackInfo ci) {
        java.util.function.Consumer<GuiScreen> keyHook = ModernUI.sOnGuiKeyInput;
        if (keyHook != null) {
            keyHook.accept((GuiScreen) (Object) this);
        }
        if (!Keyboard.getEventKeyState()) {
            return;
        }
        int key = Keyboard.getEventKey();
        if (TooltipRenderer.sTooltip) {
            if (key == Keyboard.KEY_UP) {
                TooltipRenderer.INSTANCE.updateArrowMovement(-1);
            } else if (key == Keyboard.KEY_DOWN) {
                TooltipRenderer.INSTANCE.updateArrowMovement(1);
            }
        }
        if (key == Keyboard.KEY_M && GuiScreen.isCtrlKeyDown() && GuiScreen.isShiftKeyDown()) {
            BlurHandler.INSTANCE.toggleRadialBlur();
        }
    }
}
