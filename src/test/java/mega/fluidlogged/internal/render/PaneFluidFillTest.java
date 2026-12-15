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

package mega.fluidlogged.internal.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.BlockPane;
import net.minecraft.block.material.Material;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.fluids.Fluid;

import org.junit.jupiter.api.Test;

import mega.fluidlogged.api.FLBlockAccess;

/**
 * The Minecraft side of the pane fill. The layouts here never need a pane's arms (a single fluid fills every quarter),
 * so nothing touches vanilla's block registry.
 */
class PaneFluidFillTest {

    private static final Block ROCK = new TestBlock(Material.rock);
    private static final Block GLASS_PANE = new TestPane(Material.glass);
    private static final Block IRON_BARS = new TestPane(Material.iron);

    @Test
    void onlyGlassPanesCanBeFilled() {
        assertTrue(PaneFluidFill.isFillablePane(GLASS_PANE));
        assertFalse(PaneFluidFill.isFillablePane(IRON_BARS));
        assertFalse(PaneFluidFill.isFillablePane(ROCK));
        assertFalse(PaneFluidFill.isFillablePane(null));
    }

    @Test
    void storedFluidAboveFillsThePane() {
        Fluid water = fluid("fluidlogged_pane_water");
        IBlockAccess access = new World().block(0, 0, 0, GLASS_PANE)
            .stored(0, 1, 0, water)
            .access();
        assertEquals(
            PaneFill.ALL,
            PaneFluidFill.get(access, 0, 0, 0)
                .maskOf(water));
    }

    @Test
    void notAPaneIsEmpty() {
        Fluid water = fluid("fluidlogged_pane_rock");
        IBlockAccess access = new World().stored(0, 1, 0, water)
            .access();
        assertTrue(
            PaneFluidFill.get(access, 0, 0, 0)
                .isEmpty());
    }

    @Test
    void fluidloggedPaneGetsNoFakeFluid() {
        Fluid water = fluid("fluidlogged_pane_logged");
        IBlockAccess access = new World().block(0, 0, 0, GLASS_PANE)
            .stored(0, 0, 0, water)
            .stored(0, 1, 0, water)
            .access();
        assertTrue(
            PaneFluidFill.get(access, 0, 0, 0)
                .isEmpty());
    }

    @Test
    void gasesAndFluidsWithoutABlockAreIgnored() {
        Fluid gas = fluid("fluidlogged_pane_gas").setGaseous(true);
        IBlockAccess withGas = new World().block(0, 0, 0, GLASS_PANE)
            .stored(0, 1, 0, gas)
            .access();
        assertTrue(
            PaneFluidFill.get(withGas, 0, 0, 0)
                .isEmpty());

        Fluid blockless = new Fluid("fluidlogged_pane_blockless");
        IBlockAccess withBlockless = new World().block(0, 0, 0, GLASS_PANE)
            .stored(0, 1, 0, blockless)
            .access();
        assertTrue(
            PaneFluidFill.get(withBlockless, 0, 0, 0)
                .isEmpty());
    }

    @Test
    void fluidPassesFromNeighbouringPanesBetweenSolidBlocks() {
        // Panes north and south are full of water from above; east and west of ours are solid
        Fluid water = fluid("fluidlogged_pane_passed");
        IBlockAccess access = new World().block(0, 0, 0, GLASS_PANE)
            .block(0, 0, -1, GLASS_PANE)
            .block(0, 0, 1, GLASS_PANE)
            .stored(0, 1, -1, water)
            .stored(0, 1, 1, water)
            .access();
        assertEquals(
            PaneFill.ALL,
            PaneFluidFill.get(access, 0, 0, 0)
                .maskOf(water));
    }

    @Test
    void filledPaneCoversTheFacesNextToItsFluid() {
        Fluid water = fluid("fluidlogged_pane_cover");
        Fluid other = fluid("fluidlogged_pane_cover_other");
        IBlockAccess access = new World().block(0, 0, 0, GLASS_PANE)
            .stored(0, 1, 0, water)
            .access();
        for (int side = 0; side < 6; side++) {
            assertTrue(PaneFluidFill.coversFaceToward(access, 0, 0, 0, side, water));
        }
        assertFalse(PaneFluidFill.coversFaceToward(access, 0, 0, 0, 6, water));
        assertFalse(PaneFluidFill.coversFaceToward(access, 0, 0, 0, 2, other));
        assertFalse(PaneFluidFill.coversFaceToward(access, 0, 0, 0, 2, null));
        assertFalse(PaneFluidFill.coversFaceToward(access, 5, 5, 5, 2, water));
    }

    @Test
    void filledQuarterStandsInForTheSameFluidInHeights() {
        Fluid water = fluid("fluidlogged_pane_height");
        IBlockAccess filled = new World().block(0, 0, 0, GLASS_PANE)
            .stored(0, 1, 0, water)
            .access();
        assertSame(water.getBlock(), PaneFluidFill.liquidHeightStandIn(filled, 0, 0, 0, 0, 0, Material.water));
        assertSame(water.getBlock(), PaneFluidFill.liquidHeightStandIn(filled, 0, 0, 0, 1, 1, Material.water));
        assertNull(PaneFluidFill.liquidHeightStandIn(filled, 5, 5, 5, 5, 5, Material.water));

        IBlockAccess empty = new World().block(0, 0, 0, GLASS_PANE)
            .access();
        assertNull(PaneFluidFill.liquidHeightStandIn(empty, 0, 0, 0, 0, 0, Material.water));
    }

    @Test
    void holdsFluidChecksTheFluid() {
        Fluid water = fluid("fluidlogged_pane_holds");
        IBlockAccess access = new World().block(0, 0, 0, GLASS_PANE)
            .stored(0, 1, 0, water)
            .access();
        assertTrue(PaneFluidFill.holdsFluid(access, 0, 0, 0, water));
        assertFalse(PaneFluidFill.holdsFluid(access, 0, 0, 0, fluid("fluidlogged_pane_holds_other")));
        assertFalse(PaneFluidFill.holdsFluid(access, 0, 0, 0, null));
        assertFalse(PaneFluidFill.holdsFluid(access, 5, 5, 5, water));
    }

    @Test
    void shaderPackPassWithoutAShaderPackIsUnset() {
        assertEquals(-1, AngelicaCompat.shaderPackPass(ROCK));
    }

    private static Fluid fluid(String name) {
        return new Fluid(name).setBlock(new TestBlock(Material.water));
    }

    /** Blocks and stored fluids at positions; rock everywhere else. */
    private static final class World {

        private final Map<String, Block> blocks = new HashMap<>();
        private final Map<String, Fluid> stored = new HashMap<>();

        World block(int x, int y, int z, Block block) {
            blocks.put(key(x, y, z), block);
            return this;
        }

        World stored(int x, int y, int z, Fluid fluid) {
            stored.put(key(x, y, z), fluid);
            return this;
        }

        IBlockAccess access() {
            InvocationHandler handler = new InvocationHandler() {

                @Override
                public Object invoke(Object proxy, Method method, Object[] args) {
                    switch (method.getName()) {
                        case "fl$getFluid":
                            return stored.get(key(args));
                        case "getBlock": {
                            Block block = blocks.get(key(args));
                            return block == null ? ROCK : block;
                        }
                        case "getBlockMetadata":
                            return 0;
                        case "hashCode":
                            return System.identityHashCode(proxy);
                        case "equals":
                            return proxy == args[0];
                        case "toString":
                            return "PaneTestWorld";
                        default:
                            return defaultValue(method.getReturnType());
                    }
                }
            };
            return (IBlockAccess) Proxy.newProxyInstance(
                PaneFluidFillTest.class.getClassLoader(),
                new Class<?>[] { IBlockAccess.class, FLBlockAccess.class },
                handler);
        }

        private static String key(Object[] args) {
            return key((Integer) args[0], (Integer) args[1], (Integer) args[2]);
        }

        private static String key(int x, int y, int z) {
            return x + "," + y + "," + z;
        }

        private static Object defaultValue(Class<?> type) {
            if (!type.isPrimitive()) return null;
            if (type == boolean.class) return false;
            if (type == int.class) return 0;
            if (type == float.class) return 0F;
            if (type == double.class) return 0D;
            if (type == long.class) return 0L;
            if (type == short.class) return (short) 0;
            if (type == byte.class) return (byte) 0;
            return '\0';
        }
    }

    private static final class TestBlock extends Block {

        private TestBlock(Material material) {
            super(material);
        }
    }

    private static final class TestPane extends BlockPane {

        private TestPane(Material material) {
            super("glass", "glass_pane_top", material, false);
        }
    }
}
