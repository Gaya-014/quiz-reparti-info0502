package edu.info0502.quiz.commun;

// Calcule les points d'une bonne réponse selon le rang et le temps (barème du sujet)
public final class Bareme {

    public static final long DUREE_MAX_MS = 30_000;

    // une ligne par rang, une colonne par tranche de temps : moins de 10 s, de 10 à 20 s, de 20 à 30 s
    private static final int[][] POINTS = {
        {7, 6, 5},   // 1er joueur
        {5, 4, 3},   // 2e joueur
        {3, 2, 1}    // 3e joueur
    };

    private Bareme() {
    }

    public static int points(long tempsMs, int rang) {
        if (rang < 1 || rang > 3) {
            throw new IllegalArgumentException("Rang invalide : " + rang);
        }
        if (tempsMs < 0 || tempsMs > DUREE_MAX_MS) {
            throw new IllegalArgumentException("Temps hors délai : " + tempsMs + " ms");
        }

        int tranche;
        if (tempsMs < 10_000) {
            tranche = 0;
        } else if (tempsMs < 20_000) {
            tranche = 1;
        } else {
            tranche = 2;
        }
        return POINTS[rang - 1][tranche];
    }
}