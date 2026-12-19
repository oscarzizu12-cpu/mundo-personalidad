package com.mundoasesino.personalidad;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Carga las 500 frases desde phrases.txt (dentro del .jar). */
public final class Frases {
    private Frases() {}

    public record Entrada(String frase, String norm, String strip, String respuesta, int codigo) {}

    public static final List<Entrada> TODAS = new ArrayList<>();
    public static final Map<String, List<Entrada>> POR_NORM = new HashMap<>();
    public static final Map<String, List<Entrada>> POR_STRIP = new HashMap<>();

    public static void cargar() {
        TODAS.clear();
        POR_NORM.clear();
        POR_STRIP.clear();
        try (InputStream in = Frases.class.getResourceAsStream("/phrases.txt")) {
            if (in == null) {
                MundoPersonalidad.LOGGER.error("No encuentro phrases.txt dentro del mod");
                return;
            }
            BufferedReader br = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            int def = 5;
            String linea;
            while ((linea = br.readLine()) != null) {
                linea = linea.strip();
                if (linea.isEmpty() || linea.startsWith("#")) continue;
                if (linea.startsWith("@")) {
                    def = Integer.parseInt(linea.substring(1).strip());
                    continue;
                }
                int codigo = def;
                int colon = linea.indexOf(':');
                int bar = linea.indexOf('|');
                if (bar < 0) continue;
                if (colon > 0 && colon < bar && linea.substring(0, colon).matches("\\d")) {
                    codigo = Integer.parseInt(linea.substring(0, colon));
                    linea = linea.substring(colon + 1);
                    bar = linea.indexOf('|');
                }
                String frase = linea.substring(0, bar).strip();
                String resp = linea.substring(bar + 1).strip();
                String norm = Texto.normalize(frase);
                if (norm.isEmpty()) continue;
                Entrada e = new Entrada(frase, norm, Texto.stripFiller(norm), resp, codigo);
                TODAS.add(e);
                POR_NORM.computeIfAbsent(norm, k -> new ArrayList<>()).add(e);
                if (!e.strip().isEmpty()) POR_STRIP.computeIfAbsent(e.strip(), k -> new ArrayList<>()).add(e);
            }
            MundoPersonalidad.LOGGER.info("El mundo conoce {} frases", TODAS.size());
        } catch (Exception ex) {
            MundoPersonalidad.LOGGER.error("Error leyendo phrases.txt", ex);
        }
    }
}
