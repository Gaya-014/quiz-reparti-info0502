package edu.info0502.quiz.commun;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Stream;

import org.json.JSONObject;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

@Tag("unitaire")
class JsonTest {

    private static final LocalDateTime DATE = LocalDateTime.of(2026, 12, 1, 9, 20, 0);

    // Les 4 questions du jeu de données
    static Stream<Question> questionsDuContrat() {
        return Stream.of(
            new Question("q1", "prof", "Qui connaît la dernière décimale de π ?",
                    List.of("Chuck Norris", "chuck norris"), DATE),
            new Question("q2", "prof", "En quelle année Christophe Colomb a-t-il découvert l'Amérique ?",
                    List.of("1492", "Mille quatre cent quatre-vingt-douze",
                            "mille quatre cent quatre-vingt-douze"), DATE),
            new Question("q3", "prof", "Quelle est la capitale de l'Australie ?",
                    List.of("Canberra", "canberra"), DATE),
            new Question("q4", "animateur", "Combien de côtés a un hexagone ?",
                    List.of("6", "six", "Six"), DATE)
        );
    }

    @ParameterizedTest(name = "aller-retour JSON de {0}")
    @MethodSource("questionsDuContrat")
    void questionAllerRetour(Question q) {
        String texte = q.toJson().toString();
        Question copie = Question.fromJson(new JSONObject(texte));

        assertEquals(q.getId(), copie.getId());
        assertEquals(q.getAuteur(), copie.getAuteur());
        assertEquals(q.getEnonce(), copie.getEnonce());
        assertEquals(q.getReponses(), copie.getReponses());
        assertEquals(q.getDateCreation(), copie.getDateCreation());
    }

    @Test
    void jsonRespecteLeContrat() {
        JSONObject objet = new Question("q3", "prof", "Capitale ?",
                List.of("Canberra"), DATE).toJson();

        assertEquals("q3", objet.getString("id"));
        assertEquals("prof", objet.getString("auteur"));
        assertEquals("Capitale ?", objet.getString("enonce"));
        assertEquals(1, objet.getJSONArray("reponses").length());
        assertEquals("2026-12-01T09:20:00", objet.getString("dateCreation"));
    }

    @Test
    void champManquantRefuse() {
        JSONObject objet = new JSONObject(
                "{\"id\":\"q1\",\"auteur\":\"prof\",\"enonce\":\"Capitale ?\",\"dateCreation\":\"2026-12-01T09:20:00\"}");
        assertThrows(IllegalArgumentException.class, () -> Question.fromJson(objet));
    }

    @Test
    void reponsesVidesRefusees() {
        JSONObject objet = new JSONObject(
                "{\"id\":\"q1\",\"auteur\":\"prof\",\"enonce\":\"Capitale ?\",\"reponses\":[],\"dateCreation\":\"2026-12-01T09:20:00\"}");
        assertThrows(IllegalArgumentException.class, () -> Question.fromJson(objet));
    }

    @Test
    void dateMalEcriteRefusee() {
        JSONObject objet = new JSONObject(
                "{\"id\":\"q1\",\"auteur\":\"prof\",\"enonce\":\"Capitale ?\",\"reponses\":[\"x\"],\"dateCreation\":\"1er décembre\"}");
        assertThrows(IllegalArgumentException.class, () -> Question.fromJson(objet));
    }
}