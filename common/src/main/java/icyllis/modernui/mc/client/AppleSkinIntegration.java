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

package icyllis.modernui.mc.client;

import icyllis.modernui.mc.ModernUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.eventhandler.EventBus;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

/**
 * Optional reflection-based integration with AppleSkin 1.12.2: renders food hunger and saturation
 * icons directly inside Modern UI's rounded tooltip frame (matching Minecraft 1.17+ / 1.20.1+
 * {@code TooltipComponent} UX) and suppresses AppleSkin's external detached box while active.
 */
public final class AppleSkinIntegration {

    public static volatile boolean sEnabled = true;

    private static final ResourceLocation APPLESKIN_ICONS =
            new ResourceLocation("appleskin", "textures/icons.png");

    private static boolean sInitialized;
    private static boolean sAvailable;

    private static Field sShowInTooltipField;
    private static Field sAlwaysShowInTooltipField;
    private static Field sHasAppleCoreField;

    private static Method sIsFoodMethod;
    private static Method sGetDefaultFoodValuesMethod;
    private static Method sGetModifiedFoodValuesMethod;
    private static Method sAppleCoreDisplayMethod;
    private static Method sBwmDisplayMethod;

    private static Field sHungerField;
    private static Method sGetSatIncrementMethod;

    private static Object sAppleSkinTooltipHandler;
    private static boolean sHandlerUnregistered;

    private AppleSkinIntegration() {
    }

    public static final class FoodTooltipData {
        public final int defaultHunger;
        public final int modifiedHunger;
        public final float defaultSaturation;
        public final float modifiedSaturation;
        public final int hungerBars;
        public final int saturationBars;
        public final String hungerText;
        public final String saturationText;
        public final int width;
        public final int height;

        FoodTooltipData(int defaultHunger, int modifiedHunger,
                        float defaultSaturation, float modifiedSaturation,
                        int hungerBars, int saturationBars,
                        @Nullable String hungerText, @Nullable String saturationText,
                        int width, int height) {
            this.defaultHunger = defaultHunger;
            this.modifiedHunger = modifiedHunger;
            this.defaultSaturation = defaultSaturation;
            this.modifiedSaturation = modifiedSaturation;
            this.hungerBars = hungerBars;
            this.saturationBars = saturationBars;
            this.hungerText = hungerText;
            this.saturationText = saturationText;
            this.width = width;
            this.height = height;
        }
    }

    private static void ensureInitialized() {
        if (sInitialized) {
            return;
        }
        sInitialized = true;
        if (!Loader.isModLoaded("appleskin")) {
            return;
        }
        try {
            Class<?> modConfig = Class.forName("squeek.appleskin.ModConfig");
            sShowInTooltipField = modConfig.getField("SHOW_FOOD_VALUES_IN_TOOLTIP");
            sAlwaysShowInTooltipField = modConfig.getField("ALWAYS_SHOW_FOOD_VALUES_TOOLTIP");

            Class<?> appleSkin = Class.forName("squeek.appleskin.AppleSkin");
            sHasAppleCoreField = appleSkin.getField("hasAppleCore");

            Class<?> foodHelper = Class.forName("squeek.appleskin.helpers.FoodHelper");
            Class<?> basicValues = Class.forName("squeek.appleskin.helpers.FoodHelper$BasicFoodValues");
            sIsFoodMethod = foodHelper.getMethod("isFood", ItemStack.class);
            sGetDefaultFoodValuesMethod = foodHelper.getMethod("getDefaultFoodValues", ItemStack.class);
            sGetModifiedFoodValuesMethod = foodHelper.getMethod("getModifiedFoodValues",
                    ItemStack.class, EntityPlayer.class);

            sHungerField = basicValues.getField("hunger");
            sGetSatIncrementMethod = basicValues.getMethod("getSaturationIncrement");

            try {
                Class<?> appleCoreHelper = Class.forName("squeek.appleskin.helpers.AppleCoreHelper");
                sAppleCoreDisplayMethod = appleCoreHelper.getMethod("getFoodValuesForDisplay",
                        basicValues, EntityPlayer.class);
            } catch (Throwable ignored) {
            }
            try {
                Class<?> bwmHelper = Class.forName("squeek.appleskin.helpers.BetterWithModsHelper");
                sBwmDisplayMethod = bwmHelper.getMethod("getFoodValuesForDisplay", basicValues);
            } catch (Throwable ignored) {
            }
            sAvailable = true;
            ModernUI.LOGGER.info(ModernUI.MARKER, "AppleSkin detected; in-tooltip food integration ready");
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Failed to initialize AppleSkin integration", t);
            sAvailable = false;
        }
    }

    /**
     * Synchronizes whether AppleSkin's standalone {@code TooltipOverlayHandler} is suppressed.
     */
    public static void syncEventBusHook() {
        ensureInitialized();
        if (!sAvailable) {
            return;
        }
        boolean shouldIntercept = TooltipRenderer.sTooltip && sEnabled;
        if (sAppleSkinTooltipHandler == null) {
            sAppleSkinTooltipHandler = findAppleSkinHandler();
        }
        if (sAppleSkinTooltipHandler == null) {
            return;
        }
        if (shouldIntercept && !sHandlerUnregistered) {
            MinecraftForge.EVENT_BUS.unregister(sAppleSkinTooltipHandler);
            sHandlerUnregistered = true;
        } else if (!shouldIntercept && sHandlerUnregistered) {
            MinecraftForge.EVENT_BUS.register(sAppleSkinTooltipHandler);
            sHandlerUnregistered = false;
        }
    }

    @Nullable
    private static Object findAppleSkinHandler() {
        try {
            Field listenersField = EventBus.class.getDeclaredField("listeners");
            listenersField.setAccessible(true);
            Object mapObj = listenersField.get(MinecraftForge.EVENT_BUS);
            if (mapObj instanceof Map<?, ?>) {
                for (Object key : ((Map<?, ?>) mapObj).keySet()) {
                    if (key != null && "squeek.appleskin.client.TooltipOverlayHandler".equals(key.getClass().getName())) {
                        return key;
                    }
                }
            }
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Unable to locate AppleSkin TooltipOverlayHandler", t);
        }
        return null;
    }

    /**
     * Measures food tooltip data for the given item stack if AppleSkin would display it.
     */
    @Nullable
    public static FoodTooltipData measure(@Nonnull ItemStack stack, @Nonnull FontRenderer font) {
        if (!sEnabled || stack.isEmpty()) {
            return null;
        }
        syncEventBusHook();
        if (!sAvailable || !sHandlerUnregistered) {
            return null;
        }
        try {
            boolean showOnShift = sShowInTooltipField.getBoolean(null);
            boolean alwaysShow = sAlwaysShowInTooltipField.getBoolean(null);
            if (!alwaysShow && !(showOnShift && GuiScreen.isShiftKeyDown())) {
                return null;
            }
            if (!(Boolean) sIsFoodMethod.invoke(null, stack)) {
                return null;
            }
            Minecraft mc = Minecraft.getMinecraft();
            EntityPlayer player = mc.player;
            if (player == null) {
                return null;
            }
            Object defVal = sGetDefaultFoodValuesMethod.invoke(null, stack);
            Object modVal = sGetModifiedFoodValuesMethod.invoke(null, stack, player);
            if (defVal == null || modVal == null) {
                return null;
            }
            if (sHasAppleCoreField.getBoolean(null) && sAppleCoreDisplayMethod != null) {
                defVal = sAppleCoreDisplayMethod.invoke(null, defVal, player);
                modVal = sAppleCoreDisplayMethod.invoke(null, modVal, player);
            }
            if (sBwmDisplayMethod != null) {
                defVal = sBwmDisplayMethod.invoke(null, defVal);
                modVal = sBwmDisplayMethod.invoke(null, modVal);
            }

            int defHunger = sHungerField.getInt(defVal);
            int modHunger = sHungerField.getInt(modVal);
            float defSat = ((Number) sGetSatIncrementMethod.invoke(defVal)).floatValue();
            float modSat = ((Number) sGetSatIncrementMethod.invoke(modVal)).floatValue();

            if (defHunger == modHunger && defHunger == 0 && Math.abs(defSat - modSat) < 1e-4f && Math.abs(defSat) < 1e-4f) {
                return null;
            }

            int maxHunger = Math.max(Math.abs(defHunger), Math.abs(modHunger));
            float maxSat = Math.max(Math.abs(defSat), Math.abs(modSat));

            int hungerBars = (int) Math.ceil(maxHunger / 2.0);
            String hungerText = null;
            if (hungerBars > 10) {
                hungerText = (modHunger < 0 ? "-" : "") + hungerBars + "x";
                hungerBars = 1;
            }

            int satBars = (int) Math.ceil(maxSat / 2.0f);
            String satText = null;
            if (satBars > 10 || satBars == 0) {
                if (satBars > 10) {
                    satText = (modSat < 0 ? "-" : "") + satBars + "x";
                    satBars = 1;
                }
            }

            int hungerWidth = hungerBars * 9 + (hungerText != null ? (int) (font.getStringWidth(hungerText) * 0.75f) + 2 : 0);
            int satWidth = satBars * 7 + (satText != null ? (int) (font.getStringWidth(satText) * 0.75f) + 2 : 0);
            int width = Math.max(hungerWidth, satWidth);
            int height = satBars > 0 ? 19 : 11; // 2px top pad + 9px hunger (+ 1px gap + 7px saturation)

            return new FoodTooltipData(defHunger, modHunger, defSat, modSat,
                    hungerBars, satBars, hungerText, satText, width, height);
        } catch (Throwable t) {
            return null;
        }
    }

    /**
     * Renders the food hunger and saturation bars inside the Modern UI tooltip frame.
     */
    public static void draw(@Nonnull FoodTooltipData data, int x, int y, @Nonnull FontRenderer font) {
        Minecraft mc = Minecraft.getMinecraft();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(GlStateManager.SourceFactor.SRC_ALPHA,
                GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
                GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ZERO);

        int drawY = y + 2;

        // ---- Row 1: Hunger shanks (vanilla Gui.ICONS) ----
        mc.getTextureManager().bindTexture(Gui.ICONS);
        int curX = x;
        int displayHunger = data.hungerText != null ? 2 : Math.abs(data.modifiedHunger);
        int defaultHunger = data.hungerText != null ? 2 : Math.abs(data.defaultHunger);
        for (int i = 0; i < data.hungerBars; i++) {
            int idx = i * 2;
            // background outline
            drawTexturedRect(curX, drawY, 16, 27, 9, 9);
            if (data.modifiedHunger < 0) {
                drawTexturedRect(curX, drawY, 34, 27, 9, 9);
            } else if (idx + 1 < displayHunger) {
                drawTexturedRect(curX, drawY, 52, 27, 9, 9);
            } else if (idx < displayHunger) {
                drawTexturedRect(curX, drawY, 61, 27, 9, 9);
            } else if (idx < defaultHunger) {
                // diminished hunger compared to default (AppleCore)
                GlStateManager.color(1.0f, 1.0f, 1.0f, 0.45f);
                drawTexturedRect(curX, drawY, idx + 1 < defaultHunger ? 52 : 61, 27, 9, 9);
                GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
            }
            curX += 9;
        }
        if (data.hungerText != null) {
            GlStateManager.pushMatrix();
            GlStateManager.scale(0.75f, 0.75f, 1.0f);
            font.drawStringWithShadow(data.hungerText, (curX + 2) / 0.75f, (drawY + 2) / 0.75f, 0xFFDDDDDD);
            GlStateManager.popMatrix();
            GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        }

        // ---- Row 2: Saturation icons (appleskin:textures/icons.png) ----
        if (data.saturationBars > 0) {
            drawY += 10;
            mc.getTextureManager().bindTexture(APPLESKIN_ICONS);
            curX = x;
            float modSat = Math.abs(data.modifiedSaturation);
            float defSat = Math.abs(data.defaultSaturation);
            int v = data.modifiedSaturation >= 0 ? 27 : 34;
            for (int i = 0; i < data.saturationBars; i++) {
                float effective = data.saturationText != null ? 1.0f : (modSat - i * 2.0f) / 2.0f;
                boolean faded = false;
                if (data.saturationText == null && effective <= 0.0f && defSat > i * 2.0f) {
                    effective = (defSat - i * 2.0f) / 2.0f;
                    faded = true;
                }
                if (faded) {
                    GlStateManager.color(1.0f, 1.0f, 1.0f, 0.45f);
                }
                int u;
                if (effective >= 1.0f) {
                    u = 21;
                } else if (effective > 0.5f) {
                    u = 14;
                } else if (effective > 0.25f) {
                    u = 7;
                } else if (effective > 0.0f) {
                    u = 0;
                } else {
                    u = 28;
                }
                drawTexturedRect(curX, drawY, u, v, 7, 7);
                if (faded) {
                    GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
                }
                curX += 7;
            }
            if (data.saturationText != null) {
                GlStateManager.pushMatrix();
                GlStateManager.scale(0.75f, 0.75f, 1.0f);
                font.drawStringWithShadow(data.saturationText, (curX + 2) / 0.75f, (drawY + 1) / 0.75f, 0xFFDDDDDD);
                GlStateManager.popMatrix();
                GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
            }
        }
    }

    private static void drawTexturedRect(int x, int y, int u, int v, int w, int h) {
        final float f = 1.0f / 256.0f;
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buf = tessellator.getBuffer();
        buf.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_TEX);
        buf.pos(x, y + h, 0).tex(u * f, (v + h) * f).endVertex();
        buf.pos(x + w, y + h, 0).tex((u + w) * f, (v + h) * f).endVertex();
        buf.pos(x + w, y, 0).tex((u + w) * f, v * f).endVertex();
        buf.pos(x, y, 0).tex(u * f, v * f).endVertex();
        tessellator.draw();
    }
}
