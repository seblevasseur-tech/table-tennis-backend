# Catalogue des Use Cases (Application Layer)

> **Statut** : Catalogue consolidé avec matrice de rôles (`Public`, `USER`, `REVIEWER`, `ADMIN`).
> Chaque Use Case correspond à **une interface dans `domain.port.in`** et à **une méthode dans un `ApplicationService`**.

---

## 1. Recherche Tinder & Consultation Catalogue *(Public — Connecté ou non — Lecture seule)*

### `DiscoverEquipmentCardsUseCase` *(Query hybride : Embedding local hors TX + `TX READ_ONLY` — Public)*
- **Entrée** : `DiscoverQuery(queryText, targetType [OBLIGATOIRE : BLADE ou RUBBER], optional brand, optional category, optional construction, optional rubberType, optional maxWeightGrams, optional excludeIds, limit)`
- **Règles métier** :
  - `targetType` est **strictement obligatoire et exclusif** (`BLADE` **ou** `RUBBER`, jamais les deux à la fois) ; toute requête sans `targetType` est rejetée (`400 Bad Request`).
  - L'UI n'affiche aucun résultat avant que l'utilisateur ait déclenché une recherche (ou cliqué sur une suggestion adaptée au type actif) ; changer de type (`Bois` ↔ `Revêtements`) réinitialise la recherche en cours.
- **Déroulement (Moteur hybride Niveau 1 + Niveau 2 + Référentiel `PlyMaterial`)** :
  1. *(Niveau 1 — Analyse linguistique ping + connaissance des plis)* Analyse `queryText` via `TableTennisQueryAnalyzer` (lexique FR ↔ EN, gestion des négations, plages de poids/dureté, stemming & tolérance aux fautes de frappe) et résout pour les bois les matériaux de plis via `PlyMaterialResolver` (table `ply_materials` : synonymes `Abachi/Samba → Ayous`, propriétés physiques densité / dureté / élasticité, distinction pli externe vs cœur — donnée fiable purement backend, sans tooltip UI).
  2. *(Niveau 2 — Embedding ONNX local + `pgvector`)* Calcule en local (~20 ms sur CPU, 0 € coût variable) le vecteur 384 dimensions (`e5-small-v2` quantifié) de la requête enrichie, puis interroge l'index HNSW **`pgvector`** (`equipment_embeddings`, dont chaque document bois intègre les propriétés de ses plis résolus) sur le seul `targetType` ciblé (`BLADE` ou `RUBBER`).
  3. *(Fusion hybride — TX `READ_ONLY`)* Fusionne contraintes structurées, propriétés mécaniques des plis, pénalités de négation, score lexical/fuzzy et similarité cosinus `pgvector`, puis hydrate la liste complète des avis (constructeur & experts).
- **Sortie** : `List<EquipmentCardMatch>` — chaque carte contient le matériel **dans son entièreté** (`Blade` ou `Rubber`), la **liste complète des avis** (constructeur & experts) et `matchInfo` (`matchPercentage` % + critères matchés).

### `DiscoverEquipmentCardsUseCase.findSimilar` *(Query `GET /api/discover/similar` — Public)*
- **Entrée** : `SimilarQuery(targetType [BLADE|RUBBER], sourceId, modifier [SIMILAR | MORE_CONTROL | FASTER | LIGHTER], limit)`
- **Déroulement** :
  1. Réutilise directement le **vecteur `pgvector`** stocké dans `equipment_embeddings` du matériel de référence `sourceId` (avec repli ONNX à la volée si non encore indexé) pour rechercher les plus proches voisins cosinus du même `targetType` (en excluant `sourceId`).
  2. Fusionne la similarité vectorielle avec les **propriétés des plis (`PlyMaterial`)**, la construction/type de revêtement, le poids, les notes vitesse/contrôle et le modificateur demandé (`SIMILAR`, `MORE_CONTROL`, `FASTER`, `LIGHTER`).
- **Sortie** : `List<EquipmentCardMatch>` prêtes à être swipées dans **Découvrir** (accessibles depuis chaque `TinderCard`, **Mes Matchs**, et par raccourci icône dans le **Catalogue**).

### `SearchBladesUseCase` & `GetBladeDetailUseCase` *(Queries — `READ_ONLY` — Public)*
- **`SearchBladesUseCase`** : pagination configurable (`page`, `size` ex. `10 / 20 / 50 / 100`) + **filtres sobres** (`queryText`, `brand`, `category`, `construction`, `maxWeightGrams`) adaptés à l'écran mobile. Accessible à tous en lecture seule (y compris sur la vue d'administration).
- **`GetBladeDetailUseCase`** : fiche complète d'un bois par `id` ou par **`slug`** (`GET /api/equipment/blade/{slug}` pour le partage direct `/blade/:slug`) + toutes ses métadonnées + plis résolus + tous ses avis.

### `SearchRubbersUseCase` & `GetRubberDetailUseCase` *(Queries — `READ_ONLY` — Public)*
- **`SearchRubbersUseCase`** : pagination configurable + **filtres sobres** (`queryText`, `brand`, `type` `BACKSIDE`/`SHORT_PIPS`/`MEDIUM_PIPS`/`LONG_PIPS`/`ANTI_SPIN`, `category` `DEF`→`OFF+`). Accessible à tous en lecture seule.
- **`GetRubberDetailUseCase`** : fiche complète d'un revêtement par `id` ou par **`slug`** (`GET /api/equipment/rubber/{slug}` pour le partage direct `/rubber/:slug`) + toutes ses métadonnées + tous ses avis.

### `EquipmentStatsUseCase` *(Queries — `READ_ONLY` — Public — voir [06-statistiques.md](./06-statistiques.md))*
- **Catalogue (`BLADE` / `RUBBER`)** : `getFacets`, `computeStats(StatsQuery)` et `drillDown(DrillDownQuery)` — agrégation dynamique par `BRAND`, `CATEGORY`, `CONSTRUCTION`, `GRIP_CATEGORY`, `PLY_COUNT`, `OUTER_PLY`, `WEIGHT_BUCKET`, `RUBBER_TYPE`, `HARDNESS_BUCKET`, `TACKY`, `POPULARITY_TIER`, `HAS_EXPERT_REVIEW` avec métriques `COUNT`, `ESTIMATED_SALES`, `AVG_RECENT_POPULARITY`.
- **Joueurs Pros (`PRO` — symétrie filtres d'entrée ↔ sortie sélectionnable)** :
  - `getProFacets()` (`GET /api/stats/pro/facets`) : tags `playStyleTags`, pays, marques et modèles exacts (`bladeModels`, `fhRubberModels`, `bhRubberModels`).
  - `computeProStats(ProStatsQuery)` (`GET /api/stats/pro/summary`) : croise librement tous les **filtres d'entrée** (`tags`, `tagQuery`, `bladeModels`, `fhRubberModels`, `bhRubberModels`, `brands`, `bladeBrands`, `fhBrands`, `bhBrands`, `gender`, `countries`, `playingStyle`, `grip`, `dominantHand`, `maxWorldRanking`) avec n'importe quel **filtre de sortie sélectionnable** (`ALL_BRANDS`, `BLADE_BRAND`, `BLADE_MODEL`, `FH_RUBBER_BRAND`, `FH_RUBBER_MODEL`, `BH_RUBBER_BRAND`, `BH_RUBBER_MODEL`, `PLAY_STYLE_TAG`, `COUNTRY`, `PLAYING_STYLE`, `GRIP`, `GENDER`). Exemples : tag *« rotation coup droit »* → répartition des marques jouées ; ou inversement bois *« Butterfly Viscaria »* → proportion des `playStyleTags`.
  - `drillDownPro(ProDrillDownQuery)` (`GET /api/stats/pro/drilldown`) : liste paginée des joueurs pros d'une barre/part cliquée avec raquette complète (liens directs catalogue).

---

## 2. Historique des Matchs Utilisateur *(Connecté — Rôle `USER` minimum)*

### `SaveMatchToHistoryUseCase` *(Command — Transaction `READ_WRITE` — Connecté)*
- **Entrée** : `SaveMatchCommand(userId, searchQuery, targetType, targetId, matchPercentage, matchedHighlights)`
- **Règles** : vérifie que le matériel existe, enregistre le match dans l'historique de l'utilisateur avec sa requête de recherche associée (idempotent si déjà enregistré pour la même requête).
- **Sortie** : `SavedMatchId`

### `ListUserMatchHistoryUseCase` *(Query — Transaction `READ_ONLY` — Connecté)*
- **Entrée** : `(userId, page, size)`
- **Sortie** : `PageResult<SavedMatchItem>` (matchs enregistrés triés par date décroissante, groupables/affichables avec la requête de recherche associée et le matériel résolu).

### `DeleteSavedMatchUseCase` *(Command — Transaction `READ_WRITE` — Connecté)*
- **Entrée** : `(userId, savedMatchId)`
- **Règles** : vérifie que le match appartient bien à `userId`, puis le supprime de son historique.

---

## 3. Administration Catalogue, Métadonnées & Avis *(Droit `REVIEWER` exclusivement)*

> **Règle de gestion stricte** : un visiteur non connecté ou un utilisateur `USER` (ou même un `ADMIN` sans le droit `REVIEWER`) peut **consulter** les listes et détails en **lecture seule**, mais **seul le droit `REVIEWER`** autorise les écritures ci-dessous.

### `SaveBladeAdminUseCase` *(Command — Transaction `READ_WRITE` — Droit `REVIEWER`)*
- **Entrée** : `SaveBladeAdminCommand(actorId, optional bladeId, slug, brand, name, playStyleCategory, composition, ratings, weightGrams, thicknessMm, availableHandles, imagePath, metadata, reviews)`
- **Règles** :
  - Vérifie que `actorId` possède le droit **`REVIEWER`** (`ForbiddenException` sinon).
  - Crée ou met à jour le `Blade`, synchronise l'ensemble des `metadata` (ajouts/modifications/suppressions) et synchronise la liste des `ExpertReview` (édition/ajout de l'avis constructeur `MANUFACTURER`, ajout/édition d'avis experts, **suppression d'avis y compris ceux d'un autre `REVIEWER`**) **dans une seule transaction atomique**.
  - Déclenche la mise à jour vectorielle `pgvector` après commit (`AFTER_COMMIT`).
- **Sortie** : `BladeId`

### `SaveRubberAdminUseCase` *(Command — Transaction `READ_WRITE` — Droit `REVIEWER`)*
- Même fonctionnement atomique pour un revêtement (`Rubber` + `metadata` + `ExpertReview`), réservé au droit **`REVIEWER`**.

### `DeleteExpertReviewUseCase` *(Command — Transaction `READ_WRITE` — Droit `REVIEWER`)*
- **Entrée** : `(actorId, reviewId)`
- **Règles** : vérifie que `actorId` possède le droit **`REVIEWER`** ; autorise explicitement la suppression de l'avis **même s'il a été rédigé par un autre `REVIEWER`**. Met à jour l'index `pgvector` après commit.

---

## 4. Comptes & Gestion des Rôles *(Auth + Page `ADMIN`)*

### `RegisterUserUseCase` & `AuthenticateUserUseCase` *(Public)*
- **`RegisterUserUseCase`** : `RegisterUserCommand(username, rawPassword, optional displayName)` → crée un compte avec mot de passe hashé et **le rôle `USER` par défaut uniquement**.
- **`AuthenticateUserUseCase`** : vérifie `username` + `rawPassword` et retourne le token/session avec les rôles du compte.

### `SearchUsersByUsernameUseCase` *(Query — Transaction `READ_ONLY` — Droit `ADMIN`)*
- **Entrée** : `(adminId, optional usernameFilter, page, size)`
- **Règles** : vérifie que `adminId` possède le droit **`ADMIN`** ; retourne la liste paginée des comptes filtrable par identifiant (`username`, recherche partielle insensible à la casse).
- **Sortie** : `PageResult<UserAccountSummary>` (`id`, `username`, `displayName`, `credentials`, `roles`).

### `UpdateUserRolesUseCase` *(Command — Transaction `READ_WRITE` — Droit `ADMIN`)*
- **Entrée** : `UpdateUserRolesCommand(adminId, targetUserId, roles, optional credentials)`
- **Règles** :
  - Vérifie que `adminId` possède le droit **`ADMIN`**.
  - Conserve toujours le rôle de base `USER` ; permet d'attribuer ou retirer **`REVIEWER`** et/ou **`ADMIN`** (et de renseigner les `credentials` affichés sur les avis d'expert).
  - Empêche de retirer le rôle `ADMIN` au dernier administrateur du système.
- **Sortie** : `UserAccountSummary`
