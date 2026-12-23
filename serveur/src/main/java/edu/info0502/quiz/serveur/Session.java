package edu.info0502.quiz.serveur;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import edu.info0502.quiz.commun.Dates;

// Une session de jeu, animée par un maître
public class Session {

    public enum Etat { OUVERTE, FERMEE }

    private final String id;
    private final String nom;
    private final String maitre;
    private final LocalDateTime dateCreation;
    private final List<String> questionsPosees = new ArrayList<>();
    private final Set<String> joueurs = new LinkedHashSet<>();
    private Etat etat = Etat.OUVERTE;

    public Session(String id, String nom, String maitre, LocalDateTime dateCreation) {
        if (id == null || id.isBlank() || nom == null || nom.isBlank()
                || maitre == null || maitre.isBlank() || dateCreation == null) {
            throw new IllegalArgumentException("Session incomplète");
        }
        this.id = id;
        this.nom = nom.trim();
        this.maitre = maitre;
        this.dateCreation = dateCreation.truncatedTo(ChronoUnit.SECONDS);
    }

    public String getId() {
        return id;
    }

    public String getNom() {
        return nom;
    }

    public String getMaitre() {
        return maitre;
    }

    public Etat getEtat() {
        return etat;
    }

    public boolean estOuverte() {
        return etat == Etat.OUVERTE;
    }

    // Ferme la session : plus personne ne peut la rejoindre
    public void fermer() {
        etat = Etat.FERMEE;
        joueurs.clear();
    }

    public void ajouterJoueur(String nickname) {
        joueurs.add(nickname);
    }

    public boolean retirerJoueur(String nickname) {
        return joueurs.remove(nickname);
    }

    public boolean contient(String nickname) {
        return joueurs.contains(nickname);
    }

    // Copie de la liste des joueurs présents
    public List<String> getJoueurs() {
        return List.copyOf(joueurs);
    }

    public int nombreJoueurs() {
        return joueurs.size();
    }

    public void ajouterQuestionPosee(String questionId) {
        questionsPosees.add(questionId);
    }

    public List<String> getQuestionsPosees() {
        return List.copyOf(questionsPosees);
    }

    public JSONObject toJson() {
        JSONObject objet = new JSONObject();
        objet.put("id", id);
        objet.put("nom", nom);
        objet.put("maitre", maitre);
        objet.put("etat", etat.name());
        objet.put("dateCreation", Dates.versTexte(dateCreation));
        objet.put("questionsPosees", new JSONArray(questionsPosees));
        return objet;
    }

    public static Session fromJson(JSONObject objet) {
        Session session = new Session(
                objet.getString("id"),
                objet.getString("nom"),
                objet.getString("maitre"),
                Dates.depuisTexte(objet.getString("dateCreation")));
        session.etat = Etat.valueOf(objet.getString("etat"));
        JSONArray questions = objet.optJSONArray("questionsPosees");
        if (questions != null) {
            for (int i = 0; i < questions.length(); i++) {
                session.questionsPosees.add(questions.getString(i));
            }
        }
        return session;
    }
}