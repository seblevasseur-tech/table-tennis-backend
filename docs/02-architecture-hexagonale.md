# Architecture Hexagonale, Gestion des Transactions & Recherche Sémantique Locale

> **Stack** : Java 17, Spring Boot 3.2.5, PostgreSQL (+ extension `pgvector`), Embeddings ONNX locaux (CPU, 0 €), Maven.
> **Cible UX** : Application conçue **essentiellement pour téléphone (smartphone-first)**.
> **Principe fondamental** : **toutes les dépendances pointent vers l'intérieur (`domain`)**. Le domaine métier ne connaît ni Spring, ni JPA, ni HTTP, ni PostgreSQL, ni le moteur d'embeddings.

---

## 1. Vue d'ensemble (Ports & Adapters)

```mermaid
flowchart LR
    subgraph IN["Infrastructure — Adapters Entrants (Driving)"]
        REST["REST Controllers<br/>(Public Read/Search · User Match History · Reviewer Edit · Admin Users)"]
    end

    subgraph APP["Application (Orchestration & Transactions)"]
        PORT_IN["Ports Entrants<br/>(Use Case Interfaces)"]
        SVC["Application Services<br/>(Frontière Transactionnelle & Règles de Droits)"]
    end

    subgraph DOM["Domain (Java Pur — Zéro Framework)"]
        MODEL["Entités, Agrégats,<br/>Value Objects, Règles"]
        PORT_OUT["Ports Sortants (SPI)<br/>(Repositories, SemanticSearchPort, EmbeddingPort, PasswordHasherPort)"]
    end

    subgraph OUT["Infrastructure — Adapters Sortants (Driven)"]
        JPA["Persistence & Vector Adapters<br/>(JPA Entities, pgvector, Full-Text SQL)"]
        EMB["Local Embedding Adapter<br/>(Modèle ONNX CPU — 0 € / illimité)"]
        DB[("PostgreSQL + pgvector")]
    end

    REST --> PORT_IN
    SVC -. implements .-> PORT_IN
    SVC --> MODEL
    SVC --> PORT_OUT
    JPA -. implements .-> PORT_OUT
    EMB -. implements .-> PORT_OUT
    JPA --> DB
```

---

## 2. Arborescence des packages

Racine : `com.tabletennisbusiness.app`

```text
com.tabletennisbusiness.app
├── TableTennisApplication.java
├── domain
│   ├── model                  # Agrégats, Entités, Value Objects, Enums métier
│   │   ├── equipment/         # Equipment (sealed interface), EquipmentCategory, EquipmentRatings
│   │   ├── blade/             # Blade, BladeId, BladeComposition, BladeConstruction...
│   │   ├── rubber/            # Rubber, RubberId, RubberType, SpongeHardness...
│   │   ├── review/            # ExpertReview, ReviewId, ReviewAuthorType (MANUFACTURER, COACH, PRO_PLAYER, REVIEWER)
│   │   ├── user/              # UserAccount, UserId, UserRole (USER, REVIEWER, ADMIN)
│   │   └── discovery/         # TinderSearchQuery, EquipmentCardMatch, MatchInfo, SavedMatch, SavedMatchId
│   ├── exception              # Exceptions métier (DomainException, NotFound, Forbidden, Invariant...)
│   └── port
│       ├── in                 # Interfaces des Use Cases
│       └── out                # Interfaces SPI (Repositories, SemanticSearchPort, EmbeddingPort, PasswordHasherPort)
├── application
│   ├── command                # Records immuables en entrée des écritures
│   ├── query                  # Records immuables en entrée des lectures / filtres / recherche Tinder
│   └── service                # Application Services (orchestration + frontière transactionnelle)
└── infrastructure
    ├── config                 # Wiring Spring (BeanConfiguration, Security/Roles, CORS, Transaction)
    └── adapter
        ├── in
        │   └── web            # @RestController, Request/Response DTOs, WebMappers, GlobalExceptionHandler
        └── out
            ├── persistence    # @Entity JPA, SpringData Repositories, pgvector + FTS adapters
            ├── security       # BCryptPasswordHasherAdapter, JWT / Auth filters (activé en Phase 2)
            └── embedding      # Local ONNX Embedding Adapter (CPU, zéro appel réseau externe)
```

### Découpage de la sécurité par endpoints *(activée à partir de la Phase 2)*
- **Public (connecté ou non)** : recherche Tinder, consultation de la liste paginée et des fiches bois/revêtements + avis (strictement lecture seule).
- **Connecté (`USER`, `REVIEWER`, `ADMIN`)** : gestion de son propre historique de matchs (`SavedMatch`).
- **Droit `REVIEWER` exclusivement** : création/édition de bois et revêtements, ajout/suppression de métadonnées, création/édition d'avis constructeurs et d'avis experts, suppression de tout avis (y compris d'un autre `REVIEWER`).
- **Droit `ADMIN` exclusivement** : page et endpoints de recherche des utilisateurs par identifiant + attribution/retrait des rôles.

---

## 3. Règles strictes de dépendance

| Couche | Dépendances autorisées | Interdits absolus |
| :--- | :--- | :--- |
| **`domain`** | Java standard (`java.*`) uniquement. | Aucun import `org.springframework.*`, `jakarta.persistence.*`, `com.fasterxml.jackson.*`, ONNX/ML, ni `infrastructure.*` / `application.*`. |
| **`application`** | `domain.*` (+ annotation transactionnelle si approche pragmatique, voir §4). | Aucun import `infrastructure.*`, `jakarta.persistence.*`, ni types HTTP (`ResponseEntity`, `MultipartFile`). |
| **`infrastructure`** | `domain.*`, `application.*`, Spring, JPA, pgvector, ONNX, Jackson. | Ne contient **aucune règle métier**. Les entités JPA ne sortent jamais de `infrastructure.adapter.out.persistence`. |

### Garde-fou automatisé (recommandé)
Ajouter **ArchUnit** (`archunit-junit5`) dans les tests afin de faire échouer le build automatiquement si une classe du `domain` importe Spring ou JPA, ou si `application` dépend de `infrastructure`.

---

## 4. Gestion des transactions au niveau de l'Application Service

### Principe directeur
**1 appel de Use Case (méthode publique d'un `ApplicationService`) = 1 unité de travail = 1 frontière transactionnelle.**

- **Option A — Pragmatique Spring *(recommandée par défaut)*** : le `domain` reste 100 % Java pur, et les `ApplicationService` utilisent `@Transactional` / `@Transactional(readOnly = true)`.
- **Option B — Puriste (zéro Spring dans `application`)** : un port `TransactionPort` (`executeInTransaction` / `executeReadOnly`) est injecté dans les services et implémenté côté `infrastructure` via `TransactionTemplate`.

<!-- TODO: valider le choix entre Option A (pragmatique @Transactional dans application) et Option B (puriste TransactionPort) -->

### Règles transactionnelles strictes

1. **Par défaut en lecture** : toutes les Queries utilisent `@Transactional(readOnly = true)`.
2. **Écritures explicites** : seules les Commands qui modifient l'état utilisent `@Transactional` (read-write) — en particulier la sauvegarde unique d'une fiche matériel + métadonnées + avis (`SaveBladeAdminUseCase` / `SaveRubberAdminUseCase`).
3. **Rollback cohérent** : toutes les exceptions métier héritent de `RuntimeException` (`DomainException`).
4. **Calcul d'embedding hors transaction DB** : le calcul d'embedding local (~25 ms) s'exécute **avant** d'ouvrir la transaction de recherche ou en **post-commit** (`@TransactionalEventListener(phase = AFTER_COMMIT)`) lors de l'indexation.
5. **Pas de `@Transactional` sur les Controllers ni sur les PersistenceAdapters**.
6. **Pas de Lazy Loading hors transaction** : les `PersistenceAdapters` retournent des objets du `domain` complètement hydratés.

---

## 5. Moteur d'Analyse & Recherche Sémantique Locale (0 € / Illimité)

```mermaid
sequenceDiagram
    actor User as Utilisateur (connecté ou non)
    participant SVC as DiscoveryApplicationService
    participant EMB as LocalEmbeddingPort (ONNX CPU)
    participant DB as SemanticSearchPort (PostgreSQL + pgvector)

    User->>SVC: requête texte libre (+ filtres souples optionnels)
    SVC->>EMB: embed(queryText) [local CPU, ~25ms, hors TX]
    EMB-->>SVC: vecteur requête
    SVC->>DB: recherche hybride (pgvector + filtres specs + avis) [TX READ_ONLY]
    DB-->>SVC: Top-N fiches classées par % de correspondance
    SVC-->>User: List<EquipmentCardMatch> (matériel complet + avis + % match)
```

---

## 6. Conventions de nommage

| Élément | Convention | Exemple |
| :--- | :--- | :--- |
| Identifiant typé (VO) | `<Entity>Id` | `BladeId`, `RubberId`, `ReviewId`, `UserId`, `SavedMatchId` |
| Entité / Agrégat | Nom métier en anglais | `Blade`, `Rubber`, `ExpertReview`, `UserAccount`, `SavedMatch` |
| Port entrant (Use Case) | `<Verbe><Nom>UseCase` | `SaveBladeAdminUseCase`, `UpdateUserRolesUseCase`, `SaveMatchHistoryUseCase`, `DiscoverEquipmentCardsUseCase` |
| Command / Query | `<Verbe><Nom>Command` / `<Nom>Query` | `SaveBladeAdminCommand`, `UpdateUserRolesCommand`, `TinderSearchQuery` |
| Application Service | `<Domaine>ApplicationService` | `BladeApplicationService`, `UserAccountApplicationService`, `DiscoveryApplicationService` |
| Port sortant | `<Nom>Repository` / `<Nom>Port` | `BladeRepository`, `UserAccountRepository`, `SavedMatchRepository`, `SemanticSearchPort` |
| Entité JPA | `<Nom>JpaEntity` | `BladeJpaEntity`, `UserAccountJpaEntity`, `SavedMatchJpaEntity` |
| Controller REST | `<Nom>Controller` | `BladeAdminController`, `UserAdminController`, `MatchHistoryController`, `DiscoveryController` |
