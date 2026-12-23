package edu.info0502.quiz.commun;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

@Tag("unitaire")
class ScoreTest {

    private Score alice;

    @BeforeEach
    void preparer() {
        alice = new Score("alice");
    }

    @Test
    void nouveauScoreVautZero() {
        assertEquals(0, alice.getTotal());
        assertEquals(0, alice.getPoints("s1"));
    }

    @Test
    void pointsCumulesParSession() {
        alice.ajouterPoints("s1", 7);
        alice.ajouterPoints("s1", 5);
        alice.ajouterPoints("s2", 6);

        assertEquals(12, alice.getPoints("s1"));
        assertEquals(6, alice.getPoints("s2"));
        assertEquals(18, alice.getTotal());
    }

    @Test
    void pointsNegatifsRefuses() {
        assertThrows(IllegalArgumentException.class, () -> alice.ajouterPoints("s1", -3));
    }

    @Test
    void sessionVideRefusee() {
        assertThrows(IllegalArgumentException.class, () -> alice.ajouterPoints(" ", 5));
    }

    @Test
    void nicknameInvalideRefuse() {
        assertThrows(IllegalArgumentException.class, () -> new Score("alice dupont"));
    }

    @Test
    void parSessionNonModifiable() {
        alice.ajouterPoints("s1", 7);
        assertThrows(UnsupportedOperationException.class,
                () -> alice.getParSession().put("s1", 1000));
    }

    @Test
    void jsonRespecteLeFormat() {
        alice.ajouterPoints("s1", 12);
        alice.ajouterPoints("s2", 6);
        JSONObject objet = alice.toJson();

        assertEquals("alice", objet.getString("nickname"));
        assertEquals(18, objet.getInt("total"));
        assertEquals(12, objet.getJSONObject("parSession").getInt("s1"));
    }

    @Test
    void jsonAllerRetourEtTotalRecalcule() {
        JSONObject objet = new JSONObject(
                "{\"nickname\":\"alice\",\"total\":999,\"parSession\":{\"s1\":12,\"s2\":6}}");
        Score copie = Score.fromJson(objet);

        assertEquals(12, copie.getPoints("s1"));
        assertEquals(18, copie.getTotal());
    }

    @Test
    void parSessionAbsentRefuse() {
        JSONObject objet = new JSONObject("{\"nickname\":\"alice\",\"total\":18}");
        assertThrows(IllegalArgumentException.class, () -> Score.fromJson(objet));
    }
}