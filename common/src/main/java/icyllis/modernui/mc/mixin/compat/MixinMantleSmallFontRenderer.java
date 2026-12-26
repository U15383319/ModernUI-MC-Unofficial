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

package icyllis.modernui.mc.mixin.compat;

import icyllis.modernui.mc.text.TextLayoutEngine;
import mantle.client.SmallFontRenderer;
import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Routes Mantle's standalone {@link SmallFontRenderer} (used by Tinkers' Construct manuals and
 * other Mantle-based books) through Modern UI's vector text engine when enabled.
 */
@Mixin(value = SmallFontRenderer.class, remap = false)
public abstract class MixinMantleSmallFontRenderer {

    @Shadow
    private float posX;

    @Shadow
    private float posY;

    // Matches vanilla FontRenderer naming convention (blue = G, green = B)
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

    @Shadow
    private void resetStyles() {
    }

    @Unique
    private int modernUI$renderString(String text, int x, int y, int color, boolean shadow) {
        if (text == null) {
            return 0;
        }
        if ((color & 0xFC000000) == 0) {
            color |= 0xFF000000;
        }
        if (shadow) {
            color = (color & 0xFCFCFC) >> 2 | (color & 0xFF000000);
        }
        this.red = (color >> 16 & 255) / 255.0F;
        this.blue = (color >> 8 & 255) / 255.0F;
        this.green = (color & 255) / 255.0F;
        this.alpha = (color >> 24 & 255) / 255.0F;
        GL11.glColor4f(this.red, this.blue, this.green, this.alpha);
        this.posX = (float) x;
        this.posY = (float) y;
        final TextLayoutEngine engine = TextLayoutEngine.INSTANCE;
        float drawX = this.posX;
        float drawY = this.posY;
        if (shadow) {
            float offset = engine.getShadowOffset() - 1.0f;
            drawX += offset;
            drawY += offset;
        }
        this.posX += engine.drawText(text, drawX, drawY,
                this.red, this.blue, this.green, this.alpha, shadow, this.colorCode);
        return (int) this.posX;
    }

    @Inject(method = "drawString(Ljava/lang/String;IIIZ)I", at = @At("HEAD"), cancellable = true)
    private void onDrawString(String text, int x, int y, int color, boolean dropShadow,
                              CallbackInfoReturnable<Integer> cir) {
        if (TextLayoutEngine.sEnabled) {
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            this.resetStyles();
            int result;
            if (dropShadow) {
                result = modernUI$renderString(text, x + 1, y + 1, color, true);
                result = Math.max(result, modernUI$renderString(text, x, y, color, false));
            } else {
                result = modernUI$renderString(text, x, y, color, false);
            }
            cir.setReturnValue(result);
        }
    }

    @Inject(method = "renderString(Ljava/lang/String;IIIZ)I", at = @At("HEAD"), cancellable = true)
    private void onRenderString(String text, int x, int y, int color, boolean dropShadow,
                                CallbackInfoReturnable<Integer> cir) {
        if (TextLayoutEngine.sEnabled) {
            cir.setReturnValue(modernUI$renderString(text, x, y, color, dropShadow));
        }
    }

    @Inject(method = "bidiReorder(Ljava/lang/String;)Ljava/lang/String;", at = @At("HEAD"), cancellable = true)
    private void onBidiReorder(String text, CallbackInfoReturnable<String> cir) {
        if (TextLayoutEngine.sEnabled) {
            cir.setReturnValue(text);
        }
    }

    @Inject(method = "getStringWidth(Ljava/lang/String;)I", at = @At("HEAD"), cancellable = true)
    private void onGetStringWidth(String text, CallbackInfoReturnable<Integer> cir) {
        if (TextLayoutEngine.sEnabled) {
            cir.setReturnValue(TextLayoutEngine.INSTANCE.getStringWidth(text));
        }
    }

    @Inject(method = "getCharWidth(C)I", at = @At("HEAD"), cancellable = true)
    private void onGetCharWidth(char character, CallbackInfoReturnable<Integer> cir) {
        if (TextLayoutEngine.sEnabled) {
            cir.setReturnValue(TextLayoutEngine.INSTANCE.getCharWidth(character));
        }
    }

    @Inject(method = "trimStringToWidth(Ljava/lang/String;IZ)Ljava/lang/String;", at = @At("HEAD"), cancellable = true)
    private void onTrimStringToWidth(String text, int width, boolean reverse,
                                     CallbackInfoReturnable<String> cir) {
        if (TextLayoutEngine.sEnabled) {
            cir.setReturnValue(TextLayoutEngine.INSTANCE.trimStringToWidth(text, width, reverse));
        }
    }

    @Inject(method = "sizeStringToWidth(Ljava/lang/String;I)I", at = @At("HEAD"), cancellable = true)
    private void onSizeStringToWidth(String str, int wrapWidth, CallbackInfoReturnable<Integer> cir) {
        if (TextLayoutEngine.sEnabled) {
            cir.setReturnValue(TextLayoutEngine.INSTANCE.sizeStringToWidth(str, wrapWidth));
        }
    }
}
