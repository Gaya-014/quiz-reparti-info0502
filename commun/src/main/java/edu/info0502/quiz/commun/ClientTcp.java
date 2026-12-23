package edu.info0502.quiz.commun;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import org.json.JSONObject;

// Connexion TCP d'un client (maître, joueur, simulateur) vers le Serveur Quiz
public class ClientTcp implements AutoCloseable {

    // Délai maximal d'attente d'une réponse : 10 secondes
    private static final int DELAI_REPONSE_MS = 10_000;

    private final Socket socket;
    private final BufferedReader entree;
    private final PrintWriter sortie;

    public ClientTcp(String hote, int port) throws IOException {
        this.socket = new Socket(hote, port);
        this.socket.setSoTimeout(DELAI_REPONSE_MS);
        this.entree = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
        this.sortie = new PrintWriter(
                new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8), true);
    }

    // Envoie une requête et attend la réponse du serveur
    public synchronized ReponseTcp envoyer(RequeteTcp requete) throws IOException {
        sortie.println(requete.toLigne());
        String ligne = entree.readLine();
        if (ligne == null) {
            throw new IOException("Le serveur a fermé la connexion");
        }
        return ReponseTcp.fromLigne(ligne);
    }

    // Raccourci : envoyer("CONNEXION", donnees)
    public ReponseTcp envoyer(String type, JSONObject donnees) throws IOException {
        return envoyer(new RequeteTcp(type, donnees));
    }

    public boolean estOuvert() {
        return !socket.isClosed();
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}