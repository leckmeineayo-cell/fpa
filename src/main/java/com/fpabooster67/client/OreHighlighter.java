package com.fpabooster67.client;

import com.fpabooster67.FpaBooster67;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Подсветка руды (уголь, железо, алмазы) сквозь стены. Раз в полсекунды ищем руду вокруг игрока,
 * а при отрисовке обводим каждую найденную руду рамкой, которую видно сквозь блоки.
 */
@Mod.EventBusSubscriber(modid = FpaBooster67.MODID, value = Dist.CLIENT)
public final class OreHighlighter {

    /** Кнопка по умолчанию не назначена (GLFW_KEY_UNKNOWN): игрок выбирает её сам в настройках управления. */
    public static final KeyMapping TOGGLE_KEY = new KeyMapping(
            "key.fpabooster67.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN,
            "key.categories.fpabooster67");

    /** Как далеко от игрока ищем руду (в блоках). */
    private static final int RADIUS = 32;
    private static final int SCAN_EVERY_TICKS = 10;
    private static final int MAX_ORES = 3000;

    private static final int COAL = 0;
    private static final int IRON = 1;
    private static final int DIAMOND = 2;

    /** Цвета рамок: уголь светло-серый, железо оранжевый, алмаз голубой. */
    private static final float[][] COLORS = {
            {0.85F, 0.85F, 0.85F},
            {1.00F, 0.60F, 0.25F},
            {0.20F, 0.95F, 1.00F},
    };

    private static final class Ore {
        final BlockPos pos;
        final int kind;

        Ore(BlockPos pos, int kind) {
            this.pos = pos;
            this.kind = kind;
        }
    }

    private static boolean enabled = true;
    private static List<Ore> ores = new ArrayList<>();
    private static int ticks;

    private OreHighlighter() {
    }

    private static int kindOf(BlockState state) {
        Block b = state.getBlock();
        if (b == Blocks.COAL_ORE || b == Blocks.DEEPSLATE_COAL_ORE) {
            return COAL;
        }
        if (b == Blocks.IRON_ORE || b == Blocks.DEEPSLATE_IRON_ORE) {
            return IRON;
        }
        if (b == Blocks.DIAMOND_ORE || b == Blocks.DEEPSLATE_DIAMOND_ORE) {
            return DIAMOND;
        }
        return -1;
    }

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        while (TOGGLE_KEY.consumeClick()) {
            if (mc.screen == null) {
                enabled = !enabled;
                if (!enabled) {
                    ores = new ArrayList<>();
                }
                ticks = SCAN_EVERY_TICKS;
            }
        }
        if (!enabled || mc.level == null || mc.player == null) {
            if (mc.level == null) {
                ores = new ArrayList<>();
            }
            return;
        }
        if (++ticks >= SCAN_EVERY_TICKS) {
            ticks = 0;
            ores = scan(mc.level, mc.player);
        }
    }

    /** Ищем руду в чанках вокруг игрока. Секции без нужных блоков пропускаем сразу. */
    private static List<Ore> scan(ClientLevel level, LocalPlayer player) {
        List<Ore> found = new ArrayList<>();
        int px = player.getBlockX();
        int py = player.getBlockY();
        int pz = player.getBlockZ();
        int minCx = (px - RADIUS) >> 4;
        int maxCx = (px + RADIUS) >> 4;
        int minCz = (pz - RADIUS) >> 4;
        int maxCz = (pz + RADIUS) >> 4;
        long maxDistSq = (long) RADIUS * RADIUS;

        for (int cx = minCx; cx <= maxCx; cx++) {
            for (int cz = minCz; cz <= maxCz; cz++) {
                ChunkAccess chunk = level.getChunk(cx, cz, ChunkStatus.FULL, false);
                if (chunk == null) {
                    continue;
                }
                LevelChunkSection[] sections = chunk.getSections();
                for (int i = 0; i < sections.length; i++) {
                    LevelChunkSection section = sections[i];
                    if (section == null || section.hasOnlyAir()) {
                        continue;
                    }
                    int baseY = chunk.getMinBuildHeight() + i * 16;
                    if (baseY + 15 < py - RADIUS || baseY > py + RADIUS) {
                        continue;
                    }
                    if (!section.maybeHas(state -> kindOf(state) >= 0)) {
                        continue;
                    }
                    for (int x = 0; x < 16; x++) {
                        for (int y = 0; y < 16; y++) {
                            for (int z = 0; z < 16; z++) {
                                int kind = kindOf(section.getBlockState(x, y, z));
                                if (kind < 0) {
                                    continue;
                                }
                                int wx = (cx << 4) + x;
                                int wy = baseY + y;
                                int wz = (cz << 4) + z;
                                long dx = wx - px;
                                long dy = wy - py;
                                long dz = wz - pz;
                                if (dx * dx + dy * dy + dz * dz > maxDistSq) {
                                    continue;
                                }
                                found.add(new Ore(new BlockPos(wx, wy, wz), kind));
                                if (found.size() >= MAX_ORES) {
                                    return found;
                                }
                            }
                        }
                    }
                }
            }
        }
        return found;
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS
                || !enabled || ores.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        PoseStack pose = event.getPoseStack();
        Vec3 cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(OreRenderTypes.LINES_THROUGH_WALLS);

        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        for (Ore ore : ores) {
            float[] c = COLORS[ore.kind];
            AABB box = new AABB(ore.pos).inflate(0.002D);
            LevelRenderer.renderLineBox(pose, lines, box, c[0], c[1], c[2], 1.0F);
        }
        pose.popPose();
        buffers.endBatch(OreRenderTypes.LINES_THROUGH_WALLS);
    }
}
