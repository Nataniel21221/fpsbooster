package pl.licznik;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.math.BlockPos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class LicznikMod implements ModInitializer {
    private record Pomiar(ServerWorld world, PlayerEntity player, BlockPos srodek, int przed) {}

    private final List<Pomiar> czekajace = new ArrayList<>();
    private final Map<BlockPos, Integer> uzycia = new HashMap<>();
    private final Map<BlockPos, Integer> pierwsze = new HashMap<>();

    @Override
    public void onInitialize() {
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            BlockPos pos = hit.getBlockPos();
            if (world instanceof ServerWorld sw
                    && !player.isSpectator()
                    && player.getStackInHand(hand).isOf(Items.BONE_MEAL)
                    && sw.getBlockState(pos).isOf(Blocks.GRASS_BLOCK)) {
                if (sw.getBlockState(pos.up()).isAir()) {
                    czekajace.add(new Pomiar(sw, player, pos.toImmutable(), policz(sw, pos)));
                } else {
                    player.sendMessage(Text.literal("Usuń roślinę ze środka, inaczej mączka nie zadziała."), false);
                }
            }
            return ActionResult.PASS;
        });

        // liczymy na koniec ticku, gdy rośliny już wyrosły
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (Pomiar p : czekajace) {
                int nowe = policz(p.world(), p.srodek()) - p.przed();
                int nr = uzycia.getOrDefault(p.srodek(), 0) % 2 + 1;
                uzycia.put(p.srodek(), nr);

                String tekst = "Użycie " + nr + ": nowe kwiatki = " + nowe;
                if (nr == 1) {
                    pierwsze.put(p.srodek(), nowe);
                } else {
                    tekst += " (razem z 1 i 2: " + (pierwsze.getOrDefault(p.srodek(), 0) + nowe) + ")";
                }
                p.player().sendMessage(Text.literal(tekst), false);
            }
            czekajace.clear();
        });
    }

    private static int policz(ServerWorld world, BlockPos srodek) {
        int ile = 0;
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                if (world.getBlockState(srodek.add(x, 1, z)).isIn(BlockTags.SMALL_FLOWERS)) {
                    ile++;
                }
            }
        }
        return ile;
    }
}
