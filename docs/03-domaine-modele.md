# Modèle Métier (Domain Model)

> **Statut** : Modèle consolidé (Catalogue enrichi + Comptes & Rôles `USER`/`REVIEWER`/`ADMIN` + Avis Constructeur/Experts + Fiches Tinder + Historique des Matchs).
> **Règle d'or** : tous les objets décrits ici vivent dans `domain.model` en **Java pur** (avec validation de leurs invariants dès la construction).

---

## 1. Ubiquitous Language (Glossaire FR / EN)

| Français | Anglais (Code) | Définition |
| :--- | :--- | :--- |
| Matériel | `Equipment` | `sealed interface` commune implémentée par `Blade` et `Rubber`. |
| Bois | `Blade` | Palette en bois / composite avec photo, poids, épaisseur, composition pli par pli et métadonnées. |
| Composition de plis | `BladeComposition` | Value Object décrivant les plis successifs d'un bois (ex. `Koto - ALC - Limba - Kiri - Limba - ALC - Koto`), son nombre de plis et sa construction. |
| Matériau de pli | `PlyMaterial` | Référentiel backend fiable (issu des lexiques `stervinou.net/ttbdb`) décrivant chaque essence de bois naturel (`WOOD`) ou fibre composite (`COMPOSITE`), ses synonymes, sa description ping et ses propriétés physiques/mécaniques (densité, dureté Monnin/Janka, élasticité MPa). Utilisé exclusivement côté backend pour fiabiliser la recommandation de bois (pas d'affichage en tooltip UI). |
| Revêtement | `Rubber` | Plaque collée sur une face du bois (`BACKSIDE`, `SHORT_PIPS`, `MEDIUM_PIPS`, `LONG_PIPS`, `ANTI_SPIN`) avec catégorie de vitesse (`DEF`→`OFF+`), dureté et métadonnées. |
| Compte Utilisateur | `UserAccount` | Compte avec identifiant (`username`), mot de passe hashé et rôles cumulables (`USER` par défaut, `REVIEWER`, `ADMIN`). |
| Avis constructeur / expert | `ExpertReview` | Avis sur un `Blade` ou un `Rubber`, rédigé en **champ libre (bullet points)** par un `REVIEWER` (avis `MANUFACTURER` ou avis d'expert : entraîneur, joueur pro). |
| Fiche Tinder | `EquipmentCardMatch` | Carte normalisée renvoyée par la recherche : le matériel **dans son entièreté** (`Blade` ou `Rubber`), la **liste complète des avis** et les informations de correspondance (`% match` + critères). |
| Match sauvegardé | `SavedMatch` | Élément de l'historique d'un utilisateur connecté associant une **requête de recherche** et le(s) match(s) matériel enregistré(s) (supprimable par son propriétaire). |

---

## 2. Vue d'ensemble du modèle

```mermaid
classDiagram
    class Equipment {
        <<interface>>
    }

    class Blade {
        +BladeId id
        +String slug
        +String brand
        +String name
        +EquipmentCategory playStyleCategory
        +BladeComposition composition
        +EquipmentRatings ratings
        +Integer weightGrams
        +BigDecimal thicknessMm
        +Set~HandleType~ availableHandles
        +String imagePath
        +Map~String,String~ metadata
    }

    class BladeComposition {
        <<ValueObject>>
        +BladeConstruction construction
        +Integer plyCount
        +List~String~ plies
        +String pliesSummary
    }

    class PlyMaterial {
        +PlyMaterialId id
        +String slug
        +String name
        +List~String~ aliases
        +PlyMaterialKind kind
        +String description
        +Double specificGravity
        +Double monninHardness
        +Integer elasticityMpa
        +Integer jankaLbf
    }

    class Rubber {
        +RubberId id
        +String slug
        +String brand
        +String name
        +RubberType type
        +EquipmentCategory playStyleCategory
        +SpongeHardness hardness
        +EquipmentRatings ratings
        +Set~SpongeThickness~ availableThicknesses
        +boolean tacky
        +String imagePath
        +Map~String,String~ metadata
    }

    class UserAccount {
        +UserId id
        +String username
        +String passwordHash
        +String displayName
        +String credentials
        +Set~UserRole~ roles
        +Instant createdAt
    }

    class ExpertReview {
        +ReviewId id
        +EquipmentTargetType targetType
        +UUID targetId
        +ReviewAuthorType authorType
        +UserId authorId
        +String authorDisplayName
        +String authorCredentials
        +PlayStyle recommendedPlayStyle
        +String content
        +Instant createdAt
        +Instant updatedAt
    }

    class EquipmentCardMatch {
        <<ValueObject>>
        +Equipment equipment
        +List~ExpertReview~ reviews
        +MatchInfo matchInfo
    }

    class MatchInfo {
        <<ValueObject>>
        +int matchPercentage
        +List~String~ matchedHighlights
    }

    class SavedMatch {
        +SavedMatchId id
        +UserId userId
        +String searchQuery
        +EquipmentTargetType targetType
        +UUID targetId
        +int matchPercentage
        +List~String~ matchedHighlights
        +Instant savedAt
    }

    Equipment <|.. Blade
    Equipment <|.. Rubber
    Blade *-- BladeComposition
    BladeComposition ..> PlyMaterial : resolved plies (backend knowledge base)
    UserAccount "0..1" -- "0..*" ExpertReview : writes/deletes (if REVIEWER)
    UserAccount "1" -- "0..*" SavedMatch : saves & deletes matches
    ExpertReview ..> Blade : targetId (if BLADE)
    ExpertReview ..> Rubber : targetId (if RUBBER)
    SavedMatch ..> Equipment : targetId
    EquipmentCardMatch *-- Equipment : Blade or Rubber complet
    EquipmentCardMatch *-- ExpertReview : constructeur & experts
    EquipmentCardMatch *-- MatchInfo : % match & critères
```

> **Note DDD** : les agrégats (`Blade`, `Rubber`, `UserAccount`, `ExpertReview`, `SavedMatch`) se référencent entre eux **par identifiant typé** (`BladeId`, `RubberId`, `UserId`, `ReviewId`, `SavedMatchId`).

---

## 3. Détail des Agrégats & Value Objects

### 3.1 `Blade` (Bois) — Enrichi avec poids, composition & métadonnées
- **Identifiant** : `BladeId` (UUID) + `slug` unique (aligné avec `assets/blades/blades.json`)
- **Attributs** :
  - `brand` (normalisé, ex. `Butterfly`, `Stiga`, `Tibhar`), `name`
  - `playStyleCategory` (`EquipmentCategory` partagé avec `Rubber` : `DEF`, `ALL_MINUS`, `ALL`, `ALL_PLUS`, `OFF_MINUS`, `OFF`, `OFF_PLUS`)
  - `composition` (`BladeComposition` VO) :
    - `construction` (`ALL_WOOD`, `ALL_WOOD_BALSA`, `INNER_COMPOSITE`, `OUTER_COMPOSITE`, `COMPOSITE`, `SINGLE_PLY`)
    - `plyCount` (ex. `5`, `7`)
    - `plies` (liste ordonnée pli par pli via `stervinou.net/ttbdb`, ex. `["Koto", "ALC", "Limba", "Kiri", "Limba", "ALC", "Koto"]`)
    - `pliesSummary` (résumé textuel exploitable en carte Tinder et indexé par `pgvector`)
  - `weightGrams` (optionnel, borné `45..160`), `thicknessMm` (optionnel, borné `3.5..15.0`)
  - `ratings` (`EquipmentRatings` : `speed`, `control`, optionnel `stiffness`)
  - `availableHandles` (`FLARED`, `STRAIGHT`, `ANATOMIC`, `CHINESE_PENHOLD`, `JAPANESE_PENHOLD`)
  - `imagePath` (ex. `/assets/blades/butterfly-viscaria-table-tennis-blade.jpg`)
  - `metadata` (`Map<String, String>` : métadonnées extensibles affichables, ajoutables et supprimables par un `REVIEWER`, ex. `headDimensions`, `releaseYear`, `sourceUrl`)
- **Invariants métier** :
  - `brand`, `name` et `slug` obligatoires ; unicité `(brand, name)`.
  - Si `plies` est renseigné et non vide, `plyCount == plies.size()`.

#### `PlyMaterial` (Référentiel backend des plis — Bois naturels & Composites)
- **Identifiant** : `PlyMaterialId` (UUID) + `slug` unique (91 matériaux : 48 bois naturels + 43 composites issus de `stervinou.net/ttbdb/lexik.php` et `lexik2.php`, stockés en table `ply_materials`).
- **Attributs** :
  - `name` (`Limba`, `Koto`, `Ayous`, `Hinoki`, `ALC`, `ZLC`…), `aliases` (`Abachi`/`Samba` → `Ayous`, `Cyprès japonais` → `Hinoki`, `Paulownia` → `Kiri`…), `kind` (`WOOD`, `COMPOSITE`)
  - `description` : description orientée sensations ping et rôle dans la raquette
  - Propriétés mécaniques mesurées (pour les bois) : `specificGravity` (densité g/cm³), `monninHardness`, `jankaLbf`, `elasticityMpa` (rigidité)
- **Rôle dans la recommandation (backend uniquement, sans tooltip frontend)** :
  - Résolution automatique des plis (externe vs cœur) pour chaque `Blade` via `PlyMaterialResolver`.
  - Prise en compte des synonymes et des propriétés physiques dans le scoring Niveau 1 (ex. pli externe tendre pour toucher/dwell-time, bois léger `< 0.55 g/cm³`, rigidité `>= 14500 MPa` vs flexibilité `< 10500 MPa`).
  - Injection automatique des caractéristiques des plis dans le document vectorisé dans `pgvector` (Niveau 2).

---

### 3.2 `Rubber` (Revêtement)
- **Identifiant** : `RubberId` (UUID) + `slug` unique
- **Attributs** :
  - `brand`, `name`
  - `type` (`RubberType`) : `BACKSIDE`, `SHORT_PIPS`, `MEDIUM_PIPS`, `LONG_PIPS`, `ANTI_SPIN`
  - `playStyleCategory` (`EquipmentCategory` partagé avec `Blade` : `DEF`, `ALL_MINUS`, `ALL`, `ALL_PLUS`, `OFF_MINUS`, `OFF`, `OFF_PLUS`)
  - `ratings` (`speed`, `spin`, `control`), `hardness`, `availableThicknesses`, `tacky`, `imagePath`
  - `metadata` (`Map<String, String>` : métadonnées extensibles clé/valeur administrables par un `REVIEWER`)
- **Invariants métier** :
  - `brand`, `name` et `slug` obligatoires ; unicité `(brand, name)`.
  - Si `type == BACKSIDE`, `OX` (sans mousse) est interdit.

---

### 3.3 `UserAccount` & `UserRole` (Comptes & Droits)
- **Identifiant** : `UserId` (UUID)
- **Attributs** :
  - `username` : identifiant unique (insensible à la casse, utilisé pour la connexion et le filtrage sur la page admin des utilisateurs)
  - `passwordHash` : mot de passe hashé (BCrypt, jamais stocké en clair ni exposé)
  - `displayName` : nom affiché *(optionnel, défaut `username`)*
  - `credentials` : titre affiché sur les avis si `REVIEWER` (ex. « Entraîneur DEJEPS », « Joueur N°120 FFTT »)
  - `roles` (`Set<UserRole>`) : droits cumulables :
    - `USER` : rôle attribué **par défaut** à toute création de compte (permet d'enregistrer et supprimer ses matchs ; consultation en lecture seule du catalogue/admin).
    - `REVIEWER` : **seul droit** permettant d'ajouter des bois/revêtements, d'éditer fiches et métadonnées, d'ajouter/modifier les avis constructeurs, d'ajouter des avis et de **supprimer des avis (y compris ceux d'un autre `REVIEWER`)**.
    - `ADMIN` : permet de gérer les rôles des utilisateurs sur la page de gestion des utilisateurs filtrable par identifiant.
- **Invariants métier** :
  - `username` unique, non vide (`3..50` caractères).
  - `roles` contient toujours au moins `USER`.
  - Seul un compte possédant `ADMIN` peut modifier les `roles` d'un compte.
  - Un `ADMIN` ne peut pas se retirer à lui-même son propre droit `ADMIN` s'il est le dernier administrateur actif.

---

### 3.4 `ExpertReview` (Avis Constructeur & Avis Experts — Champ Libre Bullet Points)
- **Identifiant** : `ReviewId` (UUID)
- **Cible** : `targetType` (`BLADE`, `RUBBER`) + `targetId` (`UUID`)
- **Origine** :
  - `authorType` (`ReviewAuthorType`) :
    - `MANUFACTURER` : **avis constructeur** (avis de référence initial)
    - `COACH`, `PRO_PLAYER`, `REVIEWER` : avis d'expert rédigé par un utilisateur ayant le droit `REVIEWER`
  - `authorId` (`UserId`, identifiant du `REVIEWER` ayant créé l'avis ; optionnel pour un avis `MANUFACTURER` importé automatiquement)
  - `authorDisplayName` (ex. « Butterfly (Constructeur) », « Jean Dupont »)
  - `authorCredentials` (ex. « Fiche constructeur », « Entraîneur DEJEPS »)
  - `recommendedPlayStyle` (`PlayStyle`, optionnel)
- **Contenu libre (`content`)** :
  - **Champ texte libre** au format **bullet points**, guidé côté UI par des exemples, sans structure stricte.
- **Invariants métier** :
  - **Seul un compte ayant le droit `REVIEWER`** peut créer/modifier un avis constructeur (`MANUFACTURER`), ajouter un avis ou **supprimer un avis (y compris celui d'un autre `REVIEWER`)**.
  - Au plus **un avis `MANUFACTURER`** par matériel `(targetType, targetId)`.
  - `content` obligatoire, non vide (`10..2000` caractères).

---

### 3.5 Fiche Tinder (`EquipmentCardMatch` & `MatchInfo`) et Requête (`DiscoverQuery`)
Gabarit **rigide et homogène** renvoyé par le moteur de recherche/découverte, contenant **3 blocs complets** :
1. **`equipment` (`Equipment` — implémentée par `Blade` et `Rubber`)** : le matériel **dans son entièreté** (photo HD, identité, catégorie `DEF`→`OFF+`, toutes les specs techniques, notes et métadonnées).
2. **`reviews` (`List<ExpertReview>`)** : liste complète des avis associés (experts + constructeur `MANUFACTURER`).
3. **`matchInfo` (`MatchInfo` VO)** : `matchPercentage` (`0..100` %) et `matchedHighlights` (critères qui expliquent la correspondance par rapport à la recherche).

**Invariants métier de recherche (`DiscoverQuery`)** :
- **`targetType` obligatoire et exclusif (`BLADE` OU `RUBBER`)** : une recherche ne peut **jamais** cibler simultanément des bois et des revêtements ; elle renvoie uniquement des `Blade` si `targetType == BLADE`, ou uniquement des `Rubber` si `targetType == RUBBER`.
- **Déclenchement explicite** : aucun résultat de match n'est affiché côté interface tant que l'utilisateur n'a pas saisi une recherche ou choisi une suggestion adaptée au type sélectionné.

---

### 3.6 Historique des Matchs Utilisateur (`SavedMatch`)
Permet à tout utilisateur connecté (`USER`, `REVIEWER`, `ADMIN`) de conserver ses trouvailles Tinder :
- **Identifiant** : `SavedMatchId` (UUID)
- **Attributs** :
  - `userId` (`UserId`) : propriétaire du match enregistré
  - `searchQuery` (`String`) : **requête de recherche associée** ayant conduit à ce match (peut être vide si issu d'une découverte sans texte)
  - `targetType` (`BLADE`, `RUBBER`) + `targetId` (`UUID`) : matériel matché
  - `matchPercentage` (`0..100`) & `matchedHighlights` : snapshot du score au moment de la recherche
  - `savedAt` (`Instant`)
- **Invariants métier** :
  - Un utilisateur ne peut consulter et **supprimer que ses propres `SavedMatch`** (`savedMatch.userId().equals(actorId)`).
  - Évite les doublons exacts sur `(userId, searchQuery, targetType, targetId)`.
