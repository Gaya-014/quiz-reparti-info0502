package edu.info0502.quiz.serveur;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;

import edu.info0502.quiz.commun.Bareme;
import edu.info0502.quiz.commun.MessageMqtt;
import edu.info0502.quiz.commun.Question;
import edu.info0502.quiz.commun.Topics;

// Reçoit les messages MQTT des maîtres et des joueurs, gère les tours et publie les résultats
public class ServiceJeu implements ReceptionMqtt {

    public static final int ABSENCES_MAX = 5;
    public static final String RAISON_EJECTION = "5 questions consécutives sans réponse";

    private ServiceSessions sessions;
    private ServiceQuestions questions;
    private ServiceScores scores;
    private Publieur publieur;

    private Map<String, TourDeQuestion> tours = new HashMap<>();   // sessionId -> dernier tour
    private Map<String, Integer> numeros = new HashMap<>();        // sessionId -> numéro du dernier tour
    private Map<String, Integer> absences = new HashMap<>();       // nickname -> tours de suite sans réponse

    public ServiceJeu(ServiceSessions sessions, ServiceQuestions questions, ServiceScores scores) {
        this.sessions = sessions;
        this.questions = questions;
        this.scores = scores;
    }

    public void setPublieur(Publieur publieur) {
        this.publieur = publieur;
    }

    @Override
    public void messageRecu(String sessionId, String canal, MessageMqtt message) {
        long maintenant = System.currentTimeMillis();

        if (canal.equals("reponses")) {
            if (message.getType().equals("REPONSE")) {
                recevoirReponse(sessionId, message, maintenant);
            }
            return;
        }

        String maitre = sessions.maitreDe(sessionId);
        if (maitre == null || !maitre.equals(message.getEmetteur())) {
            ServeurTcp.journal("Message ignoré : " + message.getEmetteur() + " n'est pas le maître de " + sessionId);
            return;
        }
        if (message.getType().equals("CREER_QUESTION")) {
            creerQuestion(message);
        } else if (message.getType().equals("POSER_QUESTION")) {
            poserQuestion(sessionId, message, maintenant);
        }
    }

    private synchronized void creerQuestion(MessageMqtt message) {
        String maitre = message.getEmetteur();
        try {
            Question question = questions.creerQuestion(maitre, message.getDonnees());
            envoyerAuMaitre(maitre, "QUESTION_ENREGISTREE", new JSONObject().put("questionId", question.getId()));
            ServeurTcp.journal("Question " + question.getId() + " créée par " + maitre);
        } catch (IllegalArgumentException e) {
            erreurAuMaitre(maitre, CodesErreur.QUESTION_INVALIDE, e.getMessage());
        }
    }

    synchronized void poserQuestion(String sessionId, MessageMqtt message, long maintenant) {
        String maitre = message.getEmetteur();
        TourDeQuestion actuel = tours.get(sessionId);
        if (actuel != null && !actuel.estTermine()) {
            erreurAuMaitre(maitre, CodesErreur.TOUR_EN_COURS, "Un tour est déjà en cours");
            return;
        }
        String questionId = message.getDonnees().optString("questionId");
        Question question = questions.getQuestion(questionId);
        if (question == null) {
            erreurAuMaitre(maitre, CodesErreur.QUESTION_INCONNUE, "Question inconnue : " + questionId);
            return;
        }
        List<String> joueurs = sessions.joueursDe(sessionId);
        if (joueurs.isEmpty()) {
            erreurAuMaitre(maitre, CodesErreur.PAS_DE_JOUEUR, "Aucun joueur dans la session");
            return;
        }

        int numero = numeros.getOrDefault(sessionId, 0) + 1;
        numeros.put(sessionId, numero);
        TourDeQuestion tour = new TourDeQuestion(numero, question, maintenant, joueurs);
        tours.put(sessionId, tour);
        sessions.noterQuestionPosee(sessionId, questionId);

        envoyerAuMaitre(maitre, "QUESTION_LANCEE",
                new JSONObject().put("numero", numero).put("questionId", questionId));
        JSONObject donnees = new JSONObject();
        donnees.put("numero", numero);
        donnees.put("enonce", question.getEnonce());
        donnees.put("duree", Bareme.DUREE_MAX_MS / 1000);
        donnees.put("debut", maintenant);
        publier(Topics.sessionQuestions(sessionId), "QUESTION", donnees);
        ServeurTcp.journal("Question " + questionId + " lancée dans " + sessionId + " (tour " + numero + ")");

        lancerChrono(sessionId, tour);
    }

    private void lancerChrono(String sessionId, TourDeQuestion tour) {
        Thread chrono = new Thread(() -> {
            try {
                Thread.sleep(Bareme.DUREE_MAX_MS);
            } catch (InterruptedException e) {
                return;
            }
            finDuTemps(sessionId, tour, System.currentTimeMillis());
        });
        chrono.setDaemon(true);
        chrono.start();
    }

    synchronized void finDuTemps(String sessionId, TourDeQuestion tour, long maintenant) {
        if (tours.get(sessionId) != tour) {
            return;
        }
        if (tour.terminerSiTempsEcoule(maintenant)) {
            finirTour(sessionId, tour);
        }
    }

    synchronized void recevoirReponse(String sessionId, MessageMqtt message, long maintenant) {
        String joueur = message.getEmetteur();
        TourDeQuestion tour = tours.get(sessionId);
        if (tour == null || !sessions.joueursDe(sessionId).contains(joueur)) {
            ServeurTcp.journal("Réponse ignorée de " + joueur + " (pas dans la session " + sessionId + " ou pas de tour)");
            return;
        }

        JSONObject donnees = message.getDonnees();
        JSONObject resultat;
        if (donnees.optInt("numero") != tour.getNumero()) {
            resultat = new JSONObject().put("numero", donnees.optInt("numero")).put("statut", "HORS_DELAI");
        } else {
            resultat = tour.repondre(joueur, donnees.optString("texte"), maintenant);
            if (resultat == null) {
                ServeurTcp.journal("Réponse ignorée de " + joueur + " (arrivé pendant la question)");
                return;
            }
        }
        publier(Topics.joueur(joueur), "RESULTAT_REPONSE", resultat);

        if (resultat.optBoolean("correcte")) {
            scores.ajouterPoints(joueur, sessionId, resultat.getInt("points"));
            if (tour.estTermine()) {
                finirTour(sessionId, tour);
            } else {
                JSONObject dernier = new JSONObject().put("nickname", joueur).put("rang", resultat.getInt("rang"));
                publier(Topics.sessionInfos(sessionId), "EVOLUTION", new JSONObject()
                        .put("numero", tour.getNumero())
                        .put("nbBonnesReponses", tour.nombreBonnesReponses())
                        .put("dernierGagnant", dernier));
            }
        }
    }

    private void finirTour(String sessionId, TourDeQuestion tour) {
        JSONObject fin = new JSONObject();
        fin.put("numero", tour.getNumero());
        fin.put("raison", tour.getRaison());
        fin.put("bonneReponse", tour.getQuestion().getReponses().get(0));
        fin.put("gagnants", tour.getGagnants());
        publier(Topics.sessionInfos(sessionId), "FIN_QUESTION", fin);

        String maitre = sessions.maitreDe(sessionId);
        if (maitre != null) {
            envoyerAuMaitre(maitre, "TOUR_TERMINE", new JSONObject()
                    .put("numero", tour.getNumero())
                    .put("raison", tour.getRaison())
                    .put("gagnants", tour.getGagnants()));
        }
        ServeurTcp.journal("Fin du tour " + tour.getNumero() + " dans " + sessionId + " (" + tour.getRaison() + ")");

        List<String> absents = tour.absents();
        for (String joueur : sessions.joueursDe(sessionId)) {
            if (absents.contains(joueur)) {
                int nombre = absences.getOrDefault(joueur, 0) + 1;
                absences.put(joueur, nombre);
                if (nombre >= ABSENCES_MAX) {
                    ejecter(sessionId, joueur);
                }
            } else {
                absences.put(joueur, 0);
            }
        }
    }

    private void ejecter(String sessionId, String joueur) {
        sessions.retirerJoueur(joueur);
        absences.remove(joueur);
        publier(Topics.joueur(joueur), "EJECTION", new JSONObject()
                .put("raison", RAISON_EJECTION)
                .put("score", scores.points(joueur, sessionId)));
        publier(Topics.sessionInfos(sessionId), "JOUEUR_EJECTE", new JSONObject()
                .put("nickname", joueur)
                .put("raison", RAISON_EJECTION));
        ServeurTcp.journal(joueur + " éjecté de " + sessionId);
    }

    // Appelés par GestionnaireClient (requêtes TCP)
    public synchronized void joueurArrive(String sessionId, String nickname) {
        absences.put(nickname, 0);
        publier(Topics.sessionInfos(sessionId), "JOUEUR_ARRIVE", new JSONObject().put("nickname", nickname));
    }

    public synchronized void joueurParti(String sessionId, String nickname) {
        absences.remove(nickname);
        publier(Topics.sessionInfos(sessionId), "JOUEUR_PARTI", new JSONObject().put("nickname", nickname));
    }

    public synchronized void sessionFermee(String sessionId) {
        tours.remove(sessionId);
        publier(Topics.sessionInfos(sessionId), "SESSION_FERMEE",
                new JSONObject().put("classement", scores.classement(sessionId)));
    }

    // Pour les tests
    synchronized TourDeQuestion getTour(String sessionId) {
        return tours.get(sessionId);
    }

    synchronized int absencesDe(String nickname) {
        return absences.getOrDefault(nickname, 0);
    }

    private void envoyerAuMaitre(String maitre, String type, JSONObject donnees) {
        publier(Topics.maitre(maitre), type, donnees);
    }

    private void erreurAuMaitre(String maitre, String code, String texte) {
        envoyerAuMaitre(maitre, "ERREUR", new JSONObject().put("code", code).put("message", texte));
    }

    private void publier(String topic, String type, JSONObject donnees) {
        if (publieur != null) {
            publieur.publier(topic, MessageMqtt.creer(type, MessageMqtt.EMETTEUR_SERVEUR, donnees));
        }
    }
}