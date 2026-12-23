package edu.info0502.quiz.commun;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.json.JSONObject;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

@Tag("unitaire")
class TopicsTest {

    @Test
    void topicsDeSession() {
        assertEquals("quiz/sessions/s1/maitre", Topics.sessionMaitre("s1"));
        assertEquals("quiz/sessions/s1/questions", Topics.sessionQuestions("s1"));
        assertEquals("quiz/sessions/s1/reponses", Topics.sessionReponses("s1"));
        assertEquals("quiz/sessions/s1/infos", Topics.sessionInfos("s1"));
    }

    @Test
    void topicsPersonnels() {
        assertEquals("quiz/maitres/prof", Topics.maitre("prof"));
        assertEquals("quiz/joueurs/alice", Topics.joueur("alice"));
    }

    @Test
    void jokersDuServeur() {
        assertEquals("quiz/sessions/+/maitre", Topics.TOUTES_SESSIONS_MAITRE);
        assertEquals("quiz/sessions/+/reponses", Topics.TOUTES_SESSIONS_REPONSES);
    }

    @Test
    void topicsEnvoyesAuJoueur() {
        JSONObject topics = Topics.topicsJoueur("s1", "alice");

        assertEquals("quiz/sessions/s1/questions", topics.getString("questions"));
        assertEquals("quiz/sessions/s1/reponses", topics.getString("reponses"));
        assertEquals("quiz/sessions/s1/infos", topics.getString("infos"));
        assertEquals("quiz/joueurs/alice", topics.getString("perso"));
    }

    @ParameterizedTest(name = "{0} -> session {1}")
    @CsvSource({
        "quiz/sessions/s1/reponses, s1",
        "quiz/sessions/s42/maitre,  s42"
    })
    void sessionRetrouveeDansLeTopic(String topic, String attendu) {
        assertEquals(attendu, Topics.sessionIdDepuisTopic(topic));
    }

    @Test
    void topicSansSessionRefuse() {
        assertThrows(IllegalArgumentException.class,
                () -> Topics.sessionIdDepuisTopic("quiz/joueurs/alice"));
    }

    @ParameterizedTest(name = "nom refusé dans un topic : [{0}]")
    @ValueSource(strings = {"", " ", "a/b", "a+b", "a#b"})
    void caracteresSpeciauxRefuses(String nom) {
        assertThrows(IllegalArgumentException.class, () -> Topics.joueur(nom));
    }
}