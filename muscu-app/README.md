# Carnet muscu — APK Android

Le carnet d'entraînement (HTML) emballé dans une vraie appli Android, avec un **chrono de repos natif** :
- notification avec décompte en direct (visible écran verrouillé) et boutons **+30 s** / **Arrêter** ;
- sonnerie + vibration à la fin du repos, même appli fermée ou écran éteint ;
- exports CSV → dossier Téléchargements ; sauvegarde JSON → menu Partager d'Android (Drive…) ;
- écran maintenu allumé pendant la séance.

## Mettre à jour le carnet
Remplacer `app/src/main/assets/www/index.html` par la nouvelle version (en gardant le bloc « Pont Android » et les appels `nativeRest()`), puis pousser : GitHub compile l'APK automatiquement (onglet **Actions**) et le publie dans **Releases**.

La clé `carnet.keystore` signe toutes les versions : les mises à jour s'installent par-dessus sans perdre les données.
