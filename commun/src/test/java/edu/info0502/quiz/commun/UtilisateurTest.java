package edu.info0502.quiz.commun;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDateTime;

import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

@Tag("unitaire")
class UtilisateurTest {

    private static final LocalDateTime DATE = LocalDateTime.of(2026, 12, 1, 9, 12, 0);

    private Utilisateur alice;

    @BeforeEach
    void preparer() {
        alice = Utilisateur.inscrire("alice", "alice123", Role.JOUEUR, DATE);
    }

    @Test
    void motDePasseJamaisStockeEnClair() {
        assertNotEquals("alice123", alice.getHashMotDePasse());
        assertEquals(64, alice.getHashMotDePasse().length());
    }

    @Test
    void empreinteSha256Connue() {
        // Valeur de référence publique : SHA-256 de "password"
        assertEquals("5e884898da28047151d0e56f8dc6292773603d0d6aabbdd62a11ef721d1542d8",
                Utilisateur.hacher("password"));
    }

    @Test
    void verificationDuMotDePasse() {
        assertTrue(alice.verifierMotDePasse("alice123"));
        assertFalse(alice.verifierMotDePasse("alice12"));
        assertFalse(alice.verifierMotDePasse(null));
    }

    @ParameterizedTest(name = "nickname accepté : {0}")
    @ValueSource(strings = {"abc", "alice", "prof", "dylan_2", "bob-42"})
    void nicknamesValides(String nickname) {
        assertTrue(Utilisateur.nicknameValide(nickname));
    }

    @ParameterizedTest(name = "nickname refusé : \"{0}\"")
    @ValueSource(strings = {"", "ab", "alice dupont", "alice/1", "a+b", "bob#", "élodie",
            "nom_beaucoup_trop_long_123"})
    void nicknamesInvalides(String nickname) {
        assertFalse(Utilisateur.nicknameValide(nickname));
    }

    @Test
    void nicknameNullInvalide() {
        assertFalse(Utilisateur.nicknameValide(null));
    }

    @Test
    void inscriptionAvecNicknameInvalideRefusee() {
        assertThrows(IllegalArgumentException.class,
                () -> Utilisateur.inscrire("bob/x", "bob123", Role.JOUEUR, DATE));
    }

    @Test
    void motDePasseVideRefuse() {
        assertThrows(IllegalArgumentException.class,
                () -> Utilisateur.inscrire("bob", "", Role.JOUEUR, DATE));
    }

    @Test
    void jsonAllerRetour() {
        Utilisateur copie = Utilisateur.fromJson(new JSONObject(alice.toJson().toString()));

        assertEquals("alice", copie.getNickname());
        assertEquals(Role.JOUEUR, copie.getRole());
        assertEquals(DATE, copie.getDateInscription());
        assertTrue(copie.verifierMotDePasse("alice123"));
    }

    @Test
    void jsonNeContientPasLeMotDePasseEnClair() {
        String texte = alice.toJson().toString();
        assertFalse(texte.contains("alice123"));
        assertTrue(texte.contains("\"dateInscription\":\"2026-12-01T09:12:00\""));
    }

    @Test
    void roleInconnuRefuse() {
        JSONObject objet = alice.toJson();
        objet.put("role", "ADMIN");
        assertThrows(IllegalArgumentException.class, () -> Utilisateur.fromJson(objet));
    }
}