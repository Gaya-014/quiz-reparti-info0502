package edu.info0502.quiz.commun;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

// Une question du quiz, créée par un maître du jeu
public final class Question {

    private final String id;
    private final String auteur;
    private final String enonce;
    private final List<String> reponses;
    private final LocalDateTime dateCreation;

    public Question(String id, String auteur, String enonce,
                    List<String> reponses, LocalDateTime dateCreation) {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Identifiant de question vide");
        }
        if (auteur == null || auteur.isBlank()) {
            throw new IllegalArgumentException("Auteur vide");
        }
        if (enonce == null || enonce.isBlank()) {
            throw new IllegalArgumentException("Énoncé vide");
        }
        if (reponses == null || reponses.isEmpty()) {
            throw new IllegalArgumentException("Il faut au moins une réponse acceptée");
        }
        if (dateCreation == null) {
            throw new IllegalArgumentException("Date de création absente");
        }

        List<String> nettoyees = new ArrayList<>();
        for (String r : reponses) {
            if (r == null || r.isBlank()) {
                throw new IllegalArgumentException("Réponse acceptée vide");
            }
            nettoyees.add(r.trim());
        }

        this.id = id.trim();
        this.auteur = auteur.trim();
        this.enonce = enonce.trim();
        this.reponses = List.copyOf(nettoyees);
        this.dateCreation = dateCreation.truncatedTo(ChronoUnit.SECONDS);
    }

    public String getId() {
        return id;
    }

    public String getAuteur() {
        return auteur;
    }

    public String getEnonce() {
        return enonce;
    }

  
    public List<String> getReponses() {
        return reponses;
    }

    public LocalDateTime getDateCreation() {
        return dateCreation;
    }

    // Correspondance exacte avec une des réponses acceptées, après suppression des espaces au début et à la fin
    public boolean estCorrecte(String texte) {
        if (texte == null) {
            return false;
        }
        return reponses.contains(texte.trim());
    }

   
    public JSONObject toJson() {
        JSONObject objet = new JSONObject();
        objet.put("id", id);
        objet.put("auteur", auteur);
        objet.put("enonce", enonce);
        objet.put("reponses", new JSONArray(reponses));
        objet.put("dateCreation", Dates.versTexte(dateCreation));
        return objet;
    }

    // JSON -> Question
    public static Question fromJson(JSONObject objet) {
        try {
            JSONArray tableau = objet.getJSONArray("reponses");
            List<String> liste = new ArrayList<>();
            for (int i = 0; i < tableau.length(); i++) {
                liste.add(tableau.getString(i));
            }
            return new Question(
                    objet.getString("id"),
                    objet.getString("auteur"),
                    objet.getString("enonce"),
                    liste,
                    Dates.depuisTexte(objet.getString("dateCreation")));
        } catch (JSONException | DateTimeParseException e) {
            throw new IllegalArgumentException("JSON de question invalide : " + e.getMessage(), e);
        }
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Question)) {
            return false;
        }
        Question autre = (Question) o;
        return id.equals(autre.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return id + " (" + auteur + ") : " + enonce + " " + reponses;
    }
}