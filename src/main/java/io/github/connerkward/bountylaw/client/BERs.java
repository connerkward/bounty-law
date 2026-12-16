package io.github.connerkward.bountylaw.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.connerkward.bountylaw.BoardBlockEntity;
import io.github.connerkward.bountylaw.BountyBoardBlock;
import io.github.connerkward.bountylaw.BountyLaw;
import io.github.connerkward.bountylaw.PosterBlockEntity;
import io.github.connerkward.bountylaw.PosterData;
import io.github.connerkward.bountylaw.WantedPosterBlock;
import io.github.connerkward.bountylaw.core.PosterLayout;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client-only: the block entity renderers for the hung poster and the board face. */
@EventBusSubscriber(modid = BountyLaw.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class BERs {
    private BERs() {}

    @SubscribeEvent
    public static void register(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(BountyLaw.POSTER_BE.get(), ctx -> new PosterBER());
        e.registerBlockEntityRenderer(BountyLaw.BOARD_BE.get(), ctx -> new BoardBER());
    }

    static final class PosterBER implements BlockEntityRenderer<PosterBlockEntity> {
        @Override
        public void render(PosterBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
            if (be.data().id == null) return;
            Direction f = be.getBlockState().getValue(WantedPosterBlock.FACING);
            int lt = be.getLevel() == null ? light : LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos());
            ps.pushPose();
            ps.translate(0.5, 0.5, 0.5);
            ps.mulPose(Axis.YP.rotationDegrees(-f.toYRot()));
            ps.translate(0, 0, -0.5 + 1 / 16f + 0.001);
            PosterRender.draw(ps, buf, lt, be.data(), 12 / 16f);
            ps.popPose();
        }
    }

    static final class BoardBER implements BlockEntityRenderer<BoardBlockEntity> {
        @Override
        public void render(BoardBlockEntity be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
            if (be.shown().isEmpty()) return;
            Direction f = be.getBlockState().getValue(BountyBoardBlock.FACING);
            int lt = be.getLevel() == null ? light : LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().relative(f));
            ps.pushPose();
            ps.translate(0.5, 0.5, 0.5);
            ps.mulPose(Axis.YP.rotationDegrees(-f.toYRot()));
            ps.translate(0, 0, 0.5 + 0.001);
            for (int i = 0; i < be.shown().size() && i < 4; i++) {
                PosterData d = be.shown().get(i);
                float[] c = PosterLayout.boardCell(i);
                ps.pushPose();
                ps.translate(c[0] / 16f, c[1] / 16f, 0);
                PosterRender.draw(ps, buf, lt, d, 6 / 16f);
                ps.popPose();
            }
            ps.popPose();
        }
    }
}
