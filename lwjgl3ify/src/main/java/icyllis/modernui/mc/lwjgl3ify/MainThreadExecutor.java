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

import icyllis.modernui.mc.ModernUI;

import javax.annotation.Nonnull;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Lightweight main-thread task queue for Minecraft 1.7.10 (which predates 1.8+'s
 * {@code Minecraft.addScheduledTask} and {@code isCallingFromMinecraftThread}).
 */
public final class MainThreadExecutor {

    private static volatile Thread sMainThread;
    private static final ConcurrentLinkedQueue<Runnable> sQueue = new ConcurrentLinkedQueue<>();

    private MainThreadExecutor() {
    }

    public static void initMainThread() {
        if (sMainThread == null) {
            sMainThread = Thread.currentThread();
        }
    }

    public static boolean isMainThread() {
        return Thread.currentThread() == sMainThread;
    }

    public static void post(@Nonnull Runnable task) {
        sQueue.add(task);
    }

    @Nonnull
    public static <T> CompletableFuture<T> call(@Nonnull Callable<T> task) {
        CompletableFuture<T> future = new CompletableFuture<>();
        if (isMainThread()) {
            try {
                future.complete(task.call());
            } catch (Throwable t) {
                future.completeExceptionally(t);
            }
            return future;
        }
        sQueue.add(() -> {
            try {
                future.complete(task.call());
            } catch (Throwable t) {
                future.completeExceptionally(t);
            }
        });
        return future;
    }

    public static void drain() {
        Runnable task;
        while ((task = sQueue.poll()) != null) {
            try {
                task.run();
            } catch (Throwable t) {
                ModernUI.LOGGER.error(ModernUI.MARKER, "Error executing main-thread task", t);
            }
        }
    }
}
