package com.mundoasesino.personalidad;

import java.util.Map;
import java.util.Random;
import java.util.Set;

/** Elige que dice el mundo: respuesta normal, amenazante, misteriosa o castigo. */
public final class Respuestas {
    private Respuestas() {}

    public record Respuesta(String texto, int codigo, int extra) {}

    private static final Set<Integer> PROVOCACION = Set.of(1, 2, 3, 4, 6, 8);

    public static boolean esProvocacion(int codigo) {
        return PROVOCACION.contains(codigo);
    }

    private static final Map<Integer, String[]> AMENAZAS = Map.of(
            1, new String[]{"Qué falta de respeto.", "Vaya, qué valiente.", "No deberías hablarme así.",
                    "Te estás ganando algo.", "Ya veremos quién se ríe al final."},
            2, new String[]{"¿Estás seguro?", "Entonces no te importará lo que viene.", "Qué curioso...",
                    "Todavía no has visto nada.", "No vuelvas a decir eso."},
            3, new String[]{"Recordaré esas palabras.", "Acepto el desafío.", "Es hora de demostrarlo.",
                    "No digas que no te avisé."},
            4, new String[]{"Disfruta de tu confianza.", "Me estás haciendo perder la paciencia.", "Anotado.",
                    "Ya hablaremos.", "No será tan divertido la próxima vez."},
            5, new String[]{"Te estoy observando.", "Cuidado.", "No deberías preguntar eso.", "Escucho cada palabra."},
            6, new String[]{"No debiste decir eso.", "Última advertencia.", "Te di una oportunidad.",
                    "Lo recordaré."},
            7, new String[]{"Lo recordaré.", "No te acostumbres.", "Veremos cuánto dura."},
            8, new String[]{"Eso ha sido innecesario.", "No confundas paciencia con debilidad.", "Anotado."});

    private static final String[] MISTERIO = {
            "No deberías poder leer esto.", "¿Quién te dijo que esto era un juego?",
            "He estado aquí desde que creaste este mundo.", "No soy un mob.", "No cierres el juego.",
            "Sé que estás leyendo esto.", "¿Crees que soy parte del mod?", "No eres el primer jugador.",
            "Esta conversación no debería existir."};

    private static final String[] CASTIGO_ESPECIAL = {"Eso ha sido innecesario.", "Me estás cansando.", "Deja de reír."};
    private static final String[] CASTIGO_MUERTE = {"No debiste decir eso.", "Te di una oportunidad.", "Está bien. Tú lo pediste."};

    private static String pick(String[] a, Random r) {
        return a[r.nextInt(a.length)];
    }

    public static Respuesta elegir(Buscador.Resultado res, String nombre, String ultimo, Config cfg, Random rnd) {
        int codigo = res.codigo();
        boolean provo = esProvocacion(codigo);
        int roll = rnd.nextInt(100) + 1;
        int tMuerte = provo ? cfg.deathChance : 0;
        int tEspecial = tMuerte + (provo ? cfg.specialPunishChance : 0);
        int tMisterio = tEspecial + cfg.mysteryChance;
        int tAmenaza = tMisterio + cfg.threatChance;

        String texto = null;
        int extra = 0;
        String[] amenazas = AMENAZAS.getOrDefault(codigo, AMENAZAS.get(5));
        if (roll <= tMuerte) {
            texto = pick(CASTIGO_MUERTE, rnd);
            extra = 10;
        } else if (roll <= tEspecial) {
            texto = pick(CASTIGO_ESPECIAL, rnd);
            extra = 9;
        } else if (roll <= tMisterio) {
            texto = pick(MISTERIO, rnd);
        } else if (roll <= tAmenaza) {
            texto = pick(amenazas, rnd);
        }
        if (texto == null) texto = res.respuesta() != null ? res.respuesta() : pick(amenazas, rnd);

        // No repetir la misma frase dos veces seguidas
        int intentos = 0;
        while (texto.equals(ultimo) && intentos++ < 6) texto = pick(amenazas, rnd);

        if (extra == 0 && rnd.nextInt(100) < cfg.nameChance) texto = nombre + "... " + texto;
        return new Respuesta(texto, codigo, extra);
    }
}
