package edu.info0502.quiz.serveur;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import edu.info0502.quiz.commun.Question;
import edu.info0502.quiz.commun.Role;
import edu.info0502.quiz.commun.Score;
import edu.info0502.quiz.commun.Utilisateur;

@Tag("unitaire")
class PersistanceTest {

    private static final LocalDateTime DATE = LocalDateTime.of(2026, 12, 1, 9, 12, 0);

    @TempDir
    Path dossierTemporaire;

    private Path dossierData;
    private Persistance persistance;

    @BeforeEach
    void preparer() {
        dossierData = dossierTemporaire.resolve("data");
        persistance = new Persistance(dossierData);
    }

    @Test
    void premierDemarrageSansFichier() {
        assertTrue(persistance.chargerUtilisateurs().isEmpty());
        assertTrue(persistance.chargerQuestions().isEmpty());
        assertTrue(persistance.chargerScores().isEmpty());
    }

    @Test
    void dossierDataCreeAutomatiquement() {
        persistance.sauvegarderUtilisateurs(List.of());
        assertTrue(Files.isDirectory(dossierData));
        assertTrue(Files.exists(dossierData.resolve(Persistance.UTILISATEURS)));
    }

    @Test
    void utilisateursRetrouvesApresRedemarrage() {
        persistance.sauvegarderUtilisateurs(List.of(
                Utilisateur.inscrire("prof", "prof123", Role.MAITRE, DATE),
                Utilisateur.inscrire("alice", "alice123", Role.JOUEUR, DATE)));

        // Nouveau serveur qui relit le même dossier
        List<Utilisateur> relus = new Persistance(dossierData).chargerUtilisateurs();

        assertEquals(2, relus.size());
        assertEquals("prof", relus.get(0).getNickname());
        assertEquals(Role.MAITRE, relus.get(0).getRole());
        assertTrue(relus.get(1).verifierMotDePasse("alice123"));
    }

    @Test
    void questionsRetrouveesApresRedemarrage() {
        persistance.sauvegarderQuestions(List.of(
                new Question("q3", "prof", "Quelle est la capitale de l'Australie ?",
                        List.of("Canberra", "canberra"), DATE)));

        List<Question> relues = new Persistance(dossierData).chargerQuestions();

        assertEquals(1, relues.size());
        assertTrue(relues.get(0).estCorrecte("Canberra"));
    }

    @Test
    void scoresRetrouvesApresRedemarrage() {
        Score alice = new Score("alice");
        alice.ajouterPoints("s1", 12);
        alice.ajouterPoints("s2", 6);
        persistance.sauvegarderScores(List.of(alice));

        List<Score> relus = new Persistance(dossierData).chargerScores();

        assertEquals(18, relus.get(0).getTotal());
        assertEquals(12, relus.get(0).getPoints("s1"));
    }

    @Test
    void fichierLisibleParUnHumain() throws IOException {
        persistance.sauvegarderUtilisateurs(List.of(
                Utilisateur.inscrire("alice", "alice123", Role.JOUEUR, DATE)));

        String contenu = Files.readString(dossierData.resolve(Persistance.UTILISATEURS));

        assertTrue(contenu.contains("\"utilisateurs\""));
        assertTrue(contenu.contains("\n"));
        assertTrue(!contenu.contains("alice123"));
    }

    @Test
    void sauvegardeRemplaceLAncienContenu() {
        persistance.sauvegarderUtilisateurs(List.of(
                Utilisateur.inscrire("alice", "alice123", Role.JOUEUR, DATE),
                Utilisateur.inscrire("bob", "bob123", Role.JOUEUR, DATE)));
        persistance.sauvegarderUtilisateurs(List.of(
                Utilisateur.inscrire("chloe", "chloe123", Role.JOUEUR, DATE)));

        List<Utilisateur> relus = persistance.chargerUtilisateurs();

        assertEquals(1, relus.size());
        assertEquals("chloe", relus.get(0).getNickname());
        assertTrue(!Files.exists(dossierData.resolve(Persistance.UTILISATEURS + ".tmp")));
    }

    @Test
    void fichierAbimeRefuse() throws IOException {
        Files.createDirectories(dossierData);
        Files.writeString(dossierData.resolve(Persistance.UTILISATEURS), "ceci n'est pas du JSON");

        assertThrows(IllegalStateException.class, () -> persistance.chargerUtilisateurs());
    }
}