# Les Astres d’Éric – 3.2 bêta 6D388 (26/12/2026)

Base : sources Android 3.2-beta6D363 ; serveur 6D384 inchangé.

## Modifications
- Règles des aspects dans un même thème : conjonction 8°, sextile 4°, carré 5°, trigone 6°, opposition 8°. Bonus unique de 2° si le Soleil ou la Lune intervient.
- La carte, l’interprétation du thème et la rubrique « Transits importants » emploient le même calcul. Réactivation : même paire (dans les deux sens) et même aspect. Orbe des transits ordinaires : 2° inchangé. Synastrie et paramètres personnalisables des Grands cycles inchangés.
- Mon compte affiche les crédits plutôt qu’un droit d’analyse gratuit quotidien. Les données de test et la désactivation de la monétisation réelle restent visibles dans la bêta.
- Confirmation IA : crédit requis par analyse. Aucun changement de l’authentification, des préférences locales, des appels API, du code AdMob ou des fichiers serveur.
- Version visible : 3.2 bêta 6D388.

## Tests locaux
Depuis le dossier LesAstresEric-Offline, exécuter `node tests/natal-orbs-6d388.test.cjs`.
Les tests de régression existants (smoke, regression, validation, offset-regression, timezone-extended, timezone-iana et pluto) chargeaient le moteur sans sa bibliothèque Astronomy : ils la chargent désormais comme l’application. Tous passent, ainsi que le précontrôle Android et le test Placidus fourni. Aucun de ces tests ne remplace un test de l’APK sur appareil réel.

## Suite
Compiler via le workflow GitHub Actions existant (APK Debug et signature permanente). Installer par-dessus la bêta actuelle, sans effacer les données. Vérifier la version, Mon compte, le thème natal, les filtres Prévisions et « Transits importants », et le secours hors ligne. Manuel PDF et finalisation Play Store restent à réaliser. Pas d’activation commerciale.
