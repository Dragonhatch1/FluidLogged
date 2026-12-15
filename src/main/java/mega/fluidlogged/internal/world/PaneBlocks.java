/*
 * This file is part of FluidLogged.
 * Copyright (C) 2025 The MEGA Team, FalsePattern
 * All Rights Reserved
 * The above copyright notice, this permission notice and the word "MEGA"
 * shall be included in all copies or substantial portions of the Software.
 * FluidLogged is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, only version 3 of the License.
 * FluidLogged is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 * You should have received a copy of the GNU Lesser General Public License
 * along with FluidLogged. If not, see <https://www.gnu.org/licenses/>.
 */

package mega.fluidlogged.internal.world;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.BlockPane;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.common.util.ForgeDirection;

/**
 * Blocks shaped like a glass pane: vanilla's {@link BlockPane} and its subclasses, plus panes from other mods that
 * copy its shape without extending it. Those are found by class name, so the mods stay optional.
 *
 * <p>
 * Every pane here has a {@code canPaneConnectTo(IBlockAccess, int, int, int, ForgeDirection)} method like vanilla's,
 * draws its arms 2/16 thick in the middle of the block, and draws as a full cross when nothing connects.
 */
public final class PaneBlocks {

    /** Panes from other mods, by class name (subclasses count too). */
    private static final String[] MODDED_PANES = {
        // Tinkers' Construct clear glass panes; GlassPaneConnectedMeta (stained) extends it
        "tconstruct.smeltery.blocks.GlassPaneConnected", };

    private static final MethodType CONNECT_TYPE = MethodType
        .methodType(boolean.class, IBlockAccess.class, int.class, int.class, int.class, ForgeDirection.class);

    private static volatile List<ModdedPane> modded;

    private PaneBlocks() {}

    /** Whether this block is shaped like a pane. */
    public static boolean isPane(Block block) {
        return block instanceof BlockPane || moddedPane(block) != null;
    }

    /** Whether this block is a pane from another mod (not a {@link BlockPane}). */
    public static boolean isModdedPane(Block block) {
        return !(block instanceof BlockPane) && moddedPane(block) != null;
    }

    /** Whether the pane {@code block} at (x, y, z) connects toward {@code dir}. False if it isn't a pane. */
    public static boolean connects(Block block, IBlockAccess access, int x, int y, int z, ForgeDirection dir) {
        int nx = x + dir.offsetX, nz = z + dir.offsetZ;
        if (block instanceof BlockPane) return ((BlockPane) block).canPaneConnectTo(access, nx, y, nz, dir);
        ModdedPane pane = moddedPane(block);
        if (pane == null) return false;
        try {
            return (boolean) pane.connect.invoke(block, access, nx, y, nz, dir);
        } catch (Throwable t) {
            return false;
        }
    }

    private static ModdedPane moddedPane(Block block) {
        if (block == null) return null;
        for (ModdedPane pane : modded()) {
            if (pane.type.isInstance(block)) return pane;
        }
        return null;
    }

    /** Looked up on first use, once the mods' classes can be loaded. */
    private static List<ModdedPane> modded() {
        List<ModdedPane> result = modded;
        if (result != null) return result;
        List<ModdedPane> found = new ArrayList<>(MODDED_PANES.length);
        ClassLoader loader = PaneBlocks.class.getClassLoader();
        for (String name : MODDED_PANES) {
            try {
                Class<?> type = Class.forName(name, false, loader);
                MethodHandle connect = MethodHandles.publicLookup()
                    .findVirtual(type, "canPaneConnectTo", CONNECT_TYPE);
                found.add(new ModdedPane(type, connect));
            } catch (Throwable ignored) {
                // Mod not installed, or its pane changed shape
            }
        }
        result = Collections.unmodifiableList(found);
        modded = result;
        return result;
    }

    private static final class ModdedPane {

        final Class<?> type;
        final MethodHandle connect;

        ModdedPane(Class<?> type, MethodHandle connect) {
            this.type = type;
            this.connect = connect;
        }
    }
}
