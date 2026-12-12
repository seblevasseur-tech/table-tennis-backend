# Vision Produit — Le « Tinder du Ping »

> **Statut** : Vision consolidée — **application pensée essentiellement pour téléphone (smartphone-first)**.

## 1. Pitch

Application **essentiellement conçue pour téléphone** (`360px–430px` en priorité) dédiée aux joueurs de tennis de table permettant de :
1. **Arriver et chercher gratuitement du matériel fiable (avec ou sans connexion)** :
   - Un **choix exclusif** avant recherche : l'utilisateur cherche **soit un Bois (`BLADE`), soit un Revêtement (`RUBBER`)** — jamais les deux mélangés dans une même recherche.
   - Une **barre de recherche libre façon Google** accompagnée de **suggestions guidées cliquables adaptées au type sélectionné** (sans structure stricte).
   - **Aucun résultat de match n'est affiché avant qu'une recherche soit lancée** par l'utilisateur.
   - Un moteur d'analyse sémantique **100 % local** (gratuit et illimité, sans générateur de texte LLM payant) qui croise la requête avec les caractéristiques techniques et les avis fiables en base.
2. **Découvrir les résultats au format « Tinder du ping »** :
   - Restitution en pile de **fiches standardisées et homogènes (`EquipmentCardMatch`)** : le matériel **dans son entièreté** (photo, specs, poids/composition ou type de picot), la **liste des avis** (constructeur & experts) et le **% de correspondance** par rapport à la recherche.
   - Un **utilisateur connecté** peut **enregistrer une liste de matchs dans son historique** (avec la **requête de recherche associée**) et **supprimer ses matchs** à tout moment. Hors connexion, l'onglet `Matchs (0)` n'est pas affiché dans la navigation et tenter d'enregistrer un match invite à se connecter.
3. **Consulter la liste des bois et revêtements (et l'administrer si `REVIEWER`)** :
   - **Tout le monde** (visiteur non connecté ou utilisateur classique `USER`) peut **consulter la liste des bois et revêtements** (image, nom, **marque d'une couleur différente**, quelques filtres simples sans surcharge) en **lecture seule** — aucune modification possible.
   - **Seuls les utilisateurs ayant le droit `REVIEWER`** peuvent ajouter des bois/revêtements, éditer les fiches & métadonnées, ajouter/modifier les avis constructeurs, ajouter des avis et **supprimer des avis (y compris ceux d'un autre `REVIEWER`)**.
   - Les utilisateurs ayant le droit **`ADMIN`** disposent d'une **page de gestion des utilisateurs** (filtrable par identifiant) pour attribuer ou retirer les rôles (`USER`, `REVIEWER`, `ADMIN`).

---

## 2. Rôles & Matrice des Droits

Chaque compte possède un **identifiant**, un **mot de passe** et un ensemble de **rôles** (cumulables). Par défaut, tout nouveau compte reçoit uniquement le rôle **`USER`**.

| Action | Visiteur (non connecté) | `USER` (défaut) | `REVIEWER` | `ADMIN` |
| :--- | :---: | :---: | :---: | :---: |
| Recherche libre gratuite & fiches Tinder | Oui | Oui | Oui | Oui |
| Voir la liste catalogue/admin des bois & revêtements (lecture seule) | Oui | Oui | Oui | Oui |
| Consulter les statistiques filtrables & graphiques (catalogue) | Oui | Oui | Oui | Oui |
| Enregistrer des matchs dans son historique (+ requête associée) & les supprimer | Non | **Oui** | Oui | Oui |
| Ajouter un bois / revêtement, éditer fiche & métadonnées | Non | Non | **Oui (exclusif)** | Non *(sauf si aussi `REVIEWER`)* |
| Ajouter / modifier l'avis constructeur (`MANUFACTURER`) | Non | Non | **Oui (exclusif)** | Non *(sauf si aussi `REVIEWER`)* |
| Ajouter un avis & supprimer un avis (y compris d'un autre `REVIEWER`) | Non | Non | **Oui (exclusif)** | Non *(sauf si aussi `REVIEWER`)* |
| Gérer les rôles des utilisateurs (page filtrable par identifiant) | Non | Non | Non | **Oui (exclusif)** |

> **Principe initial des avis** : en premier lieu, chaque matériel dispose de l'**avis constructeur (`MANUFACTURER`)** ; les experts habilités **`REVIEWER`** (entraîneurs, joueurs pros...) enrichissent et modèrent ensuite les avis en texte libre (format bullet points).

---

## 3. Découpage en phases (Roadmap)

### Phase 1 — Socle Catalogue, Avis Constructeur & Interface d'Administration Paginée *(MVP)*
- Base de données des **Bois** (`Blade` : 649 bois avec photos, poids, épaisseur, nombre de plis, composition pli par pli, métadonnées) et **Revêtements** (`Rubber` : `BACKSIDE`, `SHORT_PIPS`, `MEDIUM_PIPS`, `LONG_PIPS`, `ANTI_SPIN` + catégorie `DEF`→`OFF+`).
- **Interface mobile-first de consultation/administration paginée** (Bois / Revêtements au choix, image + nom + marque de couleur différente, quelques filtres essentiels, fiche entièrement éditable avec bouton d'enregistrement unique et pop-up de confirmation si non enregistré).
- *Note de démarrage* : l'écran d'administration est mis en place en premier (sans authentification bloquante au tout début en dev), puis sécurisé par les rôles `USER` / `REVIEWER` / `ADMIN` dès l'activation des comptes.

### Phase 2 — Comptes, Rôles (`USER` / `REVIEWER` / `ADMIN`) & Historique des Matchs
- Authentification par **identifiant + mot de passe** (rôle `USER` attribué par défaut).
- Page d'administration des rôles utilisateurs (`ADMIN`) filtrable par **identifiant**.
- Enregistrement et suppression des **matchs dans l'historique utilisateur** avec la requête de recherche associée.
- Activation stricte de la lecture seule pour les non-`REVIEWER` et des droits d'édition/modération pour les `REVIEWER`.

### Phase 3 — Recherche Sémantique Locale & Expérience Tinder *(0 € coût variable)*
- Indexation vectorielle **100 % locale** (embeddings ONNX sur CPU + **`pgvector`** dans PostgreSQL) sur les fiches techniques et les avis.
- **Barre de recherche libre façon Google** avec exemples guidés → pile de **fiches Tinder standardisées (`EquipmentCardMatch`)** avec `% match`, matériel complet et liste des avis.

### Phase 4 — Statistiques & Exploration Visuelle Mobile-First *(inspiré de `kijoukoi`)*
- Onglet dédié **Statistiques (`📊 Stats`)** public en lecture seule (voir [06-statistiques.md](./06-statistiques.md)) :
  - Sélecteur exclusif `Bois` / `Revêtements` + **vues rapides (presets)** en 1 tap (*Marques*, *Constructions*, *Catégories*, *Poids / Dureté*, *Plis externes*, *Tendances 12 mois*).
  - Filtres combinables dans un **tiroir mobile (bottom-sheet)** avec chips tactiles pour ne jamais masquer le graphique.
  - Graphiques adaptés au téléphone (**barres horizontales tactiles** + **donut SVG** avec légende en dessous) et **drill-down au clic** vers les fiches matériels + mise en Match rapide.
  - Exploite les métadonnées `estimatedSales` (part de ventes mondiales estimées) et `recentPopularity` (tendance 12 mois /10).
  - *(Phase 4b)* Toggle *« Mes Matchs »* pour les utilisateurs connectés afin d'analyser leur propre profil matériel.

---

## 4. Hors périmètre pour le moment

- **Pas de générateur de texte LLM** (ni facturation au token, ni quotas/crédits).
- **Pas de suivi d'historique de raquettes assemblées par joueur** pour le moment.
- **Pas d'ouverture « Bring Your Own AI » / MCP** pour le moment.
