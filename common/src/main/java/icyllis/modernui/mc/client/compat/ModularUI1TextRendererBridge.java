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

package icyllis.modernui.mc.client.compat;

import com.gtnewhorizons.modularui.api.drawable.TextRenderer;
import org.apache.commons.lang3.tuple.Pair;

import java.util.List;

/**
 * Bridge exposing {@link TextRenderer#drawMeasuredLines} to {@code MixinModularUI1GuiHelper}
 * outside the Mixin package so SpongeMixin never rejects loading it at runtime.
 */
public final class ModularUI1TextRendererBridge extends TextRenderer {

    public void drawLines(List<Pair<String, Float>> measuredLines, List<Integer> colors, boolean hasTitle) {
        super.drawMeasuredLines(measuredLines, colors, hasTitle);
    }
}
