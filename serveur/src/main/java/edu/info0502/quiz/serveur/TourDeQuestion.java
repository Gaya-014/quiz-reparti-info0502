package edu.info0502.quiz.serveur;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import edu.info0502.quiz.commun.Bareme;
import edu.info0502.quiz.commun.Question;

public class TourDeQuestion {

    public static final String TROIS_BONNES_REPONSES = "TROIS_BONNES_REPONSES";
    public static final String TEMPS_ECOULE = "TEMPS_ECOULE";

    private int numero;
    private Question question;
    private long debut;
    private List<String> participants;
    private Set<String> ontRepondu = new HashSet<>();
    private List<JSONObject> gagnants = new ArrayList<>();
    private boolean termine;
    private String raison;

    // participants = joueurs présents au lancement ; ceux qui arrivent après jouent au tour suivant
    public TourDeQuestion(int numero, Question question, long debut, List<String> participants) {
        this.numero = numero;
        this.question = question;
        this.debut = debut;
        this.participants = new ArrayList<>(participants);
    }

    // Renvoie les données de RESULTAT_REPONSE, ou null si le joueur ne participe pas au tour
    public synchronized JSONObject repondre(String nickname, String texte, long maintenant) {
        if (!participants.contains(nickname)) {
            return null;
        }
        JSONObject resultat = new JSONObject();
        resultat.put("numero", numero);

        long tempsMs = maintenant - debut;
        if (termine || tempsMs > Bareme.DUREE_MAX_MS) {
            resultat.put("statut", "HORS_DELAI");
            return resultat;
        }
        ontRepondu.add(nickname);

        if (aDejaTrouve(nickname)) {
            resultat.put("statut", "DEJA_TROUVE");
            return resultat;
        }
        if (!question.estCorrecte(texte)) {
            resultat.put("correcte", false);
            return resultat;
        }

        int rang = gagnants.size() + 1;
        int points = Bareme.points(tempsMs, rang);
        JSONObject gagnant = new JSONObject();
        gagnant.put("nickname", nickname);
        gagnant.put("rang", rang);
        gagnant.put("tempsMs", tempsMs);
        gagnant.put("points", points);
        gagnants.add(gagnant);

        if (gagnants.size() == 3) {
            termine = true;
            raison = TROIS_BONNES_REPONSES;
        }

        resultat.put("correcte", true);
        resultat.put("rang", rang);
        resultat.put("tempsMs", tempsMs);
        resultat.put("points", points);
        return resultat;
    }

    // Appelé par le chrono : termine le tour si les 30 s sont passées
    public synchronized boolean terminerSiTempsEcoule(long maintenant) {
        if (!termine && maintenant - debut >= Bareme.DUREE_MAX_MS) {
            termine = true;
            raison = TEMPS_ECOULE;
            return true;
        }
        return false;
    }

    private boolean aDejaTrouve(String nickname) {
        for (JSONObject gagnant : gagnants) {
            if (gagnant.getString("nickname").equals(nickname)) {
                return true;
            }
        }
        return false;
    }

    // Participants qui n'ont rien envoyé pendant le tour
    public synchronized List<String> absents() {
        List<String> liste = new ArrayList<>();
        for (String joueur : participants) {
            if (!ontRepondu.contains(joueur)) {
                liste.add(joueur);
            }
        }
        return liste;
    }

    public synchronized boolean estTermine() {
        return termine;
    }

    public synchronized String getRaison() {
        return raison;
    }

    public synchronized JSONArray getGagnants() {
        return new JSONArray(gagnants);
    }

    public synchronized int nombreBonnesReponses() {
        return gagnants.size();
    }

    public int getNumero() {
        return numero;
    }

    public Question getQuestion() {
        return question;
    }

    public long getDebut() {
        return debut;
    }
}