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

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.LoaderState;
import cpw.mods.fml.common.eventhandler.EventBus;
import icyllis.modernui.mc.ModernUI;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.MinecraftForge;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

/**
 * Optional reflection-based integration with AppleSkin 1.7.10 / AppleCore: renders food hunger and
 * saturation icons directly inside Modern UI's rounded tooltip frame.
 */
public final class AppleSkinIntegration {

    public static volatile boolean sEnabled = true;

    private static final ResourceLocation APPLESKIN_ICONS =
            new ResourceLocation("appleskin", "textures/icons.png");
    private static final ResourceLocation APPLECORE_ICONS =
            new ResourceLocation("applecore", "textures/icons.png");

    private static boolean sInitialized;
    private static boolean sAppleSkinAvailable;
    private static boolean sAppleCoreAvailable;

    // AppleSkin reflection
    private static Field sShowInTooltipField;
    private static Field sAlwaysShowInTooltipField;
    private static Field sHasAppleCoreField;
    private static Method sIsFoodMethod;
    private static Method sGetDefaultFoodValuesMethod;
    private static Method sGetModifiedFoodValuesMethod;
    private static Method sAppleCoreDisplayMethod;
    private static Field sHungerField;
    private static Method sGetSatIncrementMethod;
    private static Object sAppleSkinTooltipHandler;
    private static boolean sHandlerUnregistered;

    // AppleCore direct reflection (when AppleCore is installed without AppleSkin, or to suppress
    // AppleCore 1.7.10's own detached TooltipOverlayHandler on the FML event bus)
    private static Object sAppleCoreAccessor;
    private static Field sAcShowInTooltipField;
    private static Field sAcAlwaysShowInTooltipField;
    private static Method sAcIsFood;
    private static Method sAcGetDefault;
    private static Method sAcGetUnmodified;
    private static Method sAcGetModified;
    private static Field sAcHunger;
    private static Method sAcGetSatIncrement;
    private static Object sAppleCoreTooltipHandler;
    private static boolean sAcHandlerUnregistered;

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
        public final ResourceLocation satTexture;
        public final boolean appleCoreIcons;

        FoodTooltipData(int defaultHunger, int modifiedHunger,
                        float defaultSaturation, float modifiedSaturation,
                        int hungerBars, int saturationBars,
                        @Nullable String hungerText, @Nullable String saturationText,
                        int width, int height, @Nullable ResourceLocation satTexture,
                        boolean appleCoreIcons) {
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
            this.satTexture = satTexture;
            this.appleCoreIcons = appleCoreIcons;
        }
    }

    private static void ensureInitialized() {
        if (sInitialized) {
            return;
        }
        // Wait until all mods have finished initialization so AppleCoreAPI.accessor and
        // TooltipOverlayHandler registrations exist regardless of mod load order.
        if (!Loader.instance().hasReachedState(LoaderState.POSTINITIALIZATION)) {
            return;
        }
        sInitialized = true;
        if (Loader.isModLoaded("appleskin") || Loader.isModLoaded("AppleSkin")) {
            initAppleSkin();
        }
        if (Loader.isModLoaded("AppleCore") || Loader.isModLoaded("applecore")) {
            initAppleCore();
        }
    }

    private static void initAppleSkin() {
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
            sAppleSkinAvailable = true;
            ModernUI.LOGGER.info(ModernUI.MARKER, "AppleSkin detected; in-tooltip food integration ready");
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Failed to initialize AppleSkin integration", t);
            sAppleSkinAvailable = false;
        }
    }

    private static void initAppleCore() {
        try {
            Class<?> api = Class.forName("squeek.applecore.api.AppleCoreAPI");
            Field accessorField = api.getField("accessor");
            sAppleCoreAccessor = accessorField.get(null);
            if (sAppleCoreAccessor == null) {
                return;
            }
            Class<?> accessorCls = sAppleCoreAccessor.getClass();
            sAcIsFood = accessorCls.getMethod("isFood", ItemStack.class);
            try {
                sAcGetDefault = accessorCls.getMethod("getFoodValues", ItemStack.class);
            } catch (NoSuchMethodException ignored) {
                sAcGetDefault = null;
            }
            sAcGetUnmodified = accessorCls.getMethod("getUnmodifiedFoodValues", ItemStack.class);
            sAcGetModified = accessorCls.getMethod("getFoodValuesForPlayer", ItemStack.class, EntityPlayer.class);
            Class<?> foodValues = Class.forName("squeek.applecore.api.food.FoodValues");
            sAcHunger = foodValues.getField("hunger");
            sAcGetSatIncrement = foodValues.getMethod("getSaturationIncrement");
            try {
                Class<?> modConfig = Class.forName("squeek.applecore.ModConfig");
                sAcShowInTooltipField = modConfig.getField("SHOW_FOOD_VALUES_IN_TOOLTIP");
                sAcAlwaysShowInTooltipField = modConfig.getField("ALWAYS_SHOW_FOOD_VALUES_TOOLTIP");
            } catch (Throwable ignored) {
                sAcShowInTooltipField = null;
                sAcAlwaysShowInTooltipField = null;
            }
            sAppleCoreAvailable = true;
            ModernUI.LOGGER.info(ModernUI.MARKER, "AppleCore detected; in-tooltip food integration ready");
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "AppleCore food tooltip integration unavailable", t);
            sAppleCoreAvailable = false;
        }
    }

    public static void syncEventBusHook() {
        ensureInitialized();
        boolean shouldIntercept = TooltipRenderer.sTooltip && sEnabled;
        if (sAppleSkinAvailable) {
            if (sAppleSkinTooltipHandler == null) {
                sAppleSkinTooltipHandler = findEventHandler(
                        MinecraftForge.EVENT_BUS, "squeek.appleskin.client.TooltipOverlayHandler");
            }
            if (sAppleSkinTooltipHandler != null) {
                if (shouldIntercept && !sHandlerUnregistered) {
                    MinecraftForge.EVENT_BUS.unregister(sAppleSkinTooltipHandler);
                    sHandlerUnregistered = true;
                } else if (!shouldIntercept && sHandlerUnregistered) {
                    MinecraftForge.EVENT_BUS.register(sAppleSkinTooltipHandler);
                    sHandlerUnregistered = false;
                }
            }
        }
        if (sAppleCoreAvailable) {
            EventBus fmlBus = FMLCommonHandler.instance().bus();
            if (sAppleCoreTooltipHandler == null) {
                sAppleCoreTooltipHandler = findEventHandler(
                        fmlBus, "squeek.applecore.client.TooltipOverlayHandler");
            }
            if (sAppleCoreTooltipHandler != null) {
                if (shouldIntercept && !sAcHandlerUnregistered) {
                    fmlBus.unregister(sAppleCoreTooltipHandler);
                    sAcHandlerUnregistered = true;
                    ModernUI.LOGGER.info(ModernUI.MARKER,
                            "Integrated AppleCore TooltipOverlayHandler into Modern UI tooltips");
                } else if (!shouldIntercept && sAcHandlerUnregistered) {
                    fmlBus.register(sAppleCoreTooltipHandler);
                    sAcHandlerUnregistered = false;
                }
            }
        }
    }

    @Nullable
    private static Object findEventHandler(@Nonnull EventBus bus, @Nonnull String className) {
        try {
            Field listenersField = EventBus.class.getDeclaredField("listeners");
            listenersField.setAccessible(true);
            Object mapObj = listenersField.get(bus);
            if (mapObj instanceof Map<?, ?>) {
                for (Object key : ((Map<?, ?>) mapObj).keySet()) {
                    if (key != null && className.equals(key.getClass().getName())) {
                        return key;
                    }
                }
            }
        } catch (Throwable t) {
            ModernUI.LOGGER.warn(ModernUI.MARKER, "Unable to locate event handler {}", className, t);
        }
        return null;
    }

    public static boolean isAppleCoreIntegrated() {
        ensureInitialized();
        return sAppleCoreAvailable;
    }

    @Nullable
    public static FoodTooltipData measure(@Nullable ItemStack stack, @Nonnull FontRenderer font) {
        if (!sEnabled || stack == null) {
            return null;
        }
        syncEventBusHook();
        if (sAppleSkinAvailable && sHandlerUnregistered) {
            return measureAppleSkin(stack, font);
        }
        if (sAppleCoreAvailable) {
            return measureAppleCore(stack, font);
        }
        return null;
    }

    @Nullable
    private static FoodTooltipData measureAppleSkin(@Nonnull ItemStack stack, @Nonnull FontRenderer font) {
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
            EntityPlayer player = mc.thePlayer;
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
            int defHunger = sHungerField.getInt(defVal);
            int modHunger = sHungerField.getInt(modVal);
            float defSat = ((Number) sGetSatIncrementMethod.invoke(defVal)).floatValue();
            float modSat = ((Number) sGetSatIncrementMethod.invoke(modVal)).floatValue();
            return buildFoodData(defHunger, modHunger, defSat, modSat, font, APPLESKIN_ICONS, false);
        } catch (Throwable t) {
            return null;
        }
    }

    @Nullable
    private static FoodTooltipData measureAppleCore(@Nonnull ItemStack stack, @Nonnull FontRenderer font) {
        try {
            boolean showOnShift = sAcShowInTooltipField == null || sAcShowInTooltipField.getBoolean(null);
            boolean alwaysShow = sAcAlwaysShowInTooltipField != null && sAcAlwaysShowInTooltipField.getBoolean(null);
            if (!alwaysShow && !(showOnShift && GuiScreen.isShiftKeyDown())) {
                return null;
            }
            if (!(Boolean) sAcIsFood.invoke(sAppleCoreAccessor, stack)) {
                return null;
            }
            Minecraft mc = Minecraft.getMinecraft();
            EntityPlayer player = mc.thePlayer;
            if (player == null) {
                return null;
            }
            Object defVal = sAcGetDefault != null
                    ? sAcGetDefault.invoke(sAppleCoreAccessor, stack)
                    : sAcGetUnmodified.invoke(sAppleCoreAccessor, stack);
            Object modVal = sAcGetModified.invoke(sAppleCoreAccessor, stack, player);
            if (defVal == null || modVal == null) {
                if (stack.getItem() instanceof ItemFood) {
                    ItemFood food = (ItemFood) stack.getItem();
                    int h = food.func_150905_g(stack);
                    float s = h * food.func_150906_h(stack) * 2.0f;
                    return buildFoodData(h, h, s, s, font, APPLECORE_ICONS, true);
                }
                return null;
            }
            int defHunger = sAcHunger.getInt(defVal);
            int modHunger = sAcHunger.getInt(modVal);
            float defSat = ((Number) sAcGetSatIncrement.invoke(defVal)).floatValue();
            float modSat = ((Number) sAcGetSatIncrement.invoke(modVal)).floatValue();
            return buildFoodData(defHunger, modHunger, defSat, modSat, font, APPLECORE_ICONS, true);
        } catch (Throwable t) {
            return null;
        }
    }

    @Nullable
    private static FoodTooltipData buildFoodData(int defHunger, int modHunger,
                                                 float defSat, float modSat,
                                                 @Nonnull FontRenderer font,
                                                 @Nullable ResourceLocation satTexture,
                                                 boolean appleCoreIcons) {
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
        if (satBars > 10) {
            satText = (modSat < 0 ? "-" : "") + satBars + "x";
            satBars = 1;
        }

        int hungerWidth = hungerBars * 9 + (hungerText != null ? (int) (font.getStringWidth(hungerText) * 0.75f) + 2 : 0);
        int satWidth = satBars * 7 + (satText != null ? (int) (font.getStringWidth(satText) * 0.75f) + 2 : 0);
        int width = Math.max(hungerWidth, satWidth);
        int height = satBars > 0 ? 19 : 11;

        return new FoodTooltipData(defHunger, modHunger, defSat, modSat,
                hungerBars, satBars, hungerText, satText, width, height, satTexture, appleCoreIcons);
    }

    public static void draw(@Nonnull FoodTooltipData data, int x, int y, @Nonnull FontRenderer font) {
        Minecraft mc = Minecraft.getMinecraft();
        GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);

        int drawY = y + 2;

        mc.getTextureManager().bindTexture(Gui.icons);
        int curX = x;
        int displayHunger = data.hungerText != null ? 2 : Math.abs(data.modifiedHunger);
        int defaultHunger = data.hungerText != null ? 2 : Math.abs(data.defaultHunger);
        for (int i = 0; i < data.hungerBars; i++) {
            int idx = i * 2;
            drawTexturedRect(curX, drawY, 16, 27, 9, 9);
            if (data.modifiedHunger < 0) {
                drawTexturedRect(curX, drawY, 34, 27, 9, 9);
            } else if (idx + 1 < displayHunger) {
                drawTexturedRect(curX, drawY, 52, 27, 9, 9);
            } else if (idx < displayHunger) {
                drawTexturedRect(curX, drawY, 61, 27, 9, 9);
            } else if (idx < defaultHunger) {
                GL11.glColor4f(1.0f, 1.0f, 1.0f, 0.45f);
                drawTexturedRect(curX, drawY, idx + 1 < defaultHunger ? 52 : 61, 27, 9, 9);
                GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);
            }
            curX += 9;
        }
        if (data.hungerText != null) {
            GL11.glPushMatrix();
            GL11.glScalef(0.75f, 0.75f, 1.0f);
            font.drawStringWithShadow(data.hungerText,
                    Math.round((curX + 2) / 0.75f), Math.round((drawY + 2) / 0.75f), 0xFFDDDDDD);
            GL11.glPopMatrix();
            GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);
        }

        if (data.saturationBars > 0 && data.satTexture != null) {
            drawY += 10;
            curX = x;
            float modSat = Math.abs(data.modifiedSaturation);
            float defSat = Math.abs(data.defaultSaturation);
            if (data.appleCoreIcons) {
                // AppleCore 1.7.10 icons.png uses 9x9 sprites at v=0 (positive) / v=9 (negative),
                // u=0,9,18,27,36 scaled at 0.75f over a dark hunger-shank backdrop from Gui.icons.
                int v = data.modifiedSaturation >= 0 ? 0 : 9;
                GL11.glPushMatrix();
                GL11.glScalef(0.75f, 0.75f, 1.0f);
                for (int i = 0; i < data.saturationBars; i++) {
                    float effective = data.saturationText != null ? 1.0f : (modSat - i * 2.0f) / 2.0f;
                    boolean faded = false;
                    if (data.saturationText == null && effective <= 0.0f && defSat > i * 2.0f) {
                        effective = (defSat - i * 2.0f) / 2.0f;
                        faded = true;
                    }
                    int sx = Math.round(curX / 0.75f);
                    int sy = Math.round(drawY / 0.75f);
                    GL11.glColor4f(1.0f, 1.0f, 1.0f, faded ? 0.45f : 1.0f);
                    mc.getTextureManager().bindTexture(Gui.icons);
                    drawTexturedRect(sx, sy, 16, 27, 9, 9);
                    int u;
                    if (effective >= 1.0f) {
                        u = 27;
                    } else if (effective > 0.5f) {
                        u = 18;
                    } else if (effective > 0.25f) {
                        u = 9;
                    } else if (effective > 0.0f) {
                        u = 0;
                    } else {
                        u = 36;
                    }
                    mc.getTextureManager().bindTexture(data.satTexture);
                    drawTexturedRect(sx, sy, u, v, 9, 9);
                    curX += 7;
                }
                GL11.glPopMatrix();
                GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);
            } else {
                mc.getTextureManager().bindTexture(data.satTexture);
                int v = data.modifiedSaturation >= 0 ? 27 : 34;
                for (int i = 0; i < data.saturationBars; i++) {
                    float effective = data.saturationText != null ? 1.0f : (modSat - i * 2.0f) / 2.0f;
                    boolean faded = false;
                    if (data.saturationText == null && effective <= 0.0f && defSat > i * 2.0f) {
                        effective = (defSat - i * 2.0f) / 2.0f;
                        faded = true;
                    }
                    if (faded) {
                        GL11.glColor4f(1.0f, 1.0f, 1.0f, 0.45f);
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
                        GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);
                    }
                    curX += 7;
                }
            }
            if (data.saturationText != null) {
                GL11.glPushMatrix();
                GL11.glScalef(0.75f, 0.75f, 1.0f);
                font.drawStringWithShadow(data.saturationText,
                        Math.round((curX + 2) / 0.75f), Math.round((drawY + 1) / 0.75f), 0xFFDDDDDD);
                GL11.glPopMatrix();
                GL11.glColor4f(1.0f, 1.0f, 1.0f, 1.0f);
            }
        }
    }

    private static void drawTexturedRect(int x, int y, int u, int v, int w, int h) {
        final float f = 1.0f / 256.0f;
        Tessellator tess = Tessellator.instance;
        tess.startDrawingQuads();
        tess.addVertexWithUV(x, y + h, 0.0, u * f, (v + h) * f);
        tess.addVertexWithUV(x + w, y + h, 0.0, (u + w) * f, (v + h) * f);
        tess.addVertexWithUV(x + w, y, 0.0, (u + w) * f, v * f);
        tess.addVertexWithUV(x, y, 0.0, u * f, v * f);
        tess.draw();
    }
}
