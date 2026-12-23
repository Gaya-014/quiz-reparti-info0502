package edu.info0502.quiz.commun;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

// Format unique des dates dans les fichiers JSON : 2026-12-01T09:20:00
public final class Dates {

    public static final DateTimeFormatter FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    private Dates() {
    }

    public static String versTexte(LocalDateTime date) {
        return date.format(FORMAT);
    }

   
    public static LocalDateTime depuisTexte(String texte) {
        return LocalDateTime.parse(texte, FORMAT);
    }
}