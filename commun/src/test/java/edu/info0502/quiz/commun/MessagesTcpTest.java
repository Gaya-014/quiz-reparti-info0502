package edu.info0502.quiz.commun;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.json.JSONObject;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

@Tag("unitaire")
class MessagesTcpTest {

    @Test
    void requeteAllerRetourSurUneLigne() {
        JSONObject donnees = new JSONObject()
                .put("nickname", "alice")
                .put("motDePasse", "alice123")
                .put("role", "JOUEUR");
        RequeteTcp requete = new RequeteTcp("INSCRIPTION", donnees);

        String ligne = requete.toLigne();
        assertFalse(ligne.contains("\n"));

        RequeteTcp recue = RequeteTcp.fromLigne(ligne);
        assertEquals("INSCRIPTION", recue.getType());
        assertEquals("alice", recue.getDonnees().getString("nickname"));
        assertEquals("JOUEUR", recue.getDonnees().getString("role"));
    }

    @Test
    void requeteSansDonneesAcceptee() {
        RequeteTcp recue = RequeteTcp.fromLigne("{\"type\":\"LISTER_SESSIONS\"}");
        assertEquals("LISTER_SESSIONS", recue.getType());
        assertTrue(recue.getDonnees().isEmpty());
    }

    @ParameterizedTest(name = "ligne refusée : [{0}]")
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "bonjour", "[1,2,3]", "{\"donnees\":{}}"})
    void lignesInvalidesRefusees(String ligne) {
        assertThrows(IllegalArgumentException.class, () -> RequeteTcp.fromLigne(ligne));
    }

    @Test
    void reponseOkRespecteLeFormat() {
        JSONObject objet = ReponseTcp.ok("Inscription réussie", null).toJson();

        assertEquals("OK", objet.getString("statut"));
        assertEquals("OK", objet.getString("code"));
        assertEquals("Inscription réussie", objet.getString("message"));
        assertTrue(objet.getJSONObject("donnees").isEmpty());
    }

    @Test
    void reponseErreurRespecteLeFormat() {
        ReponseTcp reponse = ReponseTcp.erreur("NICKNAME_PRIS", "Ce nickname est déjà utilisé");

        assertFalse(reponse.estOk());
        assertEquals("ERREUR", reponse.getStatut());
        assertEquals("NICKNAME_PRIS", reponse.getCode());
    }

    @Test
    void reponseAllerRetour() {
        ReponseTcp envoyee = ReponseTcp.ok("Bienvenue dans la session Culture G",
                new JSONObject().put("sessionId", "s1"));

        ReponseTcp recue = ReponseTcp.fromLigne(envoyee.toLigne());

        assertTrue(recue.estOk());
        assertEquals("Bienvenue dans la session Culture G", recue.getMessage());
        assertEquals("s1", recue.getDonnees().getString("sessionId"));
    }

    @Test
    void statutInconnuRefuse() {
        String ligne = "{\"statut\":\"PEUT_ETRE\",\"code\":\"OK\",\"message\":\"\",\"donnees\":{}}";
        assertThrows(IllegalArgumentException.class, () -> ReponseTcp.fromLigne(ligne));
    }
}