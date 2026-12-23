package edu.info0502.quiz.serveur;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import edu.info0502.quiz.commun.Score;

public class ServiceScores {

    private final Persistance persistance;
    private final Map<String, Score> scores = new LinkedHashMap<>();

    public ServiceScores(Persistance persistance) {
        this.persistance = persistance;
        for (Score score : persistance.chargerScores()) {
            scores.put(score.getNickname(), score);
        }
    }

    // le joueur apparaît dans la session avec 0 point
    public synchronized void inscrireDansSession(String nickname, String sessionId) {
        ajouterPoints(nickname, sessionId, 0);
    }

    public synchronized void ajouterPoints(String nickname, String sessionId, int points) {
        Score score = scores.get(nickname);
        if (score == null) {
            score = new Score(nickname);
            scores.put(nickname, score);
        }
        score.ajouterPoints(sessionId, points);
        persistance.sauvegarderScores(scores.values());
    }

    public synchronized int points(String nickname, String sessionId) {
        Score score = scores.get(nickname);
        if (score == null) {
            return 0;
        }
        return score.getPoints(sessionId);
    }

    public synchronized int total(String nickname) {
        Score score = scores.get(nickname);
        if (score == null) {
            return 0;
        }
        return score.getTotal();
    }

    // sessionId null : classement général
    public synchronized JSONArray classement(String sessionId) {
        List<JSONObject> lignes = new ArrayList<>();
        for (Score score : scores.values()) {
            if (sessionId == null) {
                lignes.add(ligne(score.getNickname(), score.getTotal()));
            } else if (score.getParSession().containsKey(sessionId)) {
                lignes.add(ligne(score.getNickname(), score.getPoints(sessionId)));
            }
        }
        lignes.sort(new ComparateurClassement());
        return new JSONArray(lignes);
    }

    private static JSONObject ligne(String nickname, int points) {
        JSONObject ligne = new JSONObject();
        ligne.put("nickname", nickname);
        ligne.put("points", points);
        return ligne;
    }

    // plus de points d'abord, puis ordre alphabétique en cas d'égalité
    private static class ComparateurClassement implements Comparator<JSONObject> {
        @Override
        public int compare(JSONObject a, JSONObject b) {
            int pointsA = a.getInt("points");
            int pointsB = b.getInt("points");
            if (pointsA != pointsB) {
                return pointsB - pointsA;
            }
            return a.getString("nickname").compareTo(b.getString("nickname"));
        }
    }
}