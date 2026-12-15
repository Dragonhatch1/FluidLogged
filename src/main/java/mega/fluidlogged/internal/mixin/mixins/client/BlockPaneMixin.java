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

package mega.fluidlogged.internal.mixin.mixins.client;

import net.minecraft.block.Block;
import net.minecraft.block.BlockPane;
import net.minecraft.block.material.Material;

import org.spongepowered.asm.mixin.Mixin;

import mega.fluidlogged.internal.render.PaneFluidFill;

@Mixin(BlockPane.class)
public abstract class BlockPaneMixin extends Block {

    protected BlockPaneMixin(Material material) {
        super(material);
    }

    /**
     * Glass panes take part in both render passes, so the fake fluid next to them can draw in its own pass (lava in
     * the first, water in the second). canRenderInPass has no position; RenderBlocksMixin decides per pane what to
     * draw, and draws the glass only in its own pass.
     */
    @Override
    public boolean canRenderInPass(int pass) {
        if (PaneFluidFill.isFillablePane(this)) return pass == 0 || pass == 1;
        return pass == this.getRenderBlockPass();
    }
}
