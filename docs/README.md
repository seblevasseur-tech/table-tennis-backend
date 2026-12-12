# Documentation — Table Tennis Backend

Ce dossier regroupe les fichiers de conception qui servent de **contrat de référence** pour le développement (humain et agent IA).

> **Priorité transverse** : l'application a pour vocation d'exister **essentiellement sur téléphone (mobile-first)**.

## Sommaire

1. [01-vision-produit.md](./01-vision-produit.md) — Vision produit (« Tinder du ping » mobile-first), matrice des rôles (`USER`, `REVIEWER`, `ADMIN`) et découpage par phases.
2. [02-architecture-hexagonale.md](./02-architecture-hexagonale.md) — Règles d'architecture hexagonale, **gestion des transactions**, **moteur de recherche sémantique local** (`pgvector` + ONNX) et conventions de nommage.
3. [03-domaine-modele.md](./03-domaine-modele.md) — Modèle métier (`Equipment`, `Blade`, `Rubber`, `UserAccount`, `ExpertReview`, `EquipmentCardMatch`, `SavedMatch`), invariants et glossaire.
4. [04-use-cases.md](./04-use-cases.md) — Catalogue des Commands & Queries (Tinder public, historique de matchs utilisateur, édition `REVIEWER`, gestion rôles `ADMIN`).
5. [05-administration-donnees.md](./05-administration-donnees.md) — Spécification de l'administration paginée mobile-first (Bois/Revêtements, lecture seule vs `REVIEWER`, métadonnées, avis, enregistrement unique, confirmation de fermeture & gestion des rôles `ADMIN`).
6. [06-statistiques.md](./06-statistiques.md) — Spécification de la fonctionnalité **Statistiques mobile-first** (inspirée de `kijoukoi`, repensée pour smartphone : presets en 1 tap, bottom-sheet de filtres, barres horizontales & donut SVG, drill-down vers les fiches & contrat API `/api/stats/*`).

## Comment utiliser ces fichiers

- **Faire évoluer avant de coder** : ajuste le modèle, les règles ou les Use Cases ici avant de demander l'implémentation d'une feature.
- **Compléter les zones `<!-- TODO -->`** : les sections marquées `TODO` correspondent aux choix produit ou techniques qu'il te reste à trancher.
- **Garder les fichiers concis** : privilégie des règles claires, des tableaux et des diagrammes Mermaid plutôt que de longs paragraphes.
