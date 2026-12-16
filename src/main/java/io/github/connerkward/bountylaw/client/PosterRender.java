package io.github.connerkward.bountylaw.client;

import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.connerkward.bountylaw.BountyLaw;
import io.github.connerkward.bountylaw.Money;
import io.github.connerkward.bountylaw.PosterData;
import io.github.connerkward.bountylaw.core.PosterLayout;
import io.github.connerkward.bountylaw.core.PosterState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix4f;

/**
 * Draws one wanted poster in local space centred on the origin, facing +z: parchment, WANTED, the face (8x8 plus the hat
 * layer, from the target's skin), the name, the live bounty, a wax seal, and a red stamp once cleared.
 * Colours are the Tradewind brand: paper #d9ccad, ink #2a2117, wax red #b63a21. No filtering: the skin and font are
 * point-sampled by the game, the sheet is flat colour quads.
 */
final class PosterRender {
    private PosterRender() {}

    static final ResourceLocation SOLID = BountyLaw.id("textures/block/solid.png");
    static final int PAPER = 0xd9ccad, INK = 0x2a2117, WAX = 0xb63a21, SHADE = 0xc4b794;

    /** @param wBlocks poster width in blocks (design sheet is 12 x 16 units, so the height is 4/3 of that). */
    static void draw(PoseStack ps, MultiBufferSource buf, int light, PosterData d, float wBlocks) {
        float u = wBlocks / PosterLayout.W;
        float hBlocks = PosterLayout.H * u;
        float z = 0f;
        // paper, with a thin ink border
        rect(ps, buf, light, -wBlocks / 2, hBlocks / 2, wBlocks / 2, -hBlocks / 2, z, INK);
        z += 0.0004f;
        rect(ps, buf, light, -wBlocks / 2 + 0.5f * u, hBlocks / 2 - 0.5f * u, wBlocks / 2 - 0.5f * u, -hBlocks / 2 + 0.5f * u, z, PAPER);
        Font font = Minecraft.getInstance().font;
        text(ps, buf, light, font, "WANTED", 6f, 1.1f, 10f, 0.3f, INK, z + 0.0004f, u, hBlocks);
        // face frame, face, hat
        z += 0.0004f;
        rect(ps, buf, light, at(u, 2.6f, 0), hAt(u, hBlocks, 3.0f), at(u, 9.4f, 0), hAt(u, hBlocks, 9.8f), z, INK);
        z += 0.0004f;
        ResourceLocation skin = skinOf(d);
        face(ps, buf, light, skin, at(u, 3f, 0), hAt(u, hBlocks, 3.4f), at(u, 9f, 0), hAt(u, hBlocks, 9.4f), z, 8, 8);
        face(ps, buf, light, skin, at(u, 2.8f, 0), hAt(u, hBlocks, 3.2f), at(u, 9.2f, 0), hAt(u, hBlocks, 9.6f), z + 0.0004f, 40, 8);
        z += 0.0008f;
        text(ps, buf, light, font, PosterLayout.clip(d.name, 16), 6f, 10.1f, 10.4f, 0.27f, INK, z, u, hBlocks);
        String amount = Money.formatShort(d.bounty);
        text(ps, buf, light, font, amount, 4.7f, 12.6f, 7.4f, 0.3f, INK, z, u, hBlocks);
        // wax seal: a plus-shaped blob, bottom right
        rect(ps, buf, light, at(u, 9.6f, 0), hAt(u, hBlocks, 12.7f), at(u, 11.0f, 0), hAt(u, hBlocks, 15.0f), z, WAX);
        rect(ps, buf, light, at(u, 9.2f, 0), hAt(u, hBlocks, 13.2f), at(u, 11.4f, 0), hAt(u, hBlocks, 14.5f), z, WAX);
        if (d.state != PosterState.LIVE) stamp(ps, buf, light, font, d.state == PosterState.CLAIMED ? "CLAIMED" : "PARDONED", u, hBlocks, z + 0.001f);
    }

    private static float at(float u, float dx, float unused) { return -PosterLayout.W * u / 2 + dx * u; }
    private static float hAt(float u, float hBlocks, float dy) { return hBlocks / 2 - dy * u; }

    private static void stamp(PoseStack ps, MultiBufferSource buf, int light, Font font, String word, float u, float hBlocks, float z) {
        ps.pushPose();
        ps.translate(0, -0.5f * u, z);
        ps.mulPose(Axis.ZP.rotationDegrees(-24f));
        float w = font.width(word);
        float s = PosterLayout.fitScale(w, 11f, 0.9f);
        float hw = (w * s) / 2f + 0.5f, hh = (8 * s) / 2f + 0.5f;
        float t = 0.35f;
        // frame
        rect(ps, buf, light, -hw * u, hh * u, hw * u, (hh - t) * u, 0, WAX);
        rect(ps, buf, light, -hw * u, (-hh + t) * u, hw * u, -hh * u, 0, WAX);
        rect(ps, buf, light, -hw * u, hh * u, (-hw + t) * u, -hh * u, 0, WAX);
        rect(ps, buf, light, (hw - t) * u, hh * u, hw * u, -hh * u, 0, WAX);
        ps.translate(-(w * s) / 2f * u, (8 * s) / 2f * u, 0.0005f);
        ps.scale(u * s, -u * s, u * s);
        font.drawInBatch(word, 0, 0, 0xff000000 | WAX, false, ps.last().pose(), buf, Font.DisplayMode.NORMAL, 0, light);
        ps.popPose();
    }

    private static void text(PoseStack ps, MultiBufferSource buf, int light, Font font, String s, float cx, float top, float maxW,
                             float maxScale, int color, float z, float u, float hBlocks) {
        float w = font.width(s);
        float sc = PosterLayout.fitScale(w, maxW, maxScale);
        ps.pushPose();
        ps.translate(at(u, cx, 0) - (w * sc / 2f) * u, hAt(u, hBlocks, top), z);
        ps.scale(u * sc, -u * sc, u * sc);
        font.drawInBatch(s, 0, 0, 0xff000000 | color, false, ps.last().pose(), buf, Font.DisplayMode.NORMAL, 0, light);
        ps.popPose();
    }

    private static void rect(PoseStack ps, MultiBufferSource buf, int light, float x0, float yTop, float x1, float yBot, float z, int rgb) {
        quad(ps, buf.getBuffer(RenderType.entityCutoutNoCull(SOLID)), light, x0, yTop, x1, yBot, z, rgb, 0, 0, 1, 1);
    }

    private static void face(PoseStack ps, MultiBufferSource buf, int light, ResourceLocation skin, float x0, float yTop, float x1, float yBot,
                             float z, int sx, int sy) {
        float u0 = sx / 64f, v0 = sy / 64f, u1 = (sx + 8) / 64f, v1 = (sy + 8) / 64f;
        quad(ps, buf.getBuffer(RenderType.entityCutoutNoCull(skin)), light, x0, yTop, x1, yBot, z, 0xffffff, u0, v0, u1, v1);
    }

    private static void quad(PoseStack ps, VertexConsumer vc, int light, float x0, float yTop, float x1, float yBot, float z, int rgb,
                             float u0, float v0, float u1, float v1) {
        PoseStack.Pose p = ps.last();
        int c = 0xff000000 | rgb;
        vc.addVertex(p, x0, yBot, z).setColor(c).setUv(u0, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, 1);
        vc.addVertex(p, x1, yBot, z).setColor(c).setUv(u1, v1).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, 1);
        vc.addVertex(p, x1, yTop, z).setColor(c).setUv(u1, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, 1);
        vc.addVertex(p, x0, yTop, z).setColor(c).setUv(u0, v0).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0, 0, 1);
    }

    /** The skin to draw: an online player's own, else the textures stored with the poster, else the default skin for the uuid. */
    private static ResourceLocation skinOf(PosterData d) {
        Minecraft mc = Minecraft.getInstance();
        if (d.id == null) return net.minecraft.client.resources.DefaultPlayerSkin.getDefaultTexture();
        if (mc.getConnection() != null) {
            PlayerInfo info = mc.getConnection().getPlayerInfo(d.id);
            if (info != null) return info.getSkin().texture();
        }
        GameProfile gp = new GameProfile(d.id, d.name.isEmpty() ? "?" : d.name);
        if (!d.skin.isEmpty()) gp.getProperties().put("textures", new Property("textures", d.skin));
        return mc.getSkinManager().getInsecureSkin(gp).texture();
    }
}
