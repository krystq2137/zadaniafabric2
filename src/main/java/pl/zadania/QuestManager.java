package pl.zadania;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.WorldSavePath;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class QuestManager {

    /** Postep jednego gracza (zapisywany do JSON). */
    public static class PlayerProgress {
        public Map<String, Integer> progress = new HashMap<>();
        public List<String> done = new ArrayList<>();
    }

    private static class QuestFile {
        List<Quest> quests = new ArrayList<>();
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int MAX_SHOWN = 4;

    private static List<Quest> quests = new ArrayList<>();
    private static Map<String, PlayerProgress> data = new HashMap<>();
    private static Path saveFile;
    private static MinecraftServer server;

    private QuestManager() {}

    // ---------- start / zapis ----------

    public static void onServerStart(MinecraftServer srv) {
        server = srv;
        loadQuests();
        saveFile = srv.getSavePath(WorldSavePath.ROOT).resolve("zadania_postep.json");
        data = new HashMap<>();
        if (Files.exists(saveFile)) {
            try (Reader r = Files.newBufferedReader(saveFile)) {
                Type t = new TypeToken<Map<String, PlayerProgress>>() {}.getType();
                Map<String, PlayerProgress> loaded = GSON.fromJson(r, t);
                if (loaded != null) data = loaded;
            } catch (Exception e) {
                ZadaniaMod.LOGGER.error("Nie udalo sie wczytac postepu zadan", e);
            }
        }
    }

    public static void save() {
        if (saveFile == null) return;
        try (Writer w = Files.newBufferedWriter(saveFile)) {
            GSON.toJson(data, w);
        } catch (IOException e) {
            ZadaniaMod.LOGGER.error("Nie udalo sie zapisac postepu zadan", e);
        }
    }

    private static void loadQuests() {
        Path cfg = FabricLoader.getInstance().getConfigDir().resolve("zadania.json");
        quests = new ArrayList<>();
        try {
            if (!Files.exists(cfg)) {
                QuestFile def = new QuestFile();
                def.quests = defaultQuests();
                try (Writer w = Files.newBufferedWriter(cfg)) {
                    GSON.toJson(def, w);
                }
            }
            try (Reader r = Files.newBufferedReader(cfg)) {
                QuestFile f = GSON.fromJson(r, QuestFile.class);
                if (f != null && f.quests != null) quests = f.quests;
            }
        } catch (Exception e) {
            ZadaniaMod.LOGGER.error("Blad wczytywania config/zadania.json", e);
        }
        ZadaniaMod.LOGGER.info("Wczytano zadan: {}", quests.size());
    }

    private static List<Quest> defaultQuests() {
        List<Quest> l = new ArrayList<>();
        l.add(new Quest("gornik", "Gornik", "BREAK",
                List.of("minecraft:stone", "minecraft:deepslate", "minecraft:cobblestone"),
                64, 50, List.of("give %player% minecraft:iron_ingot 16")));
        l.add(new Quest("drwal", "Drwal", "BREAK",
                List.of("minecraft:oak_log", "minecraft:birch_log", "minecraft:spruce_log",
                        "minecraft:jungle_log", "minecraft:acacia_log", "minecraft:dark_oak_log",
                        "minecraft:cherry_log"),
                32, 40, List.of("give %player% minecraft:golden_apple 1")));
        l.add(new Quest("lowca", "Lowca potworow", "KILL",
                List.of("minecraft:zombie", "minecraft:skeleton", "minecraft:spider", "minecraft:creeper"),
                15, 100, List.of("give %player% minecraft:diamond 1")));
        l.add(new Quest("kopacz", "Kopacz", "BREAK",
                List.of("minecraft:dirt", "minecraft:sand", "minecraft:gravel"),
                100, 30, List.of("give %player% minecraft:emerald 5")));
        return l;
    }

    public static List<Quest> getQuests() {
        return quests;
    }

    public static PlayerProgress get(ServerPlayerEntity p) {
        return data.computeIfAbsent(p.getUuidAsString(), k -> new PlayerProgress());
    }

    // ---------- logika ----------

    public static void addProgress(ServerPlayerEntity p, String type, String targetId) {
        if (p.isCreative()) return;
        PlayerProgress d = get(p);
        boolean changed = false;
        for (Quest q : quests) {
            if (!q.type.equalsIgnoreCase(type)) continue;
            if (d.done.contains(q.id) || !q.matches(targetId)) continue;
            int v = d.progress.merge(q.id, 1, Integer::sum);
            changed = true;
            if (v >= q.amount) complete(p, q, d);
        }
        if (changed) sync(p);
    }

    private static void complete(ServerPlayerEntity p, Quest q, PlayerProgress d) {
        d.done.add(q.id);
        d.progress.remove(q.id);

        p.sendMessage(Text.literal("[Zadania] ").formatted(Formatting.GOLD)
                .append(Text.literal("Ukończono zadanie: " + q.name + "!").formatted(Formatting.GREEN)), false);
        p.sendMessage(Text.literal("✔ Zadanie ukończone: " + q.name).formatted(Formatting.GREEN), true);
        p.playSoundToPlayer(SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 1.0f, 1.0f);

        if (q.rewardXp > 0) {
            p.addExperience(q.rewardXp);
            p.sendMessage(Text.literal("[Zadania] Nagroda: +" + q.rewardXp + " XP").formatted(Formatting.AQUA), false);
        }
        if (q.rewardCommands != null && server != null) {
            for (String c : q.rewardCommands) {
                String cmd = c.replace("%player%", p.getName().getString());
                server.getCommandManager().executeWithPrefix(server.getCommandSource(), cmd);
            }
        }
    }

    /** Wysyla klientowi aktualny stan zadan (jesli klient ma moda). */
    public static void sync(ServerPlayerEntity p) {
        if (!ServerPlayNetworking.canSend(p, QuestSyncPayload.ID)) return;
        PlayerProgress d = get(p);
        StringBuilder sb = new StringBuilder();
        sb.append(d.done.size()).append(';').append(quests.size());
        int shown = 0;
        for (Quest q : quests) {
            if (d.done.contains(q.id)) continue;
            if (shown >= MAX_SHOWN) break;
            int prog = Math.min(d.progress.getOrDefault(q.id, 0), q.amount);
            sb.append('\n').append(q.name.replace(';', ',').replace('\n', ' '))
              .append(';').append(prog).append(';').append(q.amount);
            shown++;
        }
        ServerPlayNetworking.send(p, new QuestSyncPayload(sb.toString()));
    }
}
