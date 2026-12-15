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
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.fluids.BlockFluidBase;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.RenderBlockFluid;

import mega.fluidlogged.api.FLBlockAccess;
import mega.fluidlogged.internal.FLUtil;

/**
 * Draws the fake fluid inside glass panes (see {@link PaneFill}). Each fluid is drawn in its own render pass, with its
 * own textures, colour and light, and surface heights from the same code that draws the real fluid next to it.
 */
public final class PaneFluidRenderer {

    private static final double EPS = 0.001D;
    /** Forge draws a source block's surface at this height. */
    private static final float FORGE_SOURCE_HEIGHT = 0.875F;
    /** Where a pane's glass faces sit: its arms are 2/16 thick, centred in the block. */
    private static final double GLASS_NEAR = 7.0D / 16.0D;
    private static final double GLASS_FAR = 9.0D / 16.0D;
    /** Texels per block on a side face: vanilla's mapping of the flowing texture, and the still texture's. */
    private static final double FLOW_SCALE = 8.0D;
    private static final double STILL_SCALE = 16.0D;

    private PaneFluidRenderer() {}

    /**
     * Whether the pane at (x, y, z) holds fake fluid that draws in a later pass than {@code pass}. The vanilla chunk
     * renderer only runs the translucent pass for a section if some block asks for it.
     */
    public static boolean needsLaterPass(IBlockAccess access, int x, int y, int z, int pass) {
        for (Fluid fluid : PaneFluidFill.get(access, x, y, z)
            .fluids()) {
            if (fluid.getBlock()
                .getRenderBlockPass() > pass) return true;
        }
        return false;
    }

    /** Draws the fake fluid of the pane at (x, y, z) that belongs in {@code pass}. */
    public static boolean render(RenderBlocks rb, int x, int y, int z, int pass) {
        IBlockAccess access = rb.blockAccess;
        PaneFill<Fluid> fill = PaneFluidFill.get(access, x, y, z);
        boolean drew = false;
        for (Fluid fluid : fill.fluids()) {
            Block fluidBlock = fluid.getBlock();
            if (!fluidBlock.canRenderInPass(pass)) continue;
            Tessellator tessellator = Tessellator.instance;
            // Under Angelica with a shader pack, tag these quads as the fluid rather than as the pane
            AngelicaCompat.beginMaterial(tessellator, fluidBlock);
            try {
                int arms = PaneFluidFill.armMask(access, x, y, z);
                draw(rb, access, tessellator, fill.maskOf(fluid), arms, fluid, fluidBlock, x, y, z);
                drew = true;
            } finally {
                AngelicaCompat.endMaterial();
            }
        }
        return drew;
    }

    /**
     * Draws the stored fluid of a fluidlogged glass pane, in place of the full fluid block FluidLogged would draw.
     *
     * <p>
     * A translucent fluid and a translucent pane (stained glass, or any glass a shader pack moves to that layer) are
     * drawn in the same pass, where faces are sorted back to front by their centre and a fluid surface hides anything
     * drawn after it. A full block's top face runs straight through the glass, with its centre on the glass, so the
     * sort
     * can put it on the wrong side and the surface hides the glass and the fluid below it; around a bend, where glass
     * runs two ways through the block, that happens readily. Drawn in pieces that stop at the glass, every face is on
     * one side of it.
     *
     * @return false if (x, y, z) doesn't hold {@code fluidBlock} as stored fluid; then nothing was drawn
     */
    public static boolean renderStored(RenderBlocks rb, Block fluidBlock, int x, int y, int z) {
        IBlockAccess access = rb.blockAccess;
        if (!(access instanceof FLBlockAccess)) return false;
        Fluid fluid = ((FLBlockAccess) access).fl$getFluid(x, y, z);
        if (fluid == null || fluid.getBlock() != fluidBlock) return false;
        Tessellator tessellator = Tessellator.instance;
        AngelicaCompat.beginMaterial(tessellator, fluidBlock);
        try {
            int arms = PaneFluidFill.armMask(access, x, y, z);
            draw(rb, access, tessellator, PaneFill.ALL, arms, fluid, fluidBlock, x, y, z);
        } finally {
            AngelicaCompat.endMaterial();
        }
        return true;
    }

    /**
     * @param mask quarters to fill
     * @param arms the pane's arms, as bits {@code 1 << PaneFill.NORTH} etc.
     */
    private static void draw(RenderBlocks rb, IBlockAccess access, Tessellator t, int mask, int arms, Fluid fluid,
        Block fluidBlock, int x, int y, int z) {

        int color = fluidBlock.colorMultiplier(access, x, y, z);
        float r = (color >> 16 & 255) / 255.0F;
        float g = (color >> 8 & 255) / 255.0F;
        float b = (color & 255) / 255.0F;
        IIcon flow = rb.getBlockIconFromSideAndMetadata(fluidBlock, 2, 0);
        int ownLight = fluidBlock.getMixedBrightnessForBlock(access, x, y, z);

        Context c = new Context();
        c.t = t;
        c.still = rb.getBlockIconFromSideAndMetadata(fluidBlock, 1, 0);
        c.flow = flow;
        c.r = r;
        c.g = g;
        c.b = b;
        c.ownLight = ownLight;
        c.belowLight = fluidBlock.getMixedBrightnessForBlock(access, x, y - 1, z);
        c.grid = surfaceGrid(rb, access, fluidBlock, x, y, z, mask);
        c.y = y;
        c.fillAbove = PaneFluidFill.get(access, x, y + 1, z)
            .maskOf(fluid);
        c.sameAbove = isSameFluid(access, x, y + 1, z, fluid);
        c.fillBelow = PaneFluidFill.get(access, x, y - 1, z)
            .maskOf(fluid);
        c.coverBelow = isSameFluid(access, x, y - 1, z, fluid) || access.getBlock(x, y - 1, z)
            .isOpaqueCube();
        c.north = new Neighbour(access, fluidBlock, fluid, x, y, z - 1);
        c.south = new Neighbour(access, fluidBlock, fluid, x, y, z + 1);
        c.west = new Neighbour(access, fluidBlock, fluid, x - 1, y, z);
        c.east = new Neighbour(access, fluidBlock, fluid, x + 1, y, z);

        for (int q = 0; q < 4; q++) {
            int bit = 1 << q;
            if ((mask & bit) == 0) continue;
            int qx = q & 1; // 0 = west half, 1 = east half
            int qz = q >> 1; // 0 = north half, 1 = south half

            // A quarter stops at the glass where an arm runs between it and the next quarter, so no face of the fluid
            // crosses the glass. The arm along x = 0.5 is the north or south one; along z = 0.5, the west or east one.
            boolean armAlongX = (arms & (1 << (qz == 0 ? PaneFill.NORTH : PaneFill.SOUTH))) != 0;
            boolean armAlongZ = (arms & (1 << (qx == 0 ? PaneFill.WEST : PaneFill.EAST))) != 0;
            double ix = armAlongX ? (qx == 0 ? GLASS_NEAR : GLASS_FAR) : 0.5D; // inner x edge
            double iz = armAlongZ ? (qz == 0 ? GLASS_NEAR : GLASS_FAR) : 0.5D; // inner z edge
            double ox = qx; // outer x edge
            double oz = qz;

            if (!armAlongX && !armAlongZ && arms != 0) {
                // Neither inner edge has an arm, but the glass's centre post still reaches into this quarter's inner
                // corner (inside a bend): go around it in two pieces
                double px = qx == 0 ? GLASS_NEAR : GLASS_FAR;
                double pz = qz == 0 ? GLASS_NEAR : GLASS_FAR;
                piece(c, bit, ox, px, oz, iz, x, y, z);
                piece(c, bit, px, ix, oz, pz, x, y, z);
                continue;
            }
            piece(c, bit, ox, ix, oz, iz, x, y, z);

            // Inner faces, where the next quarter is empty (so behind glass). They sit in the middle of the glass,
            // x or z = 0.5, rather than on its face, which would flicker against it. They use the still texture, so
            // through the glass the fluid looks like the middle of a pool rather than the streaky edge of one.
            IIcon still = c.still;
            double x0 = x + Math.min(ox, ix), x1 = x + Math.max(ox, ix);
            double z0 = z + Math.min(oz, iz), z1 = z + Math.max(oz, iz);
            double mx = x + 0.5D, mz = z + 0.5D;
            if (qz == 1 && (mask & (bit >> 2)) == 0) {
                side(
                    t,
                    still,
                    ownLight,
                    0.8F,
                    r,
                    g,
                    b,
                    x0,
                    mz,
                    x1,
                    mz,
                    c.h(x0 - x, 0.5D),
                    c.h(x1 - x, 0.5D),
                    y,
                    x0 - x,
                    x1 - x,
                    STILL_SCALE);
            }
            if (qz == 0 && (mask & (bit << 2)) == 0) {
                side(
                    t,
                    still,
                    ownLight,
                    0.8F,
                    r,
                    g,
                    b,
                    x1,
                    mz,
                    x0,
                    mz,
                    c.h(x1 - x, 0.5D),
                    c.h(x0 - x, 0.5D),
                    y,
                    x1 - x,
                    x0 - x,
                    STILL_SCALE);
            }
            if (qx == 1 && (mask & (bit >> 1)) == 0) {
                side(
                    t,
                    still,
                    ownLight,
                    0.6F,
                    r,
                    g,
                    b,
                    mx,
                    z1,
                    mx,
                    z0,
                    c.h(0.5D, z1 - z),
                    c.h(0.5D, z0 - z),
                    y,
                    z1 - z,
                    z0 - z,
                    STILL_SCALE);
            }
            if (qx == 0 && (mask & (bit << 1)) == 0) {
                side(
                    t,
                    still,
                    ownLight,
                    0.6F,
                    r,
                    g,
                    b,
                    mx,
                    z0,
                    mx,
                    z1,
                    c.h(0.5D, z0 - z),
                    c.h(0.5D, z1 - z),
                    y,
                    z0 - z,
                    z1 - z,
                    STILL_SCALE);
            }
        }
    }

    /** What one fluid's drawing needs, shared by its pieces. */
    private static final class Context {

        Tessellator t;
        IIcon still, flow;
        float r, g, b;
        int ownLight, belowLight;
        double[][] grid;
        int y;
        boolean sameAbove, coverBelow;
        int fillAbove, fillBelow;
        Neighbour north, south, west, east;

        /** Surface height at a point in the block (0 to 1 along x and z), from the 3x3 grid of corner heights. */
        double h(double fx, double fz) {
            return y + grid[index(fx)][index(fz)] - EPS;
        }

        private static int index(double f) {
            return f <= 0.0D ? 0 : f >= 1.0D ? 2 : 1;
        }
    }

    /**
     * One rectangle of fluid, between {@code a} and {@code b} along x and z (0 to 1 within the block, either order):
     * its top and bottom, and its sides that lie on the block's edge.
     */
    private static void piece(Context c, int bit, double ax, double bx, double az, double bz, int x, int y, int z) {
        Tessellator t = c.t;
        double fx0 = Math.min(ax, bx), fx1 = Math.max(ax, bx), fz0 = Math.min(az, bz), fz1 = Math.max(az, bz);
        double x0 = x + fx0, x1 = x + fx1, z0 = z + fz0, z1 = z + fz1;
        double hNW = c.h(fx0, fz0), hNE = c.h(fx1, fz0), hSW = c.h(fx0, fz1), hSE = c.h(fx1, fz1);

        // Texture positions follow the block, so the pieces line up
        double u0 = c.still.getInterpolatedU(fx0 * 16.0D), u1 = c.still.getInterpolatedU(fx1 * 16.0D);
        double v0 = c.still.getInterpolatedV(fz0 * 16.0D), v1 = c.still.getInterpolatedV(fz1 * 16.0D);

        if (!c.sameAbove && (c.fillAbove & bit) == 0) {
            t.setBrightness(c.ownLight);
            t.setColorOpaque_F(c.r, c.g, c.b);
            quad(t, x0, hNW, z0, u0, v0, x0, hSW, z1, u0, v1, x1, hSE, z1, u1, v1, x1, hNE, z0, u1, v0);
        }
        if (!c.coverBelow && (c.fillBelow & bit) == 0) {
            t.setBrightness(c.belowLight);
            t.setColorOpaque_F(0.5F * c.r, 0.5F * c.g, 0.5F * c.b);
            double yb = y + EPS;
            quad(t, x0, yb, z0, u0, v0, x1, yb, z0, u1, v0, x1, yb, z1, u1, v1, x0, yb, z1, u0, v1);
        }
        // Sides on the block's edge look at the neighbour
        if (fz0 == 0.0D && c.north.shouldDraw(PaneFill.across(bit, PaneFill.NORTH))) {
            side(t, c.flow, c.north.light, 0.8F, c.r, c.g, c.b, x0, z0, x1, z0, hNW, hNE, y, fx0, fx1, FLOW_SCALE);
        }
        if (fz1 == 1.0D && c.south.shouldDraw(PaneFill.across(bit, PaneFill.SOUTH))) {
            side(t, c.flow, c.south.light, 0.8F, c.r, c.g, c.b, x1, z1, x0, z1, hSE, hSW, y, fx1, fx0, FLOW_SCALE);
        }
        if (fx0 == 0.0D && c.west.shouldDraw(PaneFill.across(bit, PaneFill.WEST))) {
            side(t, c.flow, c.west.light, 0.6F, c.r, c.g, c.b, x0, z1, x0, z0, hSW, hNW, y, fz1, fz0, FLOW_SCALE);
        }
        if (fx1 == 1.0D && c.east.shouldDraw(PaneFill.across(bit, PaneFill.EAST))) {
            side(t, c.flow, c.east.light, 0.6F, c.r, c.g, c.b, x1, z0, x1, z1, hNE, hSE, y, fz0, fz1, FLOW_SCALE);
        }
    }

    /** Whether (x, y, z) holds {@code fluid}: as a fluid block at any level, or stored in a fluidlogged block. */
    private static boolean isSameFluid(IBlockAccess access, int x, int y, int z, Fluid fluid) {
        return fluid.equals(FLUtil.fromBucketBlock(FLUtil.getFluidOrBlock(access, x, y, z)));
    }

    /** What lies past one outer face of the pane, for culling and light. */
    private static final class Neighbour {

        private final boolean sameFluid;
        private final boolean opaque;
        private final int fill;
        final int light;

        Neighbour(IBlockAccess access, Block fluidBlock, Fluid fluid, int x, int y, int z) {
            this.sameFluid = isSameFluid(access, x, y, z, fluid);
            this.opaque = access.getBlock(x, y, z)
                .isOpaqueCube();
            this.fill = PaneFluidFill.get(access, x, y, z)
                .maskOf(fluid);
            this.light = fluidBlock.getMixedBrightnessForBlock(access, x, y, z);
        }

        /** @param touching the neighbour's quarter that sits against ours */
        boolean shouldDraw(int touching) {
            return !sameFluid && !opaque && (fill & touching) == 0;
        }
    }

    /**
     * Surface heights on a 3x3 grid (index 0, 1, 2 = offset 0, 0.5, 1 along x and z). Block corners come from the
     * height code of the fluid's own renderer, so they match the real fluid beside the pane; edge midpoints and the
     * centre are averaged from the filled quarters.
     */
    private static double[][] surfaceGrid(RenderBlocks rb, IBlockAccess access, Block fluidBlock, int x, int y, int z,
        int mask) {
        double nw = (mask & PaneFill.NW) != 0 ? cornerHeight(rb, access, fluidBlock, x, y, z) : Double.NaN;
        double ne = (mask & PaneFill.NE) != 0 ? cornerHeight(rb, access, fluidBlock, x + 1, y, z) : Double.NaN;
        double sw = (mask & PaneFill.SW) != 0 ? cornerHeight(rb, access, fluidBlock, x, y, z + 1) : Double.NaN;
        double se = (mask & PaneFill.SE) != 0 ? cornerHeight(rb, access, fluidBlock, x + 1, y, z + 1) : Double.NaN;
        double[][] h = new double[3][3];
        h[0][0] = nw;
        h[2][0] = ne;
        h[0][2] = sw;
        h[2][2] = se;
        h[1][0] = avg(nw, ne);
        h[1][2] = avg(sw, se);
        h[0][1] = avg(nw, sw);
        h[2][1] = avg(ne, se);
        h[1][1] = avg(avg(nw, ne), avg(sw, se));
        return h;
    }

    /** Surface height at the block corner (cx, cz), from the fluid's own renderer. */
    private static double cornerHeight(RenderBlocks rb, IBlockAccess access, Block fluidBlock, int cx, int y, int cz) {
        if (fluidBlock instanceof BlockLiquid) {
            return rb.getLiquidHeight(cx, y, cz, fluidBlock.getMaterial());
        }
        if (fluidBlock instanceof BlockFluidBase) {
            BlockFluidBase forge = (BlockFluidBase) fluidBlock;
            RenderBlockFluid renderer = RenderBlockFluid.instance;
            return renderer.getFluidHeightAverage(
                new float[] { renderer.getFluidHeightForRender(access, cx - 1, y, cz - 1, forge),
                    renderer.getFluidHeightForRender(access, cx, y, cz - 1, forge),
                    renderer.getFluidHeightForRender(access, cx - 1, y, cz, forge),
                    renderer.getFluidHeightForRender(access, cx, y, cz, forge) });
        }
        return FORGE_SOURCE_HEIGHT;
    }

    /** Average of the values present (NaN = quarter not filled). */
    private static double avg(double a, double b) {
        if (Double.isNaN(a)) return b;
        if (Double.isNaN(b)) return a;
        return (a + b) * 0.5D;
    }

    /**
     * A vertical face from (ax, az) to (bx, bz) with surface heights ha and hb, drawn both ways round like vanilla
     * fluids so it shows from inside the fluid too.
     *
     * @param ta    position of the a end along the block's edge, 0 to 1, for the texture
     * @param tb    position of the b end
     * @param scale texels per block: 8 for the (double-size) flowing texture, as vanilla maps sides; 16 for the still
     *              texture, mapped like a top face
     */
    private static void side(Tessellator t, IIcon icon, int light, float shade, float r, float g, float b, double ax,
        double az, double bx, double bz, double ha, double hb, int y, double ta, double tb, double scale) {
        t.setBrightness(light);
        t.setColorOpaque_F(shade * r, shade * g, shade * b);
        double u0 = icon.getInterpolatedU(ta * scale), u1 = icon.getInterpolatedU(tb * scale);
        double va = icon.getInterpolatedV((1.0D - (ha - y)) * scale);
        double vb = icon.getInterpolatedV((1.0D - (hb - y)) * scale);
        double vBottom = icon.getInterpolatedV(scale);
        quad(t, ax, ha, az, u0, va, bx, hb, bz, u1, vb, bx, y, bz, u1, vBottom, ax, y, az, u0, vBottom);
    }

    /** Adds a quad and its reverse. */
    private static void quad(Tessellator t, double x1, double y1, double z1, double u1, double v1, double x2, double y2,
        double z2, double u2, double v2, double x3, double y3, double z3, double u3, double v3, double x4, double y4,
        double z4, double u4, double v4) {
        t.addVertexWithUV(x1, y1, z1, u1, v1);
        t.addVertexWithUV(x2, y2, z2, u2, v2);
        t.addVertexWithUV(x3, y3, z3, u3, v3);
        t.addVertexWithUV(x4, y4, z4, u4, v4);
        t.addVertexWithUV(x4, y4, z4, u4, v4);
        t.addVertexWithUV(x3, y3, z3, u3, v3);
        t.addVertexWithUV(x2, y2, z2, u2, v2);
        t.addVertexWithUV(x1, y1, z1, u1, v1);
    }
}
