package edu.info0502.quiz.serveur;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import edu.info0502.quiz.commun.Question;

@Tag("unitaire")
class ServiceQuestionsTest {

    @TempDir
    Path dossierData;

    private ServiceQuestions service;

    @BeforeEach
    void preparer() {
        service = new ServiceQuestions(new Persistance(dossierData));
    }

    private static JSONObject question(String enonce, String... reponses) {
        return new JSONObject().put("enonce", enonce).put("reponses", new JSONArray(reponses));
    }

    @Test
    void creationDUneQuestion() {
        Question q = service.creerQuestion("prof",
                question("En quelle année Christophe Colomb a-t-il découvert l'Amérique ?", "1492", "mille quatre cent quatre-vingt-douze"));

        assertEquals("q1", q.getId());
        assertEquals("prof", q.getAuteur());
        assertTrue(q.estCorrecte("1492"));
        assertEquals(q, service.getQuestion("q1"));
    }

    @Test
    void numerotationQ1Q2() {
        service.creerQuestion("prof", question("Capitale de l'Australie ?", "Canberra"));
        Question deuxieme = service.creerQuestion("prof", question("Côtés d'un hexagone ?", "6", "six"));

        assertEquals("q2", deuxieme.getId());
    }

    @Test
    void questionSansReponsesRefusee() {
        assertThrows(IllegalArgumentException.class,
                () -> service.creerQuestion("prof", new JSONObject().put("enonce", "Énoncé")));
        assertThrows(IllegalArgumentException.class,
                () -> service.creerQuestion("prof", question("Énoncé")));
    }

    @Test
    void enonceVideRefuseSansGrillerDeNumero() {
        assertThrows(IllegalArgumentException.class,
                () -> service.creerQuestion("prof", question("  ", "x")));

        assertEquals("q1", service.creerQuestion("prof", question("Capitale ?", "Canberra")).getId());
    }

    @Test
    void questionInconnue() {
        assertNull(service.getQuestion("q9"));
    }

    @Test
    void questionsConserveesApresRedemarrage() {
        service.creerQuestion("prof", question("Capitale de l'Australie ?", "Canberra"));

        ServiceQuestions apres = new ServiceQuestions(new Persistance(dossierData));

        assertEquals(1, apres.nombreQuestions());
        assertTrue(apres.getQuestion("q1").estCorrecte("Canberra"));
        assertEquals("q2", apres.creerQuestion("prof", question("Hexagone ?", "6")).getId());
    }
}