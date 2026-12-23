package edu.info0502.quiz.commun;

import org.json.JSONObject;


public final class Topics {

    // Le serveur s'abonne avec le joker + : il reçoit les messages de toutes les sessions
    public static final String TOUTES_SESSIONS_MAITRE = "quiz/sessions/+/maitre";
    public static final String TOUTES_SESSIONS_REPONSES = "quiz/sessions/+/reponses";

    private Topics() {
    }

    public static String sessionMaitre(String sessionId) {
        return "quiz/sessions/" + verifier(sessionId) + "/maitre";
    }

    public static String sessionQuestions(String sessionId) {
        return "quiz/sessions/" + verifier(sessionId) + "/questions";
    }

    public static String sessionReponses(String sessionId) {
        return "quiz/sessions/" + verifier(sessionId) + "/reponses";
    }

    public static String sessionInfos(String sessionId) {
        return "quiz/sessions/" + verifier(sessionId) + "/infos";
    }

    public static String maitre(String nickname) {
        return "quiz/maitres/" + verifier(nickname);
    }

    public static String joueur(String nickname) {
        return "quiz/joueurs/" + verifier(nickname);
    }

    // Topics envoyés au joueur dans la réponse à REJOINDRE_SESSION
    public static JSONObject topicsJoueur(String sessionId, String nickname) {
        JSONObject topics = new JSONObject();
        topics.put("questions", sessionQuestions(sessionId));
        topics.put("reponses", sessionReponses(sessionId));
        topics.put("infos", sessionInfos(sessionId));
        topics.put("perso", joueur(nickname));
        return topics;
    }

  
    public static JSONObject topicsMaitre(String sessionId, String nickname) {
        JSONObject topics = new JSONObject();
        topics.put("maitre", sessionMaitre(sessionId));
        topics.put("questions", sessionQuestions(sessionId));
        topics.put("infos", sessionInfos(sessionId));
        topics.put("perso", maitre(nickname));
        return topics;
    }

   
    public static String sessionIdDepuisTopic(String topic) {
        if (topic == null) {
            throw new IllegalArgumentException("Topic absent");
        }
        String[] parties = topic.split("/");
        if (parties.length != 4 || !"quiz".equals(parties[0]) || !"sessions".equals(parties[1])) {
            throw new IllegalArgumentException("Ce topic ne concerne pas une session : " + topic);
        }
        return parties[2];
    }

    
    private static String verifier(String morceau) {
        if (morceau == null || morceau.isBlank()
                || morceau.contains("/") || morceau.contains("+") || morceau.contains("#")) {
            throw new IllegalArgumentException("Nom invalide dans un topic : " + morceau);
        }
        return morceau;
    }
}