package edu.info0502.quiz.serveur;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import edu.info0502.quiz.commun.MessageMqtt;

@Tag("unitaire")
class ServiceJeuTest {

    @TempDir
    Path dossierData;

    private ServiceSessions sessions;
    private ServiceQuestions questions;
    private ServiceScores scores;
    private ServiceJeu jeu;
    private List<String> publies = new ArrayList<>();   // "topic|type|données"
    private long t0;

    @BeforeEach
    void preparer() {
        Persistance persistance = new Persistance(dossierData);
        ServiceUtilisateurs utilisateurs = new ServiceUtilisateurs(persistance);
        scores = new ServiceScores(persistance);
        sessions = new ServiceSessions(persistance, utilisateurs, scores);
        questions = new ServiceQuestions(persistance);
        jeu = new ServiceJeu(sessions, questions, scores);

        // faux publieur : il garde les messages au lieu de les envoyer au broker
        jeu.setPublieur((topic, message) -> publies.add(topic + "|" + message.getType() + "|" + message.getDonnees()));

        inscrire(utilisateurs, "prof", "MAITRE");
        inscrire(utilisateurs, "animateur", "MAITRE");
        for (String joueur : List.of("alice", "bob", "chloe", "dylan")) {
            inscrire(utilisateurs, joueur, "JOUEUR");
        }
        sessions.creerSession("prof", new JSONObject().put("nom", "Culture G"));
        for (String joueur : List.of("alice", "bob", "chloe", "dylan")) {
            sessions.rejoindreSession(joueur, new JSONObject().put("sessionId", "s1"));
        }
        t0 = System.currentTimeMillis();
    }

    private static void inscrire(ServiceUtilisateurs utilisateurs, String nickname, String role) {
        utilisateurs.inscrire(new JSONObject().put("nickname", nickname).put("motDePasse", "mdp123").put("role", role));
    }

    private void creerQuestion(String enonce, String... reponses) {
        JSONObject donnees = new JSONObject().put("enonce", enonce).put("reponses", new JSONArray(reponses));
        jeu.messageRecu("s1", "maitre", MessageMqtt.creer("CREER_QUESTION", "prof", donnees));
    }

    private void poser(String questionId, long heure) {
        jeu.poserQuestion("s1", MessageMqtt.creer("POSER_QUESTION", "prof",
                new JSONObject().put("questionId", questionId)), heure);
    }

    private void repondre(String joueur, int numero, String texte, long heure) {
        jeu.recevoirReponse("s1", MessageMqtt.creer("REPONSE", joueur,
                new JSONObject().put("numero", numero).put("texte", texte)), heure);
    }

    // premier message publié sur ce topic avec ce type (null si aucun)
    private String trouver(String topic, String type) {
        for (String ligne : publies) {
            if (ligne.startsWith(topic + "|" + type + "|")) {
                return ligne;
            }
        }
        return null;
    }

    private int compter(String type) {
        int nombre = 0;
        for (String ligne : publies) {
            if (ligne.contains("|" + type + "|")) {
                nombre++;
            }
        }
        return nombre;
    }

    @Test
    @DisplayName("Le maître crée une question : QUESTION_ENREGISTREE q1")
    void creerQuestion() {
        creerQuestion("Quelle est la capitale de l'Australie ?", "Canberra");

        String message = trouver("quiz/maitres/prof", "QUESTION_ENREGISTREE");
        assertTrue(message != null && message.contains("q1"));
    }

    @Test
    @DisplayName("Question sans réponse : ERREUR QUESTION_INVALIDE")
    void questionInvalide() {
        creerQuestion("Énoncé sans réponse");

        assertTrue(trouver("quiz/maitres/prof", "ERREUR").contains(CodesErreur.QUESTION_INVALIDE));
    }

    @Test
    @DisplayName("Un joueur qui se fait passer pour le maître est ignoré")
    void fauxMaitreIgnore() {
        JSONObject donnees = new JSONObject().put("enonce", "Triche ?").put("reponses", new JSONArray().put("oui"));
        jeu.messageRecu("s1", "maitre", MessageMqtt.creer("CREER_QUESTION", "alice", donnees));

        assertEquals(0, questions.nombreQuestions());
        assertTrue(publies.isEmpty());
    }

    @Test
    @DisplayName("Lancement refusé : QUESTION_INCONNUE, TOUR_EN_COURS, PAS_DE_JOUEUR")
    void erreursDeLancement() {
        poser("q9", t0);
        assertTrue(trouver("quiz/maitres/prof", "ERREUR").contains(CodesErreur.QUESTION_INCONNUE));

        creerQuestion("Capitale de l'Australie ?", "Canberra");
        poser("q1", t0);
        publies.clear();
        poser("q1", t0 + 1000);
        assertTrue(trouver("quiz/maitres/prof", "ERREUR").contains(CodesErreur.TOUR_EN_COURS));

        sessions.creerSession("animateur", new JSONObject().put("nom", "Sciences"));
        jeu.poserQuestion("s2", MessageMqtt.creer("POSER_QUESTION", "animateur",
                new JSONObject().put("questionId", "q1")), t0);
        assertTrue(trouver("quiz/maitres/animateur", "ERREUR").contains(CodesErreur.PAS_DE_JOUEUR));
    }

    @Test
    @DisplayName("Scénario D6 complet : messages, points et absences")
    void scenarioD6() {
        creerQuestion("En quelle année Christophe Colomb a-t-il découvert l'Amérique ?",
                "1492", "mille quatre cent quatre-vingt-douze");
        publies.clear();
        poser("q1", t0);

        assertTrue(trouver("quiz/maitres/prof", "QUESTION_LANCEE") != null);
        String question = trouver("quiz/sessions/s1/questions", "QUESTION");
        assertTrue(question.contains("Colomb"));
        assertFalse(question.contains("1492"));   // les réponses ne sont jamais envoyées aux joueurs

        repondre("alice", 1, "1492", t0 + 7200);
        repondre("bob", 1, "1429", t0 + 9000);
        repondre("bob", 1, "1492", t0 + 14500);
        repondre("chloe", 1, "mille quatre cent quatre-vingt-douze", t0 + 22100);

        assertTrue(trouver("quiz/joueurs/alice", "RESULTAT_REPONSE").contains("\"points\":7"));
        assertEquals(2, compter("EVOLUTION"));
        assertTrue(trouver("quiz/sessions/s1/infos", "FIN_QUESTION").contains("TROIS_BONNES_REPONSES"));
        assertTrue(trouver("quiz/maitres/prof", "TOUR_TERMINE") != null);

        assertEquals(7, scores.points("alice", "s1"));
        assertEquals(4, scores.points("bob", "s1"));
        assertEquals(1, scores.points("chloe", "s1"));
        assertEquals(1, jeu.absencesDe("dylan"));
        assertEquals(0, jeu.absencesDe("alice"));
    }

    @Test
    @DisplayName("Scénario D9 : fin à 30 s (TEMPS_ECOULE) puis réponse HORS_DELAI")
    void scenarioD9() {
        creerQuestion("Quelle est la capitale de l'Australie ?", "Canberra", "canberra");
        poser("q1", t0);
        repondre("alice", 1, "Canberra", t0 + 8000);

        jeu.finDuTemps("s1", jeu.getTour("s1"), t0 + 30000);
        assertTrue(trouver("quiz/sessions/s1/infos", "FIN_QUESTION").contains("TEMPS_ECOULE"));

        repondre("dylan", 1, "Sydney", t0 + 31000);
        assertTrue(trouver("quiz/joueurs/dylan", "RESULTAT_REPONSE").contains("HORS_DELAI"));
    }

    @Test
    @DisplayName("Réponse d'un joueur absent de la session : ignorée")
    void joueurHorsSessionIgnore() {
        creerQuestion("Capitale de l'Australie ?", "Canberra");
        poser("q1", t0);
        repondre("eve", 1, "Canberra", t0 + 5000);

        assertEquals(null, trouver("quiz/joueurs/eve", "RESULTAT_REPONSE"));
    }

    @Test
    @DisplayName("5 tours sans répondre : dylan est éjecté et garde son score")
    void ejectionApresCinqAbsences() {
        creerQuestion("Capitale de l'Australie ?", "Canberra");
        for (int tour = 1; tour <= 5; tour++) {
            long debut = t0 + tour * 100_000L;
            poser("q1", debut);
            repondre("alice", tour, "Canberra", debut + 5000);
            repondre("bob", tour, "Sydney", debut + 6000);
            repondre("chloe", tour, "Sydney", debut + 6000);
            jeu.finDuTemps("s1", jeu.getTour("s1"), debut + 30000);
        }

        assertTrue(trouver("quiz/joueurs/dylan", "EJECTION") != null);
        assertTrue(trouver("quiz/sessions/s1/infos", "JOUEUR_EJECTE").contains("dylan"));
        assertFalse(sessions.joueursDe("s1").contains("dylan"));
        assertTrue(sessions.joueursDe("s1").contains("bob"));
    }

    @Test
    @DisplayName("Arrivée d'un joueur et fermeture de session : JOUEUR_ARRIVE, SESSION_FERMEE")
    void arriveeEtFermeture() {
        jeu.joueurArrive("s1", "alice");
        jeu.sessionFermee("s1");

        assertTrue(trouver("quiz/sessions/s1/infos", "JOUEUR_ARRIVE").contains("alice"));
        assertTrue(trouver("quiz/sessions/s1/infos", "SESSION_FERMEE").contains("classement"));
    }
}