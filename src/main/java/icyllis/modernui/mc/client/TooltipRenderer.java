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

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.init.Blocks;
import net.minecraft.item.EnumRarity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL20;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Replaces vanilla 1.7.10 tooltip rendering with rounded SDF frames, adaptive rarity/title borders,
 * centered titles, title dividers, and smooth scrolling.
 */
public final class TooltipRenderer implements ScrollController.IListener {

    public static final TooltipRenderer INSTANCE = new TooltipRenderer();

    public static volatile boolean sTooltip = true;

    public static final int[] sFillColor = new int[4];
    public static final int[] sStrokeColor = new int[4];
    public static volatile float sBorderWidth = 4 / 3f;
    public static volatile float sCornerRadius = 3;
    public static volatile float sShadowRadius = 10;
    public static volatile float sShadowAlpha = 0.35f;
    public static volatile boolean sAdaptiveColors = true;
    public static volatile int sBorderColorCycle = 1000;

    public static volatile boolean sExactPositioning = true;
    public static volatile boolean sRoundedShapes = true;
    public static volatile boolean sCenterTitle = true;
    public static volatile boolean sTitleBreak = true;
    public static volatile int sArrowScrollFactor = 60;

    private static final int H_BORDER = 4;
    private static final int V_BORDER = 4;
    private static final int LINE_HEIGHT = 10;
    private static final int TITLE_GAP = 2;
    private static final long MARQUEE_DELAY_MILLIS = 1200;

    private static final int[] FORMATTING_COLORS = {
            0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
            0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
    };

    private final int[] mWorkStrokeColor = new int[4];
    private final int[] mActiveStrokeColor = new int[4];

    public volatile boolean mLayoutRTL;

    private boolean mDraw;
    private float mScroll;
    private int mMarqueeDir;
    private long mMarqueeEndMillis;

    private int mPendingArrowMove;
    private final ScrollController mScroller = new ScrollController(this);

    private boolean mFrameGap;
    private long mCurrTimeMillis;
    private long mCurrDeltaMillis;

    @Nullable
    private ItemStack mActiveStack;
    @Nullable
    private ItemStack mLastSeenItem;
    private String mLastSeenTitle;
    private boolean mUseSpectrum;
    private int mNumDrawsInThisFrame;

    private TooltipRenderer() {
    }

    public void setActiveStack(@Nullable ItemStack stack) {
        mActiveStack = stack;
    }

    @Nullable
    public ItemStack getActiveStack() {
        return mActiveStack;
    }

    public void update(long deltaMillis, long timeMillis) {
        if (mDraw) {
            mDraw = false;
            if (mFrameGap) {
                mScroller.scrollTo(0);
                mScroller.abortAnimation();
                mMarqueeEndMillis = timeMillis;
                mMarqueeDir = 1;
            }
            mFrameGap = false;
        } else {
            mFrameGap = true;
            mLastSeenItem = null;
            mLastSeenTitle = null;
            mPendingArrowMove = 0;
        }
        mCurrTimeMillis = timeMillis;
        mCurrDeltaMillis = deltaMillis;
        mNumDrawsInThisFrame = 0;
    }

    public void updateArrowMovement(int move) {
        if (sArrowScrollFactor > 0) {
            mPendingArrowMove += move;
        }
    }

    public float getScroll() {
        return mScroll;
    }

    @Override
    public void onScrollAmountUpdated(ScrollController controller, float amount) {
        mMarqueeDir = 0;
        mScroll = amount;
    }

    private void computeWorkingColor(@Nullable ItemStack item, @Nonnull String title) {
        if (sAdaptiveColors && item != null) {
            if (sRoundedShapes && item.getItem() == Item.getItemFromBlock(Blocks.dragon_egg)) {
                mUseSpectrum = true;
                return;
            }
            int baseColor = -1;
            try {
                EnumRarity rarity = item.getRarity();
                if (rarity != null && rarity != EnumRarity.common && rarity.rarityColor != null) {
                    int idx = rarity.rarityColor.ordinal();
                    if (idx >= 0 && idx < FORMATTING_COLORS.length) {
                        baseColor = FORMATTING_COLORS[idx];
                    }
                }
            } catch (Throwable ignored) {
            }
            LinkedHashSet<Integer> colors = collectColors(title, baseColor);
            if (!colors.isEmpty()) {
                ArrayList<float[]> hsvColors = new ArrayList<>(16);
                for (Integer c : colors) {
                    float[] hsv = new float[3];
                    ColorUtil.RGBToHSV(c, hsv);
                    if (hsv[1] >= 0.15f) {
                        hsv[1] = Math.min(hsv[1], 0.9f);
                        hsv[2] = Math.max(0.2f, Math.min(hsv[2], 0.85f));
                        hsvColors.add(hsv);
                    }
                }
                if (!hsvColors.isEmpty()) {
                    int size = hsvColors.size();
                    if (size > 4) {
                        if (sRoundedShapes) {
                            mUseSpectrum = true;
                            return;
                        }
                        Collections.shuffle(hsvColors);
                    }
                    final boolean mag = item.isItemEnchanted();
                    int c1 = ColorUtil.HSVToColor(hsvColors.get(0));
                    int c2, c3, c4;
                    if (size > 2) {
                        c2 = ColorUtil.HSVToColor(hsvColors.get(1));
                        c3 = ColorUtil.HSVToColor(hsvColors.get(2));
                        if (size >= 4) {
                            c4 = ColorUtil.HSVToColor(hsvColors.get(3));
                        } else {
                            float[] hsv = hsvColors.get(1);
                            hsv[0] = (hsv[0] + 180f) % 360f;
                            c4 = ColorUtil.HSVToColor(hsv);
                        }
                    } else if (size == 2) {
                        c3 = ColorUtil.HSVToColor(hsvColors.get(1));
                        c2 = ColorUtil.lerpColor(0.5f, c1, c3);
                        float[] hsv = new float[3];
                        ColorUtil.RGBToHSV(c2, hsv);
                        c4 = adjustColor(hsv, false, true, false, mag);
                    } else {
                        float[] hsv = hsvColors.get(0);
                        c2 = adjustColor(hsv, false, true, false, mag);
                        c3 = adjustColor(hsv, true, true, true, mag);
                        c4 = adjustColor(hsv, true, false, true, mag);
                    }
                    mWorkStrokeColor[0] = (sStrokeColor[0] & 0xFF000000) | (c1 & 0xFFFFFF);
                    mWorkStrokeColor[1] = (sStrokeColor[1] & 0xFF000000) | (c2 & 0xFFFFFF);
                    mWorkStrokeColor[2] = (sStrokeColor[2] & 0xFF000000) | (c3 & 0xFFFFFF);
                    mWorkStrokeColor[3] = (sStrokeColor[3] & 0xFF000000) | (c4 & 0xFFFFFF);
                    mUseSpectrum = false;
                    return;
                }
            }
        }
        System.arraycopy(sStrokeColor, 0, mWorkStrokeColor, 0, 4);
        mUseSpectrum = false;
    }

    @Nonnull
    private static LinkedHashSet<Integer> collectColors(@Nonnull String text, int baseColor) {
        LinkedHashSet<Integer> colors = new LinkedHashSet<>(16);
        int current = baseColor;
        final int len = text.length();
        for (int i = 0; i < len; i++) {
            char c = text.charAt(i);
            if (c == '\u00a7' && i + 1 < len) {
                char code = Character.toLowerCase(text.charAt(++i));
                int idx = "0123456789abcdef".indexOf(code);
                if (idx >= 0) {
                    current = FORMATTING_COLORS[idx];
                } else if (code == 'r') {
                    current = baseColor;
                }
            } else if (current != -1 && !Character.isWhitespace(c)) {
                if (colors.add(current) && colors.size() >= 16) {
                    break;
                }
            }
        }
        return colors;
    }

    private static int findSingleStyle(@Nonnull String line) {
        int currentColor = 15;
        int currentFormat = 0;
        int seenStyle = -1;
        int visibleCount = 0;
        final int len = line.length();
        for (int i = 0; i < len; i++) {
            char c = line.charAt(i);
            if (c == '\u00a7' && i + 1 < len) {
                char code = Character.toLowerCase(line.charAt(++i));
                int colorIdx = "0123456789abcdef".indexOf(code);
                if (colorIdx >= 0) {
                    currentColor = colorIdx;
                    currentFormat = 0;
                } else if (code == 'l') {
                    currentFormat |= 1;
                } else if (code == 'o') {
                    currentFormat |= 2;
                } else if (code == 'n') {
                    currentFormat |= 4;
                } else if (code == 'm') {
                    currentFormat |= 8;
                } else if (code == 'k') {
                    currentFormat |= 16;
                } else if (code == 'r') {
                    currentColor = 15;
                    currentFormat = 0;
                }
            } else if (!Character.isWhitespace(c)) {
                int style = (currentFormat << 4) | currentColor;
                if (seenStyle == -1) {
                    seenStyle = style;
                } else if (seenStyle != style) {
                    return -1;
                }
                if (++visibleCount > 50) {
                    break;
                }
            }
        }
        return seenStyle;
    }

    private static boolean isBlankLine(@Nonnull String line) {
        final int len = line.length();
        for (int i = 0; i < len; i++) {
            char c = line.charAt(i);
            if (c == '\u00a7' && i + 1 < len) {
                i++;
            } else if (!Character.isWhitespace(c)) {
                return false;
            }
        }
        return true;
    }

    private static boolean shouldShowTitleGap(@Nullable ItemStack stack,
                                              @Nonnull List<String> lines,
                                              int titleLinesCount) {
        if (lines.size() <= titleLinesCount) {
            return false;
        }
        if (stack != null) {
            return true;
        }
        if (titleLinesCount > 1 || isBlankLine(lines.get(titleLinesCount))) {
            return false;
        }
        int singleStyle = -2;
        int limit = Math.min(lines.size(), 3);
        for (int i = 0; i < limit; i++) {
            String line = lines.get(i);
            if (isBlankLine(line)) {
                continue;
            }
            int lineStyle = findSingleStyle(line);
            if (lineStyle == -1) {
                return true;
            }
            if (singleStyle == -2) {
                singleStyle = lineStyle;
            } else if (singleStyle != lineStyle) {
                return true;
            }
        }
        return false;
    }

    static int adjustColor(float[] hsv, boolean hue, boolean sat, boolean val, boolean magnified) {
        float h = hsv[0];
        float s = hsv[1];
        float v = hsv[2];
        if (hue) {
            if (h >= 60f && h <= 240f) {
                h += magnified ? 27f : 15f;
            } else {
                h -= magnified ? 18f : 10f;
            }
            h = (h + 360f) % 360f;
        }
        if (sat) {
            if (s < 0.6f) {
                s += magnified ? 0.18f : 0.12f;
            } else {
                s -= magnified ? 0.12f : 0.06f;
            }
        }
        if (val) {
            if (v < 0.6f) {
                v += magnified ? 0.12f : 0.08f;
            } else {
                v -= magnified ? 0.08f : 0.04f;
            }
        }
        return ColorUtil.HSVToColor(h, s, v);
    }

    private void updateBorderColor() {
        float p = (mCurrTimeMillis % sBorderColorCycle) / (float) sBorderColorCycle;
        if (mLayoutRTL) {
            int pos = (int) ((mCurrTimeMillis / sBorderColorCycle) & 3);
            for (int i = 0; i < 4; i++) {
                mActiveStrokeColor[i] = ColorUtil.lerpColor(p,
                        mWorkStrokeColor[(i + pos) & 3],
                        mWorkStrokeColor[(i + pos + 1) & 3]);
            }
        } else {
            int pos = 3 - (int) ((mCurrTimeMillis / sBorderColorCycle) & 3);
            for (int i = 0; i < 4; i++) {
                mActiveStrokeColor[i] = ColorUtil.lerpColor(p,
                        mWorkStrokeColor[(i + pos) & 3],
                        mWorkStrokeColor[(i + pos + 3) & 3]);
            }
        }
    }

    private int chooseBorderColor(int corner) {
        return sBorderColorCycle > 0 ? mActiveStrokeColor[corner] : mWorkStrokeColor[corner];
    }

    private void uniformBorderColor(int location, int corner) {
        int color = chooseBorderColor(corner);
        GL20.glUniform4f(location,
                ((color >> 16) & 0xff) / 255f,
                ((color >> 8) & 0xff) / 255f,
                (color & 0xff) / 255f,
                (color >>> 24) / 255f);
    }

    /**
     * Draws a Modern UI tooltip replacing {@code GuiScreen.drawHoveringText}.
     */
    public void drawTooltip(@Nullable ItemStack stack,
                            @Nonnull List<String> textLines,
                            int mouseX, int mouseY,
                            int screenWidth, int screenHeight,
                            int maxTextWidth,
                            @Nonnull FontRenderer font) {
        if (textLines.isEmpty()) {
            return;
        }
        mDraw = true;

        final boolean primaryDraw = (mNumDrawsInThisFrame == 0);
        mNumDrawsInThisFrame++;

        final String title = textLines.get(0);
        if (!primaryDraw) {
            computeWorkingColor(stack, title);
        } else if (stack != mLastSeenItem || !title.equals(mLastSeenTitle)) {
            mLastSeenItem = stack;
            mLastSeenTitle = title;
            computeWorkingColor(stack, title);
        }

        int tooltipTextWidth = 0;
        for (String textLine : textLines) {
            tooltipTextWidth = Math.max(tooltipTextWidth, font.getStringWidth(textLine));
        }

        boolean needsWrap = false;
        int titleLinesCount = 1;
        int tooltipX = mouseX + 12;
        if (tooltipX + tooltipTextWidth + 4 > screenWidth) {
            tooltipX = mouseX - 16 - tooltipTextWidth;
            if (tooltipX < 4) {
                if (mouseX > screenWidth / 2) {
                    tooltipTextWidth = mouseX - 12 - 8;
                } else {
                    tooltipTextWidth = screenWidth - 16 - mouseX;
                }
                needsWrap = true;
            }
        }

        if (maxTextWidth > 0 && tooltipTextWidth > maxTextWidth) {
            tooltipTextWidth = maxTextWidth;
            needsWrap = true;
        }

        if (needsWrap) {
            int wrappedTooltipWidth = 0;
            List<String> wrappedTextLines = new ArrayList<>();
            for (int i = 0; i < textLines.size(); i++) {
                @SuppressWarnings("unchecked")
                List<String> wrappedLine = font.listFormattedStringToWidth(textLines.get(i), tooltipTextWidth);
                if (i == 0) {
                    titleLinesCount = wrappedLine.size();
                }
                for (String line : wrappedLine) {
                    wrappedTooltipWidth = Math.max(wrappedTooltipWidth, font.getStringWidth(line));
                    wrappedTextLines.add(line);
                }
            }
            tooltipTextWidth = wrappedTooltipWidth;
            textLines = wrappedTextLines;

            if (mouseX > screenWidth / 2) {
                tooltipX = mouseX - 16 - tooltipTextWidth;
            } else {
                tooltipX = mouseX + 12;
            }
        }

        int tooltipY = mouseY - 12;
        int tooltipHeight = 8;
        final boolean titleGap = shouldShowTitleGap(stack, textLines, titleLinesCount);
        if (textLines.size() > 1) {
            tooltipHeight += (textLines.size() - 1) * LINE_HEIGHT;
            if (titleGap) {
                tooltipHeight += TITLE_GAP;
            }
        }

        final AppleSkinIntegration.FoodTooltipData foodData = AppleSkinIntegration.measure(stack, font);
        final int foodOffsetY;
        if (foodData != null) {
            foodOffsetY = tooltipHeight;
            tooltipHeight += foodData.height;
            if (foodData.width > tooltipTextWidth) {
                tooltipTextWidth = foodData.width;
                if (tooltipX + tooltipTextWidth + 4 > screenWidth) {
                    tooltipX = Math.max(4, mouseX - 16 - tooltipTextWidth);
                }
            }
        } else {
            foodOffsetY = 0;
        }

        if (tooltipY + tooltipHeight + 6 > screenHeight) {
            tooltipY = screenHeight - tooltipHeight - 6;
        }
        if (tooltipY < 6) {
            tooltipY = 6;
        }

        float partialX = 0;
        float partialY = 0;
        if (sExactPositioning) {
            Minecraft mc = Minecraft.getMinecraft();
            ScaledResolution res = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
            double cursorX = Mouse.getX() * res.getScaledWidth_double() / mc.displayWidth;
            double cursorY = (mc.displayHeight - 1 - Mouse.getY()) * res.getScaledHeight_double() / mc.displayHeight;
            if ((int) cursorX == mouseX && (int) cursorY == mouseY) {
                partialX = (float) (cursorX - mouseX);
                partialY = (float) (cursorY - mouseY);
            }
        }

        float scroll = 0;
        float maxScroll = 6 + tooltipHeight + 6 - screenHeight;
        if (primaryDraw) {
            if (maxScroll > 0) {
                mScroller.setMaxScroll(maxScroll);
                if (mPendingArrowMove != 0) {
                    if (mMarqueeDir != 0) {
                        mScroller.scrollTo(mScroll);
                        mScroller.abortAnimation();
                    }
                    mScroller.scrollBy(mPendingArrowMove * sArrowScrollFactor);
                    mPendingArrowMove = 0;
                }
                mScroller.update(ScrollController.getElapsedTime());
                mScroll = Math.max(0, Math.min(mScroll, maxScroll));
                if (mMarqueeDir != 0 && mCurrTimeMillis - mMarqueeEndMillis >= MARQUEE_DELAY_MILLIS) {
                    float t = Math.max(0.0f, Math.min(0.5f * tooltipTextWidth / screenWidth, 0.5f));
                    float baseMultiplier = (1.5f - t) * 0.01f;
                    mScroll += mMarqueeDir * mCurrDeltaMillis *
                            (baseMultiplier + baseMultiplier * Math.min(maxScroll / screenHeight, 1.5f));
                    if (mMarqueeDir > 0) {
                        if (mScroll >= maxScroll) {
                            mMarqueeDir = -1;
                            mMarqueeEndMillis = mCurrTimeMillis;
                        }
                    } else {
                        if (mScroll <= 0) {
                            mMarqueeDir = 1;
                            mMarqueeEndMillis = mCurrTimeMillis;
                        }
                    }
                }
            } else {
                mScroll = 0;
                mPendingArrowMove = 0;
            }
            scroll = mScroll;
        }

        if (sBorderColorCycle > 0) {
            updateBorderColor();
        }

        final boolean itemTitle = titleGap;

        GL11.glDisable(GL12.GL_RESCALE_NORMAL);
        RenderHelper.disableStandardItemLighting();
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_DEPTH_TEST);

        GL11.glPushMatrix();
        GL11.glTranslatef(partialX, partialY - scroll, 300.0f);

        if (!sRoundedShapes || !drawRoundedBackground(tooltipX, tooltipY, tooltipTextWidth, tooltipHeight)) {
            drawVanillaBackground(tooltipX, tooltipY, tooltipTextWidth, tooltipHeight);
        }
        if (itemTitle && sTitleBreak) {
            float breakY = tooltipY + titleLinesCount * LINE_HEIGHT;
            fillGrad(tooltipX, breakY - 0.5f, tooltipX + tooltipTextWidth, breakY + 0.5f,
                    0xE0C8C8C8, 0xE0C8C8C8, 0xE0C8C8C8, 0xE0C8C8C8);
        }

        GL11.glEnable(GL11.GL_TEXTURE_2D);
        int lineY = tooltipY;
        for (int lineNumber = 0; lineNumber < textLines.size(); ++lineNumber) {
            String line = textLines.get(lineNumber);
            int lineX = tooltipX;
            if (itemTitle && lineNumber < titleLinesCount && sCenterTitle) {
                lineX += (tooltipTextWidth - font.getStringWidth(line)) / 2;
            } else if (mLayoutRTL) {
                lineX += tooltipTextWidth - font.getStringWidth(line);
            }
            font.drawStringWithShadow(line, lineX, lineY, -1);
            if (lineNumber + 1 == titleLinesCount) {
                lineY += TITLE_GAP;
            }
            lineY += LINE_HEIGHT;
        }

        if (foodData != null) {
            AppleSkinIntegration.draw(foodData, tooltipX, tooltipY + foodOffsetY, font);
        }

        GL11.glPopMatrix();

        GL11.glEnable(GL11.GL_LIGHTING);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        RenderHelper.enableStandardItemLighting();
        GL11.glEnable(GL12.GL_RESCALE_NORMAL);
    }

    private boolean drawRoundedBackground(float tooltipX, float tooltipY,
                                          int tooltipWidth, int tooltipHeight) {
        final int program = TooltipShader.getProgram();
        if (program == 0) {
            return false;
        }
        float halfWidth = tooltipWidth / 2f;
        float halfHeight = tooltipHeight / 2f;
        float centerX = tooltipX + halfWidth;
        float centerY = tooltipY + halfHeight;
        float sizeX = halfWidth + H_BORDER;
        float sizeY = halfHeight + V_BORDER;
        float shadowRadius = Math.max(sShadowRadius, 0.00001f);

        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA,
                GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);

        final int prevProgram = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        GL20.glUseProgram(program);
        GL20.glUniform4f(TooltipShader.uPushData0, sizeX, sizeY, sCornerRadius, sBorderWidth / 2f);
        float rainbowOffset = 0;
        if (mUseSpectrum) {
            rainbowOffset = 1;
            if (sBorderColorCycle > 0) {
                long overallCycle = sBorderColorCycle * 4L;
                rainbowOffset += (float) (mCurrTimeMillis % overallCycle) / overallCycle;
            }
            if (!mLayoutRTL) {
                rainbowOffset = -rainbowOffset;
            }
        }
        GL20.glUniform4f(TooltipShader.uPushData1,
                sShadowAlpha, 4f / shadowRadius, (sFillColor[0] >>> 24) / 255f, rainbowOffset);
        if (rainbowOffset == 0) {
            uniformBorderColor(TooltipShader.uPushData2, 0);
            uniformBorderColor(TooltipShader.uPushData3, 1);
            uniformBorderColor(TooltipShader.uPushData4, 3);
            uniformBorderColor(TooltipShader.uPushData5, 2);
        }

        GL11.glPushMatrix();
        GL11.glTranslatef(centerX, centerY, 0.0f);
        float extent = sBorderWidth / 2f + 0.5f + shadowRadius * 1.2f;
        float extentX = sizeX + extent;
        float extentY = sizeY + extent;
        Tessellator tess = Tessellator.instance;
        tess.startDrawingQuads();
        tess.addVertex(extentX, -extentY, 0.0);
        tess.addVertex(-extentX, -extentY, 0.0);
        tess.addVertex(-extentX, extentY, 0.0);
        tess.addVertex(extentX, extentY, 0.0);
        tess.draw();
        GL11.glPopMatrix();

        GL20.glUseProgram(prevProgram);

        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
        return true;
    }

    private void drawVanillaBackground(float tooltipX, float tooltipY,
                                       int tooltipWidth, int tooltipHeight) {
        float left = tooltipX - H_BORDER;
        float top = tooltipY - V_BORDER;
        float right = tooltipX + tooltipWidth + H_BORDER;
        float bottom = tooltipY + tooltipHeight + V_BORDER;

        fillGrad(left, top - 1, right, top, sFillColor[0], sFillColor[1], sFillColor[1], sFillColor[0]);
        fillGrad(left, bottom, right, bottom + 1, sFillColor[3], sFillColor[2], sFillColor[2], sFillColor[3]);
        fillGrad(left, top, right, bottom, sFillColor[0], sFillColor[1], sFillColor[2], sFillColor[3]);
        fillGrad(left - 1, top, left, bottom, sFillColor[0], sFillColor[0], sFillColor[3], sFillColor[3]);
        fillGrad(right, top, right + 1, bottom, sFillColor[1], sFillColor[1], sFillColor[2], sFillColor[2]);

        fillGrad(left, top, right, top + 1,
                chooseBorderColor(0), chooseBorderColor(1), chooseBorderColor(1), chooseBorderColor(0));
        fillGrad(right - 1, top, right, bottom,
                chooseBorderColor(1), chooseBorderColor(1), chooseBorderColor(2), chooseBorderColor(2));
        fillGrad(left, bottom - 1, right, bottom,
                chooseBorderColor(3), chooseBorderColor(2), chooseBorderColor(2), chooseBorderColor(3));
        fillGrad(left, top, left + 1, bottom,
                chooseBorderColor(0), chooseBorderColor(0), chooseBorderColor(3), chooseBorderColor(3));
    }

    private static void fillGrad(float left, float top, float right, float bottom,
                                 int colorUL, int colorUR, int colorLR, int colorLL) {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
        GL11.glShadeModel(GL11.GL_SMOOTH);

        Tessellator tess = Tessellator.instance;
        tess.startDrawingQuads();
        setColor(tess, colorUR);
        tess.addVertex(right, top, 0.0);
        setColor(tess, colorUL);
        tess.addVertex(left, top, 0.0);
        setColor(tess, colorLL);
        tess.addVertex(left, bottom, 0.0);
        setColor(tess, colorLR);
        tess.addVertex(right, bottom, 0.0);
        tess.draw();

        GL11.glShadeModel(GL11.GL_FLAT);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_TEXTURE_2D);
    }

    private static void setColor(Tessellator tess, int color) {
        tess.setColorRGBA(color >> 16 & 0xFF, color >> 8 & 0xFF, color & 0xFF, color >>> 24);
    }
}
