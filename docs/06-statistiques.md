# Spécification — Fonctionnalité « Statistiques » (Mobile-First)

> **Statut** : Conception validée pour phase de développement.
> **Inspiration** : Projet `kijoukoi` (filtres combinables → graphique dynamique → drill-down au clic), **entièrement repensé pour une utilisation simple et fluide sur smartphone (`360px–430px`)**.

---

## 1. Retour d'expérience `kijoukoi` → Principes Mobile-First

| Limite constatée sur `kijoukoi` | Solution retenue pour PingMatch |
| :--- | :--- |
| Mur de ~15 filtres ouverts en permanence au-dessus du graphique (2 écrans de scroll sur téléphone) | **Graphique visible dès le 1er écran**. Les filtres sont dans un **tiroir mobile (bottom-sheet)** ouvert via `🎛 Filtres (N)`, avec puces actives supprimables en 1 tap |
| Graphique `doughnut` Chart.js avec légende à droite (`position: 'right'`) illisible sur `360px` | **Barres horizontales tactiles** par défaut (lisibles même avec 8–10 labels longs) ; **Donut SVG** uniquement pour ≤ 6 catégories avec **légende en dessous** |
| Sélecteur technique brut (`racket.blade.brand.name`, etc.) sans guidage | **Vues rapides (« Presets ») en 1 tap** : *Marques*, *Constructions*, *Catégories*, *Poids / Dureté*, *Plis externes*, *Top Tendances* |
| Double-sliders Angular Material difficiles à manipuler au pouce | **Chips de tranches rapides** (`< 82g`, `82–87g`, `88g+` ; `< 43°`, `43–47°`, `48°+`) + bornes numériques optionnelles |
| Dépendances lourdes (`@angular/material` + `chart.js`) | **Composants SVG/CSS natifs Angular 18** (~3 kB, zéro dépendance tierce, rendu Retina net, zones tactiles ≥ `44px`) |
| `DynamicStatsRepository` couplé à JPA Criteria | **Architecture hexagonale stricte** (`EquipmentStatsUseCase` + `StatsApplicationService`) exploitant aussi `PlyMaterialResolver`, `estimatedSales` et `recentPopularity` |

---

## 2. Principe Fondamental : Symétrie « Filtres d'entrée (N) → Sortie sélectionnable (1) »

Comme dans `kijoukoi`, le cœur fonctionnel des statistiques repose sur une **symétrie complète** entre :
- **N filtres d'entrée combinables** (ex. tags de style de jeu, modèle exact de bois, modèle exact de revêtement CD/RV, marque par emplacement, classement WTT, pays, genre, prise, main dominante) ;
- **1 filtre de sortie sélectionnable (`groupBy`)** qui définit l'axe du graphique affiché (n'importe quelle dimension peut être soit un **filtre d'entrée**, soit la **sortie analysée**).

### Exemples d'usages bidirectionnels couverts

| Scénario | Filtre(s) d'entrée | Filtre de sortie (`groupBy`) | Résultat attendu + Drill-down |
| :--- | :--- | :--- | :--- |
| **Tag joueur → Marques jouées** | Tag / recherche *« rotation coup droit »* (ou `Topspin forte rotation` + `Plaque collante / hybride CD`) | `Marques jouées` (`ALL_BRANDS`) ou `Marque CD` (`FH_RUBBER_BRAND`) | Répartition des marques de tennis de table jouées par ces profils (ex. *Butterfly*, *DHS*, *Tibhar*…) ; tap sur une marque → liste des joueurs + raquettes |
| **Bois précis → Profil / Tags (`playStyleTags`)** | Modèle de bois = **`Butterfly Viscaria`** | `Tags de jeu` (`PLAY_STYLE_TAG`) | Proportion des différents `playStyleTags` caractérisant les joueurs de Viscaria (ex. *100 % Attaquant*, *86 % Topspin des deux côtés*, *64 % Plaque collante / hybride CD*…) ; tap sur un tag → joueurs correspondants |
| **Revêtement CD + Niveau → Bois associés** | Modèle CD = **`Butterfly Dignics 09C`** + **`Top 50 WTT`** | `Modèle de bois` (`BLADE_MODEL`) | Quels bois les pros du Top 50 associent le plus souvent au *Dignics 09C* en coup droit |
| **Style défensif → Revêtements revers** | Tag = **`Défense moderne`** (ou Style = `Défenseur`) | `Modèle RV` (`BH_RUBBER_MODEL`) | Quels picots longs / revêtements revers dominent chez les défenseurs pros |

> **Règle de calcul des pourcentages (dimensions multi-valeurs)** : un joueur pro possède plusieurs `playStyleTags` et peut jouer plusieurs marques (ex. bois Butterfly + CD DHS). Pour les sorties multi-valeurs (`PLAY_STYLE_TAG`, `ALL_BRANDS`), le pourcentage affiché est la **proportion de joueurs correspondants** (`count / totalMatching × 100`, en barres horizontales) afin de lire directement *« X % des joueurs de Butterfly Viscaria ont ce tag »* (et non un % dilué sur la somme des occurrences).

---

## 3. Parcours Utilisateur sur Téléphone

```text
┌─────────────────────────────────────┐
│ 📊 Statistiques   [🏓 Bois][🔴 Rev.]│  ← Sélecteur exclusif (comme Découvrir)
│ [Marques][Constr.][Catég.][Poids] → │  ← Presets horizontaux en 1 tap
│ [🎛 Filtres (2)]  [Butterfly ✕]     │  ← Bouton bottom-sheet + chips actifs
├─────────────────────────────────────┤
│ [ 132 bois ] [ Moy. 86g ] [ 7,8/10 ]│  ← 3 mini-KPI synthétiques
│ Mesure : (Modèles) (Ventes) (12m)   │  ← Switch de métrique en 1 tap
├─────────────────────────────────────┤
│  Butterfly   ██████████████  34% ›  │  ← Barres horizontales tactiles (≥44px)
│  Victas      ████████        18% ›  │    Tap sur une barre → drill-down
│  Stiga       ██████          14% ›  │    Regroupement auto "Autres" (> Top 8)
│  Autres (12) ████            10% ›  │
├─────────────────────────────────────┤
│ ▾ Butterfly — 45 bois (tri : 12m)   │  ← Drill-down instantané au tap
│  [img] Fan Zhendong ALC  9,8/10  ♡  │    Clic fiche → /blade/:slug ou Match
│  [img] Viscaria          9,7/10  ♥  │
└─────────────────────────────────────┘
```

### Règles d'ergonomie clés
1. **Zéro écran vide** : dès l'ouverture de l'onglet `Stats`, le preset par défaut (*Top Marques* sur `Bois`) s'affiche immédiatement.
2. **Drill-down immédiat** : toucher n'importe quelle barre ou part du donut affiche (ou met à jour) la liste paginée des équipements correspondants juste dessous, avec :
   - accès direct à la fiche complète (`/blade/:slug` ou `/rubber/:slug`),
   - bouton rapide `♡ / ♥` pour ajouter/retirer des *Mes Matchs*,
   - tri rapide (`Popularité 12m`, `Ventes estimées`, `Nom`).
3. **Tiroir de filtres (Bottom-Sheet)** :
   - Affiche en temps réel le nombre de matériels correspondants sur le CTA sticky en bas (`Voir les 42 bois`),
   - Bouton `Réinitialiser` toujours accessible.
4. **Extension ultérieure (Phase 4b — Connecté)** : toggle *« Catalogue global » / « Mes Matchs »* pour visualiser le profil statistique de ses propres matchs sauvegardés.

---

## 3. Dimensions, Métriques & Filtres Supportés

### 3.1 Dimensions d'agrégation (`groupBy`)

| Dimension (`StatDimension`) | Cible | Visuel recommandé sur mobile | Détail |
| :--- | :---: | :--- | :--- |
| `BRAND` | Bois & Revêt. | Barres horizontales (Top 8 + *Autres*) | Répartition par marque |
| `CATEGORY` | Bois & Revêt. | Donut SVG + légende dessous | `DEF`, `ALL-`, `ALL`, `ALL+`, `OFF-`, `OFF`, `OFF+` |
| `CONSTRUCTION` | Bois | Donut SVG + légende dessous | Tout bois, Carbone interne, Carbone externe, Composite, Balsa, Monoplis |
| `GRIP_CATEGORY` | Bois | Donut SVG + légende dessous | Shakehand, Chinese Penhold, Japanese Penhold, Oversized |
| `PLY_COUNT` | Bois | Barres horizontales | 1 pli, 3 plis, 5 plis, 7 plis, 9+ plis |
| `OUTER_PLY` | Bois | Barres horizontales (Top 8 + *Autres*) | Pli externe résolu via `PlyMaterialResolver` (*Limba*, *Koto*, *Hinoki*, *Ayous*…) |
| `WEIGHT_BUCKET` | Bois | Barres horizontales (ordre croissant) | `< 80g`, `80–84g`, `85–89g`, `90–94g`, `95g+` |
| `RUBBER_TYPE` | Revêt. | Donut SVG + légende dessous | Backside, Picot court, Picot mi-long, Picot long, Antitop |
| `HARDNESS_BUCKET` | Revêt. | Barres horizontales (ordre croissant) | `< 40°`, `40–43°`, `44–47°`, `48–50°`, `51°+` (via `TableTennisQueryAnalyzer.estimateHardnessDegrees`) |
| `TACKY` | Revêt. | Donut SVG (2 parts) | Surface collante vs Non collante |
| `POPULARITY_TIER` | Bois & Revêt. | Barres horizontales | `< 5/10`, `5–6.9`, `7–8.4`, `8.5+/10` (sur les 12 derniers mois) |
| `HAS_EXPERT_REVIEW` | Bois & Revêt. | Donut SVG (2 parts) | Fiches avec avis expert vs avis constructeur seul |

### 3.2 Métriques (`metric`)

| Métrique (`StatMetric`) | Description | Usage métier |
| :--- | :--- | :--- |
| `COUNT` *(défaut)* | Nombre de modèles par tranche | Voir la richesse d'offre du catalogue |
| `ESTIMATED_SALES` | Somme des `estimatedSales` par tranche | Estimer la **part de marché mondiale** par marque, construction ou type |
| `AVG_RECENT_POPULARITY` | Moyenne de `recentPopularity` (`0–10`) par tranche | Identifier les segments / marques les plus **tendances sur 12 mois** |

### 3.3 Filtres combinables (`StatsFilter`)

* **Communs** : `targetType` (`BLADE` | `RUBBER`, obligatoire), `brands` (`List<String>`), `categories` (`List<EquipmentCategory>`), `minRecentPopularity` (`Double`), `onlyWithExpertReviews` (`Boolean`).
* **Bois (`BLADE`)** : `constructions` (`List<BladeConstruction>`), `gripCategories` (`List<String>`), `outerPly` (`String`), `minWeightGrams` / `maxWeightGrams` (`Integer`).
* **Revêtements (`RUBBER`)** : `rubberTypes` (`List<RubberType>`), `tacky` (`Boolean`), `minHardness` / `maxHardness` (`Double`).

---

## 4. Architecture Backend (Hexagonale) & Contrat API

```mermaid
flowchart LR
    UI["Angular StatsComponent<br/>(Mobile-First SVG/CSS)"] -->|GET /api/stats/summary<br/>GET /api/stats/drilldown<br/>GET /api/stats/facets| CTRL["StatsController<br/>(infrastructure/adapter/in/web)"]
    CTRL --> PORT["EquipmentStatsUseCase<br/>(domain/port/in)"]
    PORT --> SVC["StatsApplicationService<br/>(application/service)<br/>@Transactional(readOnly=true)"]
    SVC --> B_REPO["BladeRepository"]
    SVC --> R_REPO["RubberRepository"]
    SVC --> REV_REPO["ExpertReviewRepository"]
    SVC --> PLY_REPO["PlyMaterialRepository<br/>+ PlyMaterialResolver"]
```

### Pourquoi une agrégation en mémoire dans `StatsApplicationService` ?
- Le catalogue compte **~1 250 équipements** (649 bois, 602 revêtements) : filtrer, résoudre les plis (`PlyMaterialResolver`), lire `estimatedSales` / `recentPopularity` depuis `metadata` et agréger en Java pur prend **< 5 ms**.
- **Avantages** : respect strict de l'architecture hexagonale (zéro dépendance JPA Criteria dans le domaine), prise en charge native des champs JSON (`metadata`) et des plis résolus, **100 % testable en JUnit pur** sans base PostgreSQL.

### Contrat REST (Public — Lecture seule)

#### 1. `GET /api/stats/facets?targetType=BLADE|RUBBER`
Retourne les options disponibles pour alimenter le tiroir de filtres (marques triées par fréquence, plis externes disponibles, bornes min/max poids ou dureté).

#### 2. `GET /api/stats/summary`
* **Query params** : `targetType`, `groupBy`, `metric` (`COUNT` | `ESTIMATED_SALES` | `AVG_RECENT_POPULARITY`), `maxBuckets` (défaut `8`), + filtres combinables (`brands`, `categories`, `constructions`, `rubberTypes`, `tacky`, `minWeightGrams`, `maxWeightGrams`, `minHardness`, `maxHardness`, `outerPly`, `minRecentPopularity`, `onlyWithExpertReviews`).
* **Réponse JSON** :
```json
{
  "targetType": "BLADE",
  "groupBy": "BRAND",
  "metric": "ESTIMATED_SALES",
  "recommendedChart": "HORIZONTAL_BAR",
  "totalMatching": 649,
  "kpis": {
    "totalEstimatedSales": 52400000,
    "avgRecentPopularity": 6.1,
    "avgWeightGrams": 86.4,
    "avgHardnessDegrees": null,
    "expertReviewCoveragePct": 14
  },
  "buckets": [
    {
      "key": "Butterfly",
      "label": "Butterfly",
      "count": 81,
      "metricValue": 14800000,
      "percentage": 28.2,
      "avgRecentPopularity": 7.6,
      "isOther": false
    }
  ],
  "topItems": [
    {
      "id": "...",
      "slug": "butterfly-fan-zhendong-alc-table-tennis-blade",
      "brand": "Butterfly",
      "name": "Butterfly Fan Zhendong ALC",
      "category": "OFF",
      "imagePath": "/api/images/blades/...",
      "estimatedSales": 480000,
      "recentPopularity": 9.8
    }
  ]
}
```

#### 3. `GET /api/stats/drilldown`
* **Query params** : mêmes filtres que `/summary` + `groupBy`, `bucketKey`, `sortBy` (`RECENT_POPULARITY` | `ESTIMATED_SALES` | `NAME`), `page` (défaut `0`), `size` (défaut `15`).
* **Réponse JSON** : `PageResult<StatEquipmentItem>` prêt à afficher en cartes compactes empilées.

#### 4. Statistiques Joueurs Pros & Tags de jeu (`/api/stats/pro/*`)
* **`GET /api/stats/pro/facets`** : liste des `playStyleTags` (26 tags triés par fréquence), pays, marques jouées, **modèles de bois (`bladeModels`)**, **modèles revêtement CD (`fhRubberModels`)** et **modèles revêtement RV (`bhRubberModels`)** triés par nombre de joueurs pros.
* **`GET /api/stats/pro/summary`** :
  * **Filtre de sortie sélectionnable (`ProStatDimension`)** : `ALL_BRANDS` *(marques jouées bois + CD + RV)*, `BLADE_BRAND`, `BLADE_MODEL`, `FH_RUBBER_BRAND`, `FH_RUBBER_MODEL`, `BH_RUBBER_BRAND`, `BH_RUBBER_MODEL`, `PLAY_STYLE_TAG` *(proportion de joueurs par tag)*, `COUNTRY`, `PLAYING_STYLE`, `GRIP`, `GENDER`.
  * **Filtres d'entrée combinables (symétriques)** :
    * `tags` (multi-sélection exacte sur `playStyleTags`), `tagQuery` (recherche libre tolérante sur les tags avec synonymes FR ping ex. *« rotation coup droit »*),
    * `bladeModels` (ex. `Butterfly Viscaria`), `fhRubberModels` (ex. `Butterfly Dignics 09C`), `bhRubberModels` (ex. `Butterfly Zyre-03`),
    * `brands` (toutes marques confondues), `bladeBrands`, `fhBrands`, `bhBrands`,
    * `gender`, `countries`, `playingStyle`, `grip`, `dominantHand`, `maxWorldRanking` (`Top 20 / 50 / 100`).
* **`GET /api/stats/pro/drilldown`** : retourne les `ProStatsPlayerItem` (portrait, rang WTT, pays, tags, raquette complète Bois / CD / RV avec liens directs vers `/blade/:slug` et `/rubber/:slug`).

---

## 5. Stratégie d'Implémentation Incrémentale (Plan de Dev)

### Étape 1 — Socle Backend (`table-tennis-backend`)
1. Créer les modèles domaine dans `domain/model/stats/` (`StatDimension`, `StatMetric`, `ChartHint`, `StatsSummary`, `StatsKpis`, `StatBucket`, `StatEquipmentItem`).
2. Définir le port entrant `EquipmentStatsUseCase` (`domain/port/in/`).
3. Implémenter `StatsApplicationService` (`application/service/`) avec filtrage, agrégation, regroupement automatique `"Autres"` et drill-down paginé.
4. Exposer `StatsController` + `StatsWebDtos` (`infrastructure/adapter/in/web/`), câbler le bean dans `BeanConfiguration.java`.
5. Ajouter les tests unitaires `StatsApplicationServiceTest` (filtres combinés, métriques `COUNT` / `ESTIMATED_SALES` / `AVG_RECENT_POPULARITY`, plis externes, tranches poids/dureté, drill-down et bucket `"Autres"`).

### Étape 2 — Composants Graphiques Réutilisables Mobile-First (`table-tennis-frontend/src/app/shared/components/`)
1. `HorizontalBarChartComponent` : barres horizontales tactiles (`min-height: 44px`), valeur + `%`, état sélectionné au tap, zéro lib externe.
2. `DonutChartComponent` : anneau SVG léger avec valeur centrale (total), interaction au tap par secteur et **légende en grille 2 colonnes sous le donut**.

### Étape 3 — Écran Statistiques & Navigation (`table-tennis-frontend/src/app/features/stats/`)
1. Ajouter les méthodes `getStatsFacets`, `getStatsSummary`, `getStatsDrilldown` dans `EquipmentApiService`.
2. Créer `StatsComponent` (lazy-loaded sur `/stats`) avec :
   - sélecteur `Bois / Revêtements`,
   - ruban scrollable de presets rapides,
   - 3 mini-KPI + switch métrique,
   - rendu automatique Barres ou Donut selon `recommendedChart`,
   - bottom-sheet de filtres tactiles (chips poids/dureté, marques, catégories, construction/type),
   - panneau de drill-down en cartes compactes (lien fiche + bouton `♡/♥ Match`).
3. Ajouter l'entrée `📊 Stats` dans `app.component.html` (`bottom-nav`) et la route `/stats` dans `app.routes.ts`.

### Étape 4 — Enrichissements Optionnels (Phase 4b)
- Toggle **« Mes Matchs »** (pour utilisateurs connectés) calculé côté client sur `FavoritesService.entries()` pour afficher le profil statistique de ses favoris.
- Partage d'une vue statistique par URL (`queryParams` synchronisés avec `targetType`, `groupBy`, `metric` et filtres actifs).
