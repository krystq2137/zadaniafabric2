package pl.zadania;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

public class ZadaniaClient implements ClientModInitializer {

    private record Entry(String name, int prog, int amount) {}

    private static volatile List<Entry> entries = new ArrayList<>();
    private static volatile int done = 0;
    private static volatile int total = 0;
    private static volatile boolean hasData = false;
    private static volatile boolean hudEnabled = true;

    @Override
    public void onInitializeClient() {
        // odbior stanu zadan z serwera
        ClientPlayNetworking.registerGlobalReceiver(QuestSyncPayload.ID, (payload, context) -> parse(payload.data()));

        // panel zadan na ekranie
        HudElementRegistry.addLast(Identifier.of(ZadaniaMod.MOD_ID, "panel"),
                (DrawContext ctx, net.minecraft.client.render.RenderTickCounter tick) -> render(ctx));

        // /zadaniahud - wlacz/wylacz panel
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                dispatcher.register(ClientCommandManager.literal("zadaniahud").executes(c -> {
                    hudEnabled = !hudEnabled;
                    c.getSource().sendFeedback(Text.literal(hudEnabled
                            ? "Panel zadań włączony." : "Panel zadań wyłączony."));
                    return 1;
                })));
    }

    private static void parse(String data) {
        String[] lines = data.split("\n");
        List<Entry> list = new ArrayList<>();
        try {
            String[] head = lines[0].split(";");
            done = Integer.parseInt(head[0]);
            total = Integer.parseInt(head[1]);
            for (int i = 1; i < lines.length; i++) {
                String[] p = lines[i].split(";");
                list.add(new Entry(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2])));
            }
            entries = list;
            hasData = true;
        } catch (Exception ignored) {
        }
    }

    private static void render(DrawContext ctx) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (!hasData || !hudEnabled || mc.options.hudHidden || mc.player == null) return;

        TextRenderer tr = mc.textRenderer;
        List<Entry> list = entries;

        final int width = 150;
        final int pad = 6;
        int height = 16 + (list.isEmpty() ? 14 : list.size() * 24) + 14;

        int x = ctx.getScaledWindowWidth() - width - 6;
        int y = (ctx.getScaledWindowHeight() - height) / 2;

        // tlo i obramowanie
        ctx.fill(x, y, x + width, y + height, 0xB0101010);
        ctx.fill(x, y, x + width, y + 1, 0xFFFFAA00);

        // tytul
        ctx.drawTextWithShadow(tr, "✦ ZADANIA ✦", x + pad, y + 5, 0xFFFFAA00);

        int cy = y + 18;
        if (list.isEmpty()) {
            ctx.drawTextWithShadow(tr, "✔ Wszystko ukończone!", x + pad, cy, 0xFF55FF55);
            cy += 14;
        }
        for (Entry e : list) {
            ctx.drawTextWithShadow(tr, e.name(), x + pad, cy, 0xFFFFFF55);
            String counter = e.prog() + "/" + e.amount();
            ctx.drawTextWithShadow(tr, counter, x + width - pad - tr.getWidth(counter), cy, 0xFFFFFFFF);

            int barX = x + pad;
            int barY = cy + 11;
            int barW = width - pad * 2;
            ctx.fill(barX, barY, barX + barW, barY + 5, 0xFF333333);
            int filled = e.amount() <= 0 ? 0 : barW * e.prog() / e.amount();
            ctx.fill(barX, barY, barX + filled, barY + 5, 0xFF55FF55);
            cy += 24;
        }

        // stopka
        ctx.drawTextWithShadow(tr, "Ukończone: " + done + "/" + total, x + pad, y + height - 12, 0xFFAAAAAA);
    }
}
