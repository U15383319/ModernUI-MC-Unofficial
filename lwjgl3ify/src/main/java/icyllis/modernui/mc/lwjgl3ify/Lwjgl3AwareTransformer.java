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

package icyllis.modernui.mc.lwjgl3ify;

import net.minecraft.launchwrapper.IClassTransformer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;

import java.util.ArrayList;

/**
 * Marks Modern UI core ({@code icyllis.modernui.*}) and Arc3D ({@code icyllis.arc3d.*}) classes
 * with {@code @Lwjgl3Aware} before LWJGL3ify's {@code LwjglRedirectTransformer} runs.
 * <p>
 * Production shadow JARs also carry {@code Lwjgl3ify-Aware: true} in {@code MANIFEST.MF}, while
 * this transformer ensures unshaded development runs ({@code runClient25}) also preserve native
 * LWJGL 3 references in {@code modernui-core} and {@code arc3d} jars.
 */
public final class Lwjgl3AwareTransformer implements IClassTransformer {

    private static final String LWJGL3_AWARE_DESC = "Lme/eigenraven/lwjgl3ify/api/Lwjgl3Aware;";

    @Override
    public byte[] transform(String name, String transformedName, byte[] basicClass) {
        if (basicClass == null || transformedName == null) {
            return basicClass;
        }
        if (transformedName.startsWith("icyllis.arc3d.")
                || (transformedName.startsWith("icyllis.modernui.")
                && !transformedName.startsWith("icyllis.modernui.mc."))) {
            ClassNode node = new ClassNode();
            new ClassReader(basicClass).accept(node, 0);
            if (node.visibleAnnotations == null) {
                node.visibleAnnotations = new ArrayList<>(1);
            }
            for (AnnotationNode an : node.visibleAnnotations) {
                if (LWJGL3_AWARE_DESC.equals(an.desc)) {
                    return basicClass;
                }
            }
            node.visibleAnnotations.add(new AnnotationNode(LWJGL3_AWARE_DESC));
            ClassWriter writer = new ClassWriter(0);
            node.accept(writer);
            return writer.toByteArray();
        }
        return basicClass;
    }
}
