package edu.info0502.quiz.serveur;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;

import org.json.JSONArray;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

@Tag("unitaire")
class ServiceScoresTest {

    @TempDir
    Path dossierData;

    private ServiceScores scores;

    @BeforeEach
    void preparer() {
        scores = new ServiceScores(new Persistance(dossierData));
    }

    @Test
    void nouveauJoueurAZero() {
        assertEquals(0, scores.points("alice", "s1"));
        assertEquals(0, scores.total("alice"));
    }

    @Test
    void classementDuScenarioDeReference() {
        scores.inscrireDansSession("dylan", "s1");
        scores.ajouterPoints("chloe", "s1", 1);
        scores.ajouterPoints("alice", "s1", 7);
        scores.ajouterPoints("bob", "s1", 4);

        JSONArray classement = scores.classement("s1");

        assertEquals(4, classement.length());
        assertEquals("alice", classement.getJSONObject(0).getString("nickname"));
        assertEquals(7, classement.getJSONObject(0).getInt("points"));
        assertEquals("bob", classement.getJSONObject(1).getString("nickname"));
        assertEquals("chloe", classement.getJSONObject(2).getString("nickname"));
        assertEquals("dylan", classement.getJSONObject(3).getString("nickname"));
        assertEquals(0, classement.getJSONObject(3).getInt("points"));
    }

    @Test
    void classementGlobalUtiliseLeTotal() {
        scores.ajouterPoints("alice", "s1", 7);
        scores.ajouterPoints("alice", "s2", 6);
        scores.ajouterPoints("bob", "s1", 10);

        JSONArray classement = scores.classement(null);

        assertEquals("alice", classement.getJSONObject(0).getString("nickname"));
        assertEquals(13, classement.getJSONObject(0).getInt("points"));
    }

    @Test
    void egaliteDepartageeParNickname() {
        scores.ajouterPoints("bob", "s1", 5);
        scores.ajouterPoints("alice", "s1", 5);

        assertEquals("alice", scores.classement("s1").getJSONObject(0).getString("nickname"));
    }

    @Test
    void sessionSansJoueurDonneClassementVide() {
        scores.ajouterPoints("alice", "s1", 7);

        assertEquals(0, scores.classement("s2").length());
    }

    @Test
    void scoresConservesApresRedemarrage() {
        scores.ajouterPoints("alice", "s1", 7);

        ServiceScores apresRedemarrage = new ServiceScores(new Persistance(dossierData));

        assertEquals(7, apresRedemarrage.points("alice", "s1"));
    }
}