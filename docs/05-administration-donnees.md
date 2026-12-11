# Administration des Données & Gestion des Rôles — Spécification

> **Statut** : Spécification de référence — **conçue prioritairement pour téléphone (mobile-first `360px–430px`)**.
> **Note de phasage** : l'écran de consultation/édition paginée est implémenté dès la Phase 1 (en mode dev libre avant branchement de l'auth), puis verrouillé selon les règles de rôles `USER` / `REVIEWER` / `ADMIN` ci-dessous dès l'activation des comptes en Phase 2.

---

## 1. Règles d'Accès & Droits sur les Écrans d'Administration

| Écran / Action | Visiteur (non connecté) | `USER` (défaut) | `REVIEWER` | `ADMIN` |
| :--- | :---: | :---: | :---: | :---: |
| **Voir la liste paginée Bois / Revêtements** & ouvrir une fiche en consultation | **Oui (lecture seule)** | **Oui (lecture seule)** | **Oui (édition)** | **Oui (lecture seule si non `REVIEWER`)** |
| **Ajouter** un bois ou revêtement | Non | Non | **Oui** | Non *(sauf si aussi `REVIEWER`)* |
| **Modifier** une fiche, **ajouter / supprimer** des métadonnées | Non | Non | **Oui** | Non *(sauf si aussi `REVIEWER`)* |
| **Ajouter / modifier** l'avis constructeur (`MANUFACTURER`) | Non | Non | **Oui** | Non *(sauf si aussi `REVIEWER`)* |
| **Ajouter** un avis & **supprimer** un avis *(y compris celui d'un autre `REVIEWER`)* | Non | Non | **Oui** | Non *(sauf si aussi `REVIEWER`)* |
| **Page de gestion des utilisateurs & rôles** *(filtrable par identifiant)* | Non | Non | Non | **Oui** |

> **Comportement lecture seule** : pour un visiteur non connecté ou un utilisateur sans le droit `REVIEWER`, l'écran affiche exactement les mêmes informations (liste paginée, fiches complètes, métadonnées, avis) mais **aucune modification n'est possible** (pas de boutons *Nouveau*, *Enregistrer*, *Ajouter/Supprimer métadonnée*, *Ajouter/Supprimer avis*, champs en lecture seule).

---

## 2. Écran Liste Paginée Bois / Revêtements *(Mobile-First)*

### 2.1 Sélecteur de type & création
- En-tête compact adapté au pouce :
  - Sélecteur segmenté **Bois** / **Revêtements**.
  - Bouton **« + Nouveau »** visible uniquement si l'utilisateur a le droit **`REVIEWER`**.

### 2.2 Présentation visuelle de chaque élément *(pensée pour téléphone)*
- Pas de tableau horizontal surchargé : chaque élément est une **carte compacte mobile** affichant clairement :
  - **L'image** (miniature nette du bois ou du revêtement)
  - **La marque dans une couleur d'accent distincte** *(pour la repérer au premier coup d'œil par rapport au nom)*
  - **Le nom du matériel** (en texte principal)
  - Quelques badges compacts utiles (ex. catégorie `OFF`, poids `86g` ou type `BACKSIDE` / `LONG_PIPS`, indicateur d'avis).

### 2.3 Filtres sobres *(« différents filtres mais pas trop »)*
Pour rester fluide et lisible sur un écran de téléphone, la barre de filtres reste volontairement concise :
- **Champ recherche texte** (nom ou marque)
- **2 à 3 filtres essentiels maximum** (en chips / sélecteurs compacts ou bottom-sheet) :
  - Communs : **Marque**, **Catégorie** (`DEF`, `ALL-`, `ALL`, `ALL+`, `OFF-`, `OFF`, `OFF+`)
  - Spécifique Bois : **Construction** (`Tout bois`, `Carbone interne`, `Carbone externe`...) ou **Plage de poids**
  - Spécifique Revêtement : **Type** (`BACKSIDE`, `SHORT_PIPS`, `MEDIUM_PIPS`, `LONG_PIPS`, `ANTI_SPIN`)

### 2.4 Pagination & nombre d'éléments visibles par page
- Pagination serveur (`page`, `size`, `totalElements`, `totalPages`).
- **Sélecteur du nombre d'éléments visibles par page** : **`10`**, **`20`** *(défaut)*, **`50`**, **`100`** (changer la taille revient en page 1).
- Contrôles compacts tactiles : `‹` / `Page X / Y (N)` / `›`.

---

## 3. Fiche Détaillée — Consultation & Édition Complète (`REVIEWER`)

Cliquer sur un élément ouvre sa fiche (en **plein écran / slide-over sur téléphone**, ou en panneau latéral sur desktop) :
- **Sans droit `REVIEWER`** : consultation propre en **lecture seule**.
- **Avec droit `REVIEWER`** : **tout est éditable** dans un formulaire unique :

1. **Identité & Média** : `brand`, `name`, `slug`, `playStyleCategory` (`DEF`→`OFF+`), `imagePath` + aperçu de l'image.
2. **Caractéristiques techniques** :
   - *Bois* : `weightGrams`, `thicknessMm`, `construction`, `plyCount`, liste éditable des **plis (`plies`)** (ajouter / modifier / supprimer), `pliesSummary`, `ratings` (`speed`, `control`, `stiffness`), `availableHandles`.
   - *Revêtement* : `type` (`BACKSIDE`, `SHORT_PIPS`, `MEDIUM_PIPS`, `LONG_PIPS`, `ANTI_SPIN`), `hardness`, `tacky`, `ratings` (`speed`, `spin`, `control`), `availableThicknesses`.
3. **Toutes les métadonnées (affichage, ajout, suppression)** :
   - Affiche toutes les métadonnées (`metadata` clé/valeur) ; permet d'**ajouter** une paire clé/valeur, d'en **modifier** une ou d'en **supprimer** une.
4. **Avis (Constructeur + Experts)** :
   - **Avis constructeur (`MANUFACTURER`)** : consultable, ajoutable et modifiable directement en bullet points.
   - **Autres avis** : liste des avis existants avec bouton **« + Ajouter un avis »** (champ libre bullet points guidé par exemples) et bouton **Supprimer** sur chaque avis — **un `REVIEWER` peut supprimer l'avis d'un autre `REVIEWER`**.

---

## 4. Enregistrement Unique & Pop-up de Confirmation de Fermeture (`REVIEWER`)

### 4.1 Bouton d'enregistrement unique
- Une **barre sticky mobile** en bas ou en haut de la fiche propose un **unique bouton « Enregistrer »** (actif uniquement si `isDirty == true` et formulaire valide).
- Enregistre **atomiquement en une seule transaction `READ_WRITE`** : la fiche matériel + toutes les métadonnées (ajouts/suppressions) + l'avis constructeur et l'ensemble des ajouts/modifications/suppressions d'avis.

### 4.2 Fermeture & Pop-up de confirmation si non enregistré
- Bouton **Fermer** (`×`) toujours accessible pour revenir à la liste.
- Si `isDirty == true` au clic sur **Fermer** (ou changement d'élément/onglet/page), une **pop-up de confirmation** s'affiche :
  - **Enregistrer et fermer** : sauvegarde atomique puis fermeture.
  - **Quitter sans enregistrer** : abandon des modifications locales et fermeture.
  - **Annuler** : reste sur la fiche en cours.
- Si `isDirty == false` (ou en mode lecture seule), la fermeture est immédiate sans pop-up.

```mermaid
flowchart TD
    A[Liste paginée mobile Bois / Revêtements] -->|Clic carte| B{Compte a droit REVIEWER ?}
    B -->|Non| R[Fiche en lecture seule + bouton Fermer]
    B -->|Oui| E[Fiche entièrement éditable]
    E --> M[Modif champs / métadonnées / avis]
    M -->|Clic Enregistrer| S[PUT atomique unique en BDD] --> OK[isDirty = false + Toast]
    M -->|Clic Fermer| D{isDirty == true ?}
    D -->|Non| C[Fermeture immédiate]
    D -->|Oui| P[Pop-up de confirmation]
    P -->|Enregistrer et fermer| S2[PUT atomique] --> C
    P -->|Quitter sans enregistrer| C
    P -->|Annuler| E
```

---

## 5. Page de Gestion des Utilisateurs & Rôles *(Droit `ADMIN` exclusivement)*

Accessible uniquement aux comptes ayant le droit **`ADMIN`** (ergonomie mobile-first en cartes empilées) :
- **Filtre par identifiant (`username`)** : champ de recherche instantanée filtrant la liste paginée des comptes sur leur identifiant.
- **Liste des utilisateurs** : chaque carte affiche l'`identifiant`, le nom affiché, les badges de rôles actuels (`USER`, `REVIEWER`, `ADMIN`) et les crédentials optionnels.
- **Gestion des rôles** : l'`ADMIN` active/désactive en un geste les droits **`REVIEWER`** et **`ADMIN`** (le rôle de base `USER` reste toujours présent ; protection contre la suppression du dernier `ADMIN`).

---

## 6. Contrat REST Résumé

| Méthode | Endpoint | Droit requis *(Phase 2+)* | Rôle |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/admin/blades?page=0&size=20&...` | Public *(lecture seule)* | Liste paginée des bois + filtres sobres |
| `GET` | `/api/admin/blades/{id}` | Public *(lecture seule)* | Fiche complète + métadonnées + avis |
| `POST` / `PUT` | `/api/admin/blades[/{id}]` | **`REVIEWER`** | Création / enregistrement unique atomique (bois + métadonnées + avis) |
| `GET` | `/api/admin/rubbers?page=0&size=20&...` | Public *(lecture seule)* | Liste paginée des revêtements + filtres sobres |
| `GET` | `/api/admin/rubbers/{id}` | Public *(lecture seule)* | Fiche complète + métadonnées + avis |
| `POST` / `PUT` | `/api/admin/rubbers[/{id}]` | **`REVIEWER`** | Création / enregistrement unique atomique (revêtement + métadonnées + avis) |
| `DELETE` | `/api/admin/reviews/{id}` | **`REVIEWER`** | Suppression d'un avis (y compris d'un autre `REVIEWER`) |
| `GET` | `/api/admin/users?username=...&page=0&size=20` | **`ADMIN`** | Liste des comptes filtrable par identifiant |
| `PUT` | `/api/admin/users/{id}/roles` | **`ADMIN`** | Attribution / retrait des rôles (`REVIEWER`, `ADMIN`) |
