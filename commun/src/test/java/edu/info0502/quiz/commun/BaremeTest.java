package edu.info0502.quiz.commun;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@Tag("unitaire")
class BaremeTest {

    // valeurs du barème du sujet, avec les bornes 10 s et 20 s
    @ParameterizedTest(name = "{0} ms, rang {1} -> {2} points")
    @CsvSource({
        "0,     1, 7",
        "9999,  1, 7",
        "9999,  2, 5",
        "9999,  3, 3",
        "10000, 1, 6",
        "19999, 2, 4",
        "19999, 3, 2",
        "20000, 1, 5",
        "25000, 2, 3",
        "30000, 3, 1"
    })
    void pointsSelonTempsEtRang(long tempsMs, int rang, int attendu) {
        assertEquals(attendu, Bareme.points(tempsMs, rang));
    }

    @Test
    void scenarioQuestionQ2() {
        assertEquals(7, Bareme.points(7_200, 1));   // alice
        assertEquals(4, Bareme.points(14_500, 2));  // bob
        assertEquals(1, Bareme.points(22_100, 3));  // chloe
    }

    @Test
    void reponseHorsDelaiRefusee() {
        assertThrows(IllegalArgumentException.class, () -> Bareme.points(30_001, 1));
    }

    @Test
    void rangInvalideRefuse() {
        assertThrows(IllegalArgumentException.class, () -> Bareme.points(5_000, 0));
        assertThrows(IllegalArgumentException.class, () -> Bareme.points(5_000, 4));
    }
}