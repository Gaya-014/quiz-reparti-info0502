package edu.info0502.quiz.commun;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unitaire")
class QuestionTest {

    private static final LocalDateTime DATE = LocalDateTime.of(2026, 12, 1, 9, 20, 0);

    private Question q3;

    @BeforeEach
    void preparer() {
        q3 = new Question("q3", "prof", "Quelle est la capitale de l'Australie ?",
                List.of("Canberra", "canberra"), DATE);
    }

    @Test
    void bonneReponseAcceptee() {
        assertTrue(q3.estCorrecte("Canberra"));
    }

    @Test
    void espacesIgnores() {
        assertTrue(q3.estCorrecte("   Canberra  "));
    }

    @Test
    void varianteAcceptee() {
        assertTrue(q3.estCorrecte("canberra"));
    }

    @Test
    void mauvaiseReponseRefusee() {
        assertFalse(q3.estCorrecte("Sydney"));
        assertFalse(q3.estCorrecte(null));
    }

    @Test
    void correspondanceExacte() {
        assertFalse(q3.estCorrecte("CANBERRA"));
    }

    @Test
    void questionSansReponseRefusee() {
        assertThrows(IllegalArgumentException.class,
                () -> new Question("q9", "prof", "Énoncé", List.of(), DATE));
    }

    @Test
    void enonceVideRefuse() {
        assertThrows(IllegalArgumentException.class,
                () -> new Question("q9", "prof", "   ", List.of("x"), DATE));
    }

    @Test
    void auteurVideRefuse() {
        assertThrows(IllegalArgumentException.class,
                () -> new Question("q9", " ", "Énoncé", List.of("x"), DATE));
    }

    @Test
    void reponsesNonModifiables() {
        assertThrows(UnsupportedOperationException.class,
                () -> q3.getReponses().add("Sydney"));
    }

    @Test
    void copieDefensive() {
        List<String> liste = new ArrayList<>(List.of("Canberra"));
        Question q = new Question("q8", "prof", "Capitale ?", liste, DATE);
        liste.add("Sydney");
        assertFalse(q.estCorrecte("Sydney"));
    }
}