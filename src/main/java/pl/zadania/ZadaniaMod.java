package pl.zadania;

import com.mojang.brigadier.Command;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.entity.Entity;
import net.minecraft.registry.Registries;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ZadaniaMod implements ModInitializer {

    public static final String MOD_ID = "zadania";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private int tickCounter = 0;

    @Override
    public void onInitialize() {
        // pakiet serwer -> klient
        PayloadTypeRegistry.playS2C().register(QuestSyncPayload.ID, QuestSyncPayload.CODEC);

        // start / stop / autozapis
        ServerLifecycleEvents.SERVER_STARTED.register(QuestManager::onServerStart);
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> QuestManager.save());
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            if (++tickCounter >= 6000) { // co 5 minut
                tickCounter = 0;
                QuestManager.save();
            }
        });

        // wejscie / wyjscie gracza
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
                QuestManager.sync(handler.getPlayer()));
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> QuestManager.save());

        // niszczenie blokow
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (player instanceof ServerPlayerEntity sp) {
                String id = Registries.BLOCK.getId(state.getBlock()).toString();
                QuestManager.addProgress(sp, "BREAK", id);
            }
        });

        // zabijanie mobow
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            Entity attacker = source.getAttacker();
            if (attacker instanceof ServerPlayerEntity sp) {
                String id = Registries.ENTITY_TYPE.getId(entity.getType()).toString();
                QuestManager.addProgress(sp, "KILL", id);
            }
        });

        // komenda /zadania
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("zadania").executes(ctx -> {
                    ServerPlayerEntity p = ctx.getSource().getPlayer();
                    if (p == null) return 0;
                    QuestManager.PlayerProgress d = QuestManager.get(p);
                    p.sendMessage(Text.literal("--- Twoje zadania ---").formatted(Formatting.GOLD), false);
                    for (Quest q : QuestManager.getQuests()) {
                        if (d.done.contains(q.id)) {
                            p.sendMessage(Text.literal("✔ " + q.name + " (ukończone)").formatted(Formatting.GREEN), false);
                        } else {
                            int prog = d.progress.getOrDefault(q.id, 0);
                            p.sendMessage(Text.literal("▸ " + q.name + " - " + prog + "/" + q.amount)
                                    .formatted(Formatting.YELLOW), false);
                        }
                    }
                    return Command.SINGLE_SUCCESS;
                })));

        LOGGER.info("Zadania Gracza zaladowane.");
    }
}
