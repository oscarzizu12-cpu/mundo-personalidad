package com.mundoasesino.personalidad;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Configuracion editable en config/mundo_personalidad.json */
public class Config {
    public boolean enabled = true;
    /** El mundo siempre tarda entre estos dos valores (en segundos) en responder. */
    public int delayMinSeconds = 5;
    public int delayMaxSeconds = 30;
    /** Tiempo minimo entre dos respuestas al mismo jugador. */
    public int cooldownSeconds = 45;
    // Probabilidades (en %). Lo que sobra hasta 100 es la respuesta normal de la tabla.
    public int deathChance = 1;
    public int specialPunishChance = 4;
    public int mysteryChance = 10;
    public int threatChance = 20;
    /** Probabilidad de poner el nombre del jugador delante de la respuesta. */
    public int nameChance = 10;
    /** Minutos que deben pasar antes de que el mundo recuerde una provocacion. */
    public int memoryMinutes = 30;
    public int memoryChance = 35;
    /** Parecido minimo (0 a 1) para aceptar una frase con faltas de ortografia. */
    public double fuzzyThreshold = 0.82;
    /** Si es false, el mundo ignora preguntas y comentarios normales y solo responde a provocaciones. */
    public boolean respondNeutral = true;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    public static Config load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("mundo_personalidad.json");
        try {
            if (Files.exists(file)) {
                Config c = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Config.class);
                if (c != null) {
                    c.fix();
                    Files.writeString(file, GSON.toJson(c), StandardCharsets.UTF_8);
                    return c;
                }
            }
        } catch (Exception e) {
            MundoPersonalidad.LOGGER.warn("No se pudo leer la configuracion, uso la de por defecto", e);
        }
        Config c = new Config();
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(c), StandardCharsets.UTF_8);
        } catch (Exception e) {
            MundoPersonalidad.LOGGER.warn("No se pudo guardar la configuracion", e);
        }
        return c;
    }

    private void fix() {
        if (delayMinSeconds < 1) delayMinSeconds = 1;
        if (delayMaxSeconds < delayMinSeconds) delayMaxSeconds = delayMinSeconds;
        if (fuzzyThreshold < 0.5 || fuzzyThreshold > 1.0) fuzzyThreshold = 0.82;
    }
}
