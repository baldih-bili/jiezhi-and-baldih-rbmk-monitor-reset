package com.rbmkdisplay.client.render;

import com.rbmkdisplay.block.BlockRbmkCustomScreen;
import com.rbmkdisplay.block.BlockRbmkGraph;
import com.rbmkdisplay.block.BlockRbmkMonitor;
import com.rbmkdisplay.block.BlockRbmkScreen;
import com.rbmkdisplay.block.RealPower;
import com.rbmkdisplay.block.TileRbmkMonitorScreen;
import com.rbmkdisplay.client.dfc.RbmkScreenCanvas;
import com.rbmkdisplay.dfc.ScreenStructure;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 重置版监控屏渲染中枢 —— 本类是重置版的招牌改动：监控屏体系里
 * <b>不存在任何 TileEntitySpecialRenderer</b>。
 *
 * <p>旧版（RBMK 显示屏 18.1 及更早，继承自节枝特效工具）用 TESR 画整块
 * 吊装屏：外壳几何、边框、画面全在 TileEntitySpecialRenderer.render 里
 * 每帧重画。重置版把它拆成两层，全部自研：</p>
 *
 * <ul>
 *   <li><b>结构层（静态）</b>：屏体金属板段是普通方块模型
 *       （{@code rbmk_screen_panel} / {@code rbmk_screen_te}），进区块
 *       静态网格，由原版区块渲染器画 —— 有真实的方块光照与环境光遮蔽，
 *       零每帧顶点开销；</li>
 *   <li><b>画面层（动态）</b>：本类监听 {@link RenderWorldLastEvent}，
 *       对每块在册的屏把画面（{@link RbmkScreenCanvas} 的 768×576
 *       高清动态纹理）作为一个四边形贴在模型板面前方。世界几何此时
 *       已经写进深度缓冲，遮挡天然正确；在册屏数量有限，只做距离与
 *       背面剔除，不做视锥剔除。</li>
 * </ul>
 *
 * <p>与旧 TESR 的关键差异：本类不继承任何渲染器基类；屏外观的几何
 * 设计（板段拼板、边框贴图、吊梁）全部落在方块模型与自研贴图上；
 * 本类只负责"把最新画面贴到板面"这一件事。重置版屏体一律平贴
 * （旧版的连续俯仰倾斜不再渲染，倾斜数据保留但不再影响外观）。</p>
 */
@SideOnly(Side.CLIENT)
public final class ScreenWorldRenderer {

    /** 可见距离上限（格）。更远的屏不画画面（模型板段仍由区块网格显示）。 */
    private static final double MAX_DISTANCE = 64.0;
    /** 画面 quad 相对模型板面外移（格），防止与静态网格 z-fighting。 */
    private static final double FACE_EPS = 0.01;
    /** 画面相对板面四边的缩进（格），露出模型板段的金属边框。 */
    private static final double BORDER = 0.06;
    /** 板厚：与 {@code BlockRbmkScreenPart.HALF_THICK}(0.125) 一致。 */
    private static final double PLATE = 0.125;

    /**
     * 在册屏（客户端）。{@link TileRbmkMonitorScreen#update()} 的客户端
     * 分支在首 tick 注册自己，{@code invalidate()}（拆屏/卸区块）注销。
     */
    private static final Set<TileRbmkMonitorScreen> LIVE =
            Collections.newSetFromMap(new ConcurrentHashMap<TileRbmkMonitorScreen, Boolean>());

    public ScreenWorldRenderer() {
    }

    /** 屏 TE 客户端首 tick 注册（画面层开始工作）。 */
    public static void track(TileRbmkMonitorScreen te) {
        if (te != null) {
            LIVE.add(te);
        }
    }

    /** 屏 TE 卸载/拆除时注销，避免悬空引用。 */
    public static void untrack(TileRbmkMonitorScreen te) {
        if (te != null) {
            LIVE.remove(te);
        }
    }

    /** 当前在册屏数（诊断用）。 */
    public static int trackedCount() {
        return LIVE.size();
    }

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        World world = mc.world;
        Entity view = mc.getRenderViewEntity();
        if (world == null || view == null || LIVE.isEmpty()) {
            return;
        }
        float pt = event.getPartialTicks();
        double camX = view.lastTickPosX + (view.posX - view.lastTickPosX) * pt;
        double camY = view.lastTickPosY + (view.posY - view.lastTickPosY) * pt;
        double camZ = view.lastTickPosZ + (view.posZ - view.lastTickPosZ) * pt;
        for (TileRbmkMonitorScreen te : LIVE) {
            if (te == null || te.isInvalid()) {
                continue;
            }
            World teWorld = te.getWorld();
            if (teWorld == null || teWorld != world) {
                continue;
            }
            BlockPos origin = te.getPos();
            if (origin == null) {
                continue;
            }
            IBlockState state = world.getBlockState(origin);
            if (!(state.getBlock() instanceof BlockRbmkScreen)) {
                continue;
            }
            EnumFacing facing = state.getValue(BlockRbmkScreen.FACING);
            // 背面剔除：板面朝 facing，相机在板背则整个面被模型板挡住
            double toCamX = camX - (origin.getX() + 0.5);
            double toCamZ = camZ - (origin.getZ() + 0.5);
            double dot = toCamX * facing.getXOffset() + toCamZ * facing.getZOffset();
            if (dot <= 0.0) {
                continue;
            }
            Frame frame = Frame.of(origin, facing);
            double cx = frame.midX - camX;
            double cy = frame.midY - camY;
            double cz = frame.midZ - camZ;
            if (cx * cx + cy * cy + cz * cz > MAX_DISTANCE * MAX_DISTANCE) {
                continue;
            }
            this.drawScreen(te, state, frame, facing, camX, camY, camZ);
        }
    }

    /** 单屏：刷新画布帧并把画面 quad 贴上模型板面。 */
    private void drawScreen(TileRbmkMonitorScreen te, IBlockState state, Frame frame,
                            EnumFacing facing, double camX, double camY, double camZ) {
        RbmkScreenCanvas canvas = te.canvas();
        boolean realOff = te.isRealScreen() && te.getRealPowerState() != RealPower.ON;
        if (realOff) {
            boolean curve = state.getBlock() instanceof BlockRbmkGraph
                    || te instanceof com.rbmkdisplay.block.TileRbmkCycleScreen;
            canvas.renderRealPowerOff(curve);
            canvas.uploadIfDirty(System.currentTimeMillis());
        } else {
            boolean powered = te.isPowered();
            int page = 1;
            if (te instanceof com.rbmkdisplay.block.TileRbmkCycleScreen) {
                page = ((com.rbmkdisplay.block.TileRbmkCycleScreen) te).pageForRender();
            } else if (state.getBlock() instanceof BlockRbmkCustomScreen) {
                page = 3;
            } else if (state.getBlock() instanceof BlockRbmkGraph) {
                page = 4;
            } else if (state.getBlock() instanceof BlockRbmkMonitor) {
                page = 2;
            } else if (state.getBlock() instanceof com.rbmkdisplay.block.BlockRbmkTermScreen) {
                page = 5;
            }
            if (te instanceof com.rbmkdisplay.block.TileRbmkTermScreen) {
                canvas.setTermLines(((com.rbmkdisplay.block.TileRbmkTermScreen) te).termSnapshot());
            }
            canvas.setMainStepMs(te.getRefreshMs());
            canvas.setAlert(te.getAlertLevel(), te.getAlertReason());
            canvas.render(powered ? te.clientBootElapsedMs() : -1L, powered,
                    te.getData(), te.getEvents(), page,
                    powered ? te.clientFaultElapsedMs() : -1L);
            canvas.uploadIfDirty(System.currentTimeMillis());
        }
        if (canvas.texture() == null) {
            return;
        }
        // 画面四角（世界坐标，含法线外移与边框缩进）
        double[] quad = frame.quad(BORDER, FACE_EPS);
        GlStateManager.pushMatrix();
        GlStateManager.disableLighting();
        GlStateManager.enableTexture2D();
        GlStateManager.disableCull();
        GlStateManager.disableBlend();
        GlStateManager.color(1.0f, 1.0f, 1.0f, 1.0f);
        GlStateManager.enableDepth();
        GlStateManager.depthMask(true);
        Minecraft.getMinecraft().getTextureManager().bindTexture(canvas.location());
        Tessellator tess = Tessellator.getInstance();
        BufferBuilder buf = tess.getBuffer();
        buf.begin(7, DefaultVertexFormats.POSITION_TEX);
        this.t(buf, quad[0] - camX, quad[1] - camY, quad[2] - camZ, 0.0f, 0.0f);
        this.t(buf, quad[3] - camX, quad[4] - camY, quad[5] - camZ, 0.0f, 1.0f);
        this.t(buf, quad[6] - camX, quad[7] - camY, quad[8] - camZ, 1.0f, 1.0f);
        this.t(buf, quad[9] - camX, quad[10] - camY, quad[11] - camZ, 1.0f, 0.0f);
        tess.draw();
        GlStateManager.enableCull();
        GlStateManager.disableBlend();
        GlStateManager.enableLighting();
        GlStateManager.popMatrix();
    }

    private void t(BufferBuilder buf, double x, double y, double z, float u, float v) {
        buf.pos(x, y, z).tex(u, v).endVertex();
    }

    /**
     * 屏板面外接矩形：遍历 12 格合并板面（朝 facing 的薄面）的世界坐标
     * 范围。几何定义与 {@code BlockRbmkScreenPart.plateBox} 保持一致，
     * 画面 quad 与模型板段严丝合缝。
     */
    private static final class Frame {
        EnumFacing facing;
        double midX;
        double midY;
        double midZ;
        double minX;
        double minY;
        double minZ;
        double maxX;
        double maxY;
        double maxZ;

        static Frame of(BlockPos origin, EnumFacing facing) {
            Frame f = new Frame();
            f.facing = facing;
            double minX = Double.MAX_VALUE;
            double minY = Double.MAX_VALUE;
            double minZ = Double.MAX_VALUE;
            double maxX = -Double.MAX_VALUE;
            double maxY = -Double.MAX_VALUE;
            double maxZ = -Double.MAX_VALUE;
            for (int part = 0; part < 12; ++part) {
                BlockPos p = ScreenStructure.partPos(origin, part, facing);
                if (p == null) {
                    continue;
                }
                double x0 = p.getX();
                double y0 = p.getY();
                double z0 = p.getZ();
                double x1 = x0 + 1.0;
                double y1 = y0 + 1.0;
                double z1 = z0 + 1.0;
                switch (facing) {
                    case NORTH: {
                        z0 = z0 + 1.0 - PLATE;
                        z1 = z0;
                        break;
                    }
                    case SOUTH: {
                        z1 = z0 + PLATE;
                        z0 = z1;
                        break;
                    }
                    case WEST: {
                        x0 = x0 + 1.0 - PLATE;
                        x1 = x0;
                        break;
                    }
                    case EAST: {
                        x1 = x0 + PLATE;
                        x0 = x1;
                        break;
                    }
                    default:
                        break;
                }
                minX = Math.min(minX, x0);
                minY = Math.min(minY, y0);
                minZ = Math.min(minZ, z0);
                maxX = Math.max(maxX, x1);
                maxY = Math.max(maxY, y1);
                maxZ = Math.max(maxZ, z1);
            }
            f.minX = minX;
            f.minY = minY;
            f.minZ = minZ;
            f.maxX = maxX;
            f.maxY = maxY;
            f.maxZ = maxZ;
            f.midX = (minX + maxX) / 2.0;
            f.midY = (minY + maxY) / 2.0;
            f.midZ = (minZ + maxZ) / 2.0;
            return f;
        }

        /**
         * 画面四角（世界坐标，返回 12 个 double：4 个顶点 × xyz）。
         * UV 语义与旧版一致：u=0 在 {@code rightOf(facing)} 正方向侧
         * （col 3 格位一侧），v=0 在屏顶（y 大侧）。缩进留出模型板段的
         * 金属边框，再沿法线外移 eps 防 z-fighting。
         */
        double[] quad(double border, double eps) {
            EnumFacing right = ScreenStructure.rightOf(this.facing);
            // u 轴边：u=0 在 right 正方向侧
            double u0c;
            double u1c;
            if (right.getXOffset() > 0) {
                u0c = this.maxX;
                u1c = this.minX;
            } else if (right.getXOffset() < 0) {
                u0c = this.minX;
                u1c = this.maxX;
            } else if (right.getZOffset() > 0) {
                u0c = this.maxZ;
                u1c = this.minZ;
            } else {
                u0c = this.minZ;
                u1c = this.maxZ;
            }
            double vTop = this.maxY;
            double vBot = this.minY;
            double plane;
            if (this.facing.getXOffset() > 0) {
                plane = this.maxX + eps;
            } else if (this.facing.getXOffset() < 0) {
                plane = this.minX - eps;
            } else if (this.facing.getZOffset() > 0) {
                plane = this.maxZ + eps;
            } else {
                plane = this.minZ - eps;
            }
            // 边框缩进：u/v 两端各收 border（u 轴双向同时收）
            double u0a = u0c + (u0c > u1c ? -border : border);
            double u1a = u1c + (u1c > u0c ? -border : border);
            double vT = vTop - border;
            double vB = vBot + border;
            double[] out = new double[12];
            int i = 0;
            // 顶点序 (u=0,v=top) (u=0,v=bot) (u=1,v=bot) (u=1,v=top)
            double[] cu = new double[]{u0a, u0a, u1a, u1a};
            double[] cv = new double[]{vT, vB, vB, vT};
            for (int k = 0; k < 4; ++k) {
                double x;
                double y;
                double z;
                if (this.facing.getAxis() == EnumFacing.Axis.X) {
                    x = plane;
                    y = cv[k];
                    z = cu[k];
                } else {
                    x = cu[k];
                    y = cv[k];
                    z = plane;
                }
                out[i++] = x;
                out[i++] = y;
                out[i++] = z;
            }
            return out;
        }
    }
}
