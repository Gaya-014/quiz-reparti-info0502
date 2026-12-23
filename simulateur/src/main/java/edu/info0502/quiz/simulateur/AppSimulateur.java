package edu.info0502.quiz.simulateur;

import java.nio.file.Path;
import java.util.Scanner;

import edu.info0502.quiz.commun.Config;

// Lance plusieurs joueurs automatiques dans une session
public class AppSimulateur {

    public static void main(String[] args) throws InterruptedException {
        if (args.length < 3) {
            System.out.println("Usage : simulateur <session> <nombre de joueurs> <réponse> [réponse ...]");
            System.out.println("Exemple : simulateur s10 10 1492 six faux");
            return;
        }
        String sessionId = args[0];
        int nombre = Integer.parseInt(args[1]);
        String[] reponses = new String[args.length - 2];
        for (int i = 2; i < args.length; i++) {
            reponses[i - 2] = args[i];
        }

        Config config = Config.charger(Path.of(Config.FICHIER_PAR_DEFAUT));

        JoueurAutomatique[] joueurs = new JoueurAutomatique[nombre];
        Thread[] threads = new Thread[nombre];
        for (int i = 0; i < nombre; i++) {
            joueurs[i] = new JoueurAutomatique("bot" + (i + 1), sessionId, reponses,
                    config.getServeurHote(), config.getServeurPort(), config.getMqttUrl());
            threads[i] = new Thread(joueurs[i]);
            threads[i].start();
        }
        for (int i = 0; i < nombre; i++) {
            threads[i].join();
        }

        System.out.println(nombre + " joueurs automatiques lancés. Appuyez sur Entrée pour les arrêter.");
        Scanner clavier = new Scanner(System.in);
        clavier.nextLine();

        joueurs[0].afficherClassement();
        for (int i = 0; i < nombre; i++) {
            joueurs[i].arreter();
        }
        System.out.println("Simulateur arrêté.");
    }
}