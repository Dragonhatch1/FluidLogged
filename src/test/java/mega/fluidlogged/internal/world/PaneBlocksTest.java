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

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.block.Block;
import net.minecraft.block.BlockPane;
import net.minecraft.block.material.Material;
import net.minecraftforge.common.util.ForgeDirection;

import org.junit.jupiter.api.Test;

/** Tinkers' Construct isn't on the test classpath, so this also covers the modded panes being absent. */
class PaneBlocksTest {

    @Test
    void vanillaPanesArePanes() {
        Block pane = new TestPane();
        assertTrue(PaneBlocks.isPane(pane));
        assertFalse(PaneBlocks.isModdedPane(pane));
    }

    @Test
    void otherBlocksAreNot() {
        Block rock = new TestBlock();
        assertFalse(PaneBlocks.isPane(rock));
        assertFalse(PaneBlocks.isModdedPane(rock));
        assertFalse(PaneBlocks.isPane(null));
        assertFalse(PaneBlocks.connects(rock, null, 0, 0, 0, ForgeDirection.NORTH));
    }

    private static final class TestBlock extends Block {

        private TestBlock() {
            super(Material.rock);
        }
    }

    private static final class TestPane extends BlockPane {

        private TestPane() {
            super("glass", "glass_pane_top", Material.glass, false);
        }
    }
}
