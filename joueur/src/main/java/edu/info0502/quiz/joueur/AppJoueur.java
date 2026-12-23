package edu.info0502.quiz.joueur;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Scanner;

import edu.info0502.quiz.commun.ClientTcp;
import edu.info0502.quiz.commun.Config;

public class AppJoueur {

    public static void main(String[] args) {
        String fichier = Config.FICHIER_PAR_DEFAUT;
        if (args.length > 0) {
            fichier = args[0];
        }
        Config config = Config.charger(Path.of(fichier));
        Scanner clavier = new Scanner(System.in);

        try (ClientTcp client = new ClientTcp(config.getServeurHote(), config.getServeurPort())) {
            System.out.println("Connecté au serveur " + config.getServeurHote() + ":" + config.getServeurPort());
            MenuJoueur menu = new MenuJoueur(client, clavier, config.getMqttUrl());
            menu.lancer();
        } catch (IOException e) {
            System.out.println("Erreur réseau : " + e.getMessage());
        }
    }
}