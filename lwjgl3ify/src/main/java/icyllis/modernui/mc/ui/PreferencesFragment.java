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

package icyllis.modernui.mc.ui;

import icyllis.modernui.R;
import icyllis.modernui.animation.LayoutTransition;
import icyllis.modernui.animation.MotionEasingUtils;
import icyllis.modernui.animation.ObjectAnimator;
import icyllis.modernui.animation.ValueAnimator;
import icyllis.modernui.annotation.NonNull;
import icyllis.modernui.annotation.Nullable;
import icyllis.modernui.core.Context;
import icyllis.modernui.core.Core;
import icyllis.modernui.fragment.Fragment;
import icyllis.modernui.graphics.Color;
import icyllis.modernui.graphics.MathUtil;
import icyllis.modernui.graphics.drawable.BuiltinIconDrawable;
import icyllis.modernui.graphics.drawable.ColorDrawable;
import icyllis.modernui.graphics.drawable.RippleDrawable;
import icyllis.modernui.graphics.drawable.StateListDrawable;
import icyllis.modernui.graphics.text.FontFamily;
import icyllis.modernui.mc.ModernUI;
import icyllis.modernui.mc.ModernUIConfig;
import icyllis.modernui.mc.MuiModApi;
import icyllis.modernui.mc.UIManager;
import icyllis.modernui.mc.lwjgl3ify.ModernUIFrameworkConfig;
import icyllis.modernui.mc.lwjgl3ify.ui.FrameworkFonts;
import icyllis.modernui.mc.client.WindowModeHandler;
import icyllis.modernui.resources.TypedValue;
import icyllis.modernui.text.Editable;
import icyllis.modernui.text.InputFilter;
import icyllis.modernui.text.method.DigitsInputFilter;
import icyllis.modernui.util.ColorStateList;
import icyllis.modernui.util.DataSet;
import icyllis.modernui.util.StateSet;
import icyllis.modernui.view.ContextMenu;
import icyllis.modernui.view.Gravity;
import icyllis.modernui.view.LayoutInflater;
import icyllis.modernui.view.Menu;
import icyllis.modernui.view.MenuItem;
import icyllis.modernui.view.OneShotPreDrawListener;
import icyllis.modernui.view.View;
import icyllis.modernui.view.ViewGroup;
import icyllis.modernui.widget.AdapterView;
import icyllis.modernui.widget.ArrayAdapter;
import icyllis.modernui.widget.Button;
import icyllis.modernui.widget.Checkable;
import icyllis.modernui.widget.EditText;
import icyllis.modernui.widget.FrameLayout;
import icyllis.modernui.widget.LinearLayout;
import icyllis.modernui.widget.PagerAdapter;
import icyllis.modernui.widget.ScrollView;
import icyllis.modernui.widget.SeekBar;
import icyllis.modernui.widget.Spinner;
import icyllis.modernui.widget.Switch;
import icyllis.modernui.widget.TabLayout;
import icyllis.modernui.widget.TextView;
import icyllis.modernui.widget.Toast;
import icyllis.modernui.widget.ToggleButton;
import icyllis.modernui.widget.ViewPager;
import cpw.mods.fml.client.config.GuiConfig;
import cpw.mods.fml.client.config.IConfigElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.I18n;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.common.config.Configuration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;

import static icyllis.modernui.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static icyllis.modernui.view.ViewGroup.LayoutParams.WRAP_CONTENT;

/**
 * Upstream-style 5-tab Preferences fragment (Screen, View, Font, Extension, Text (MC))
 * with right-click Reset to Default context menus on every option.
 */
public class PreferencesFragment extends Fragment {

    private static final ModernUIConfig.Screen DEF_SCREEN = new ModernUIConfig.Screen();
    private static final ModernUIConfig.Tooltip DEF_TOOLTIP = new ModernUIConfig.Tooltip();
    private static final ModernUIConfig.General DEF_GENERAL = new ModernUIConfig.General();
    private static final ModernUIConfig.Text DEF_TEXT = new ModernUIConfig.Text();
    private static final ModernUIFrameworkConfig.ViewConfig DEF_VIEW = ModernUIFrameworkConfig.DEFAULT_VIEW;
    private static final ModernUIFrameworkConfig.TextEngineConfig DEF_TEXT_EX = ModernUIFrameworkConfig.DEFAULT_TEXT;

    public static final int ID_RESET_TO_DEFAULT = 0x7f000002;

    private volatile boolean mDirty;
    private ViewPager mPager;

    final Runnable mOnConfigChanged = () -> {
        mDirty = true;
        Core.postOnMainThread(ModernUIConfig::apply);
    };

    static void commitMain(@NonNull Runnable mutation, @Nullable Runnable onChanged) {
        Core.postOnMainThread(() -> {
            mutation.run();
            if (onChanged != null) {
                onChanged.run();
            } else {
                ModernUIConfig.apply();
            }
        });
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable DataSet savedInstanceState) {
        var context = requireContext();
        var base = new FrameLayout(context);
        var pager = mPager = new ViewPager(context) {
            @Override
            protected boolean canScroll(View v, boolean checkV, int dx, int x, int y) {
                if (checkV && v instanceof SeekBar) {
                    return true;
                }
                return super.canScroll(v, checkV, dx, x, y);
            }
        };
        {
            pager.setAdapter(new PreferencesAdapter());
            pager.setFocusableInTouchMode(true);
            pager.setKeyboardNavigationCluster(true);

            OneShotPreDrawListener.add(pager, () -> {
                var animator = ObjectAnimator.ofFloat(pager,
                        View.ROTATION_Y, pager.isLayoutRtl() ? -45 : 45, 0);
                animator.setInterpolator(MotionEasingUtils.MOTION_EASING_EMPHASIZED);
                animator.start();
            });

            var lp = new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT);
            lp.gravity = Gravity.CENTER_HORIZONTAL;
            lp.topMargin = base.dp(48);
            base.addView(pager, lp);
        }

        {
            var tabLayout = new TabLayout(context);
            var value = new TypedValue();
            var theme = context.getTheme();
            if (theme.resolveAttribute(R.ns, R.attr.colorSurfaceContainerLow, value, true)) {
                tabLayout.setBackground(theme.getResources().loadDrawable(value, null, theme));
            }
            tabLayout.setElevation(base.dp(3));
            tabLayout.setTabMode(TabLayout.MODE_AUTO);
            tabLayout.setTabGravity(TabLayout.GRAVITY_CENTER);
            tabLayout.setupWithViewPager(pager);

            var lp = new FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
            lp.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
            base.addView(tabLayout, lp);
            CenterFragment2.sTestViews.put("prefs:pager", pager);
        }

        return base;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mDirty) {
            mDirty = false;
            Core.postOnMainThread(() -> {
                ModernUIConfig.save();
                ModernUIFrameworkConfig.save();
                ModernUIConfig.apply();
                ModernUI.LOGGER.info(UIManager.MARKER, "Saved Modern UI config");
            });
        }
    }

    private class PreferencesAdapter extends PagerAdapter {

        @Override
        public int getCount() {
            return 5;
        }

        @NonNull
        @Override
        public Object instantiateItem(@NonNull ViewGroup container, int position) {
            final int dp20 = container.dp(20);
            final int maxWidth = container.dp(800) + dp20 + dp20;
            var context = container.getContext();
            var sv = new ClampingScrollView(context);
            sv.setChildMaxWidth(maxWidth);
            sv.setTag(position);
            ViewGroup layout = switch (position) {
                case 0 -> createPage1(context);
                case 1 -> createPage2(context);
                case 2 -> createPage3(context);
                case 3 -> createPage4(context);
                default -> createPage5(context);
            };
            layout.setPadding(dp20, 0, dp20, dp20);
            var params = new ScrollView.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER_HORIZONTAL);
            sv.addView(layout, params);
            container.addView(sv);
            return sv;
        }

        @Override
        public void destroyItem(@NonNull ViewGroup container, int position, @NonNull Object object) {
            container.removeView((View) object);
        }

        @Override
        public boolean isViewFromObject(@NonNull View view, @NonNull Object object) {
            return view == object;
        }

        @Override
        public int getItemPosition(@NonNull Object object) {
            if (object instanceof View v && v.getTag() instanceof Integer tag) {
                return tag;
            }
            return POSITION_NONE;
        }

        @Override
        public CharSequence getPageTitle(int position) {
            return I18n.format(switch (position) {
                case 0 -> "modernui.center.category.screen";
                case 1 -> "modernui.center.category.view";
                case 2 -> "modernui.center.category.font";
                case 3 -> "modernui.center.category.extension";
                default -> "modernui.center.category.text";
            });
        }
    }

    // ---- Page 1: Screen ----

    public LinearLayout createPage1(Context context) {
        var content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        var s = ModernUIConfig.SCREEN;

        var list = createCategoryList(content, null);

        list.addView(createGuiScaleOption(context));

        new BooleanOption(context, "modernui.config.screen.useNewGuiScale",
                () -> s.useNewGuiScale, v -> s.useNewGuiScale = v)
                .setDefaultValue(DEF_SCREEN.useNewGuiScale)
                .setOnChanged(mOnConfigChanged)
                .create(list);

        list.addView(createColorOpacityOption(context, "modernui.center.screen.backgroundOpacity",
                () -> s.backgroundColor, v -> s.backgroundColor = v, DEF_SCREEN.backgroundColor, mOnConfigChanged));

        list.addView(new StringListOption(context, "modernui.config.screen.backgroundColor",
                () -> s.backgroundColor, v -> s.backgroundColor = v, DEF_SCREEN.backgroundColor)
                .setOnChanged(mOnConfigChanged)
                .create(null));

        var durRow = new IntegerOption(context, "modernui.center.screen.backgroundDuration",
                () -> s.animationDuration, v -> s.animationDuration = v)
                .setRange(0, 800, 50)
                .setDefaultValue(DEF_SCREEN.animationDuration)
                .setOnChanged(mOnConfigChanged)
                .create(list, 3);
        CenterFragment2.sTestViews.put("modernui.config.screen.animationDuration", durRow.requireViewById(R.id.input));

        var blurRow = new BooleanOption(context, "modernui.center.screen.blurEffect",
                () -> s.blurEffect, v -> s.blurEffect = v)
                .setDefaultValue(DEF_SCREEN.blurEffect)
                .setOnChanged(mOnConfigChanged)
                .create(list);
        CenterFragment2.sTestViews.put("modernui.config.screen.blurEffect", blurRow.requireViewById(R.id.button1));

        new BooleanOption(context, "modernui.center.screen.blurWithBackground",
                () -> s.blurWithBackground, v -> s.blurWithBackground = v)
                .setDefaultValue(DEF_SCREEN.blurWithBackground)
                .setOnChanged(mOnConfigChanged)
                .create(list);

        var radRow = new IntegerOption(context, "modernui.center.screen.blurRadius",
                () -> s.blurRadius, v -> s.blurRadius = v)
                .setRange(2, 18, 1)
                .setDefaultValue(DEF_SCREEN.blurRadius)
                .setOnChanged(mOnConfigChanged)
                .create(list, 2);
        CenterFragment2.sTestViews.put("modernui.config.screen.blurRadius:slider", radRow.requireViewById(R.id.button2));

        list.addView(new StringListOption(context, "modernui.config.screen.blurBlacklist",
                () -> s.blurBlacklist, v -> s.blurBlacklist = v, DEF_SCREEN.blurBlacklist)
                .setOnChanged(mOnConfigChanged)
                .create(null));

        WindowModeHandler.WindowMode[] modes = WindowModeHandler.getSupportedModes();
        new DropDownOption<>(context, "modernui.center.screen.windowMode",
                modes,
                mode -> {
                    for (int i = 0; i < modes.length; i++) {
                        if (modes[i] == mode) {
                            return i;
                        }
                    }
                    return 0;
                },
                () -> s.windowMode != null ? s.windowMode : WindowModeHandler.WindowMode.NORMAL,
                v -> s.windowMode = v)
                .setDefaultValue(DEF_SCREEN.windowMode)
                .setOnChanged(mOnConfigChanged)
                .create(list);

        new IntegerOption(context, "modernui.center.screen.framerateInactive",
                () -> s.framerateInactive, v -> s.framerateInactive = v)
                .setRange(0, 255, 5)
                .setDefaultValue(DEF_SCREEN.framerateInactive)
                .setOnChanged(mOnConfigChanged)
                .create(list, 3);

        new IntegerOption(context, "modernui.center.screen.framerateMinimized",
                () -> s.framerateMinimized, v -> s.framerateMinimized = v)
                .setRange(0, 255, 5)
                .setDefaultValue(DEF_SCREEN.framerateMinimized)
                .setOnChanged(mOnConfigChanged)
                .create(list, 3);

        new FloatOption(context, "modernui.center.screen.masterVolumeInactive",
                () -> s.masterVolumeInactive, v -> s.masterVolumeInactive = v)
                .setRange(0.0, 1.0, 100)
                .setDefaultValue(DEF_SCREEN.masterVolumeInactive)
                .setOnChanged(mOnConfigChanged)
                .create(list, 4);

        new FloatOption(context, "modernui.center.screen.masterVolumeMinimized",
                () -> s.masterVolumeMinimized, v -> s.masterVolumeMinimized = v)
                .setRange(0.0, 1.0, 100)
                .setDefaultValue(DEF_SCREEN.masterVolumeMinimized)
                .setOnChanged(mOnConfigChanged)
                .create(list, 4);

        new BooleanOption(context, "modernui.center.screen.inventoryPause",
                () -> s.inventoryPause, v -> s.inventoryPause = v)
                .setDefaultValue(DEF_SCREEN.inventoryPause)
                .setOnChanged(mOnConfigChanged)
                .create(list);

        content.addView(list);
        return content;
    }

    // ---- Page 2: View & System ----

    public LinearLayout createPage2(Context context) {
        var content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        var v = ModernUIFrameworkConfig.VIEW;

        {
            var list = createCategoryList(content, null);

            new IntegerOption(context, "modernui.center.view.scrollbarSize",
                    () -> v.scrollbarSize, val -> v.scrollbarSize = val)
                    .setRange(0, 1024, 1).setDefaultValue(DEF_VIEW.scrollbarSize)
                    .setOnChanged(mOnConfigChanged).create(list, 4);
            new IntegerOption(context, "modernui.center.view.touchSlop",
                    () -> v.touchSlop, val -> v.touchSlop = val)
                    .setRange(0, 1024, 1).setDefaultValue(DEF_VIEW.touchSlop)
                    .setOnChanged(mOnConfigChanged).create(list, 4);
            new IntegerOption(context, "modernui.center.view.hoverSlop",
                    () -> v.hoverSlop, val -> v.hoverSlop = val)
                    .setRange(0, 1024, 1).setDefaultValue(DEF_VIEW.hoverSlop)
                    .setOnChanged(mOnConfigChanged).create(list, 4);
            new IntegerOption(context, "modernui.center.view.minScrollbarTouchTarget",
                    () -> v.minScrollbarTouchTarget, val -> v.minScrollbarTouchTarget = val)
                    .setRange(0, 1024, 1).setDefaultValue(DEF_VIEW.minScrollbarTouchTarget)
                    .setOnChanged(mOnConfigChanged).create(list, 4);
            new IntegerOption(context, "modernui.center.view.minimumFlingVelocity",
                    () -> v.minimumFlingVelocity, val -> v.minimumFlingVelocity = val)
                    .setRange(0, 32767, 1).setDefaultValue(DEF_VIEW.minimumFlingVelocity)
                    .setOnChanged(mOnConfigChanged).create(list, 5);
            new IntegerOption(context, "modernui.center.view.maximumFlingVelocity",
                    () -> v.maximumFlingVelocity, val -> v.maximumFlingVelocity = val)
                    .setRange(0, 32767, 1).setDefaultValue(DEF_VIEW.maximumFlingVelocity)
                    .setOnChanged(mOnConfigChanged).create(list, 5);
            new FloatOption(context, "modernui.center.view.scrollFriction",
                    () -> v.scrollFriction, val -> v.scrollFriction = val)
                    .setRange(0.001, 7.389, 1000).setDefaultValue(DEF_VIEW.scrollFriction)
                    .setOnChanged(mOnConfigChanged).create(list, 6);
            new IntegerOption(context, "modernui.center.view.overscrollDistance",
                    () -> v.overscrollDistance, val -> v.overscrollDistance = val)
                    .setRange(0, 1024, 1).setDefaultValue(DEF_VIEW.overscrollDistance)
                    .setOnChanged(mOnConfigChanged).create(list, 4);
            new IntegerOption(context, "modernui.center.view.overflingDistance",
                    () -> v.overflingDistance, val -> v.overflingDistance = val)
                    .setRange(0, 1024, 1).setDefaultValue(DEF_VIEW.overflingDistance)
                    .setOnChanged(mOnConfigChanged).create(list, 4);
            new FloatOption(context, "modernui.center.view.horizontalScrollFactor",
                    () -> v.horizontalScrollFactor, val -> v.horizontalScrollFactor = val)
                    .setRange(0, 1024, 10).setDefaultValue(DEF_VIEW.horizontalScrollFactor)
                    .setOnChanged(mOnConfigChanged).create(list, 6);
            new FloatOption(context, "modernui.center.view.verticalScrollFactor",
                    () -> v.verticalScrollFactor, val -> v.verticalScrollFactor = val)
                    .setRange(0, 1024, 10).setDefaultValue(DEF_VIEW.verticalScrollFactor)
                    .setOnChanged(mOnConfigChanged).create(list, 6);
            new IntegerOption(context, "modernui.center.view.hoverTooltipShowTimeout",
                    () -> v.hoverTooltipShowTimeout, val -> v.hoverTooltipShowTimeout = val)
                    .setRange(0, 1200, 1).setDefaultValue(DEF_VIEW.hoverTooltipShowTimeout)
                    .setOnChanged(mOnConfigChanged).create(list, 4);
            new IntegerOption(context, "modernui.center.view.hoverTooltipHideTimeout",
                    () -> v.hoverTooltipHideTimeout, val -> v.hoverTooltipHideTimeout = val)
                    .setRange(3000, 120000, 1).setDefaultValue(DEF_VIEW.hoverTooltipHideTimeout)
                    .setOnChanged(mOnConfigChanged).create(list, 6);
            new BooleanOption(context, "modernui.center.view.uiSounds",
                    () -> v.uiSounds, val -> v.uiSounds = val)
                    .setDefaultValue(DEF_VIEW.uiSounds)
                    .setOnChanged(mOnConfigChanged).create(list);

            content.addView(list);
        }

        {
            var list = createCategoryList(content, "modernui.center.category.system");

            list.addView(new StringListOption(context, "modernui.center.system.theme",
                    () -> v.theme, val -> v.theme = val, DEF_VIEW.theme)
                    .setOnChanged(mOnConfigChanged)
                    .create(null));

            new BooleanOption(context, "modernui.center.system.forceRtlLayout",
                    () -> v.forceRtl, val -> v.forceRtl = val)
                    .setDefaultValue(DEF_VIEW.forceRtl)
                    .setOnChanged(mOnConfigChanged).create(list);

            new FloatOption(context, "modernui.center.system.globalFontScale",
                    () -> v.fontScale, val -> v.fontScale = val)
                    .setRange(0.5, 2.0, 100).setDefaultValue(DEF_VIEW.fontScale)
                    .setOnChanged(mOnConfigChanged).create(list, 4);

            new FloatOption(context, "modernui.center.system.globalAnimationScale",
                    () -> (double) ValueAnimator.sDurationScale,
                    scale -> ValueAnimator.sDurationScale = scale.floatValue())
                    .setRange(0.1, 10.0, 100)
                    .setDefaultValue(1.0)
                    .create(list, 4);

            new BooleanOption(context, "modernui.config.general.nativeSettings",
                    () -> ModernUIConfig.GENERAL.nativeSettings,
                    val -> ModernUIConfig.GENERAL.nativeSettings = val)
                    .setDefaultValue(DEF_GENERAL.nativeSettings)
                    .setOnChanged(mOnConfigChanged).create(list);

            new BooleanOption(context, "modernui.center.system.developerMode",
                    () -> ModernUIFrameworkConfig.DEVELOPER.developerMode,
                    val -> ModernUIFrameworkConfig.DEVELOPER.developerMode = val)
                    .setDefaultValue(ModernUIFrameworkConfig.DEFAULT_DEVELOPER.developerMode)
                    .setOnChanged(mOnConfigChanged).create(list);

            var forgeConfigBtn = AdvancedOptionsFragment.createDebugButton(context,
                    I18n.format("modernui.center.advanced"));
            forgeConfigBtn.setOnClickListener(btn -> Core.postOnMainThread(() -> {
                Minecraft mc = Minecraft.getMinecraft();
                List<IConfigElement> elements = new ArrayList<>();
                Configuration clientCfg = ModernUIConfig.getConfiguration();
                if (clientCfg != null) {
                    for (String cat : clientCfg.getCategoryNames()) {
                        elements.add(new ConfigElement<>(clientCfg.getCategory(cat)));
                    }
                }
                Configuration fwCfg = ModernUIFrameworkConfig.getConfiguration();
                if (fwCfg != null) {
                    for (String cat : fwCfg.getCategoryNames()) {
                        elements.add(new ConfigElement<>(fwCfg.getCategory(cat)));
                    }
                }
                mc.displayGuiScreen(new GuiConfig(mc.currentScreen, elements, ModernUI.ID,
                        false, false, I18n.format("modernui.center.title")));
            }));
            list.addView(forgeConfigBtn);

            content.addView(list);
        }

        return content;
    }

    // ---- Page 3: Font ----

    public LinearLayout createPage3(Context context) {
        var content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        var transition = new LayoutTransition();
        transition.enableTransitionType(LayoutTransition.CHANGING);
        content.setLayoutTransition(transition);

        {
            var category = createCategoryList(content, null);

            final LinearLayout firstLine = new LinearLayout(context);
            firstLine.setOrientation(LinearLayout.HORIZONTAL);
            int dp6 = firstLine.dp(6);
            {
                TextView title = new TextView(context);
                title.setText(I18n.format("modernui.center.font.firstFont"));
                title.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
                title.setTextSize(14);
                var params = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, 1);
                params.gravity = Gravity.CENTER_VERTICAL;
                params.setMargins(dp6, 0, dp6, 0);
                firstLine.addView(title, params);
            }
            Runnable onFontChanged;
            {
                TextView value = new TextView(context);
                onFontChanged = () -> {
                    FontFamily first = FrameworkFonts.getFirstFontFamily();
                    if (first != null) {
                        value.setText(first.getFamilyName(value.getTextLocale()));
                    } else {
                        value.setText("NONE");
                    }
                };
                onFontChanged.run();
                value.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END);
                value.setTextSize(14);
                var params = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
                params.gravity = Gravity.CENTER_VERTICAL;
                params.setMargins(dp6, 0, dp6, 0);
                firstLine.addView(value, params);
            }

            var accordion = new PreferredFontAccordion(category, mOnConfigChanged, onFontChanged);
            firstLine.setOnClickListener(accordion);
            firstLine.setOnCreateContextMenuListener(accordion);
            TypedValue tvVal = new TypedValue();
            context.getTheme().resolveAttribute(R.ns, R.attr.colorControlHighlight, tvVal, true);
            firstLine.setBackground(new RippleDrawable(ColorStateList.valueOf(tvVal.data), null,
                    new ColorDrawable(~0)));
            firstLine.setMinimumHeight(firstLine.dp(36));
            applyTooltip(firstLine, "modernui.center.font.firstFont");
            category.addView(firstLine, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
            CenterFragment2.sTestViews.put("pref:font_accordion", firstLine);

            content.addView(category);
        }

        {
            var category = createCategoryList(content, null);
            var x = ModernUIConfig.TEXT;

            category.addView(new StringListOption(context, "modernui.center.font.fallbackFonts",
                    () -> x.fallbackFontFamilyList, v -> x.fallbackFontFamilyList = v, DEF_TEXT.fallbackFontFamilyList)
                    .setOnChanged(() -> {
                        mOnConfigChanged.run();
                        reloadDefaultTypeface(context, null);
                    })
                    .create(null));

            new BooleanOption(context, "modernui.center.font.colorEmoji",
                    () -> x.colorEmoji, v -> x.colorEmoji = v)
                    .setDefaultValue(DEF_TEXT.colorEmoji)
                    .setOnChanged(() -> {
                        mOnConfigChanged.run();
                        reloadDefaultTypeface(context, null);
                    })
                    .create(category);

            category.addView(new StringListOption(context, "modernui.center.font.fontRegistrationList",
                    () -> x.fontRegistrationList, v -> x.fontRegistrationList = v, DEF_TEXT.fontRegistrationList)
                    .setOnChanged(() -> {
                        mOnConfigChanged.run();
                        reloadDefaultTypeface(context, null);
                    })
                    .create(null));

            new BooleanOption(context, "modernui.center.font.linearMetrics",
                    () -> ModernUIFrameworkConfig.VIEW.linearMetrics,
                    v -> ModernUIFrameworkConfig.VIEW.linearMetrics = v)
                    .setDefaultValue(DEF_VIEW.linearMetrics)
                    .setOnChanged(mOnConfigChanged)
                    .create(category);

            content.addView(category);
        }

        return content;
    }

    // ---- Page 4: Extension & Tooltip ----

    public LinearLayout createPage4(Context context) {
        var content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        var g = ModernUIConfig.GENERAL;
        var t = ModernUIConfig.TOOLTIP;

        final View[] tooltipCategories = new View[2];
        boolean curTooltipEnabled = t.enable;

        {
            var list = createCategoryList(content, null);

            new BooleanOption(context, "modernui.center.extension.ding",
                    () -> g.ding, v -> g.ding = v)
                    .setDefaultValue(DEF_GENERAL.ding)
                    .setOnChanged(mOnConfigChanged).create(list);

            new StringOption(context, "modernui.center.extension.dingSound",
                    () -> g.dingSound, v -> g.dingSound = v)
                    .setHint("entity.experience_orb.pickup")
                    .setDefaultValue(DEF_GENERAL.dingSound)
                    .setOnChanged(mOnConfigChanged).create(list);

            new FloatOption(context, "modernui.center.extension.dingVolume",
                    () -> g.dingVolume, v -> g.dingVolume = v)
                    .setRange(0.0, 1.0, 100)
                    .setDefaultValue(DEF_GENERAL.dingVolume)
                    .setOnChanged(mOnConfigChanged).create(list, 4);

            new BooleanOption(context, "key.modernui.zoom",
                    () -> g.zoom, v -> g.zoom = v)
                    .setDefaultValue(DEF_GENERAL.zoom)
                    .setOnChanged(mOnConfigChanged).create(list);

            new BooleanOption(context, "modernui.center.text.emojiShortcodes",
                    () -> g.emojiShortcodes, v -> g.emojiShortcodes = v)
                    .setDefaultValue(DEF_GENERAL.emojiShortcodes)
                    .setOnChanged(mOnConfigChanged).create(list);

            new BooleanOption(context, "modernui.center.extension.smoothScrolling",
                    () -> g.smoothScrolling, v -> g.smoothScrolling = v)
                    .setDefaultValue(DEF_GENERAL.smoothScrolling)
                    .setOnChanged(mOnConfigChanged).create(list);

            new BooleanOption(context, "modernui.center.text.enhancedTextField",
                    () -> g.textFieldUndo, v -> g.textFieldUndo = v)
                    .setDefaultValue(DEF_GENERAL.textFieldUndo)
                    .setOnChanged(mOnConfigChanged).create(list);

            new BooleanOption(context, "modernui.config.general.guiScaleSlider",
                    () -> g.guiScaleSlider, v -> g.guiScaleSlider = v)
                    .setDefaultValue(DEF_GENERAL.guiScaleSlider)
                    .setOnChanged(mOnConfigChanged).create(list);

            new BooleanOption(context, "modernui.center.extension.tooltip",
                    () -> t.enable,
                    checked -> {
                        t.enable = checked;
                        for (var v : tooltipCategories) {
                            ThemeControl.setViewAndChildrenEnabled(v, checked);
                        }
                    })
                    .setDefaultValue(DEF_TOOLTIP.enable)
                    .setOnChanged(mOnConfigChanged).create(list);

            content.addView(list);
        }

        content.addView(tooltipCategories[0] = createTooltipCategory(content));
        content.addView(tooltipCategories[1] = createTooltipBorderCategory(content));
        for (var v : tooltipCategories) {
            ThemeControl.setViewAndChildrenEnabled(v, curTooltipEnabled);
        }

        return content;
    }

    private LinearLayout createTooltipCategory(@NonNull ViewGroup page) {
        var context = page.getContext();
        var t = ModernUIConfig.TOOLTIP;
        var category = createCategoryList(page, "modernui.center.category.tooltip");

        new BooleanOption(context, "modernui.center.tooltip.centerTitle",
                () -> t.centerTitle, v -> t.centerTitle = v)
                .setDefaultValue(DEF_TOOLTIP.centerTitle)
                .setOnChanged(mOnConfigChanged).create(category);

        new BooleanOption(context, "modernui.center.tooltip.titleBreak",
                () -> t.titleBreak, v -> t.titleBreak = v)
                .setDefaultValue(DEF_TOOLTIP.titleBreak)
                .setOnChanged(mOnConfigChanged).create(category);

        new BooleanOption(context, "modernui.center.tooltip.exactPositioning",
                () -> t.exactPositioning, v -> t.exactPositioning = v)
                .setDefaultValue(DEF_TOOLTIP.exactPositioning)
                .setOnChanged(mOnConfigChanged).create(category);

        new BooleanOption(context, "modernui.config.tooltip.appleSkinIntegration",
                () -> t.appleSkinIntegration, v -> t.appleSkinIntegration = v)
                .setDefaultValue(DEF_TOOLTIP.appleSkinIntegration)
                .setOnChanged(mOnConfigChanged).create(category);

        new IntegerOption(context, "modernui.center.tooltip.arrowScrollFactor",
                () -> t.arrowScrollFactor, v -> t.arrowScrollFactor = v)
                .setRange(0, 180, 5)
                .setDefaultValue(DEF_TOOLTIP.arrowScrollFactor)
                .setOnChanged(mOnConfigChanged).create(category, 3);

        category.addView(createColorOpacityOption(context, "modernui.center.tooltip.backgroundOpacity",
                () -> t.colorFill, v -> t.colorFill = v, DEF_TOOLTIP.colorFill, mOnConfigChanged));

        category.addView(new StringListOption(context, "modernui.config.tooltip.colorFill",
                () -> t.colorFill, v -> t.colorFill = v, DEF_TOOLTIP.colorFill)
                .setOnChanged(mOnConfigChanged).create(null));

        return category;
    }

    private LinearLayout createTooltipBorderCategory(@NonNull ViewGroup page) {
        var context = page.getContext();
        var category = createCategoryList(page, null);
        var transition = new LayoutTransition();
        transition.enableTransitionType(LayoutTransition.CHANGING);
        category.setLayoutTransition(transition);

        final Button title = new ToggleButton(context, null, R.attr.borderlessButtonStyle);
        title.setText(I18n.format("modernui.center.tooltip.borderStyle"));
        title.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        var icon = new StateListDrawable();
        icon.addState(new int[]{R.attr.state_checked}, new BuiltinIconDrawable(
                context.getResources(), BuiltinIconDrawable.KEYBOARD_ARROW_UP));
        icon.addState(StateSet.WILD_CARD, new BuiltinIconDrawable(
                context.getResources(), BuiltinIconDrawable.KEYBOARD_ARROW_DOWN));
        icon.setTintList(title.getTextColors());
        title.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, icon, null);
        title.setOnClickListener(new TooltipBorderAccordion(category, mOnConfigChanged));
        applyTooltip(title, "modernui.center.tooltip.borderStyle");

        category.addView(title, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        CenterFragment2.sTestViews.put("pref:tooltip_accordion", title);
        return category;
    }

    // ---- Page 5: Text (MC) ----

    public LinearLayout createPage5(Context context) {
        var content = new LinearLayout(context);
        content.setOrientation(LinearLayout.VERTICAL);
        var x = ModernUIConfig.TEXT;
        var ex = ModernUIFrameworkConfig.TEXT;
        final View[] categories = new View[2];
        boolean curTextEnabled = x.enable;

        {
            var list = createCategoryList(content, null);
            new BooleanOption(context, "modernui.center.text.textEngine",
                    () -> x.enable,
                    checked -> {
                        x.enable = checked;
                        for (var v : categories) {
                            ThemeControl.setViewAndChildrenEnabled(v, checked);
                        }
                    })
                    .setDefaultValue(DEF_TEXT.enable)
                    .setOnChanged(mOnConfigChanged).create(list);
            content.addView(list);
        }

        {
            var layoutCat = createCategoryList(content, "modernui.center.category.textLayout");

            var behaviors = ModernUIConfig.DefaultFontBehavior.values();
            new DropDownOption<>(context, "modernui.center.text.defaultFontBehavior",
                    behaviors,
                    Enum::ordinal,
                    () -> x.defaultFontBehavior != null ? x.defaultFontBehavior : DEF_TEXT.defaultFontBehavior,
                    v -> x.defaultFontBehavior = v)
                    .setDefaultValue(DEF_TEXT.defaultFontBehavior)
                    .setOnChanged(mOnConfigChanged).create(layoutCat);

            layoutCat.addView(new StringListOption(context, "modernui.config.text.defaultFontRuleSet",
                    () -> x.defaultFontRuleSet, v -> x.defaultFontRuleSet = v, DEF_TEXT.defaultFontRuleSet)
                    .setOnChanged(mOnConfigChanged).create(null));

            var directions = ModernUIFrameworkConfig.TextDirectionOption.values();
            new DropDownOption<>(context, "modernui.center.text.textDirection",
                    directions,
                    Enum::ordinal,
                    () -> ex.textDirection != null ? ex.textDirection : DEF_TEXT_EX.textDirection,
                    v -> ex.textDirection = v)
                    .setDefaultValue(DEF_TEXT_EX.textDirection)
                    .setOnChanged(mOnConfigChanged).create(layoutCat);

            var lbStyles = ModernUIFrameworkConfig.LineBreakStyleOption.values();
            new DropDownOption<>(context, "modernui.center.text.lineBreakStyle",
                    lbStyles,
                    Enum::ordinal,
                    () -> ex.lineBreakStyle != null ? ex.lineBreakStyle : DEF_TEXT_EX.lineBreakStyle,
                    v -> ex.lineBreakStyle = v)
                    .setDefaultValue(DEF_TEXT_EX.lineBreakStyle)
                    .setOnChanged(mOnConfigChanged).create(layoutCat);

            var lwStyles = ModernUIFrameworkConfig.LineBreakWordStyleOption.values();
            new DropDownOption<>(context, "modernui.center.text.lineBreakWordStyle",
                    lwStyles,
                    Enum::ordinal,
                    () -> ex.lineBreakWordStyle != null ? ex.lineBreakWordStyle : DEF_TEXT_EX.lineBreakWordStyle,
                    v -> ex.lineBreakWordStyle = v)
                    .setDefaultValue(DEF_TEXT_EX.lineBreakWordStyle)
                    .setOnChanged(mOnConfigChanged).create(layoutCat);

            new FloatOption(context, "modernui.center.text.baseFontSize",
                    () -> x.baseFontSize, v -> x.baseFontSize = v)
                    .setRange(6.5, 9.5, 10).setDefaultValue(DEF_TEXT.baseFontSize)
                    .setOnChanged(mOnConfigChanged).create(layoutCat, 4);

            new IntegerOption(context, "modernui.center.text.cacheLifespan",
                    () -> x.cacheLifespan, v -> x.cacheLifespan = v)
                    .setRange(2, 15, 1).setDefaultValue(DEF_TEXT.cacheLifespan)
                    .setOnChanged(mOnConfigChanged).create(layoutCat, 2);

            categories[0] = layoutCat;
            content.addView(layoutCat);
        }

        {
            var renderCat = createCategoryList(content, "modernui.center.category.textRendering");

            new BooleanOption(context, "modernui.center.font.antiAliasing",
                    () -> x.antiAliasing, v -> x.antiAliasing = v)
                    .setDefaultValue(DEF_TEXT.antiAliasing)
                    .setOnChanged(mOnConfigChanged).create(renderCat);

            new BooleanOption(context, "modernui.config.text.autoHinting",
                    () -> x.autoHinting, v -> x.autoHinting = v)
                    .setDefaultValue(DEF_TEXT.autoHinting)
                    .setOnChanged(mOnConfigChanged).create(renderCat);

            new BooleanOption(context, "modernui.center.text.linearSampling",
                    () -> ex.linearSamplingA8Atlas, v -> ex.linearSamplingA8Atlas = v)
                    .setDefaultValue(DEF_TEXT_EX.linearSamplingA8Atlas)
                    .setOnChanged(mOnConfigChanged).create(renderCat);

            new BooleanOption(context, "modernui.center.text.fixedResolution",
                    () -> ex.fixedResolution, v -> ex.fixedResolution = v)
                    .setDefaultValue(DEF_TEXT_EX.fixedResolution)
                    .setOnChanged(mOnConfigChanged).create(renderCat);

            new BooleanOption(context, "modernui.center.text.computeDeviceFontSize",
                    () -> x.computeDeviceFontSize, v -> x.computeDeviceFontSize = v)
                    .setDefaultValue(DEF_TEXT.computeDeviceFontSize)
                    .setOnChanged(mOnConfigChanged).create(renderCat);

            new BooleanOption(context, "modernui.center.text.allowSdfTextIn2D",
                    () -> ex.allowSdfTextIn2D, v -> ex.allowSdfTextIn2D = v)
                    .setDefaultValue(DEF_TEXT_EX.allowSdfTextIn2D)
                    .setOnChanged(mOnConfigChanged).create(renderCat);

            new BooleanOption(context, "modernui.center.text.useTextShadersInWorld",
                    () -> ex.useTextShadersInWorld, v -> ex.useTextShadersInWorld = v)
                    .setDefaultValue(DEF_TEXT_EX.useTextShadersInWorld)
                    .setOnChanged(mOnConfigChanged).create(renderCat);

            new IntegerOption(context, "modernui.center.text.minPixelDensityForSdf",
                    () -> ex.minPixelDensityForSdf, v -> ex.minPixelDensityForSdf = v)
                    .setRange(2, 8, 1).setDefaultValue(DEF_TEXT_EX.minPixelDensityForSdf)
                    .setOnChanged(mOnConfigChanged).create(renderCat, 2);

            new BooleanOption(context, "modernui.center.text.allowShadow",
                    () -> x.allowShadow, v -> x.allowShadow = v)
                    .setDefaultValue(DEF_TEXT.allowShadow)
                    .setOnChanged(mOnConfigChanged).create(renderCat);

            new FloatOption(context, "modernui.center.text.shadowOffset",
                    () -> x.shadowOffset, v -> x.shadowOffset = v)
                    .setRange(0.2, 2.0, 10).setDefaultValue(DEF_TEXT.shadowOffset)
                    .setOnChanged(mOnConfigChanged).create(renderCat, 4);

            new FloatOption(context, "modernui.center.text.baselineShift",
                    () -> x.baselineShift, v -> x.baselineShift = v)
                    .setRange(4.0, 10.0, 10).setDefaultValue(DEF_TEXT.baselineShift)
                    .setOnChanged(mOnConfigChanged).create(renderCat, 4);

            new FloatOption(context, "modernui.center.text.bitmapOffset",
                    () -> x.bitmapOffset, v -> x.bitmapOffset = v)
                    .setRange(-2.0, 2.0, 20).setDefaultValue(DEF_TEXT.bitmapOffset)
                    .setOnChanged(mOnConfigChanged).create(renderCat, 5);

            new FloatOption(context, "modernui.center.text.outlineOffset",
                    () -> ex.outlineOffset, v -> ex.outlineOffset = v)
                    .setRange(0.2, 2.0, 10).setDefaultValue(DEF_TEXT_EX.outlineOffset)
                    .setOnChanged(mOnConfigChanged).create(renderCat, 4);

            categories[1] = renderCat;
            content.addView(renderCat);
        }

        for (var v : categories) {
            ThemeControl.setViewAndChildrenEnabled(v, curTextEnabled);
        }
        return content;
    }

    // ---- Shared UI Builders ----

    @NonNull
    public static LinearLayout createCategoryList(@NonNull ViewGroup page, @Nullable String name) {
        var context = page.getContext();
        var layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setClipToPadding(false);

        final int dp6 = layout.dp(6);
        TypedValue value = new TypedValue();
        if (name != null) {
            var title = new TextView(context);
            title.setId(R.id.title);
            title.setText(I18n.format(name));
            title.setTextSize(16);
            if (context.getTheme().resolveAttribute(R.ns, R.attr.colorPrimary, value, true)) {
                title.setTextColor(context.getResources().loadColorStateList(value, null, context.getTheme()));
            }
            var params = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
            params.gravity = Gravity.START;
            params.setMargins(0, page.getChildCount() == 0 ? dp6 : layout.dp(18), 0, 0);
            page.addView(title, params);
        }
        ThemeControl.makeOutlinedCard(context, layout, value);

        var params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.setMargins(0, dp6, 0, dp6);
        layout.setLayoutParams(params);
        return layout;
    }

    public static LinearLayout createSwitchLayout(Context context, String name) {
        var layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setHorizontalGravity(Gravity.START);

        final int dp6 = layout.dp(6);
        var title = new TextView(context);
        title.setText(I18n.format(name));
        title.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        title.setTextSize(14);
        var tp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, 1);
        tp.gravity = Gravity.CENTER_VERTICAL;
        layout.addView(title, tp);

        var button = new Switch(context);
        button.setId(R.id.button1);
        var bp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
        bp.gravity = Gravity.CENTER_VERTICAL;
        layout.addView(button, bp);

        var params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.gravity = Gravity.CENTER;
        params.setMargins(dp6, 0, dp6, 0);
        layout.setLayoutParams(params);

        applyTooltip(layout, name);
        layout.setMinimumHeight(layout.dp(44));
        return layout;
    }

    static void applyTooltip(@NonNull View target, @NonNull String key) {
        String tooltip = key + ".tooltip";
        if (StatCollector.canTranslate(tooltip)) {
            target.setTooltipText(I18n.format(tooltip).replace("\\n", "\n"));
        }
    }

    @NonNull
    public static MenuItem addResetToDefaultMenuItem(@NonNull Menu menu) {
        return menu.add(Menu.NONE, ID_RESET_TO_DEFAULT, Menu.CATEGORY_ALTERNATIVE,
                I18n.format("gui.modernui.resetToDefault"));
    }

    @NonNull
    public static LinearLayout createInputBox(Context context, String name) {
        var layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setHorizontalGravity(Gravity.START);

        final int dp6 = layout.dp(6);
        var title = new TextView(context);
        title.setText(I18n.format(name));
        title.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        title.setTextSize(14);
        var tp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, 1);
        tp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        layout.addView(title, tp);

        var input = new EditText(context, null, R.attr.editTextOutlinedStyle);
        input.setId(R.id.input);
        input.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END);
        var ip = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
        ip.gravity = Gravity.CENTER_VERTICAL;
        layout.addView(input, ip);

        var params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.gravity = Gravity.CENTER;
        params.setMargins(dp6, 0, dp6, 0);
        layout.setLayoutParams(params);

        applyTooltip(layout, name);
        layout.setMinimumHeight(layout.dp(44));
        return layout;
    }

    @NonNull
    private static SeekBar addSliderToLayout(@NonNull LinearLayout layout, boolean discrete) {
        var slider = new SeekBar(layout.getContext(), null, null,
                discrete ? R.style.Widget_Material3_SeekBar_Discrete_Slider : R.style.Widget_Material3_SeekBar_Slider);
        slider.setId(R.id.button2);
        slider.setUserAnimationEnabled(true);
        var params = new LinearLayout.LayoutParams(slider.dp(200), WRAP_CONTENT);
        int dp8 = slider.dp(8);
        params.setMargins(dp8, 0, dp8, 0);
        params.gravity = Gravity.CENTER_VERTICAL;
        layout.addView(slider, 1, params);
        return slider;
    }

    private static LinearLayout createGuiScaleOption(Context context) {
        var layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.HORIZONTAL);
        layout.setHorizontalGravity(Gravity.START);

        final int dp6 = layout.dp(6);
        var title = new TextView(context);
        title.setText(ThemeControl.stripFormattingCodes(I18n.format("options.guiScale")));
        title.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
        title.setTextSize(14);
        var tp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, 1);
        tp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
        layout.addView(title, tp);

        var hint = new TextView(context);
        hint.setTextAppearance(R.attr.textAppearanceLabelMedium);
        var value = new TypedValue();
        if (context.getTheme().resolveAttribute(R.ns, R.attr.colorError, value, true)) {
            hint.setTextColor(context.getResources().loadColorStateList(value, null, context.getTheme()));
        }
        var hp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
        hp.gravity = Gravity.CENTER_VERTICAL;
        hp.setMargins(dp6, 0, dp6, 0);
        layout.addView(hint, hp);

        var spinner = new Spinner(context);
        List<GuiScaleItem> values = new ArrayList<>();
        for (int i = 0; i <= MuiModApi.MAX_GUI_SCALE; i++) {
            values.add(new GuiScaleItem(i));
        }
        spinner.setAdapter(new ArrayAdapter<>(context, values));
        int curValue = MathUtil.clamp(Minecraft.getMinecraft().gameSettings.guiScale, 0, MuiModApi.MAX_GUI_SCALE);
        spinner.setSelection(curValue);
        spinner.setOnItemSelectedListener((parent, view, position, id) -> {
            int newValue = position;
            Core.postOnMainThread(() -> {
                Minecraft mc = Minecraft.getMinecraft();
                if (mc.gameSettings.guiScale != newValue) {
                    mc.gameSettings.guiScale = newValue;
                    mc.gameSettings.saveOptions();
                    if (mc.currentScreen != null) {
                        var sr = new net.minecraft.client.gui.ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
                        mc.currentScreen.setWorldAndResolution(mc, sr.getScaledWidth(), sr.getScaledHeight());
                    }
                }
            });
            hint.setText(guiScaleToHintText(newValue));
        });
        hint.setText(guiScaleToHintText(curValue));

        var sp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
        sp.gravity = Gravity.CENTER_VERTICAL;
        layout.addView(spinner, sp);

        var params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
        params.gravity = Gravity.CENTER;
        params.setMargins(dp6, 0, dp6, 0);
        layout.setMinimumHeight(layout.dp(44));
        layout.setLayoutParams(params);
        applyTooltip(layout, "modernui.center.screen.guiScale");
        return layout;
    }

    private record GuiScaleItem(int scale) {
        @Override
        public String toString() {
            if (scale == 0) {
                int r = MuiModApi.calcGuiScales();
                int auto = (r >> 4) & 0xF;
                return I18n.format("options.guiScale.auto") + " (" + auto + "x)";
            }
            return (scale * 50) + "% (" + scale + "x)";
        }
    }

    private static CharSequence guiScaleToHintText(int value) {
        if (value != 0) {
            int max = icyllis.modernui.mc.client.GuiScaleSlider.computeMaxScale(Minecraft.getMinecraft());
            if (value > max) {
                return I18n.format("gui.modernui.current_s", (max * 50) + "% (" + max + "x)");
            }
        }
        return "";
    }

    public static double getFirstAlphaValue(String[] colors) {
        if (colors != null && colors.length > 0) {
            try {
                int color = Color.parseColor(colors[0]);
                return (color >>> 24) / 255.0;
            } catch (IllegalArgumentException ignored) {
            }
        }
        return 1.0;
    }

    @NonNull
    public static LinearLayout createColorOpacityOption(Context context, String name,
                                                        Supplier<String[]> getter,
                                                        Consumer<String[]> setter,
                                                        String[] defaultColors,
                                                        Runnable onChanged) {
        Supplier<Double> alphaGetter = () -> getFirstAlphaValue(getter.get());
        Consumer<Double> alphaSetter = d -> {
            int alpha = (int) (d.floatValue() * 255.0f + 0.5f);
            String[] oldArr = getter.get();
            List<String> newList = new ArrayList<>(Arrays.asList(oldArr));
            if (newList.isEmpty()) {
                newList.add("#FF000000");
            }
            for (int i = 0; i < newList.size(); i++) {
                try {
                    int color = Color.parseColor(newList.get(i));
                    color = (color & 0xFFFFFF) | (alpha << 24);
                    newList.set(i, String.format(Locale.ROOT, "#%08X", color));
                } catch (IllegalArgumentException ignored) {
                }
            }
            setter.accept(newList.toArray(new String[0]));
        };
        return new FloatOption(context, name, alphaGetter, alphaSetter)
                .setRange(0.0, 1.0, 100)
                .setDefaultValue(getFirstAlphaValue(defaultColors))
                .setOnChanged(onChanged)
                .create(null, 4);
    }

    // ---- Option Widgets with ContextMenu Reset to Default ----

    public static class BooleanOption implements
            Checkable.OnCheckedChangeListener,
            View.OnCreateContextMenuListener,
            MenuItem.OnMenuItemClickListener {

        protected final LinearLayout layout;
        protected final Switch button;
        protected final Supplier<Boolean> getter;
        protected final Consumer<Boolean> setter;
        @Nullable
        protected Runnable onChanged;
        protected boolean hasDefaultValue;
        protected boolean defaultValue;

        public BooleanOption(Context context, String name,
                             Supplier<Boolean> getter, Consumer<Boolean> setter) {
            layout = createSwitchLayout(context, name);
            button = layout.requireViewById(R.id.button1);
            this.getter = getter;
            this.setter = setter;
        }

        public BooleanOption setDefaultValue(boolean defaultValue) {
            this.hasDefaultValue = true;
            this.defaultValue = defaultValue;
            return this;
        }

        public BooleanOption setOnChanged(Runnable onChanged) {
            this.onChanged = onChanged;
            return this;
        }

        @NonNull
        public LinearLayout create(@Nullable ViewGroup parent) {
            button.setChecked(getter.get());
            button.setOnCheckedChangeListener(this);
            if (hasDefaultValue) {
                layout.setOnCreateContextMenuListener(this);
            }
            if (parent != null) {
                parent.addView(layout);
            }
            return layout;
        }

        @Override
        public void onCheckedChanged(View buttonView, boolean isChecked) {
            setter.accept(isChecked);
            if (onChanged != null) {
                onChanged.run();
            }
        }

        @Override
        public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
            addResetToDefaultMenuItem(menu)
                    .setEnabled(button.isChecked() != defaultValue)
                    .setOnMenuItemClickListener(this);
        }

        @Override
        public boolean onMenuItemClick(@NonNull MenuItem item) {
            if (item.getItemId() == ID_RESET_TO_DEFAULT) {
                button.setChecked(defaultValue);
                return true;
            }
            return false;
        }
    }

    public static class IntegerOption implements
            View.OnFocusChangeListener,
            SeekBar.OnSeekBarChangeListener,
            View.OnCreateContextMenuListener,
            MenuItem.OnMenuItemClickListener {

        protected final LinearLayout layout;
        protected final EditText input;
        protected final Supplier<Integer> getter;
        protected final Consumer<Integer> setter;
        @Nullable
        protected Runnable onChanged;
        @Nullable
        protected SeekBar slider;
        protected int minValue = Integer.MIN_VALUE;
        protected int maxValue = Integer.MAX_VALUE;
        protected int stepSize = 1;
        protected boolean hasDefaultValue;
        protected int defaultValue;

        public IntegerOption(Context context, String name,
                             Supplier<Integer> getter, Consumer<Integer> setter) {
            layout = createInputBox(context, name);
            input = layout.requireViewById(R.id.input);
            this.getter = getter;
            this.setter = setter;
        }

        public IntegerOption setRange(int minValue, int maxValue, int stepSize) {
            this.minValue = minValue;
            this.maxValue = maxValue;
            this.stepSize = stepSize;
            return this;
        }

        public IntegerOption setDefaultValue(int defaultValue) {
            this.hasDefaultValue = true;
            this.defaultValue = defaultValue;
            return this;
        }

        public IntegerOption setOnChanged(Runnable onChanged) {
            this.onChanged = onChanged;
            return this;
        }

        @NonNull
        public LinearLayout create(@Nullable ViewGroup parent, int maxLength) {
            int curValue = getter.get();
            int steps = (maxValue - minValue) / stepSize;
            if (steps > 0 && steps <= 200) {
                slider = addSliderToLayout(layout, steps <= 10);
                slider.setMax(steps);
                slider.setProgress(MathUtil.clamp((curValue - minValue) / stepSize, 0, steps));
                slider.setOnSeekBarChangeListener(this);
            }
            InputFilter digitsFilter = DigitsInputFilter.getInstance((Locale) null);
            if (maxLength > 0) {
                input.setFilters(digitsFilter, new InputFilter.LengthFilter(maxLength));
            } else {
                input.setFilters(digitsFilter);
            }
            input.setText(Integer.toString(curValue));
            input.setOnFocusChangeListener(this);
            input.setMinWidth(slider != null ? slider.dp(60) : input.dp(80));
            if (hasDefaultValue) {
                layout.setOnCreateContextMenuListener(this);
            }
            if (parent != null) {
                parent.addView(layout);
            }
            return layout;
        }

        @Override
        public void onFocusChange(View view, boolean hasFocus) {
            if (!hasFocus) {
                int newValue;
                try {
                    newValue = MathUtil.clamp(Integer.parseInt(input.getText().toString()), minValue, maxValue);
                } catch (NumberFormatException e) {
                    newValue = hasDefaultValue ? defaultValue : minValue;
                }
                replaceText(input, Integer.toString(newValue));
                if (newValue != getter.get()) {
                    setter.accept(newValue);
                    if (slider != null) {
                        slider.setProgress((newValue - minValue) / stepSize, true);
                    }
                    if (onChanged != null) {
                        onChanged.run();
                    }
                }
            }
        }

        @Override
        public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
            replaceText(input, Integer.toString(seekBar.getProgress() * stepSize + minValue));
        }

        @Override
        public void onStopTrackingTouch(SeekBar seekBar) {
            int newValue = seekBar.getProgress() * stepSize + minValue;
            if (newValue != getter.get()) {
                setter.accept(newValue);
                replaceText(input, Integer.toString(newValue));
                if (onChanged != null) {
                    onChanged.run();
                }
            }
        }

        @Override
        public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
            boolean canReset = getter.get() != defaultValue;
            addResetToDefaultMenuItem(menu)
                    .setEnabled(canReset)
                    .setOnMenuItemClickListener(this);
        }

        @Override
        public boolean onMenuItemClick(@NonNull MenuItem item) {
            if (item.getItemId() == ID_RESET_TO_DEFAULT) {
                replaceText(input, Integer.toString(defaultValue));
                setter.accept(defaultValue);
                if (slider != null) {
                    slider.setProgress((defaultValue - minValue) / stepSize, true);
                }
                if (onChanged != null) {
                    onChanged.run();
                }
                return true;
            }
            return false;
        }
    }

    public static class FloatOption implements
            View.OnFocusChangeListener,
            SeekBar.OnSeekBarChangeListener,
            View.OnCreateContextMenuListener,
            MenuItem.OnMenuItemClickListener {

        protected final LinearLayout layout;
        protected final EditText input;
        protected final Supplier<Double> getter;
        protected final Consumer<Double> setter;
        @Nullable
        protected Runnable onChanged;
        @Nullable
        protected SeekBar slider;
        protected double minValue = Double.NEGATIVE_INFINITY;
        protected double maxValue = Double.POSITIVE_INFINITY;
        protected double denominator = Double.NaN;
        protected double defaultValue = Double.NaN;

        public FloatOption(Context context, String name,
                           Supplier<Double> getter, Consumer<Double> setter) {
            layout = createInputBox(context, name);
            input = layout.requireViewById(R.id.input);
            this.getter = getter;
            this.setter = setter;
        }

        public FloatOption setRange(double minValue, double maxValue, double denominator) {
            this.minValue = minValue;
            this.maxValue = maxValue;
            this.denominator = denominator;
            return this;
        }

        public FloatOption setDefaultValue(double defaultValue) {
            this.defaultValue = defaultValue;
            return this;
        }

        public FloatOption setOnChanged(Runnable onChanged) {
            this.onChanged = onChanged;
            return this;
        }

        @NonNull
        public LinearLayout create(@Nullable ViewGroup parent, int maxLength) {
            double curValue = getter.get();
            if (!Double.isNaN(denominator)) {
                int steps = (int) Math.round((maxValue - minValue) * denominator);
                if (steps > 0 && steps <= 200) {
                    slider = addSliderToLayout(layout, steps <= 10);
                    slider.setMax(steps);
                    int curProgress = MathUtil.clamp((int) Math.round((curValue - minValue) * denominator), 0, steps);
                    slider.setProgress(curProgress);
                    slider.setOnSeekBarChangeListener(this);
                }
            }
            InputFilter digitsFilter = DigitsInputFilter.getInstance(null, minValue < 0, true);
            if (maxLength > 0) {
                input.setFilters(digitsFilter, new InputFilter.LengthFilter(maxLength));
            } else {
                input.setFilters(digitsFilter);
            }
            input.setText(floatValueToString(curValue, denominator));
            input.setOnFocusChangeListener(this);
            input.setMinWidth(slider != null ? slider.dp(60) : input.dp(80));
            if (!Double.isNaN(defaultValue)) {
                if (!Double.isNaN(denominator)) {
                    defaultValue = Math.round(defaultValue * denominator) / denominator;
                }
                layout.setOnCreateContextMenuListener(this);
            }
            if (parent != null) {
                parent.addView(layout);
            }
            return layout;
        }

        @Override
        public void onFocusChange(View view, boolean hasFocus) {
            if (!hasFocus) {
                double newValue;
                try {
                    newValue = MathUtil.clamp(Double.parseDouble(input.getText().toString()), minValue, maxValue);
                } catch (NumberFormatException e) {
                    newValue = Double.isNaN(defaultValue) ? minValue : defaultValue;
                }
                replaceText(input, floatValueToString(newValue, denominator));
                if (newValue != getter.get()) {
                    setter.accept(newValue);
                    if (slider != null) {
                        slider.setProgress((int) Math.round((newValue - minValue) * denominator), true);
                    }
                    if (onChanged != null) {
                        onChanged.run();
                    }
                }
            }
        }

        @Override
        public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
            double newValue = seekBar.getProgress() / denominator + minValue;
            replaceText(input, floatValueToString(newValue, denominator));
        }

        @Override
        public void onStopTrackingTouch(SeekBar seekBar) {
            double newValue = seekBar.getProgress() / denominator + minValue;
            if (newValue != getter.get()) {
                setter.accept(newValue);
                replaceText(input, floatValueToString(newValue, denominator));
                if (onChanged != null) {
                    onChanged.run();
                }
            }
        }

        @Override
        public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
            boolean canReset = Math.abs(getter.get() - defaultValue) > 1e-6;
            addResetToDefaultMenuItem(menu)
                    .setEnabled(canReset)
                    .setOnMenuItemClickListener(this);
        }

        @Override
        public boolean onMenuItemClick(@NonNull MenuItem item) {
            if (item.getItemId() == ID_RESET_TO_DEFAULT) {
                replaceText(input, floatValueToString(defaultValue, denominator));
                setter.accept(defaultValue);
                if (slider != null) {
                    slider.setProgress((int) Math.round((defaultValue - minValue) * denominator), true);
                }
                if (onChanged != null) {
                    onChanged.run();
                }
                return true;
            }
            return false;
        }

        private static String floatValueToString(double value, double denominator) {
            if (Double.isNaN(denominator)) {
                return Double.toString(value);
            }
            return Double.toString(Math.round(value * denominator) / denominator);
        }
    }

    public static class StringOption implements
            View.OnFocusChangeListener,
            View.OnCreateContextMenuListener,
            MenuItem.OnMenuItemClickListener {

        protected final LinearLayout layout;
        protected final EditText input;
        protected final Supplier<String> getter;
        protected final Consumer<String> setter;
        @Nullable
        protected Runnable onChanged;
        @Nullable
        protected String defaultValue;
        @Nullable
        protected String hint;

        public StringOption(Context context, String name,
                            Supplier<String> getter, Consumer<String> setter) {
            layout = createInputBox(context, name);
            input = layout.requireViewById(R.id.input);
            this.getter = getter;
            this.setter = setter;
        }

        public StringOption setHint(@Nullable String hint) {
            this.hint = hint;
            return this;
        }

        public StringOption setDefaultValue(@Nullable String defaultValue) {
            this.defaultValue = defaultValue;
            return this;
        }

        public StringOption setOnChanged(Runnable onChanged) {
            this.onChanged = onChanged;
            return this;
        }

        @NonNull
        public LinearLayout create(@Nullable ViewGroup parent) {
            String cur = getter.get();
            input.setText(cur != null ? cur : "");
            if (hint != null) {
                input.setHint(hint);
            }
            input.setSingleLine(true);
            input.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            input.setMinWidth(input.dp(180));
            input.setOnFocusChangeListener(this);
            if (defaultValue != null) {
                layout.setOnCreateContextMenuListener(this);
            }
            if (parent != null) {
                parent.addView(layout);
            }
            return layout;
        }

        @Override
        public void onFocusChange(View view, boolean hasFocus) {
            if (!hasFocus) {
                String newValue = input.getText().toString().trim();
                String cur = getter.get();
                if (!Objects.equals(newValue, cur != null ? cur : "")) {
                    setter.accept(newValue);
                    if (onChanged != null) {
                        onChanged.run();
                    }
                }
            }
        }

        @Override
        public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
            String cur = getter.get();
            boolean canReset = !Objects.equals(cur != null ? cur : "", defaultValue);
            addResetToDefaultMenuItem(menu)
                    .setEnabled(canReset)
                    .setOnMenuItemClickListener(this);
        }

        @Override
        public boolean onMenuItemClick(@NonNull MenuItem item) {
            if (item.getItemId() == ID_RESET_TO_DEFAULT && defaultValue != null) {
                replaceText(input, defaultValue);
                setter.accept(defaultValue);
                if (onChanged != null) {
                    onChanged.run();
                }
                return true;
            }
            return false;
        }
    }

    public static class DropDownOption<E> implements
            AdapterView.OnItemSelectedListener,
            View.OnCreateContextMenuListener,
            MenuItem.OnMenuItemClickListener {

        protected final LinearLayout layout;
        protected final Spinner spinner;
        protected final E[] values;
        protected final ToIntFunction<E> toIndex;
        protected final Supplier<E> getter;
        protected final Consumer<E> setter;
        @Nullable
        protected Runnable onChanged;
        protected E defaultValue;

        public DropDownOption(Context context, String name, E[] values,
                              ToIntFunction<E> toIndex,
                              Supplier<E> getter, Consumer<E> setter) {
            var option = new LinearLayout(context);
            option.setOrientation(LinearLayout.HORIZONTAL);
            option.setHorizontalGravity(Gravity.START);

            final int dp6 = option.dp(6);
            var title = new TextView(context);
            title.setText(I18n.format(name));
            title.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            title.setTextSize(14);
            applyTooltip(option, name);
            var tp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT, 1);
            tp.gravity = Gravity.CENTER_VERTICAL;
            option.addView(title, tp);

            String[] labels = new String[values.length];
            for (int i = 0; i < values.length; i++) {
                if (values[i] instanceof WindowModeHandler.WindowMode mode) {
                    labels[i] = mode.getDisplayName();
                } else {
                    labels[i] = String.valueOf(values[i]);
                }
            }
            var sp = new Spinner(context);
            sp.setAdapter(new ArrayAdapter<>(context, labels));
            var spp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
            spp.gravity = Gravity.CENTER_VERTICAL;
            option.addView(sp, spp);

            var params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
            params.gravity = Gravity.CENTER;
            params.setMargins(dp6, 0, dp6, 0);
            option.setMinimumHeight(option.dp(44));
            option.setLayoutParams(params);

            this.layout = option;
            this.spinner = sp;
            this.values = values;
            this.toIndex = toIndex;
            this.getter = getter;
            this.setter = setter;
        }

        public DropDownOption<E> setDefaultValue(E defaultValue) {
            this.defaultValue = defaultValue;
            return this;
        }

        public DropDownOption<E> setOnChanged(Runnable onChanged) {
            this.onChanged = onChanged;
            return this;
        }

        @NonNull
        public LinearLayout create(@Nullable ViewGroup parent) {
            spinner.setSelection(toIndex.applyAsInt(getter.get()));
            spinner.setOnItemSelectedListener(this);
            if (defaultValue != null) {
                layout.setOnCreateContextMenuListener(this);
            }
            if (parent != null) {
                parent.addView(layout);
            }
            return layout;
        }

        @Override
        public void onItemSelected(@NonNull AdapterView<?> parent, View view, int position, long id) {
            if (position >= 0 && position < values.length) {
                E newValue = values[position];
                if (getter.get() != newValue) {
                    setter.accept(newValue);
                    if (onChanged != null) {
                        onChanged.run();
                    }
                }
            }
        }

        @Override
        public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
            addResetToDefaultMenuItem(menu)
                    .setEnabled(!Objects.equals(defaultValue, getter.get()))
                    .setOnMenuItemClickListener(this);
        }

        @Override
        public boolean onMenuItemClick(@NonNull MenuItem item) {
            if (item.getItemId() == ID_RESET_TO_DEFAULT && defaultValue != null) {
                spinner.setSelection(toIndex.applyAsInt(defaultValue));
                return true;
            }
            return false;
        }
    }

    public static class StringListOption implements
            View.OnFocusChangeListener,
            View.OnCreateContextMenuListener,
            MenuItem.OnMenuItemClickListener {

        protected final LinearLayout layout;
        protected final EditText input;
        protected final Supplier<String[]> getter;
        protected final Consumer<String[]> setter;
        protected final String[] defaultValue;
        @Nullable
        protected Runnable onChanged;

        public StringListOption(Context context, String name,
                                Supplier<String[]> getter,
                                Consumer<String[]> setter,
                                String[] defaultValue) {
            var option = new LinearLayout(context);
            option.setOrientation(LinearLayout.HORIZONTAL);
            option.setHorizontalGravity(Gravity.START);

            final int dp3 = option.dp(3);
            var title = new TextView(context);
            title.setText(I18n.format(name));
            title.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_START);
            title.setTextSize(14);
            title.setMinWidth(option.dp(60));
            applyTooltip(option, name);
            var tp = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 2);
            tp.gravity = Gravity.START | Gravity.CENTER_VERTICAL;
            option.addView(title, tp);

            input = new EditText(context, null, R.attr.editTextOutlinedStyle);
            input.setId(R.id.input);
            input.setTextAlignment(View.TEXT_ALIGNMENT_VIEW_END);
            var ip = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 5);
            ip.gravity = Gravity.CENTER_VERTICAL;
            option.addView(input, ip);

            var params = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
            params.gravity = Gravity.CENTER;
            params.setMargins(option.dp(6), dp3, option.dp(6), dp3);
            option.setLayoutParams(params);

            this.layout = option;
            this.getter = getter;
            this.setter = setter;
            this.defaultValue = defaultValue.clone();
        }

        public StringListOption setOnChanged(Runnable onChanged) {
            this.onChanged = onChanged;
            return this;
        }

        @NonNull
        public LinearLayout create(@Nullable ViewGroup parent) {
            input.setText(String.join("\n", getter.get()));
            input.setOnFocusChangeListener(this);
            layout.setOnCreateContextMenuListener(this);
            if (parent != null) {
                parent.addView(layout);
            }
            return layout;
        }

        @Override
        public void onFocusChange(View view, boolean hasFocus) {
            if (!hasFocus) {
                ArrayList<String> result = new ArrayList<>();
                for (String s : input.getText().toString().split("\n")) {
                    String strip = s.strip();
                    if (!strip.isEmpty() && !result.contains(strip)) {
                        result.add(strip);
                    }
                }
                String[] arr = result.toArray(new String[0]);
                replaceText(input, String.join("\n", arr));
                if (!Arrays.equals(getter.get(), arr)) {
                    setter.accept(arr);
                    if (onChanged != null) {
                        onChanged.run();
                    }
                }
            }
        }

        @Override
        public void onCreateContextMenu(ContextMenu menu, View v, ContextMenu.ContextMenuInfo menuInfo) {
            boolean canReset = !Arrays.equals(getter.get(), defaultValue);
            addResetToDefaultMenuItem(menu)
                    .setEnabled(canReset)
                    .setOnMenuItemClickListener(this);
        }

        @Override
        public boolean onMenuItemClick(@NonNull MenuItem item) {
            if (item.getItemId() == ID_RESET_TO_DEFAULT) {
                replaceText(input, String.join("\n", defaultValue));
                setter.accept(defaultValue.clone());
                if (onChanged != null) {
                    onChanged.run();
                }
                return true;
            }
            return false;
        }
    }

    private static void replaceText(@NonNull EditText editText, @NonNull CharSequence newText) {
        Editable text = editText.getText();
        text.replace(0, text.length(), newText);
    }

    static void reloadDefaultTypeface(@NonNull Context context, @Nullable Runnable onFontChanged) {
        FrameworkFonts.reload().whenCompleteAsync((typeface, throwable) -> {
            if (throwable == null && typeface != null) {
                UIManager manager = UIManager.getInstanceOrNull();
                if (manager != null) {
                    manager.refreshTypeface(typeface);
                }
                if (onFontChanged != null) {
                    onFontChanged.run();
                }
                Toast.makeText(context,
                        I18n.format("gui.modernui.font_reloaded"),
                        Toast.LENGTH_SHORT).show();
            }
        }, Core.getUiThreadExecutor());
    }
}
