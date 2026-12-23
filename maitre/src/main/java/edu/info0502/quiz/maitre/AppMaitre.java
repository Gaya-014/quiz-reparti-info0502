package edu.info0502.quiz.maitre;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Scanner;

import edu.info0502.quiz.commun.ClientTcp;
import edu.info0502.quiz.commun.Config;

public class AppMaitre {

    public static void main(String[] args) {
        String fichier = Config.FICHIER_PAR_DEFAUT;
        if (args.length > 0) {
            fichier = args[0];
        }
        Config config = Config.charger(Path.of(fichier));
        Scanner clavier = new Scanner(System.in);

        try (ClientTcp client = new ClientTcp(config.getServeurHote(), config.getServeurPort())) {
            System.out.println("Connecté au serveur " + config.getServeurHote() + ":" + config.getServeurPort());
            MenuMaitre menu = new MenuMaitre(client, clavier, config.getMqttUrl());
            menu.lancer();
        } catch (IOException e) {
            System.out.println("Erreur réseau : " + e.getMessage());
        }
    }
}