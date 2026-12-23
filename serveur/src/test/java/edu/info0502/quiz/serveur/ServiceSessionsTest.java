package edu.info0502.quiz.serveur;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import edu.info0502.quiz.commun.ReponseTcp;

@Tag("unitaire")
class ServiceSessionsTest {

    @TempDir
    Path dossierData;

    private Persistance persistance;
    private ServiceUtilisateurs utilisateurs;
    private ServiceScores scores;
    private ServiceSessions sessions;

    @BeforeEach
    void preparer() {
        persistance = new Persistance(dossierData);
        utilisateurs = new ServiceUtilisateurs(persistance);
        scores = new ServiceScores(persistance);
        sessions = new ServiceSessions(persistance, utilisateurs, scores);

        inscrire("prof", "MAITRE");
        inscrire("animateur", "MAITRE");
        inscrire("alice", "JOUEUR");
        inscrire("bob", "JOUEUR");
    }

    private void inscrire(String nickname, String role) {
        utilisateurs.inscrire(new JSONObject()
                .put("nickname", nickname).put("motDePasse", nickname + "123").put("role", role));
    }

    private static JSONObject nom(String nom) {
        return new JSONObject().put("nom", nom);
    }

    private static JSONObject session(String id) {
        return new JSONObject().put("sessionId", id);
    }

    @Test
    void maitreCreeUneSession() {
        ReponseTcp reponse = sessions.creerSession("prof", nom("Culture G"));

        assertTrue(reponse.estOk());
        assertEquals("s1", reponse.getDonnees().getString("sessionId"));
        JSONObject topics = reponse.getDonnees().getJSONObject("topics");
        assertEquals("quiz/sessions/s1/maitre", topics.getString("maitre"));
        assertEquals("quiz/maitres/prof", topics.getString("perso"));
    }

    @Test
    void joueurNePeutPasCreerDeSession() {
        assertEquals(CodesErreur.ROLE_INTERDIT, sessions.creerSession("alice", nom("Triche")).getCode());
    }

    @Test
    void nomVideRefuse() {
        assertEquals(CodesErreur.DONNEES_INVALIDES, sessions.creerSession("prof", nom("  ")).getCode());
    }

    @Test
    void uneSeuleSessionOuverteParMaitreMaisPlusieursMaitres() {
        sessions.creerSession("prof", nom("Culture G"));

        assertEquals(CodesErreur.SESSION_DEJA_OUVERTE,
                sessions.creerSession("prof", nom("Autre")).getCode());
        assertEquals("s2", sessions.creerSession("animateur", nom("Sciences"))
                .getDonnees().getString("sessionId"));
    }

    @Test
    void joueurRejointEtRecoitSesTopics() {
        sessions.creerSession("prof", nom("Culture G"));
        ReponseTcp reponse = sessions.rejoindreSession("alice", session("s1"));

        assertTrue(reponse.estOk());
        JSONObject topics = reponse.getDonnees().getJSONObject("topics");
        assertEquals("quiz/sessions/s1/questions", topics.getString("questions"));
        assertEquals("quiz/joueurs/alice", topics.getString("perso"));
    }

    @Test
    void listeDesSessionsOuvertesAvecNombreDeJoueurs() {
        sessions.creerSession("prof", nom("Culture G"));
        sessions.rejoindreSession("alice", session("s1"));

        JSONArray liste = sessions.listerSessions().getDonnees().getJSONArray("sessions");

        assertEquals(1, liste.length());
        assertEquals("Culture G", liste.getJSONObject(0).getString("nom"));
        assertEquals(1, liste.getJSONObject(0).getInt("nbJoueurs"));
    }

    @Test
    void erreursPourRejoindre() {
        sessions.creerSession("prof", nom("Culture G"));

        assertEquals(CodesErreur.SESSION_INCONNUE, sessions.rejoindreSession("alice", session("s9")).getCode());
        assertEquals(CodesErreur.ROLE_INTERDIT, sessions.rejoindreSession("animateur", session("s1")).getCode());

        sessions.rejoindreSession("alice", session("s1"));
        assertEquals(CodesErreur.DEJA_EN_SESSION, sessions.rejoindreSession("alice", session("s1")).getCode());
    }

    @Test
    void quitterRenvoieLeScoreQuiEstConserve() {
        sessions.creerSession("prof", nom("Culture G"));
        sessions.rejoindreSession("alice", session("s1"));
        scores.ajouterPoints("alice", "s1", 7);

        ReponseTcp reponse = sessions.quitterSession("alice", session("s1"));

        assertTrue(reponse.estOk());
        assertEquals(7, reponse.getDonnees().getInt("score"));
        assertEquals(CodesErreur.PAS_DANS_LA_SESSION, sessions.quitterSession("alice", session("s1")).getCode());
        assertTrue(sessions.rejoindreSession("alice", session("s1")).estOk());
    }

    @Test
    void seulLeMaitreFermeSaSession() {
        sessions.creerSession("prof", nom("Culture G"));
        sessions.rejoindreSession("alice", session("s1"));

        assertEquals(CodesErreur.ROLE_INTERDIT, sessions.fermerSession("animateur", session("s1")).getCode());
        assertTrue(sessions.fermerSession("prof", session("s1")).estOk());

        assertEquals(CodesErreur.SESSION_FERMEE, sessions.rejoindreSession("bob", session("s1")).getCode());
        assertTrue(sessions.rejoindreSession("alice", session("s1")).getCode().equals(CodesErreur.SESSION_FERMEE));
        assertTrue(sessions.creerSession("prof", nom("Revanche")).estOk());
    }

    @Test
    void deconnexionDuJoueurEtDuMaitre() {
        sessions.creerSession("prof", nom("Culture G"));
        sessions.rejoindreSession("alice", session("s1"));

        assertEquals("s1", sessions.retirerJoueur("alice"));
        assertEquals(0, sessions.joueursDe("s1").size());
        assertNull(sessions.retirerJoueur("alice"));

        assertEquals("s1", sessions.fermerSessionDuMaitre("prof"));
        assertEquals(0, sessions.listerSessions().getDonnees().getJSONArray("sessions").length());
    }

    @Test
    void redemarrageFermeLesSessionsEtContinueLaNumerotation() {
        sessions.creerSession("prof", nom("Culture G"));

        ServiceSessions apres = new ServiceSessions(persistance, utilisateurs, scores);

        assertEquals(0, apres.listerSessions().getDonnees().getJSONArray("sessions").length());
        assertEquals("s2", apres.creerSession("prof", nom("Revanche")).getDonnees().getString("sessionId"));
    }
}