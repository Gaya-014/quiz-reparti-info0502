package edu.info0502.quiz.serveur;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Objects;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import edu.info0502.quiz.commun.Question;
import edu.info0502.quiz.commun.Score;
import edu.info0502.quiz.commun.Utilisateur;

// Sauvegarde des données du serveur dans des fichiers JSON (dossier data/)
public class Persistance {

    public static final String UTILISATEURS = "utilisateurs.json";
    public static final String QUESTIONS = "questions.json";
    public static final String SCORES = "scores.json";
    public static final String SESSIONS = "sessions.json";

    private final Path dossier;

    public Persistance(Path dossier) {
        this.dossier = Objects.requireNonNull(dossier, "dossier");
    }

    public Path getDossier() {
        return dossier;
    }

    // Lit le tableau "cle" du fichier
    public synchronized List<JSONObject> lire(String nomFichier, String cle) {
        Path fichier = dossier.resolve(nomFichier);
        if (!Files.exists(fichier)) {
            return new ArrayList<>();
        }
        try {
            String contenu = Files.readString(fichier, StandardCharsets.UTF_8);
            JSONArray tableau = new JSONObject(contenu).getJSONArray(cle);
            List<JSONObject> elements = new ArrayList<>();
            for (int i = 0; i < tableau.length(); i++) {
                elements.add(tableau.getJSONObject(i));
            }
            return elements;
        } catch (IOException | JSONException e) {
            throw new IllegalStateException("Fichier de données illisible : "
                    + fichier.toAbsolutePath() + " (" + e.getMessage() + ")", e);
        }
    }

    // Écrit le tableau "cle" dans le fichier
    public synchronized void ecrire(String nomFichier, String cle, List<JSONObject> elements) {
        Path fichier = dossier.resolve(nomFichier);
        Path temporaire = dossier.resolve(nomFichier + ".tmp");
        JSONObject racine = new JSONObject();
        racine.put(cle, new JSONArray(elements));
        try {
            Files.createDirectories(dossier);
            Files.writeString(temporaire, racine.toString(2), StandardCharsets.UTF_8);
            Files.move(temporaire, fichier,
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException("Impossible d'écrire " + fichier.toAbsolutePath(), e);
        }
    }

    // ---------- Utilisateurs ----------

    public List<Utilisateur> chargerUtilisateurs() {
        List<Utilisateur> liste = new ArrayList<>();
        for (JSONObject objet : lire(UTILISATEURS, "utilisateurs")) {
            liste.add(Utilisateur.fromJson(objet));
        }
        return liste;
    }

    public void sauvegarderUtilisateurs(Collection<Utilisateur> utilisateurs) {
        List<JSONObject> liste = new ArrayList<>();
        for (Utilisateur u : utilisateurs) {
            liste.add(u.toJson());
        }
        ecrire(UTILISATEURS, "utilisateurs", liste);
    }

    // ---------- Questions ----------

    public List<Question> chargerQuestions() {
        List<Question> liste = new ArrayList<>();
        for (JSONObject objet : lire(QUESTIONS, "questions")) {
            liste.add(Question.fromJson(objet));
        }
        return liste;
    }

    public void sauvegarderQuestions(Collection<Question> questions) {
        List<JSONObject> liste = new ArrayList<>();
        for (Question q : questions) {
            liste.add(q.toJson());
        }
        ecrire(QUESTIONS, "questions", liste);
    }

    // ---------- Scores ----------

    public List<Score> chargerScores() {
        List<Score> liste = new ArrayList<>();
        for (JSONObject objet : lire(SCORES, "scores")) {
            liste.add(Score.fromJson(objet));
        }
        return liste;
    }

    public void sauvegarderScores(Collection<Score> scores) {
        List<JSONObject> liste = new ArrayList<>();
        for (Score s : scores) {
            liste.add(s.toJson());
        }
        ecrire(SCORES, "scores", liste);
    }
}