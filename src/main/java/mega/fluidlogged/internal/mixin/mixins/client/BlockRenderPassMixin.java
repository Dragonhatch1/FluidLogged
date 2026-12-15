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

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import mega.fluidlogged.internal.render.PaneFluidFill;

@Mixin(Block.class)
public abstract class BlockRenderPassMixin {

    /**
     * Glass panes take part in both render passes, so the fake fluid next to them can draw in its own pass (lava in
     * the first, water in the second). canRenderInPass has no position; RenderBlocksMixin decides per pane what to
     * draw, and draws the glass only in its own pass.
     *
     * <p>
     * On Block rather than BlockPane so it also reaches other mods' panes that don't extend BlockPane (Tinkers'
     * Construct); neither kind overrides canRenderInPass.
     */
    @Inject(method = "canRenderInPass", at = @At("HEAD"), cancellable = true, remap = false)
    private void fl$panesInBothPasses(int pass, CallbackInfoReturnable<Boolean> cir) {
        if (PaneFluidFill.isFillablePane((Block) (Object) this)) cir.setReturnValue(pass == 0 || pass == 1);
    }
}
