package edu.info0502.quiz.serveur;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

// Serveur TCP : accepte les connexions et lance un thread GestionnaireClient par client
public class ServeurTcp {

    private final int portDemande;
    private final ServiceUtilisateurs utilisateurs;
    private final ServiceSessions sessions;
    private final ServiceScores scores;
    private final List<GestionnaireClient> clients = new ArrayList<>();
    private ServiceJeu jeu;

    private ServerSocket serveurSocket;
    private boolean actif;

    // port 0 : le système choisit un port libre (utilisé par les tests)
    public ServeurTcp(int port, ServiceUtilisateurs utilisateurs,
                      ServiceSessions sessions, ServiceScores scores) {
        this.portDemande = port;
        this.utilisateurs = utilisateurs;
        this.sessions = sessions;
        this.scores = scores;
    }

    public void setJeu(ServiceJeu jeu) {
        this.jeu = jeu;
    }

    public synchronized void demarrer() throws IOException {
        serveurSocket = new ServerSocket(portDemande);
        actif = true;
        Thread acceptation = new Thread(() -> accepterLesClients(), "acceptation-tcp");
        acceptation.start();
        journal("Serveur TCP à l'écoute sur le port " + getPort());
    }

    private void accepterLesClients() {
        while (estActif()) {
            try {
                Socket socket = serveurSocket.accept();
                GestionnaireClient gestionnaire =
                        new GestionnaireClient(socket, utilisateurs, sessions, scores, jeu, this);
                ajouter(gestionnaire);
                new Thread(gestionnaire, "client-" + socket.getPort()).start();
            } catch (IOException e) {
                if (estActif()) {
                    journal("Erreur lors de l'acceptation : " + e.getMessage());
                }
            }
        }
    }

    private synchronized boolean estActif() {
        return actif;
    }

    private synchronized void ajouter(GestionnaireClient gestionnaire) {
        clients.add(gestionnaire);
    }

    synchronized void retirer(GestionnaireClient gestionnaire) {
        clients.remove(gestionnaire);
    }

    public synchronized int nombreClients() {
        return clients.size();
    }

    public int getPort() {
        return serveurSocket.getLocalPort();
    }

    public synchronized void arreter() {
        actif = false;
        try {
            serveurSocket.close();
        } catch (IOException e) {
            // déjà fermé
        }
        // copie de la liste : fermer un client peut le retirer de la liste
        List<GestionnaireClient> copie = new ArrayList<>(clients);
        for (GestionnaireClient gestionnaire : copie) {
            gestionnaire.fermer();
        }
        journal("Serveur TCP arrêté");
    }

    // affiche un message avec l'heure dans la console du serveur
    static void journal(String message) {
        System.out.println("[" + LocalTime.now().truncatedTo(ChronoUnit.SECONDS) + "] " + message);
    }
}