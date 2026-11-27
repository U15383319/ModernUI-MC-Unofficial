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

package icyllis.modernui.mc.client.ui;

import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.ModernUIConfig;
import icyllis.modernui.mc.client.ColorUtil;
import icyllis.modernui.mc.client.ScrollController;
import icyllis.modernui.mc.client.WindowModeHandler;
import icyllis.modernui.mc.text.TextLayoutEngine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.resources.I18n;
import net.minecraftforge.common.config.Config;
import net.minecraftforge.common.config.ConfigManager;
import net.minecraftforge.fml.client.config.GuiConfig;
import net.minecraftforge.fml.client.config.GuiUtils;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The Modern UI settings center, styled after the original Modern UI preferences:
 * a title, flat navigation tabs, a theme-colored divider, and categories of options
 * with switches, sliders and input boxes. Changes are applied immediately and saved
 * to the config file when the screen is closed.
 */
public class CenterScreen extends GuiScreen {

    public static final int THEME_COLOR = 0xFFCDA398;
    // more opaque than the original (0xC0), because vanilla draws chat and HUD below screens
    public static final int BACKGROUND_COLOR = 0xE0292A2C;

    private static final int TAB_NORMAL = 0xFFB4B4B4;
    private static final int TAB_HOVERED = 0xFFE0E0E0;
    private static final int TAB_SELECTED = 0xFFFFFFFF;
    private static final int HOVER_BACKGROUND = 0x80A0A0A0;
    private static final int LABEL_COLOR = 0xFFE6E6E6;

    private static final int ROW_HEIGHT = 16;
    private static final int TITLE_HEIGHT = 18;
    private static final int CATEGORY_SPACING = 8;
    private static final long TOOLTIP_DELAY = 500;

    @Nullable
    private final GuiScreen mParent;

    private final List<Tab> mTabs = new ArrayList<>();
    private int mSelectedTab;

    private final Animation mOpenAnim = new Animation(0, 250);
    private final Animation mContentAnim = new Animation(1, 250);
    private final Animation mIndicatorX = new Animation(0, 200);
    private final Animation mIndicatorWidth = new Animation(0, 200);

    private final ScrollController mScroller;
    private float mScrollY;
    private int mContentHeight;

    // layout, in GUI scaled pixels
    private int mPanelLeft;
    private int mPanelTop;
    private int mPanelRight;
    private int mPanelBottom;
    private int mTabsTop;
    private int mDividerY;
    private int mContentLeft;
    private int mContentRight;
    private int mContentTop;
    private int mContentBottom;
    private int mDoneLeft;
    private int mDoneTop;
    private int mDoneRight;
    private int mDoneBottom;

    @Nullable
    private Option mFocused;
    @Nullable
    private Option mDragging;
    @Nullable
    private Option mHovered;
    private long mHoverStartMillis;
    private final Animation mDoneHover = new Animation(0, 250);
    private final Animation mAdvancedHover = new Animation(0, 250);

    private boolean mDirty;

    // the opened dropdown
    @Nullable
    private EnumOption<?> mPopup;
    private final Animation mPopupAnim = new Animation(0, 150);

    // right-click context menu ("Reset to Default")
    @Nullable
    private Option mContextOption;
    private int mContextX;
    private int mContextY;
    private final Animation mContextAnim = new Animation(0, 150);

    public CenterScreen(@Nullable GuiScreen parent) {
        mParent = parent;
        mScroller = new ScrollController((controller, amount) -> mScrollY = amount);
        buildTabs();
    }

    // ---- options ----

    private void buildTabs() {
        for (SettingsSpec.Tab spec : SettingsSpec.create()) {
            Tab tab = new Tab(spec.key);
            for (SettingsSpec.Item item : spec.items) {
                tab.add(createOption(item));
            }
            mTabs.add(tab);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Nonnull
    private Option createOption(@Nonnull SettingsSpec.Item item) {
        if (item instanceof SettingsSpec.Category) {
            return new CategoryTitle(item.key);
        }
        if (item instanceof SettingsSpec.BoolItem) {
            SettingsSpec.BoolItem b = (SettingsSpec.BoolItem) item;
            return new BooleanOption(b.key, b.defaultValue, b.getter, b.setter);
        }
        if (item instanceof SettingsSpec.IntItem) {
            SettingsSpec.IntItem i = (SettingsSpec.IntItem) item;
            return new IntOption(i.key, i.min, i.max, i.step, i.defaultValue, i.getter, i.setter);
        }
        if (item instanceof SettingsSpec.DoubleItem) {
            SettingsSpec.DoubleItem d = (SettingsSpec.DoubleItem) item;
            return new DoubleOption(d.key, d.min, d.max, d.step, d.decimals, d.defaultValue, d.getter, d.setter);
        }
        if (item instanceof SettingsSpec.StringItem) {
            SettingsSpec.StringItem str = (SettingsSpec.StringItem) item;
            return new StringOption(str.key, str.defaultValue, str.getter, str.setter);
        }
        if (item instanceof SettingsSpec.StringListItem) {
            SettingsSpec.StringListItem l = (SettingsSpec.StringListItem) item;
            return l.colors ? new ColorListOption(l.key, l.defaultValue, l.getter, l.setter)
                    : new StringListOption(l.key, l.defaultValue, l.getter, l.setter);
        }
        if (item instanceof SettingsSpec.EnumItem) {
            SettingsSpec.EnumItem e = (SettingsSpec.EnumItem) item;
            return new EnumOption(e.key, e.values, e.defaultValue, e.getter, e.setter, e.namer);
        }
        if (item instanceof SettingsSpec.MusicItem) {
            return new MusicOption();
        }
        throw new IllegalArgumentException(item.getClass().getName());
    }

    /**
     * Called when an option value is changed by the user.
     */
    private void onValueChanged() {
        mDirty = true;
        ModernUIConfig.apply();
    }

    // ---- screen ----

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        final int panelWidth = Math.min(width - 16, 400);
        mPanelLeft = (width - panelWidth) / 2;
        mPanelRight = mPanelLeft + panelWidth;
        mPanelTop = 6;
        mPanelBottom = height - 6;
        mTabsTop = mPanelTop + 26;
        mDividerY = mTabsTop + 16;
        mContentLeft = mPanelLeft + 16;
        mContentRight = mPanelRight - 16;
        mContentTop = mDividerY + 4;
        mContentBottom = mPanelBottom - 24;
        int doneWidth = 80;
        mDoneLeft = (width - doneWidth) / 2;
        mDoneRight = mDoneLeft + doneWidth;
        mDoneBottom = mPanelBottom - 6;
        mDoneTop = mDoneBottom - 14;
        if (mOpenAnim.getTarget() == 0) {
            mOpenAnim.animateTo(1);
        }
        for (Tab tab : mTabs) {
            for (Option option : tab.options) {
                option.init();
            }
        }
        layoutContent(false);
    }

    private void layoutContent(boolean resetScroll) {
        int y = 0;
        for (Option option : mTabs.get(mSelectedTab).options) {
            if (option instanceof CategoryTitle && y > 0) {
                y += CATEGORY_SPACING;
            }
            option.top = y;
            y += option.getHeight();
        }
        mContentHeight = y + 4;
        float maxScroll = Math.max(0, mContentHeight - (mContentBottom - mContentTop));
        mScroller.setMaxScroll(maxScroll);
        if (resetScroll) {
            mScroller.reset(0);
            mScrollY = 0;
        } else {
            mScrollY = Math.min(mScrollY, maxScroll);
            mScroller.reset(mScrollY);
        }
    }

    private float[] computeTabBounds(int index) {
        // left, right
        float total = 0;
        final int padding = 6;
        final int gap = 10;
        float[] widths = new float[mTabs.size()];
        for (int i = 0; i < mTabs.size(); i++) {
            widths[i] = fontRenderer.getStringWidth(mTabs.get(i).getName()) + padding * 2;
            total += widths[i];
        }
        total += gap * (mTabs.size() - 1);
        float left = (width - total) / 2f;
        for (int i = 0; i < index; i++) {
            left += widths[i] + gap;
        }
        return new float[]{left, left + widths[index]};
    }

    private void selectTab(int index) {
        if (index == mSelectedTab) {
            return;
        }
        mPopup = null;
        mContextOption = null;
        commitFocused();
        mSelectedTab = index;
        mContentAnim.set(0);
        mContentAnim.animateTo(1);
        layoutContent(true);
    }

    @Override
    public void updateScreen() {
        for (Option option : mTabs.get(mSelectedTab).options) {
            option.tick();
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        // background
        if (mc.world != null) {
            drawDefaultBackground();
        } else {
            ShapeRenderer.rect(0, 0, width, height, 0xFF191A1C);
        }
        mScroller.update(ScrollController.getElapsedTime());

        final float open = mOpenAnim.get();
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, (1 - open) * 12, 0);

        // panel
        ShapeRenderer.roundRect(mPanelLeft, mPanelTop, mPanelRight, mPanelBottom, 8,
                ShapeRenderer.alpha(BACKGROUND_COLOR, open));

        // title
        String title = I18n.format("modernui.center.title");
        drawCenteredScaledText("§l" + title, width / 2f, mPanelTop + 7, ShapeRenderer.alpha(0xFFFFFFFF, open),
                1.5f);

        // tabs
        Option hoveredOption = null;
        for (int i = 0; i < mTabs.size(); i++) {
            Tab tab = mTabs.get(i);
            float[] bounds = computeTabBounds(i);
            boolean hovered = mouseX >= bounds[0] && mouseX < bounds[1] &&
                    mouseY >= mTabsTop && mouseY < mTabsTop + 13;
            tab.hover.animateTo(hovered ? 1 : 0);
            float hover = tab.hover.get();
            if (hover > 0) {
                ShapeRenderer.roundRect(bounds[0], mTabsTop, bounds[1], mTabsTop + 13, 2,
                        ShapeRenderer.alpha(HOVER_BACKGROUND, hover * open));
            }
            int color = i == mSelectedTab ? TAB_SELECTED : hovered ? TAB_HOVERED : TAB_NORMAL;
            String name = tab.getName();
            fontRenderer.drawString(name, (bounds[0] + bounds[1]) / 2f - fontRenderer.getStringWidth(name) / 2f,
                    mTabsTop + 3, ShapeRenderer.alpha(color, Math.max(open, 0.02f)), false);
            if (i == mSelectedTab) {
                if (mIndicatorWidth.getTarget() == 0) {
                    mIndicatorX.set(bounds[0]);
                    mIndicatorWidth.set(bounds[1] - bounds[0]);
                } else {
                    mIndicatorX.animateTo(bounds[0]);
                    mIndicatorWidth.animateTo(bounds[1] - bounds[0]);
                }
            }
        }
        // selected indicator
        float ix = mIndicatorX.get();
        ShapeRenderer.roundRect(ix + 3, mTabsTop + 13, ix + mIndicatorWidth.get() - 3, mTabsTop + 14.5f, 0.75f,
                ShapeRenderer.alpha(THEME_COLOR, open));
        // divider
        ShapeRenderer.rect(mPanelLeft + 8, mDividerY, mPanelRight - 8, mDividerY + 1,
                ShapeRenderer.alpha(THEME_COLOR, open * 0.6f));

        // content, the height may change (e.g. the playlist)
        int contentHeight = 0;
        for (Option option : mTabs.get(mSelectedTab).options) {
            contentHeight = Math.max(contentHeight, option.top + option.getHeight() + 4);
        }
        if (contentHeight != mContentHeight) {
            layoutContent(false);
        }
        final float content = mContentAnim.get() * open;
        final boolean mouseInContent = mouseY >= mContentTop && mouseY < mContentBottom;
        beginScissor(mPanelLeft, mContentTop, mPanelRight, mContentBottom);
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, (1 - mContentAnim.get()) * 8, 0);
        final int contentWidth = mContentRight - mContentLeft;
        for (Option option : mTabs.get(mSelectedTab).options) {
            int y = Math.round(mContentTop + option.top - mScrollY);
            int h = option.getHeight();
            if (y + h < mContentTop || y > mContentBottom) {
                option.hideWidgets();
                continue;
            }
            boolean hovered = mouseInContent && mouseX >= mContentLeft - 4 && mouseX < mContentRight + 4 &&
                    mouseY >= y && mouseY < y + h;
            if (hovered) {
                hoveredOption = option;
            }
            option.lastY = y;
            option.draw(mContentLeft, y, contentWidth, mouseX, mouseY, hovered, content);
        }
        GlStateManager.popMatrix();
        endScissor();

        // scroll bar
        float viewHeight = mContentBottom - mContentTop;
        if (mContentHeight > viewHeight) {
            float barHeight = Math.max(12, viewHeight * viewHeight / mContentHeight);
            float barTop = mContentTop + (viewHeight - barHeight) * (mScrollY / (mContentHeight - viewHeight));
            ShapeRenderer.roundRect(mPanelRight - 7, barTop, mPanelRight - 5, barTop + barHeight, 1,
                    ShapeRenderer.alpha(0x60FFFFFF, open));
        }

        // footer
        boolean doneHovered = mouseX >= mDoneLeft && mouseX < mDoneRight && mouseY >= mDoneTop && mouseY < mDoneBottom;
        mDoneHover.animateTo(doneHovered ? 1 : 0);
        ShapeRenderer.roundRect(mDoneLeft, mDoneTop, mDoneRight, mDoneBottom, 3,
                ShapeRenderer.alpha(ColorUtil.lerpColor(mDoneHover.get(), 0x30FFFFFF, 0x60FFFFFF), open));
        String done = I18n.format("gui.done");
        fontRenderer.drawString(done, (mDoneLeft + mDoneRight) / 2f - fontRenderer.getStringWidth(done) / 2f,
                mDoneTop + 3, ShapeRenderer.alpha(0xFFFFFFFF, Math.max(open, 0.02f)), false);
        String advanced = I18n.format("modernui.center.advanced");
        int advancedWidth = fontRenderer.getStringWidth(advanced);
        int advancedLeft = mPanelRight - 12 - advancedWidth;
        boolean advancedHovered = mouseX >= advancedLeft - 3 && mouseX < mPanelRight - 9 &&
                mouseY >= mDoneTop && mouseY < mDoneBottom;
        mAdvancedHover.animateTo(advancedHovered ? 1 : 0);
        if (mAdvancedHover.get() > 0) {
            ShapeRenderer.roundRect(advancedLeft - 3, mDoneTop, mPanelRight - 9, mDoneBottom, 2,
                    ShapeRenderer.alpha(HOVER_BACKGROUND, mAdvancedHover.get() * open));
        }
        fontRenderer.drawString(advanced, advancedLeft, mDoneTop + 3,
                ShapeRenderer.alpha(advancedHovered ? TAB_HOVERED : TAB_NORMAL, Math.max(open, 0.02f)), false);

        GlStateManager.popMatrix();

        if (mPopup != null) {
            mPopup.drawPopup(mouseX, mouseY, mPopupAnim.get());
            hoveredOption = null;
        }
        if (mContextOption != null) {
            drawContextMenu(mouseX, mouseY, mContextAnim.get());
            hoveredOption = null;
        }

        // tooltip
        if (hoveredOption != mHovered) {
            mHovered = hoveredOption;
            mHoverStartMillis = Minecraft.getSystemTime();
        }
        if (mHovered != null && mDragging == null && mFocused != mHovered &&
                Minecraft.getSystemTime() - mHoverStartMillis >= TOOLTIP_DELAY) {
            String desc = mHovered.getDescription();
            if (desc != null) {
                List<String> lines = new ArrayList<>();
                lines.add(mHovered.getLabel());
                lines.addAll(Arrays.asList(desc.split("\\\\n|\n")));
                GuiUtils.drawHoveringText(lines, mouseX, mouseY, width, height, 220, fontRenderer);
            }
        }
    }

    private void drawCenteredScaledText(String text, float centerX, float y, int color, float scale) {
        if (TextLayoutEngine.sEnabled) {
            float w = TextLayoutEngine.INSTANCE.getScaledAdvance(text, scale);
            TextLayoutEngine.INSTANCE.drawScaledText(text, centerX - w / 2f, y, color, false, scale);
        } else {
            GlStateManager.pushMatrix();
            GlStateManager.translate(centerX, y, 0);
            GlStateManager.scale(scale, scale, 1);
            fontRenderer.drawString(text, -fontRenderer.getStringWidth(text) / 2f, 0, color, false);
            GlStateManager.popMatrix();
        }
    }

    private void beginScissor(int left, int top, int right, int bottom) {
        ScaledResolution res = new ScaledResolution(mc);
        int scale = res.getScaleFactor();
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(left * scale, mc.displayHeight - bottom * scale,
                Math.max(0, (right - left) * scale), Math.max(0, (bottom - top) * scale));
    }

    private static void endScissor() {
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel != 0) {
            mPopup = null;
            mContextOption = null;
            mScroller.setMaxScroll(Math.max(0, mContentHeight - (mContentBottom - mContentTop)));
            mScroller.scrollBy(Math.round(-wheel / 120.0f * 32));
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
        if (mContextOption != null) {
            Option target = mContextOption;
            boolean inside = isInsideContextMenu(mouseX, mouseY);
            mContextOption = null;
            if (mouseButton == 0 && inside && !target.isDefault()) {
                playClickSound();
                commitFocused();
                target.resetToDefault();
                onValueChanged();
                return;
            }
            if (mouseButton != 1) {
                return;
            }
        }
        if (mPopup != null) {
            EnumOption<?> popup = mPopup;
            mPopup = null;
            if (mouseButton == 0) {
                popup.popupClicked(mouseX, mouseY);
            }
            return;
        }
        if (mouseButton == 1) {
            if (mouseY >= mContentTop && mouseY < mContentBottom &&
                    mouseX >= mContentLeft - 4 && mouseX < mContentRight + 4) {
                for (Option option : mTabs.get(mSelectedTab).options) {
                    int y = Math.round(mContentTop + option.top - mScrollY);
                    if (mouseY >= y && mouseY < y + option.getHeight()) {
                        if (option.canReset()) {
                            playClickSound();
                            commitFocused();
                            mContextOption = option;
                            mContextX = mouseX;
                            mContextY = mouseY;
                            mContextAnim.set(0);
                            mContextAnim.animateTo(1);
                        }
                        break;
                    }
                }
            }
            return;
        }
        if (mouseButton != 0) {
            return;
        }
        // tabs
        if (mouseY >= mTabsTop && mouseY < mTabsTop + 13) {
            for (int i = 0; i < mTabs.size(); i++) {
                float[] bounds = computeTabBounds(i);
                if (mouseX >= bounds[0] && mouseX < bounds[1]) {
                    playClickSound();
                    selectTab(i);
                    return;
                }
            }
        }
        // footer
        if (mouseY >= mDoneTop && mouseY < mDoneBottom) {
            if (mouseX >= mDoneLeft && mouseX < mDoneRight) {
                playClickSound();
                close();
                return;
            }
            String advanced = I18n.format("modernui.center.advanced");
            if (mouseX >= mPanelRight - 15 - fontRenderer.getStringWidth(advanced) && mouseX < mPanelRight - 9) {
                playClickSound();
                commitFocused();
                saveIfDirty();
                mc.displayGuiScreen(new GuiConfig(this, ModernUI.ID, I18n.format("modernui.center.title")));
                return;
            }
        }
        // content
        Option clicked = null;
        if (mouseY >= mContentTop && mouseY < mContentBottom) {
            for (Option option : mTabs.get(mSelectedTab).options) {
                int y = Math.round(mContentTop + option.top - mScrollY);
                if (mouseY >= y && mouseY < y + option.getHeight()) {
                    if (option.mouseClicked(mContentLeft, y, mContentRight - mContentLeft, mouseX, mouseY)) {
                        clicked = option;
                    }
                    break;
                }
            }
        }
        if (mFocused != null && mFocused != clicked) {
            commitFocused();
        }
        if (clicked != null && clicked.isFocusable()) {
            mFocused = clicked;
        }
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
        if (mDragging != null) {
            mDragging.mouseDragged(mContentLeft, mContentRight - mContentLeft, mouseX);
        }
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        if (mDragging != null) {
            mDragging.mouseReleased();
            mDragging = null;
        }
    }

    @Override
    protected void keyTyped(char typedChar, int keyCode) throws IOException {
        if (mContextOption != null) {
            if (keyCode == Keyboard.KEY_ESCAPE) {
                mContextOption = null;
            }
            return;
        }
        if (mPopup != null) {
            if (keyCode == Keyboard.KEY_ESCAPE) {
                mPopup = null;
            }
            return;
        }
        if (mFocused != null) {
            if (keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_RETURN ||
                    keyCode == Keyboard.KEY_NUMPADENTER) {
                commitFocused();
                return;
            }
            mFocused.keyTyped(typedChar, keyCode);
            return;
        }
        if (keyCode == Keyboard.KEY_ESCAPE) {
            close();
        }
    }

    private void commitFocused() {
        if (mFocused != null) {
            Option focused = mFocused;
            mFocused = null;
            focused.commit();
        }
    }

    private void close() {
        commitFocused();
        mc.displayGuiScreen(mParent);
    }

    private void saveIfDirty() {
        if (mDirty) {
            mDirty = false;
            ConfigManager.sync(ModernUI.ID, Config.Type.INSTANCE);
            ModernUIConfig.apply();
        }
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        commitFocused();
        saveIfDirty();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return true;
    }

    private void playClickSound() {
        mc.getSoundHandler().playSound(net.minecraft.client.audio.PositionedSoundRecord.getMasterRecord(
                net.minecraft.init.SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private int[] computeContextMenuBounds() {
        String text = I18n.format("gui.modernui.resetToDefault");
        int w = Math.max(76, fontRenderer.getStringWidth(text) + 14);
        int h = 18;
        int x = Math.max(4, Math.min(mContextX, width - w - 4));
        int y = Math.max(4, Math.min(mContextY, height - h - 4));
        return new int[]{x, y, x + w, y + h};
    }

    private boolean isInsideContextMenu(int mouseX, int mouseY) {
        int[] b = computeContextMenuBounds();
        return mouseX >= b[0] && mouseX < b[2] && mouseY >= b[1] && mouseY < b[3];
    }

    private void drawContextMenu(int mouseX, int mouseY, float alpha) {
        if (mContextOption == null) {
            return;
        }
        int[] b = computeContextMenuBounds();
        boolean enabled = !mContextOption.isDefault();
        boolean hovered = enabled && mouseX >= b[0] && mouseX < b[2] && mouseY >= b[1] && mouseY < b[3];
        GlStateManager.pushMatrix();
        GlStateManager.translate(0, 0, 200);
        ShapeRenderer.roundRect(b[0], b[1], b[2], b[3], 4, ShapeRenderer.alpha(0xFF303134, alpha));
        ShapeRenderer.roundRectStroke(b[0], b[1], b[2], b[3], 4, 0.75f, ShapeRenderer.alpha(0x40FFFFFF, alpha));
        if (hovered) {
            ShapeRenderer.roundRect(b[0] + 2, b[1] + 2, b[2] - 2, b[3] - 2, 2, ShapeRenderer.alpha(0x30FFFFFF, alpha));
        }
        String text = I18n.format("gui.modernui.resetToDefault");
        int color = !enabled ? 0xFF707070 : hovered ? TAB_SELECTED : LABEL_COLOR;
        fontRenderer.drawString(text, b[0] + 7, b[1] + 5, ShapeRenderer.alpha(color, Math.max(alpha, 0.02f)), false);
        GlStateManager.popMatrix();
    }

    private void drawLabel(String text, int x, int y, int h, float alpha) {
        fontRenderer.drawString(text, x, y + (h - 8) / 2f, ShapeRenderer.alpha(LABEL_COLOR, Math.max(alpha, 0.02f)),
                false);
    }

    // ---- model ----

    private static final class Tab {

        final String key;
        final List<Option> options = new ArrayList<>();
        final Animation hover = new Animation(0, 250);

        Tab(String key) {
            this.key = key;
        }

        void add(Option option) {
            options.add(option);
        }

        String getName() {
            return I18n.format(key);
        }
    }

    private abstract class Option {

        final String key;
        int top;
        int lastY;

        Option(String key) {
            this.key = key;
        }

        String getLabel() {
            return I18n.format(key);
        }

        @Nullable
        String getDescription() {
            String desc = key + ".tooltip";
            return I18n.hasKey(desc) ? I18n.format(desc) : null;
        }

        int getHeight() {
            return ROW_HEIGHT;
        }

        void init() {
        }

        void tick() {
        }

        void hideWidgets() {
        }

        abstract void draw(int x, int y, int w, int mouseX, int mouseY, boolean hovered, float alpha);

        boolean mouseClicked(int x, int y, int w, int mouseX, int mouseY) {
            return false;
        }

        void mouseDragged(int x, int w, int mouseX) {
        }

        void mouseReleased() {
        }

        boolean isFocusable() {
            return false;
        }

        void keyTyped(char typedChar, int keyCode) {
        }

        void commit() {
        }

        boolean canReset() {
            return false;
        }

        boolean isDefault() {
            return true;
        }

        void resetToDefault() {
        }

        void drawRowHover(int x, int y, int w, boolean hovered, Animation anim, float alpha) {
            anim.animateTo(hovered ? 1 : 0);
            float hover = anim.get();
            if (hover > 0) {
                ShapeRenderer.roundRect(x - 4, y, x + w + 4, y + getHeight(), 3,
                        ShapeRenderer.alpha(0x18FFFFFF, hover * alpha));
            }
        }
    }

    private final class CategoryTitle extends Option {

        CategoryTitle(String key) {
            super(key);
        }

        @Override
        int getHeight() {
            return TITLE_HEIGHT;
        }

        @Nullable
        @Override
        String getDescription() {
            return null;
        }

        @Override
        void draw(int x, int y, int w, int mouseX, int mouseY, boolean hovered, float alpha) {
            fontRenderer.drawString(getLabel(), x - 2, y + 6, ShapeRenderer.alpha(THEME_COLOR, Math.max(alpha, 0.02f)),
                    false);
        }
    }

    private final class BooleanOption extends Option {

        final boolean defaultValue;
        final BooleanSupplier getter;
        final Consumer<Boolean> setter;
        final Animation checked;
        final Animation hover = new Animation(0, 250);

        BooleanOption(String key, boolean defaultValue, BooleanSupplier getter, Consumer<Boolean> setter) {
            super(key);
            this.defaultValue = defaultValue;
            this.getter = getter;
            this.setter = setter;
            checked = new Animation(getter.getAsBoolean() ? 1 : 0, 150);
        }

        @Override
        boolean canReset() {
            return true;
        }

        @Override
        boolean isDefault() {
            return getter.getAsBoolean() == defaultValue;
        }

        @Override
        void resetToDefault() {
            setter.accept(defaultValue);
        }

        @Override
        void draw(int x, int y, int w, int mouseX, int mouseY, boolean hovered, float alpha) {
            drawRowHover(x, y, w, hovered, hover, alpha);
            drawLabel(getLabel(), x, y, getHeight(), alpha);
            checked.animateTo(getter.getAsBoolean() ? 1 : 0);
            float p = checked.get();
            float right = x + w;
            float left = right - 18;
            float cy = y + getHeight() / 2f;
            int track = ColorUtil.lerpColor(p, 0xFF5C5C5C, THEME_COLOR);
            ShapeRenderer.roundRect(left, cy - 4.5f, right, cy + 4.5f, 4.5f, ShapeRenderer.alpha(track, alpha));
            ShapeRenderer.circle(left + 4.5f + p * 9, cy, 3.5f, ShapeRenderer.alpha(0xFFFFFFFF, alpha));
        }

        @Override
        boolean mouseClicked(int x, int y, int w, int mouseX, int mouseY) {
            playClickSound();
            setter.accept(!getter.getAsBoolean());
            onValueChanged();
            return true;
        }
    }

    /**
     * An input box backed by a vanilla text field, without its background.
     */
    private abstract class InputOption extends Option {

        GuiTextField field;
        final Animation hover = new Animation(0, 250);
        final Animation boxHover = new Animation(0, 250);
        // box bounds, updated when drawing
        float boxLeft;
        float boxRight;

        InputOption(String key) {
            super(key);
        }

        abstract int getBoxWidth(int w);

        abstract String getValueText();

        abstract void setValueText(String text);

        int getMaxLength() {
            return 1024;
        }

        @Override
        void init() {
            String text = field != null ? field.getText() : getValueText();
            boolean focused = field != null && field.isFocused();
            field = new GuiTextField(0, fontRenderer, 0, 0, 10, 8);
            field.setEnableBackgroundDrawing(false);
            field.setMaxStringLength(getMaxLength());
            field.setText(text);
            field.setCursorPositionZero();
            field.setFocused(focused);
        }

        @Override
        void tick() {
            if (field != null) {
                field.updateCursorCounter();
            }
        }

        @Override
        void hideWidgets() {
        }

        void drawBox(int boxLeftI, int y, int boxWidth, int mouseX, int mouseY, float alpha) {
            boxLeft = boxLeftI;
            boxRight = boxLeftI + boxWidth;
            float cy = y + getHeight() / 2f;
            boolean focused = field.isFocused();
            boolean boxHovered = mouseX >= boxLeft && mouseX < boxRight && mouseY >= y && mouseY < y + getHeight();
            boxHover.animateTo(boxHovered || focused ? 1 : 0);
            ShapeRenderer.roundRect(boxLeft, cy - 6, boxRight, cy + 6, 2,
                    ShapeRenderer.alpha(ColorUtil.lerpColor(boxHover.get(), 0x40000000, HOVER_BACKGROUND), alpha));
            if (focused) {
                ShapeRenderer.rect(boxLeft + 1, cy + 5, boxRight - 1, cy + 6, ShapeRenderer.alpha(THEME_COLOR, alpha));
            } else if (!field.getText().equals(getValueText())) {
                // keep in sync with outside changes
                field.setText(getValueText());
                field.setCursorPositionZero();
            }
            field.x = Math.round(boxLeft) + 3;
            field.y = Math.round(cy - 4);
            field.width = boxWidth - 6;
            field.height = 8;
            if (alpha > 0.5f) {
                field.drawTextBox();
            }
        }

        @Override
        void draw(int x, int y, int w, int mouseX, int mouseY, boolean hovered, float alpha) {
            drawRowHover(x, y, w, hovered, hover, alpha);
            drawLabel(getLabel(), x, y, getHeight(), alpha);
            int boxWidth = getBoxWidth(w);
            drawBox(x + w - boxWidth, y, boxWidth, mouseX, mouseY, alpha);
        }

        @Override
        boolean mouseClicked(int x, int y, int w, int mouseX, int mouseY) {
            if (mouseX >= boxLeft && mouseX < boxRight) {
                field.setFocused(true);
                field.mouseClicked(Math.max(field.x, Math.min(mouseX, field.x + field.width - 1)), field.y, 0);
                return true;
            }
            return false;
        }

        @Override
        boolean isFocusable() {
            return true;
        }

        @Override
        void keyTyped(char typedChar, int keyCode) {
            field.textboxKeyTyped(typedChar, keyCode);
        }

        @Override
        void commit() {
            field.setFocused(false);
            String text = field.getText();
            if (!text.equals(getValueText())) {
                setValueText(text);
                onValueChanged();
            }
            field.setText(getValueText());
            field.setCursorPositionZero();
        }
    }

    private final class StringOption extends InputOption {

        final String defaultValue;
        final Supplier<String> getter;
        final Consumer<String> setter;

        StringOption(String key, String defaultValue, Supplier<String> getter, Consumer<String> setter) {
            super(key);
            this.defaultValue = defaultValue != null ? defaultValue : "";
            this.getter = getter;
            this.setter = setter;
        }

        @Override
        boolean canReset() {
            return true;
        }

        @Override
        boolean isDefault() {
            String cur = getter.get();
            return Objects.equals(cur != null ? cur : "", defaultValue);
        }

        @Override
        void resetToDefault() {
            setter.accept(defaultValue);
            if (field != null) {
                field.setText(getValueText());
                field.setCursorPositionZero();
            }
        }

        @Override
        int getBoxWidth(int w) {
            return Math.min(180, w / 2);
        }

        @Override
        String getValueText() {
            return getter.get();
        }

        @Override
        void setValueText(String text) {
            setter.accept(text.trim());
        }
    }

    private class StringListOption extends InputOption {

        final String[] defaultValue;
        final Supplier<String[]> getter;
        final Consumer<String[]> setter;

        StringListOption(String key, String[] defaultValue, Supplier<String[]> getter, Consumer<String[]> setter) {
            super(key);
            this.defaultValue = defaultValue.clone();
            this.getter = getter;
            this.setter = setter;
        }

        @Override
        boolean canReset() {
            return true;
        }

        @Override
        boolean isDefault() {
            return Arrays.equals(getter.get(), defaultValue);
        }

        @Override
        void resetToDefault() {
            setter.accept(defaultValue.clone());
            if (field != null) {
                field.setText(getValueText());
                field.setCursorPositionZero();
            }
        }

        @Override
        int getBoxWidth(int w) {
            return Math.min(180, w / 2);
        }

        @Override
        String getValueText() {
            return String.join(", ", getter.get());
        }

        @Override
        void setValueText(String text) {
            List<String> list = new ArrayList<>();
            for (String s : text.split(",")) {
                s = s.trim();
                if (!s.isEmpty()) {
                    list.add(s);
                }
            }
            setter.accept(list.toArray(new String[0]));
        }
    }

    private final class ColorListOption extends StringListOption {

        ColorListOption(String key, String[] defaultValue, Supplier<String[]> getter, Consumer<String[]> setter) {
            super(key, defaultValue, getter, setter);
        }

        @Override
        int getBoxWidth(int w) {
            return Math.min(140, w / 2 - 30);
        }

        @Override
        void draw(int x, int y, int w, int mouseX, int mouseY, boolean hovered, float alpha) {
            super.draw(x, y, w, mouseX, mouseY, hovered, alpha);
            // color previews, left of the box
            String[] values = getter.get();
            float cy = y + getHeight() / 2f;
            float right = boxLeft - 4;
            for (int i = values.length - 1; i >= 0 && i >= values.length - 4; i--) {
                int color;
                try {
                    color = ModernUIConfig.parseColor(values[i]);
                } catch (RuntimeException e) {
                    continue;
                }
                // checkerboard hint for transparency
                ShapeRenderer.roundRect(right - 8, cy - 4, right, cy + 4, 2, ShapeRenderer.alpha(0xFFFFFFFF, alpha));
                ShapeRenderer.roundRect(right - 8, cy - 4, right, cy + 4, 2,
                        ShapeRenderer.alpha(0xFF000000 | color, alpha * ((color >>> 24) / 255f)));
                right -= 10;
            }
        }
    }

    /**
     * A slider with an input box, for numbers.
     */
    private abstract class NumberOption extends InputOption {

        final double min;
        final double max;
        final double step;
        // the value being dragged, NaN if not dragging
        double dragValue = Double.NaN;
        final Animation thumbHover = new Animation(0, 150);
        float sliderLeft;
        float sliderRight;

        NumberOption(String key, double min, double max, double step) {
            super(key);
            this.min = min;
            this.max = max;
            this.step = step;
        }

        abstract double getValue();

        abstract void setValue(double value);

        abstract String format(double value);

        double snap(double value) {
            value = Math.max(min, Math.min(max, value));
            if (step > 0) {
                value = min + Math.round((value - min) / step) * step;
            }
            return Math.max(min, Math.min(max, value));
        }

        @Override
        int getBoxWidth(int w) {
            return 34;
        }

        @Override
        int getMaxLength() {
            return 8;
        }

        @Override
        String getValueText() {
            return format(Double.isNaN(dragValue) ? getValue() : dragValue);
        }

        @Override
        void setValueText(String text) {
            try {
                setValue(snap(Double.parseDouble(text.trim())));
            } catch (NumberFormatException ignored) {
            }
        }

        @Override
        void draw(int x, int y, int w, int mouseX, int mouseY, boolean hovered, float alpha) {
            super.draw(x, y, w, mouseX, mouseY, hovered, alpha);
            sliderRight = boxLeft - 8;
            sliderLeft = sliderRight - Math.min(100, w / 3f);
            float cy = y + getHeight() / 2f;
            double value = Double.isNaN(dragValue) ? getValue() : dragValue;
            float p = (float) ((value - min) / (max - min));
            p = Math.max(0, Math.min(p, 1));
            float thumbX = sliderLeft + (sliderRight - sliderLeft) * p;
            ShapeRenderer.roundRect(sliderLeft, cy - 1, sliderRight, cy + 1, 1, ShapeRenderer.alpha(0x50FFFFFF, alpha));
            ShapeRenderer.roundRect(sliderLeft, cy - 1, thumbX, cy + 1, 1, ShapeRenderer.alpha(THEME_COLOR, alpha));
            boolean thumbHovered = !Double.isNaN(dragValue) ||
                    (mouseX >= sliderLeft - 4 && mouseX < sliderRight + 4 && mouseY >= cy - 5 && mouseY < cy + 5);
            thumbHover.animateTo(thumbHovered ? 1 : 0);
            float r = 3.5f + thumbHover.get() * 1.0f;
            if (thumbHover.get() > 0) {
                ShapeRenderer.circle(thumbX, cy, r + 3, ShapeRenderer.alpha(THEME_COLOR, alpha * 0.25f *
                        thumbHover.get()));
            }
            ShapeRenderer.circle(thumbX, cy, r, ShapeRenderer.alpha(THEME_COLOR, alpha));
        }

        @Override
        boolean mouseClicked(int x, int y, int w, int mouseX, int mouseY) {
            if (mouseX >= sliderLeft - 4 && mouseX < sliderRight + 4) {
                commitFocusedExternal();
                mDragging = this;
                updateDrag(mouseX);
                return true;
            }
            return super.mouseClicked(x, y, w, mouseX, mouseY);
        }

        private void updateDrag(int mouseX) {
            float p = (mouseX - sliderLeft) / Math.max(sliderRight - sliderLeft, 1);
            dragValue = snap(min + (max - min) * Math.max(0, Math.min(p, 1)));
            field.setText(format(dragValue));
        }

        @Override
        void mouseDragged(int x, int w, int mouseX) {
            updateDrag(mouseX);
        }

        @Override
        void mouseReleased() {
            if (!Double.isNaN(dragValue)) {
                double value = dragValue;
                dragValue = Double.NaN;
                if (value != getValue()) {
                    setValue(value);
                    onValueChanged();
                }
                field.setText(getValueText());
            }
        }

        @Override
        boolean isFocusable() {
            // the slider is not focusable, only the box
            return mDragging != this;
        }
    }

    private void commitFocusedExternal() {
        commitFocused();
    }

    private final class IntOption extends NumberOption {

        final int defaultValue;
        final Supplier<Integer> getter;
        final Consumer<Integer> setter;

        IntOption(String key, int min, int max, int step, int defaultValue,
                  Supplier<Integer> getter, Consumer<Integer> setter) {
            super(key, min, max, step);
            this.defaultValue = defaultValue;
            this.getter = getter;
            this.setter = setter;
        }

        @Override
        boolean canReset() {
            return true;
        }

        @Override
        boolean isDefault() {
            return getter.get() == defaultValue;
        }

        @Override
        void resetToDefault() {
            dragValue = Double.NaN;
            setter.accept(defaultValue);
            if (field != null) {
                field.setText(getValueText());
                field.setCursorPositionZero();
            }
        }

        @Override
        double getValue() {
            return getter.get();
        }

        @Override
        void setValue(double value) {
            setter.accept((int) Math.round(value));
        }

        @Override
        String format(double value) {
            return Integer.toString((int) Math.round(value));
        }
    }

    private final class DoubleOption extends NumberOption {

        final double defaultValue;
        final DoubleSupplier getter;
        final DoubleConsumer setter;
        final int decimals;

        DoubleOption(String key, double min, double max, double step, int decimals, double defaultValue,
                     DoubleSupplier getter, DoubleConsumer setter) {
            super(key, min, max, step);
            this.defaultValue = defaultValue;
            this.getter = getter;
            this.setter = setter;
            this.decimals = decimals;
        }

        @Override
        boolean canReset() {
            return true;
        }

        @Override
        boolean isDefault() {
            return Math.abs(getter.getAsDouble() - defaultValue) < 1e-6;
        }

        @Override
        void resetToDefault() {
            dragValue = Double.NaN;
            setter.accept(defaultValue);
            if (field != null) {
                field.setText(getValueText());
                field.setCursorPositionZero();
            }
        }

        @Override
        double getValue() {
            return getter.getAsDouble();
        }

        @Override
        void setValue(double value) {
            setter.accept(value);
        }

        @Override
        String format(double value) {
            return String.format(Locale.ROOT, "%." + decimals + "f", value);
        }
    }

    /**
     * The music player page.
     */
    private final class MusicOption extends Option {

        MusicPanel panel;

        MusicOption() {
            super("modernui.center.tab.music");
        }

        @Override
        void init() {
            if (panel == null) {
                panel = new MusicPanel(fontRenderer);
            }
        }

        @Override
        int getHeight() {
            return panel != null ? panel.getHeight() : 200;
        }

        @Nullable
        @Override
        String getDescription() {
            return null;
        }

        @Override
        void draw(int x, int y, int w, int mouseX, int mouseY, boolean hovered, float alpha) {
            panel.draw(x, y, w, mouseX, mouseY, alpha);
        }

        @Override
        boolean mouseClicked(int x, int y, int w, int mouseX, int mouseY) {
            if (panel.mouseClicked(mouseX, mouseY)) {
                mDragging = this;
            }
            return false;
        }

        @Override
        void mouseDragged(int x, int w, int mouseX) {
            panel.mouseDragged(mouseX);
        }

        @Override
        void mouseReleased() {
            panel.mouseReleased();
        }
    }

    /**
     * A dropdown to choose a value of an enum.
     */
    private final class EnumOption<E extends Enum<E>> extends Option {

        static final int ITEM_HEIGHT = 14;

        final E[] values;
        final E defaultValue;
        final Supplier<E> getter;
        final Consumer<E> setter;
        final Function<E, String> namer;
        final Animation hover = new Animation(0, 250);
        final Animation boxHover = new Animation(0, 250);
        float boxLeft;
        float boxRight;
        float boxBottom;

        EnumOption(String key, E[] values, E defaultValue,
                   Supplier<E> getter, Consumer<E> setter, Function<E, String> namer) {
            super(key);
            this.values = values;
            this.defaultValue = defaultValue;
            this.getter = getter;
            this.setter = setter;
            this.namer = namer;
        }

        @Override
        boolean canReset() {
            return true;
        }

        @Override
        boolean isDefault() {
            return Objects.equals(getter.get(), defaultValue);
        }

        @Override
        void resetToDefault() {
            setter.accept(defaultValue);
        }

        @Override
        void draw(int x, int y, int w, int mouseX, int mouseY, boolean hovered, float alpha) {
            drawRowHover(x, y, w, hovered, hover, alpha);
            drawLabel(getLabel(), x, y, getHeight(), alpha);
            int boxWidth = Math.min(140, w / 2);
            boxRight = x + w;
            boxLeft = boxRight - boxWidth;
            float cy = y + getHeight() / 2f;
            boxBottom = cy + 6;
            boolean boxHovered = mouseX >= boxLeft && mouseX < boxRight && mouseY >= y && mouseY < y + getHeight();
            boxHover.animateTo(boxHovered || mPopup == this ? 1 : 0);
            ShapeRenderer.roundRect(boxLeft, cy - 6, boxRight, cy + 6, 2,
                    ShapeRenderer.alpha(ColorUtil.lerpColor(boxHover.get(), 0x40000000, HOVER_BACKGROUND), alpha));
            E value = getter.get();
            fontRenderer.drawString(value != null ? namer.apply(value) : "", boxLeft + 4, cy - 4,
                    ShapeRenderer.alpha(LABEL_COLOR, Math.max(alpha, 0.02f)), false);
            // the arrow
            String arrow = "▾";
            fontRenderer.drawString(arrow, boxRight - 4 - fontRenderer.getStringWidth(arrow), cy - 4,
                    ShapeRenderer.alpha(TAB_NORMAL, Math.max(alpha, 0.02f)), false);
        }

        @Override
        boolean mouseClicked(int x, int y, int w, int mouseX, int mouseY) {
            if (mouseX >= boxLeft && mouseX < boxRight) {
                playClickSound();
                mPopup = this;
                mPopupAnim.set(0);
                mPopupAnim.animateTo(1);
                return true;
            }
            return false;
        }

        private float popupTop() {
            float height = values.length * ITEM_HEIGHT + 4;
            float top = boxBottom + 2;
            if (top + height > CenterScreen.this.height - 4) {
                // open upwards
                top = boxBottom - 12 - 2 - height;
            }
            return Math.max(4, top);
        }

        void drawPopup(int mouseX, int mouseY, float alpha) {
            float top = popupTop();
            float bottom = top + values.length * ITEM_HEIGHT + 4;
            GlStateManager.pushMatrix();
            GlStateManager.translate(0, 0, 200);
            ShapeRenderer.roundRect(boxLeft, top, boxRight, bottom, 4, ShapeRenderer.alpha(0xFF303134, alpha));
            ShapeRenderer.roundRectStroke(boxLeft, top, boxRight, bottom, 4, 0.75f,
                    ShapeRenderer.alpha(0x40FFFFFF, alpha));
            E current = getter.get();
            for (int i = 0; i < values.length; i++) {
                float itemTop = top + 2 + i * ITEM_HEIGHT;
                boolean itemHovered = mouseX >= boxLeft && mouseX < boxRight &&
                        mouseY >= itemTop && mouseY < itemTop + ITEM_HEIGHT;
                if (itemHovered) {
                    ShapeRenderer.roundRect(boxLeft + 2, itemTop, boxRight - 2, itemTop + ITEM_HEIGHT, 2,
                            ShapeRenderer.alpha(0x30FFFFFF, alpha));
                }
                int color = values[i] == current ? THEME_COLOR : itemHovered ? TAB_SELECTED : LABEL_COLOR;
                fontRenderer.drawString(namer.apply(values[i]), boxLeft + 6, itemTop + 3,
                        ShapeRenderer.alpha(color, Math.max(alpha, 0.02f)), false);
            }
            GlStateManager.popMatrix();
        }

        void popupClicked(int mouseX, int mouseY) {
            float top = popupTop() + 2;
            if (mouseX >= boxLeft && mouseX < boxRight && mouseY >= top) {
                int index = (int) ((mouseY - top) / ITEM_HEIGHT);
                if (index >= 0 && index < values.length) {
                    playClickSound();
                    if (values[index] != getter.get()) {
                        setter.accept(values[index]);
                        onValueChanged();
                    }
                }
            }
        }

        /**
         * For self test: returns the center of the item in the popup.
         */
        float[] getItemCenterForTest(int index) {
            float top = popupTop() + 2 + index * ITEM_HEIGHT;
            return new float[]{(boxLeft + boxRight) / 2, top + ITEM_HEIGHT / 2f};
        }
    }

    /**
     * For self test: returns {rowLeft, rowTop, rowRight, rowBottom, sliderLeft, sliderRight, boxLeft, boxRight}
     * of the option at the given index in the selected tab, from the last frame.
     */
    public float[] getOptionBoundsForTest(int index) {
        Option option = mTabs.get(mSelectedTab).options.get(index);
        float[] b = {mContentLeft, option.lastY, mContentRight, option.lastY + option.getHeight(), 0, 0, 0, 0};
        if (option instanceof NumberOption) {
            b[4] = ((NumberOption) option).sliderLeft;
            b[5] = ((NumberOption) option).sliderRight;
        }
        if (option instanceof InputOption) {
            b[6] = ((InputOption) option).boxLeft;
            b[7] = ((InputOption) option).boxRight;
        }
        if (option instanceof EnumOption) {
            b[6] = ((EnumOption<?>) option).boxLeft;
            b[7] = ((EnumOption<?>) option).boxRight;
        }
        return b;
    }

    /**
     * For self test: the center of an item in the opened dropdown, or null.
     */
    @Nullable
    public float[] getPopupItemCenterForTest(int index) {
        return mPopup != null ? mPopup.getItemCenterForTest(index) : null;
    }

    /**
     * For self test: the music panel controls, or null.
     */
    @Nullable
    public float[] getMusicControlsForTest() {
        for (Option option : mTabs.get(mSelectedTab).options) {
            if (option instanceof MusicOption && ((MusicOption) option).panel != null) {
                return ((MusicOption) option).panel.getControlsForTest();
            }
        }
        return null;
    }

    /**
     * For self test.
     */
    public int getSelectedTab() {
        return mSelectedTab;
    }

    /**
     * For self test.
     */
    public void selectTabForTest(int index) {
        selectTab(index);
    }

    @Nonnull
    @Override
    public String toString() {
        return "CenterScreen{tab=" + mSelectedTab + "}";
    }
}
