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

import net.minecraft.block.Block;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockPane;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.IFluidBlock;

import mega.fluidlogged.api.FLBlockAccess;
import mega.fluidlogged.internal.FLUtil;

/**
 * Reads the world for {@link PaneFill}: fake fluid in glass panes that aren't fluidlogged. Client rendering only.
 */
public final class PaneFluidFill implements PaneFill.WorldView<Fluid> {

    private static final ForgeDirection[] DIRECTIONS = { ForgeDirection.NORTH, ForgeDirection.SOUTH,
        ForgeDirection.WEST, ForgeDirection.EAST };

    private final IBlockAccess access;

    private PaneFluidFill(IBlockAccess access) {
        this.access = access;
    }

    /** Glass panes, including other mods' panes built on vanilla's pane code. Iron bars are not glass. */
    public static boolean isFillablePane(Block block) {
        return block instanceof BlockPane && block.getMaterial() == Material.glass;
    }

    /** The fake fluid of the block at (x, y, z); empty unless it is a glass pane that isn't fluidlogged. */
    public static PaneFill<Fluid> get(IBlockAccess access, int x, int y, int z) {
        if (!isFillablePane(access.getBlock(x, y, z))) return PaneFill.empty();
        return PaneFill.compute(new PaneFluidFill(access), x, y, z);
    }

    /**
     * Whether a pane's fake fluid fully covers the face that a fluid block next to it is looking at, so that fluid
     * should skip drawing that face.
     *
     * @param side the fluid block's side, as passed to shouldSideBeRendered; the pane is the neighbour on that side
     */
    public static boolean coversFaceToward(IBlockAccess access, int x, int y, int z, int side, Fluid fluid) {
        if (fluid == null || !isFillablePane(access.getBlock(x, y, z))) return false;
        int face;
        switch (side) {
            case 0: // pane below the fluid: its top face
            case 1: // pane above the fluid: its bottom face
                face = PaneFill.ALL;
                break;
            case 2: // pane to the north: its south face
                face = PaneFill.SOUTH_FACE;
                break;
            case 3:
                face = PaneFill.NORTH_FACE;
                break;
            case 4: // pane to the west: its east face
                face = PaneFill.EAST_FACE;
                break;
            case 5:
                face = PaneFill.WEST_FACE;
                break;
            default:
                return false;
        }
        return get(access, x, y, z).covers(fluid, face);
    }

    /**
     * For vanilla's corner-height calculation (RenderBlocks.getLiquidHeight): what a pane cell next to the corner
     * should count as. Its quarter at the corner holding the same kind of fluid counts as a source of it; a different
     * fluid counts as solid; an empty quarter leaves the pane as it is (null).
     */
    public static Block liquidHeightStandIn(IBlockAccess access, int x, int y, int z, int cornerX, int cornerZ,
        Material material) {
        if (!isFillablePane(access.getBlock(x, y, z))) return null;
        int quarter = 1 << ((x == cornerX ? 0 : 1) | (z == cornerZ ? 0 : 2));
        Fluid fluid = get(access, x, y, z).fluidAt(quarter);
        if (fluid == null) return null;
        Block fluidBlock = fluid.getBlock();
        return fluidBlock.getMaterial() == material ? fluidBlock : Blocks.stone;
    }

    /** For Forge's per-block fluid heights: whether this pane holds {@code fluid} anywhere. */
    public static boolean holdsFluid(IBlockAccess access, int x, int y, int z, Fluid fluid) {
        return fluid != null && isFillablePane(access.getBlock(x, y, z)) && get(access, x, y, z).maskOf(fluid) != 0;
    }

    /**
     * The arms of the glass pane at (x, y, z) as bits {@code 1 << PaneFill.NORTH} etc. A pane with no connections draws
     * as a full cross in 1.7.10, so it has all four.
     */
    public static int armMask(IBlockAccess access, int x, int y, int z) {
        Block block = access.getBlock(x, y, z);
        if (!(block instanceof BlockPane)) return 0;
        int arms = 0;
        for (int dir = 0; dir < 4; dir++) {
            ForgeDirection d = DIRECTIONS[dir];
            if (((BlockPane) block).canPaneConnectTo(access, x + d.offsetX, y, z + d.offsetZ, d)) arms |= 1 << dir;
        }
        return arms == 0 ? 0b1111 : arms;
    }

    /** Fluids that can show in a pane: they have a block, and aren't gases (which would need drawing upside down). */
    private static boolean isUsable(Fluid fluid) {
        return fluid != null && fluid.getBlock() != null && !fluid.isGaseous();
    }

    private Fluid storedFluid(int x, int y, int z) {
        return access instanceof FLBlockAccess ? ((FLBlockAccess) access).fl$getFluid(x, y, z) : null;
    }

    @Override
    public Fluid sourceAt(int x, int y, int z) {
        Fluid fluid = storedFluid(x, y, z);
        if (fluid == null) {
            // Only source blocks (meta 0) of fluid blocks; the registry lookup is skipped for everything else
            Block block = access.getBlock(x, y, z);
            boolean fluidBlock = block instanceof BlockLiquid || block instanceof IFluidBlock;
            if (fluidBlock && access.getBlockMetadata(x, y, z) == 0) fluid = FLUtil.fromBucketBlock(block);
        }
        return isUsable(fluid) ? fluid : null;
    }

    @Override
    public boolean isFillablePane(int x, int y, int z) {
        return isFillablePane(access.getBlock(x, y, z)) && storedFluid(x, y, z) == null;
    }

    @Override
    public boolean hasArm(int x, int y, int z, int direction) {
        ForgeDirection dir = DIRECTIONS[direction];
        return ((BlockPane) access.getBlock(x, y, z))
            .canPaneConnectTo(access, x + dir.offsetX, y, z + dir.offsetZ, dir);
    }

    @Override
    public boolean isClosed(int x, int y, int z) {
        return access.getBlock(x, y, z)
            .isOpaqueCube();
    }
}
