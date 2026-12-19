package com.mundoasesino.personalidad;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.message.v1.ServerMessageEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Iterator;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * El mundo escucha el chat. Detecta frases, responde entre 5 y 30 segundos despues
 * y avisa al datapack (objetivos mw_chat / mw_chatx) para subir el enfado y activar castigos.
 */
public class MundoPersonalidad implements ModInitializer {
    public static final String MOD_ID = "mundopersonalidad";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private record Programado(UUID id, long cuando, Respuestas.Respuesta respuesta, String frase, boolean recuerdo) {}

    private static final Random RND = new Random();
    private static final ConcurrentLinkedQueue<Programado> COLA = new ConcurrentLinkedQueue<>();
    private static final Set<UUID> PENDIENTES = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Long> ULTIMA = new ConcurrentHashMap<>();
    private static final Map<UUID, String> ULTIMO_TEXTO = new ConcurrentHashMap<>();

    private static volatile Config config;
    private static volatile MinecraftServer servidor;
    private static volatile long tick = 0;

    @Override
    public void onInitialize() {
        config = Config.load();
        Frases.cargar();

        ServerLifecycleEvents.SERVER_STARTED.register(s -> {
            servidor = s;
            Memoria.cargar(s.getWorldPath(LevelResource.ROOT).resolve("mundo_personalidad_memoria.json"));
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(s -> Memoria.guardar());
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> {
            servidor = null;
            COLA.clear();
            PENDIENTES.clear();
        });
        ServerTickEvents.END_SERVER_TICK.register(s -> alTick());
        ServerMessageEvents.CHAT_MESSAGE.register((mensaje, jugador, parametros) -> alChat(jugador, mensaje.signedContent()));
        LOGGER.info("El mundo ahora escucha el chat.");
    }

    // ------------------------------------------------------------------ chat
    private static void alChat(ServerPlayer jugador, String texto) {
        Config cfg = config;
        if (cfg == null || !cfg.enabled || servidor == null) return;
        if (texto == null || texto.isBlank()) return;
        UUID id = jugador.getUUID();
        if (PENDIENTES.contains(id)) return;                       // ya va a responderle
        Long ultima = ULTIMA.get(id);
        if (ultima != null && tick - ultima < cfg.cooldownSeconds * 20L) return;   // anti-spam

        Buscador.Resultado res = Buscador.buscar(texto, cfg.fuzzyThreshold, RND);
        if (res == null) return;
        if (!cfg.respondNeutral && !Respuestas.esProvocacion(res.codigo()) && res.codigo() != 7) return;

        String nombre = jugador.getName().getString();
        Respuestas.Respuesta r = Respuestas.elegir(res, nombre, ULTIMO_TEXTO.get(id), cfg, RND);
        programar(id, r, texto, false);
    }

    /** Siempre entre delayMinSeconds y delayMaxSeconds (5 a 30 s por defecto), nunca antes ni despues. */
    private static void programar(UUID id, Respuestas.Respuesta r, String frase, boolean recuerdo) {
        Config cfg = config;
        int minTicks = cfg.delayMinSeconds * 20;
        int maxTicks = cfg.delayMaxSeconds * 20;
        int espera = minTicks + RND.nextInt(maxTicks - minTicks + 1);
        PENDIENTES.add(id);
        COLA.add(new Programado(id, tick + espera, r, frase, recuerdo));
    }

    // ------------------------------------------------------------------ tick
    private static void alTick() {
        tick++;
        MinecraftServer s = servidor;
        if (s == null) return;
        Iterator<Programado> it = COLA.iterator();
        while (it.hasNext()) {
            Programado p = it.next();
            if (tick >= p.cuando()) {
                it.remove();
                entregar(s, p);
            }
        }
        if (tick % 1200 == 0) revisarRecuerdos(s);
    }

    private static void entregar(MinecraftServer s, Programado p) {
        UUID id = p.id();
        PENDIENTES.remove(id);
        ServerPlayer jugador = s.getPlayerList().getPlayer(id);
        if (jugador == null) return;
        String nombre = jugador.getName().getString();
        Respuestas.Respuesta r = p.respuesta();

        ULTIMA.put(id, tick);
        ULTIMO_TEXTO.put(id, r.texto());
        decir(s, nombre, r.texto(), r.extra() > 0 ? "red" : "gray");

        if (!p.recuerdo()) {
            if (Respuestas.esProvocacion(r.codigo())) Memoria.agregar(id, p.frase(), r.codigo());
            // El datapack recoge estos valores: sube el enfado y puede castigar
            comando(s, "scoreboard players set " + nombre + " mw_chatx " + r.extra());
            comando(s, "scoreboard players set " + nombre + " mw_chat " + r.codigo());
        }
    }

    private static void revisarRecuerdos(MinecraftServer s) {
        Config cfg = config;
        for (ServerPlayer jugador : s.getPlayerList().getPlayers()) {
            UUID id = jugador.getUUID();
            if (PENDIENTES.contains(id)) continue;
            Long ultima = ULTIMA.get(id);
            if (ultima != null && tick - ultima < cfg.cooldownSeconds * 20L) continue;
            if (RND.nextInt(100) >= cfg.memoryChance) continue;
            Memoria.Recuerdo rec = Memoria.pendiente(id, System.currentTimeMillis(), cfg.memoryMinutes * 60_000L);
            if (rec == null) continue;
            rec.recordado = true;
            Memoria.guardar();
            String[] plantillas = {
                    "Dijiste «%s»... ¿sigues pensando lo mismo?",
                    "Hace un rato dijiste «%s». ¿Lo recuerdas?",
                    "No he olvidado que dijiste «%s»."};
            String texto = String.format(plantillas[RND.nextInt(plantillas.length)], rec.frase);
            programar(id, new Respuestas.Respuesta(texto, 0, 0), rec.frase, true);
        }
    }

    // ------------------------------------------------------------------ salida
    private static void decir(MinecraftServer s, String nombre, String texto, String color) {
        String json = "[{\"text\":\"<\",\"color\":\"dark_gray\"},{\"text\":\"El Mundo\",\"color\":\"dark_red\"},"
                + "{\"text\":\"> \",\"color\":\"dark_gray\"},{\"text\":\"" + esc(texto) + "\",\"color\":\"" + color
                + "\",\"italic\":true}]";
        comando(s, "tellraw " + nombre + " " + json);
        comando(s, "playsound minecraft:ambient.cave master " + nombre + " ~ ~ ~ 0.5 0.6");
    }

    private static void comando(MinecraftServer s, String c) {
        try {
            s.getCommands().performPrefixedCommand(s.createCommandSourceStack().withSuppressedOutput(), c);
        } catch (Exception e) {
            LOGGER.warn("Comando fallido: {}", c, e);
        }
    }

    private static String esc(String t) {
        return t.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", " ").replace("\r", " ");
    }
}
