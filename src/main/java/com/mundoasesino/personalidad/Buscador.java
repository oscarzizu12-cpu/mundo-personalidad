package com.mundoasesino.personalidad;

import java.util.List;
import java.util.Random;
import java.util.Set;

/** Encuentra la frase conocida que mejor se parece a lo que escribio el jugador. */
public final class Buscador {
    private Buscador() {}

    /** Resultado: codigo de categoria y respuesta de la tabla (puede ser null si es un reconocimiento generico). */
    public record Resultado(int codigo, String respuesta) {}

    private static final Set<String> NEGACIONES = Set.of("no", "nunca", "jamas", "ni");
    private static final Set<String> INSULTOS = Set.of("idiota", "estupido", "estupida", "imbecil", "gilipollas",
            "subnormal", "basura", "inutil", "pendejo", "pendeja", "cabron", "maldito", "maldita");

    public static Resultado buscar(String bruto, double umbral, Random rnd) {
        String n = Texto.normalize(bruto);
        if (n.isEmpty()) return null;
        String sn = Texto.stripFiller(n);
        List<String> tokens = Texto.tokens(n);

        // 1) Coincidencia exacta
        List<Frases.Entrada> ex = Frases.POR_NORM.get(n);
        if (ex == null && !sn.isEmpty()) ex = Frases.POR_STRIP.get(sn);
        if (ex != null) return elegir(ex, rnd);

        // 2) La frase conocida esta dentro del mensaje (gana la mas larga = la mas especifica)
        Frases.Entrada mejor = null;
        int mejorLen = 0;
        String padN = " " + n + " ";
        String padS = " " + sn + " ";
        for (Frases.Entrada e : Frases.TODAS) {
            boolean unaPalabra = !e.norm().contains(" ");
            if (unaPalabra && tokens.size() > 3) continue;
            int idx = padN.indexOf(" " + e.norm() + " ");
            String previa = idx >= 0 ? ultimaPalabra(padN.substring(0, idx)) : null;
            String clave = e.norm();
            if (idx < 0 && !e.strip().isEmpty() && e.strip().contains(" ")) {
                idx = padS.indexOf(" " + e.strip() + " ");
                if (idx >= 0) previa = ultimaPalabra(padS.substring(0, idx));
                clave = e.strip();
            }
            if (idx < 0) continue;
            // "tengo miedo" dentro de "no tengo miedo" no cuenta
            if (previa != null && NEGACIONES.contains(previa) && !NEGACIONES.contains(primeraPalabra(clave))) continue;
            if (clave.length() > mejorLen) {
                mejorLen = clave.length();
                mejor = e;
            }
        }
        if (mejor != null) return elegir(Frases.POR_NORM.getOrDefault(mejor.norm(), List.of(mejor)), rnd);

        // 3) Parecido (faltas de ortografia)
        if (n.length() <= 60) {
            Frases.Entrada fm = null;
            double fs = 0;
            for (Frases.Entrada e : Frases.TODAS) {
                if (e.norm().length() < 6 || Math.abs(e.norm().length() - n.length()) > 3) continue;
                // "me das miedo" NO es lo mismo que "no das miedo"
                if (negaciones(n) != negaciones(e.norm())) continue;
                double s = Texto.similarity(n, e.norm());
                if (s >= umbral && s > fs) { fs = s; fm = e; }
            }
            if (fm != null) return elegir(Frases.POR_NORM.getOrDefault(fm.norm(), List.of(fm)), rnd);
        }

        // 4) Reconocimiento generico
        boolean alMundo = tokens.contains("eres") || tokens.contains("mundo") || tokens.contains("te");
        for (String t : tokens) {
            if (!alMundo || t.length() < 5) continue;
            if (INSULTOS.contains(t)) return new Resultado(1, null);
            for (String ins : INSULTOS) {
                if (Texto.similarity(t, ins) >= 0.8) return new Resultado(1, null);   // "imbesil", "idiotaa"
            }
        }
        if (tokens.contains("miedo") && tokens.contains("no")
                && (tokens.contains("das") || tokens.contains("tengo") || tokens.contains("asustas") || tokens.contains("doy"))
                && !tokens.contains("mucho")) {
            return new Resultado(2, null);
        }
        return null;
    }

    private static Resultado elegir(List<Frases.Entrada> lista, Random rnd) {
        Frases.Entrada e = lista.get(rnd.nextInt(lista.size()));
        return new Resultado(e.codigo(), e.respuesta());
    }

    private static int negaciones(String n) {
        int c = 0;
        for (String t : Texto.tokens(n)) if (NEGACIONES.contains(t)) c++;
        return c;
    }

    private static String ultimaPalabra(String s) {
        String t = s.strip();
        int i = t.lastIndexOf(' ');
        return i < 0 ? t : t.substring(i + 1);
    }

    private static String primeraPalabra(String s) {
        int i = s.indexOf(' ');
        return i < 0 ? s : s.substring(0, i);
    }
}
