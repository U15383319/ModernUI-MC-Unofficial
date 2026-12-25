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

import icyllis.modernui.mc.text.TextLayoutEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Routes rendering and measuring of {@code Minecraft.fontRenderer} to the Modern UI text engine.
 */
@Mixin(FontRenderer.class)
public abstract class MixinFontRenderer {

    @Shadow
    protected float posX;

    @Shadow
    protected float posY;

    // MCP names are swapped: red = R, blue = G, green = B
    @Shadow
    private float red;

    @Shadow
    private float blue;

    @Shadow
    private float green;

    @Shadow
    private float alpha;

    @Shadow
    private int[] colorCode;

    @Unique
    private boolean modernUI$isEngineActive() {
        if (!TextLayoutEngine.sEnabled) {
            return false;
        }
        Minecraft mc = Minecraft.getMinecraft();
        return mc != null && (Object) this == mc.fontRenderer;
    }

    @Inject(method = "renderStringAtPos", at = @At("HEAD"), cancellable = true)
    private void onRenderStringAtPos(String text, boolean shadow, CallbackInfo ci) {
        if (modernUI$isEngineActive()) {
            final TextLayoutEngine engine = TextLayoutEngine.INSTANCE;
            float x = posX;
            float y = posY;
            if (shadow) {
                float offset = engine.getShadowOffset() - 1.0f;
                x += offset;
                y += offset;
            }
            posX += engine.drawText(text, x, y, red, blue, green, alpha, shadow, colorCode);
            ci.cancel();
        }
    }

    @Inject(method = "bidiReorder", at = @At("HEAD"), cancellable = true)
    private void onBidiReorder(String text, CallbackInfoReturnable<String> cir) {
        if (modernUI$isEngineActive()) {
            cir.setReturnValue(text);
        }
    }

    @Inject(method = "getStringWidth", at = @At("HEAD"), cancellable = true)
    private void onGetStringWidth(String text, CallbackInfoReturnable<Integer> cir) {
        if (modernUI$isEngineActive()) {
            cir.setReturnValue(TextLayoutEngine.INSTANCE.getStringWidth(text));
        }
    }

    @Inject(method = "getCharWidth", at = @At("HEAD"), cancellable = true)
    private void onGetCharWidth(char character, CallbackInfoReturnable<Integer> cir) {
        if (modernUI$isEngineActive()) {
            cir.setReturnValue(TextLayoutEngine.INSTANCE.getCharWidth(character));
        }
    }

    @Inject(method = "trimStringToWidth(Ljava/lang/String;IZ)Ljava/lang/String;", at = @At("HEAD"),
            cancellable = true)
    private void onTrimStringToWidth(String text, int width, boolean reverse,
                                     CallbackInfoReturnable<String> cir) {
        if (modernUI$isEngineActive()) {
            cir.setReturnValue(TextLayoutEngine.INSTANCE.trimStringToWidth(text, width, reverse));
        }
    }

    @Inject(method = "sizeStringToWidth", at = @At("HEAD"), cancellable = true)
    private void onSizeStringToWidth(String str, int wrapWidth, CallbackInfoReturnable<Integer> cir) {
        if (modernUI$isEngineActive()) {
            cir.setReturnValue(TextLayoutEngine.INSTANCE.sizeStringToWidth(str, wrapWidth));
        }
    }
}
