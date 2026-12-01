package pl.zadania;

import java.util.ArrayList;
import java.util.List;

/** Jedno zadanie z pliku config/zadania.json (publiczne pola - wczytuje je Gson). */
public class Quest {
    public String id;
    public String name;
    /** BREAK (niszczenie blokow) lub KILL (zabijanie mobow). */
    public String type = "BREAK";
    /** Identyfikatory, np. "minecraft:stone". Pusta lista = cokolwiek. */
    public List<String> targets = new ArrayList<>();
    public int amount = 1;
    public int rewardXp = 0;
    /** Komendy uruchamiane przez serwer; %player% = nick gracza. */
    public List<String> rewardCommands = new ArrayList<>();

    public Quest() {}

    public Quest(String id, String name, String type, List<String> targets,
                 int amount, int rewardXp, List<String> rewardCommands) {
        this.id = id;
        this.name = name;
        this.type = type;
        this.targets = targets;
        this.amount = amount;
        this.rewardXp = rewardXp;
        this.rewardCommands = rewardCommands;
    }

    public boolean matches(String targetId) {
        if (targets == null || targets.isEmpty()) return true;
        for (String t : targets) {
            String n = t.toLowerCase();
            if (!n.contains(":")) n = "minecraft:" + n;
            if (n.equals(targetId)) return true;
        }
        return false;
    }
}
