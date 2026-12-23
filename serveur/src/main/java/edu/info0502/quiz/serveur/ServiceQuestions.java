package edu.info0502.quiz.serveur;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;

import edu.info0502.quiz.commun.Question;

public class ServiceQuestions {

    private Persistance persistance;
    private Map<String, Question> questions = new LinkedHashMap<>();
    private int dernierNumero;

    public ServiceQuestions(Persistance persistance) {
        this.persistance = persistance;
        for (Question q : persistance.chargerQuestions()) {
            questions.put(q.getId(), q);
            int numero = Integer.parseInt(q.getId().substring(1));
            if (numero > dernierNumero) {
                dernierNumero = numero;
            }
        }
    }

    // CREER_QUESTION {enonce, reponses}. Lève IllegalArgumentException si la question est invalide.
    public synchronized Question creerQuestion(String auteur, JSONObject donnees) {
        JSONArray tableau = donnees.optJSONArray("reponses");
        if (tableau == null) {
            throw new IllegalArgumentException("Il faut une liste de réponses acceptées");
        }
        List<String> reponses = new ArrayList<>();
        for (int i = 0; i < tableau.length(); i++) {
            reponses.add(tableau.optString(i));
        }

        int numero = dernierNumero + 1;
        Question question = new Question("q" + numero, auteur, donnees.optString("enonce"),
                reponses, LocalDateTime.now());
        dernierNumero = numero;
        questions.put(question.getId(), question);
        persistance.sauvegarderQuestions(questions.values());
        return question;
    }

    // null si la question n'existe pas
    public synchronized Question getQuestion(String questionId) {
        return questions.get(questionId);
    }

    public synchronized int nombreQuestions() {
        return questions.size();
    }
}