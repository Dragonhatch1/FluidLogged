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
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.fluids.BlockFluidBase;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import mega.fluidlogged.internal.FLUtil;
import mega.fluidlogged.internal.render.PaneFluidFill;

@Mixin(BlockFluidBase.class)
public abstract class BlockFluidBaseMixin {

    /** Don't draw a face against a glass pane whose fake fluid (the same fluid) covers it, as for fluid beside fluid. */
    @Inject(method = "shouldSideBeRendered", at = @At("HEAD"), cancellable = true)
    private void fl$cullAgainstPaneFluid(IBlockAccess world, int x, int y, int z, int side,
        CallbackInfoReturnable<Boolean> cir) {
        if (!PaneFluidFill.isFillablePane(world.getBlock(x, y, z))) return;
        if (PaneFluidFill
            .coversFaceToward(world, x, y, z, side, ((BlockFluidBase) (Object) this).getFluid())) {
            cir.setReturnValue(false);
        }
    }

    @Redirect(
        method = "shouldSideBeRendered",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/IBlockAccess;getBlock(III)Lnet/minecraft/block/Block;"),
        require = 1)
    private Block getFluidLogged(IBlockAccess instance, int x, int y, int z) {
        return FLUtil.getFluidOrBlock(instance, x, y, z);
    }
}
