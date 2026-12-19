package com.mundoasesino.personalidad;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;

import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Recuerda lo que dijo cada jugador. Se guarda dentro de la carpeta del mundo. */
public final class Memoria {
    private Memoria() {}

    public static class Recuerdo {
        public String frase;
        public int codigo;
        public long tiempo;
        public boolean recordado;
    }

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final Type TIPO = new TypeToken<Map<String, List<Recuerdo>>>() {}.getType();
    private static Map<String, List<Recuerdo>> datos = new HashMap<>();
    private static Path archivo;

    public static synchronized void cargar(Path file) {
        archivo = file;
        datos = new HashMap<>();
        try {
            if (Files.exists(file)) {
                Map<String, List<Recuerdo>> leido = GSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), TIPO);
                if (leido != null) datos = leido;
            }
        } catch (Exception e) {
            MundoPersonalidad.LOGGER.warn("No pude leer la memoria del mundo", e);
        }
    }

    public static synchronized void guardar() {
        if (archivo == null) return;
        try {
            Files.writeString(archivo, GSON.toJson(datos, TIPO), StandardCharsets.UTF_8);
        } catch (Exception e) {
            MundoPersonalidad.LOGGER.warn("No pude guardar la memoria del mundo", e);
        }
    }

    public static synchronized void agregar(UUID id, String frase, int codigo) {
        List<Recuerdo> lista = datos.computeIfAbsent(id.toString(), k -> new ArrayList<>());
        Recuerdo r = new Recuerdo();
        r.frase = limpiar(frase);
        r.codigo = codigo;
        r.tiempo = System.currentTimeMillis();
        r.recordado = false;
        lista.add(r);
        while (lista.size() > 30) lista.remove(0);
        guardar();
    }

    /** El recuerdo mas antiguo que ya tiene al menos minMs de antiguedad y no se ha mencionado. */
    public static synchronized Recuerdo pendiente(UUID id, long ahora, long minMs) {
        List<Recuerdo> lista = datos.get(id.toString());
        if (lista == null) return null;
        for (Recuerdo r : lista) {
            if (!r.recordado && ahora - r.tiempo >= minMs) return r;
        }
        return null;
    }

    /** Las ultimas n provocaciones del jugador (para que la IA las mencione). */
    public static synchronized List<String> ultimas(UUID id, int n) {
        List<String> out = new ArrayList<>();
        List<Recuerdo> lista = datos.get(id.toString());
        if (lista == null) return out;
        for (int i = Math.max(0, lista.size() - n); i < lista.size(); i++) out.add(lista.get(i).frase);
        return out;
    }

    public static String limpiar(String s) {
        if (s == null) return "";
        s = s.replaceAll("\\p{Cntrl}", " ").strip();
        if (s.length() > 60) s = s.substring(0, 57) + "...";
        return s;
    }
}
