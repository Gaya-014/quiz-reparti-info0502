package edu.info0502.quiz.serveur;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import edu.info0502.quiz.commun.ClientTcp;
import edu.info0502.quiz.commun.ReponseTcp;

// Tests avec un vrai serveur TCP et de vrais clients qui se connectent par le réseau
@Tag("integration")
class ServeurTcpIntegrationTest {

    @TempDir
    static Path dossierData;

    private static ServeurTcp serveur;
    private static int port;

    @BeforeAll
    static void demarrerServeur() throws IOException {
        Persistance persistance = new Persistance(dossierData);
        ServiceUtilisateurs utilisateurs = new ServiceUtilisateurs(persistance);
        ServiceScores scores = new ServiceScores(persistance);
        ServiceSessions sessions = new ServiceSessions(persistance, utilisateurs, scores);
        serveur = new ServeurTcp(0, utilisateurs, sessions, scores);
        serveur.demarrer();
        port = serveur.getPort();
    }

    @AfterAll
    static void arreterServeur() {
        serveur.arreter();
    }

    private static JSONObject inscription(String nickname, String motDePasse, String role) {
        return new JSONObject().put("nickname", nickname).put("motDePasse", motDePasse).put("role", role);
    }

    private static JSONObject identifiants(String nickname, String motDePasse) {
        return new JSONObject().put("nickname", nickname).put("motDePasse", motDePasse);
    }

    private static JSONObject session(String id) {
        return new JSONObject().put("sessionId", id);
    }

    // ouvre un client, inscrit et connecte l'utilisateur (mot de passe = nickname + "123")
    private static ClientTcp connecte(String nickname, String role) throws IOException {
        ClientTcp client = new ClientTcp("localhost", port);
        client.envoyer("INSCRIPTION", inscription(nickname, nickname + "123", role));
        client.envoyer("CONNEXION", identifiants(nickname, nickname + "123"));
        return client;
    }

    // nombre de joueurs d'une session ouverte, ou -1 si elle n'est pas dans la liste
    private static int nbJoueurs(ClientTcp client, String sessionId) throws IOException {
        JSONArray liste = client.envoyer("LISTER_SESSIONS", null).getDonnees().getJSONArray("sessions");
        for (int i = 0; i < liste.length(); i++) {
            if (liste.getJSONObject(i).getString("id").equals(sessionId)) {
                return liste.getJSONObject(i).getInt("nbJoueurs");
            }
        }
        return -1;
    }

    // ---------- Comptes ----------

    @Test
    void inscriptionPuisConnexion() throws IOException {
        try (ClientTcp client = new ClientTcp("localhost", port)) {
            assertTrue(client.envoyer("INSCRIPTION", inscription("alice", "alice123", "JOUEUR")).estOk());
            assertEquals(CodesErreur.NICKNAME_PRIS,
                    client.envoyer("INSCRIPTION", inscription("alice", "autre", "JOUEUR")).getCode());

            ReponseTcp connexion = client.envoyer("CONNEXION", identifiants("alice", "alice123"));
            assertTrue(connexion.estOk());
            assertEquals("JOUEUR", connexion.getDonnees().getString("role"));
        }
    }

    @Test
    void requeteAvantConnexionRefusee() throws IOException {
        try (ClientTcp client = new ClientTcp("localhost", port)) {
            assertEquals(CodesErreur.NON_CONNECTE, client.envoyer("LISTER_SESSIONS", null).getCode());
        }
    }

    @Test
    void typeInconnuRefuse() throws IOException {
        try (ClientTcp client = new ClientTcp("localhost", port)) {
            assertEquals(CodesErreur.TYPE_INCONNU, client.envoyer("BONJOUR", null).getCode());
        }
    }

    @Test
    void deconnexionPropreFermeLaConnexion() throws IOException {
        try (ClientTcp client = connecte("bob", "JOUEUR")) {
            assertTrue(client.envoyer("DECONNEXION", null).estOk());
            assertThrows(IOException.class, () -> client.envoyer("LISTER_SESSIONS", null));
        }
    }

    @Test
    void deconnexionBrutaleLibereLeCompte() throws Exception {
        ClientTcp premier = connecte("chloe", "JOUEUR");
        premier.close(); // coupure sans DECONNEXION (terminal fermé)

        try (ClientTcp second = new ClientTcp("localhost", port)) {
            ReponseTcp reponse = null;
            for (int essai = 0; essai < 20; essai++) {
                reponse = second.envoyer("CONNEXION", identifiants("chloe", "chloe123"));
                if (reponse.estOk()) {
                    break;
                }
                Thread.sleep(100); // laisse au serveur le temps de voir la coupure
            }
            assertTrue(reponse.estOk());
        }
    }

    @Test
    void cinqClientsMemeNicknameEnMemeTemps() throws Exception {
        int nombreClients = 5;
        ReponseTcp[] reponses = new ReponseTcp[nombreClients];
        Thread[] threads = new Thread[nombreClients];

        for (int i = 0; i < nombreClients; i++) {
            int numero = i;
            threads[i] = new Thread(() -> {
                try (ClientTcp client = new ClientTcp("localhost", port)) {
                    reponses[numero] = client.envoyer("INSCRIPTION", inscription("dylan", "dylan123", "JOUEUR"));
                } catch (IOException e) {
                    // la réponse reste null : le test échouera
                }
            });
            threads[i].start();
        }
        for (int i = 0; i < nombreClients; i++) {
            threads[i].join();
        }

        int acceptees = 0;
        int refusees = 0;
        for (ReponseTcp reponse : reponses) {
            if (reponse != null && reponse.estOk()) {
                acceptees++;
            } else if (reponse != null && CodesErreur.NICKNAME_PRIS.equals(reponse.getCode())) {
                refusees++;
            }
        }

        assertEquals(1, acceptees);
        assertEquals(nombreClients - 1, refusees);
    }

    // ---------- Sessions et scores ----------

    @Test
    void sessionCompleteEnReseau() throws IOException {
        try (ClientTcp maitre = connecte("maitre1", "MAITRE");
             ClientTcp joueur = connecte("joueur1", "JOUEUR")) {

            ReponseTcp creation = maitre.envoyer("CREER_SESSION", new JSONObject().put("nom", "Culture G"));
            assertTrue(creation.estOk());
            String id = creation.getDonnees().getString("sessionId");

            ReponseTcp entree = joueur.envoyer("REJOINDRE_SESSION", session(id));
            assertTrue(entree.estOk());
            assertEquals("quiz/joueurs/joueur1",
                    entree.getDonnees().getJSONObject("topics").getString("perso"));
            assertEquals(1, nbJoueurs(joueur, id));

            assertEquals(0, joueur.envoyer("QUITTER_SESSION", session(id)).getDonnees().getInt("score"));
            assertEquals(1, joueur.envoyer("CONSULTER_SCORES", session(id))
                    .getDonnees().getJSONArray("classement").length());
            assertEquals(CodesErreur.SESSION_INCONNUE,
                    joueur.envoyer("CONSULTER_SCORES", session("s999")).getCode());

            assertTrue(maitre.envoyer("FERMER_SESSION", session(id)).estOk());
            assertEquals(-1, nbJoueurs(joueur, id));
        }
    }

    @Test
    void joueurNePeutPasCreerDeSessionEnReseau() throws IOException {
        try (ClientTcp joueur = connecte("tricheur", "JOUEUR")) {
            assertEquals(CodesErreur.ROLE_INTERDIT,
                    joueur.envoyer("CREER_SESSION", new JSONObject().put("nom", "Triche")).getCode());
        }
    }

    @Test
    void deconnexionsBrutalesDuJoueurPuisDuMaitre() throws Exception {
        ClientTcp maitre = connecte("maitre2", "MAITRE");
        ClientTcp joueur = connecte("joueur2", "JOUEUR");
        try (ClientTcp observateur = connecte("joueur3", "JOUEUR")) {
            String id = maitre.envoyer("CREER_SESSION", new JSONObject().put("nom", "Sciences"))
                    .getDonnees().getString("sessionId");
            joueur.envoyer("REJOINDRE_SESSION", session(id));
            assertEquals(1, nbJoueurs(observateur, id));

            joueur.close(); // le joueur coupe : il doit sortir de la session
            int nb = 1;
            for (int essai = 0; essai < 20 && nb != 0; essai++) {
                Thread.sleep(100);
                nb = nbJoueurs(observateur, id);
            }
            assertEquals(0, nb);

            maitre.close(); // le maître coupe : sa session doit être fermée
            for (int essai = 0; essai < 20 && nb != -1; essai++) {
                Thread.sleep(100);
                nb = nbJoueurs(observateur, id);
            }
            assertEquals(-1, nb);
        }
    }
}