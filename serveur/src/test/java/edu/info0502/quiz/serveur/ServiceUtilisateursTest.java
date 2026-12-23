package edu.info0502.quiz.serveur;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import edu.info0502.quiz.commun.ReponseTcp;

@Tag("unitaire")
class ServiceUtilisateursTest {

    @TempDir
    Path dossierData;

    private ServiceUtilisateurs service;

    @BeforeEach
    void preparer() {
        service = new ServiceUtilisateurs(new Persistance(dossierData));
    }

    private static JSONObject inscription(String nickname, String motDePasse, String role) {
        return new JSONObject()
                .put("nickname", nickname)
                .put("motDePasse", motDePasse)
                .put("role", role);
    }

    private static JSONObject identifiants(String nickname, String motDePasse) {
        return new JSONObject().put("nickname", nickname).put("motDePasse", motDePasse);
    }

    @Test
    void inscriptionReussie() {
        ReponseTcp reponse = service.inscrire(inscription("alice", "alice123", "JOUEUR"));

        assertTrue(reponse.estOk());
        assertEquals(1, service.nombreUtilisateurs());
    }

    @Test
    void nicknameDejaPris() {
        service.inscrire(inscription("alice", "alice123", "JOUEUR"));
        ReponseTcp reponse = service.inscrire(inscription("alice", "autre", "JOUEUR"));

        assertEquals(CodesErreur.NICKNAME_PRIS, reponse.getCode());
    }

    @ParameterizedTest(name = "nickname refusé : [{0}]")
    @ValueSource(strings = {"ab", "alice dupont", "bob/x", "serveur", "Serveur"})
    void nicknameInvalide(String nickname) {
        ReponseTcp reponse = service.inscrire(inscription(nickname, "mdp123", "JOUEUR"));

        assertEquals(CodesErreur.NICKNAME_INVALIDE, reponse.getCode());
    }

    @Test
    void donneesManquantes() {
        ReponseTcp reponse = service.inscrire(new JSONObject().put("nickname", "alice"));

        assertEquals(CodesErreur.DONNEES_INVALIDES, reponse.getCode());
    }

    @Test
    void roleInconnu() {
        ReponseTcp reponse = service.inscrire(inscription("alice", "alice123", "ADMIN"));

        assertEquals(CodesErreur.DONNEES_INVALIDES, reponse.getCode());
    }

    @Test
    void connexionReussieRenvoieLeRole() {
        service.inscrire(inscription("prof", "prof123", "MAITRE"));
        ReponseTcp reponse = service.connecter(identifiants("prof", "prof123"));

        assertTrue(reponse.estOk());
        assertEquals("MAITRE", reponse.getDonnees().getString("role"));
        assertTrue(service.estConnecte("prof"));
    }

    @Test
    void mauvaisMotDePasse() {
        service.inscrire(inscription("alice", "alice123", "JOUEUR"));
        ReponseTcp reponse = service.connecter(identifiants("alice", "alice12"));

        assertEquals(CodesErreur.IDENTIFIANTS_INCORRECTS, reponse.getCode());
        assertFalse(service.estConnecte("alice"));
    }

    @Test
    void nicknameInconnuMemeErreur() {
        ReponseTcp reponse = service.connecter(identifiants("inconnu", "x"));

        assertEquals(CodesErreur.IDENTIFIANTS_INCORRECTS, reponse.getCode());
    }

    @Test
    void doubleConnexionRefuseeJusquaDeconnexion() {
        service.inscrire(inscription("alice", "alice123", "JOUEUR"));
        service.connecter(identifiants("alice", "alice123"));

        assertEquals(CodesErreur.DEJA_CONNECTE,
                service.connecter(identifiants("alice", "alice123")).getCode());

        service.deconnecter("alice");
        assertTrue(service.connecter(identifiants("alice", "alice123")).estOk());
    }

    @Test
    void compteConserveApresRedemarrage() {
        service.inscrire(inscription("alice", "alice123", "JOUEUR"));

        ServiceUtilisateurs apresRedemarrage = new ServiceUtilisateurs(new Persistance(dossierData));

        assertTrue(apresRedemarrage.connecter(identifiants("alice", "alice123")).estOk());
    }

    @Test
    void motDePasseJamaisEnClairDansLeFichier() throws IOException {
        service.inscrire(inscription("alice", "alice123", "JOUEUR"));

        String contenu = Files.readString(dossierData.resolve(Persistance.UTILISATEURS));

        assertTrue(contenu.contains("\"alice\""));
        assertFalse(contenu.contains("alice123"));
    }
}