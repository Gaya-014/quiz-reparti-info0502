package edu.info0502.quiz.commun;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

import org.json.JSONException;
import org.json.JSONObject;

// Score d'un joueur : points par session et total global
public final class Score {

    private final String nickname;
    private final Map<String, Integer> parSession = new TreeMap<>();

    public Score(String nickname) {
        if (!Utilisateur.nicknameValide(nickname)) {
            throw new IllegalArgumentException("Nickname invalide : " + nickname);
        }
        this.nickname = nickname;
    }

   
    public synchronized void ajouterPoints(String sessionId, int points) {
        if (sessionId == null || sessionId.isBlank()) {
            throw new IllegalArgumentException("Session absente");
        }
        if (points < 0) {
            throw new IllegalArgumentException("Points négatifs : " + points);
        }
        parSession.merge(sessionId, points, Integer::sum);
    }

    public String getNickname() {
        return nickname;
    }

  
    public synchronized int getPoints(String sessionId) {
        return parSession.getOrDefault(sessionId, 0);
    }

   
    public synchronized int getTotal() {
        int total = 0;
        for (int points : parSession.values()) {
            total += points;
        }
        return total;
    }

  
    public synchronized Map<String, Integer> getParSession() {
        return Collections.unmodifiableMap(new TreeMap<>(parSession));
    }

    // Score -> JSON (format de scores.json)
    public synchronized JSONObject toJson() {
        JSONObject objet = new JSONObject();
        objet.put("nickname", nickname);
        objet.put("total", getTotal());
        objet.put("parSession", new JSONObject(parSession));
        return objet;
    }

    // JSON -> Score
    public static Score fromJson(JSONObject objet) {
        try {
            Score score = new Score(objet.getString("nickname"));
            JSONObject sessions = objet.getJSONObject("parSession");
            for (String sessionId : sessions.keySet()) {
                score.ajouterPoints(sessionId, sessions.getInt(sessionId));
            }
            return score;
        } catch (JSONException e) {
            throw new IllegalArgumentException("JSON de score invalide : " + e.getMessage(), e);
        }
    }

    @Override
    public synchronized String toString() {
        return nickname + " : " + getTotal() + " pts " + parSession;
    }
}