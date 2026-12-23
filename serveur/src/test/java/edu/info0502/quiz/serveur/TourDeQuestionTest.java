package edu.info0502.quiz.serveur;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import edu.info0502.quiz.commun.Question;

@Tag("unitaire")
class TourDeQuestionTest {

    // heure de début du tour (en ms) : les temps de réponse sont comptés à partir d'elle
    private static final long T0 = 1_000_000L;

    private Question q2;
    private Question q3;

    @BeforeEach
    void preparer() {
        LocalDateTime date = LocalDateTime.of(2026, 12, 1, 9, 20, 0);
        q2 = new Question("q2", "prof", "En quelle année Christophe Colomb a-t-il découvert l'Amérique ?",
                List.of("1492", "Mille quatre cent quatre-vingt-douze", "mille quatre cent quatre-vingt-douze"), date);
        q3 = new Question("q3", "prof", "Quelle est la capitale de l'Australie ?",
                List.of("Canberra", "canberra"), date);
    }

    @Test
    @DisplayName("Scénario de référence D6 : alice 7 pts, bob 4 pts, chloe 1 pt, dylan absent")
    void scenarioDeReference() {
        TourDeQuestion tour = new TourDeQuestion(1, q2, T0, List.of("alice", "bob", "chloe", "dylan"));

        JSONObject alice = tour.repondre("alice", "1492", T0 + 7200);
        assertTrue(alice.getBoolean("correcte"));
        assertEquals(1, alice.getInt("rang"));
        assertEquals(7200, alice.getLong("tempsMs"));
        assertEquals(7, alice.getInt("points"));

        assertFalse(tour.repondre("bob", "1429", T0 + 9000).getBoolean("correcte"));

        JSONObject bob = tour.repondre("bob", "1492", T0 + 14500);
        assertEquals(2, bob.getInt("rang"));
        assertEquals(4, bob.getInt("points"));

        JSONObject chloe = tour.repondre("chloe", "mille quatre cent quatre-vingt-douze", T0 + 22100);
        assertEquals(3, chloe.getInt("rang"));
        assertEquals(1, chloe.getInt("points"));

        assertTrue(tour.estTermine());
        assertEquals(TourDeQuestion.TROIS_BONNES_REPONSES, tour.getRaison());
        assertEquals(List.of("dylan"), tour.absents());
        assertEquals(3, tour.getGagnants().length());
    }

    @Test
    @DisplayName("Deuxième réponse d'un joueur qui a déjà trouvé : DEJA_TROUVE")
    void dejaTrouve() {
        TourDeQuestion tour = new TourDeQuestion(1, q3, T0, List.of("alice", "bob"));
        tour.repondre("alice", "Canberra", T0 + 5000);

        assertEquals("DEJA_TROUVE", tour.repondre("alice", "canberra", T0 + 12000).getString("statut"));
        assertEquals(1, tour.nombreBonnesReponses());
    }

    @Test
    @DisplayName("Réponse après 30 s : HORS_DELAI")
    void horsDelai() {
        TourDeQuestion tour = new TourDeQuestion(1, q3, T0, List.of("alice"));

        assertEquals("HORS_DELAI", tour.repondre("alice", "Canberra", T0 + 30001).getString("statut"));
    }

    @Test
    @DisplayName("Réponse à 30 s pile : acceptée, 5 points (1er joueur)")
    void reponseA30Secondes() {
        TourDeQuestion tour = new TourDeQuestion(1, q3, T0, List.of("alice"));

        assertEquals(5, tour.repondre("alice", "Canberra", T0 + 30000).getInt("points"));
    }

    @Test
    @DisplayName("Après 3 bonnes réponses, le tour est fini : HORS_DELAI")
    void apresTroisBonnesReponses() {
        TourDeQuestion tour = new TourDeQuestion(1, q3, T0, List.of("alice", "bob", "chloe", "dylan"));
        tour.repondre("alice", "Canberra", T0 + 2000);
        tour.repondre("bob", "Canberra", T0 + 3000);
        tour.repondre("chloe", "Canberra", T0 + 4000);

        assertEquals("HORS_DELAI", tour.repondre("dylan", "Canberra", T0 + 5000).getString("statut"));
    }

    @Test
    @DisplayName("Scénario D9 : une seule bonne réponse, fin au bout de 30 s (TEMPS_ECOULE)")
    void finAuTemps() {
        TourDeQuestion tour = new TourDeQuestion(2, q3, T0, List.of("alice", "dylan"));
        assertEquals(7, tour.repondre("alice", "Canberra", T0 + 8000).getInt("points"));

        assertFalse(tour.terminerSiTempsEcoule(T0 + 29999));
        assertTrue(tour.terminerSiTempsEcoule(T0 + 30000));
        assertEquals(TourDeQuestion.TEMPS_ECOULE, tour.getRaison());
        assertEquals(List.of("dylan"), tour.absents());

        assertEquals("HORS_DELAI", tour.repondre("dylan", "Sydney", T0 + 31000).getString("statut"));
        assertFalse(tour.terminerSiTempsEcoule(T0 + 31000));
    }

    @Test
    @DisplayName("Joueur arrivé pendant la question : réponse ignorée")
    void joueurArriveEnCours() {
        TourDeQuestion tour = new TourDeQuestion(1, q3, T0, List.of("alice"));

        assertNull(tour.repondre("eve", "Canberra", T0 + 5000));
    }

    @Test
    @DisplayName("Une mauvaise réponse compte comme une participation (pas d'absence)")
    void mauvaiseReponsePasAbsent() {
        TourDeQuestion tour = new TourDeQuestion(1, q3, T0, List.of("alice", "bob"));
        tour.repondre("bob", "Sydney", T0 + 5000);

        assertEquals(List.of("alice"), tour.absents());
    }

    @Test
    @DisplayName("10 bonnes réponses en même temps : exactement 3 gagnants, rangs 1, 2, 3")
    void reponsesSimultanees() throws InterruptedException {
        List<String> joueurs = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            joueurs.add("joueur" + i);
        }
        TourDeQuestion tour = new TourDeQuestion(1, q3, T0, joueurs);

        List<Thread> threads = new ArrayList<>();
        for (String joueur : joueurs) {
            threads.add(new Thread(() -> tour.repondre(joueur, "Canberra", T0 + 5000)));
        }
        for (Thread t : threads) {
            t.start();
        }
        for (Thread t : threads) {
            t.join();
        }

        assertEquals(3, tour.nombreBonnesReponses());
        JSONArray gagnants = tour.getGagnants();
        for (int i = 0; i < 3; i++) {
            assertEquals(i + 1, gagnants.getJSONObject(i).getInt("rang"));
        }
        assertTrue(tour.estTermine());
    }
}