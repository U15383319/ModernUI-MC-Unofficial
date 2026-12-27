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

import java.util.List;

/**
 * Routes rendering and measuring of {@code Minecraft.fontRenderer} to the Modern UI text engine.
 * Runs at priority 900 so it executes before Angelica's BatchingFontRenderer (priority 1000)
 * when the Modern UI text engine is enabled, while cleanly falling back when disabled.
 */
@Mixin(value = FontRenderer.class, priority = 900)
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

    @Shadow
    private void resetStyles() {
    }

    @Shadow(remap = false)
    protected abstract void enableAlpha();

    @Shadow(remap = false)
    protected abstract void setColor(float r, float g, float b, float a);

    @Unique
    private boolean modernUI$isEngineActive() {
        if (!TextLayoutEngine.sEnabled) {
            return false;
        }
        Minecraft mc = Minecraft.getMinecraft();
        return mc != null && (Object) this == mc.fontRenderer;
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
        this.setColor(this.red, this.blue, this.green, this.alpha);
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
        if (modernUI$isEngineActive()) {
            this.enableAlpha();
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

    @Inject(method = "renderString", at = @At("HEAD"), cancellable = true)
    private void onRenderString(String text, int x, int y, int color, boolean dropShadow,
                                CallbackInfoReturnable<Integer> cir) {
        if (modernUI$isEngineActive()) {
            cir.setReturnValue(modernUI$renderString(text, x, y, color, dropShadow));
        }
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

    @SuppressWarnings("unchecked")
    @Inject(method = "listFormattedStringToWidth", at = @At("RETURN"), cancellable = true)
    private void onListFormattedStringToWidth(String str, int wrapWidth,
                                              CallbackInfoReturnable<List<String>> cir) {
        if (modernUI$isEngineActive()) {
            List<String> lines = cir.getReturnValue();
            if (lines != null && lines.size() > 1) {
                List<String> stripped = TextLayoutEngine.stripWrappedLineEndSpaces(lines);
                if (stripped != lines) {
                    cir.setReturnValue(stripped);
                }
            }
        }
    }
}
