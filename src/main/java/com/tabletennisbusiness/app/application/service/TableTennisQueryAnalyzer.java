package com.tabletennisbusiness.app.application.service;

import com.tabletennisbusiness.app.domain.model.blade.BladeConstruction;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentCategory;
import com.tabletennisbusiness.app.domain.model.equipment.EquipmentTargetType;
import com.tabletennisbusiness.app.domain.model.rubber.RubberType;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Niveau 1 — Analyseur linguistique spécialisé tennis de table :
 * - Lexique métier FR ↔ EN (~50 concepts, >180 termes)
 * - Gestion des négations ("sans carbone", "pas trop rapide", "non collant", "pas lourd"...)
 * - Plages et bornes numériques (poids "moins de 85g", "80-85g", dureté "45°"...)
 * - Stemming léger & tolérance aux fautes de frappe (distance de Damerau-Levenshtein bornée)
 * - Génération d'une requête sémantique bilingue propre pour le modèle d'embedding ONNX (Niveau 2)
 */
public final class TableTennisQueryAnalyzer {

    private static final Pattern WEIGHT_RANGE_PATTERN = Pattern.compile(
            "(?:entre\\s+)?(\\d{2,3})\\s*(?:-|a|et)\\s*(\\d{2,3})\\s*g(?:r|rammes?|rams?)?\\b"
    );
    private static final Pattern WEIGHT_MAX_PATTERN = Pattern.compile(
            "(?:moins\\s+de|inferieur\\s+a|max(?:imum)?|<=|<|sous)\\s*(\\d{2,3})\\s*g(?:r|rammes?|rams?)?\\b"
    );
    private static final Pattern WEIGHT_MIN_PATTERN = Pattern.compile(
            "(?:plus\\s+de|superieur\\s+a|min(?:imum)?|>=|>)\\s*(\\d{2,3})\\s*g(?:r|rammes?|rams?)?\\b"
    );
    private static final Pattern WEIGHT_EXACT_PATTERN = Pattern.compile(
            "\\b(\\d{2,3})\\s*g(?:r|rammes?|rams?)?\\b"
    );
    private static final Pattern HARDNESS_DEG_PATTERN = Pattern.compile(
            "\\b(\\d{2}(?:[.,]5)?)\\s*(?:°|deg(?:re|res|rees?)?)\\b"
    );

    private static final Set<String> STOP_WORDS = Set.of(
            "le", "la", "les", "un", "une", "des", "de", "du", "au", "aux", "et", "ou", "en", "pour", "avec",
            "je", "tu", "il", "elle", "on", "nous", "mon", "ma", "mes", "qui", "que", "quel", "quelle", "quels", "quelles",
            "cherche", "recherche", "veux", "voudrais", "souhaite", "besoin", "trouver", "bon", "bonne", "meilleur", "meilleurs",
            "tres", "assez", "plutot", "bien", "super", "vraiment", "plus", "moins", "entre", "autour", "environ",
            "bois", "revetement", "revetements", "plaque", "plaques", "raquette", "table", "tennis", "ping", "pong",
            "blade", "blades", "rubber", "rubbers", "the", "and", "for", "with", "about", "around", "looking", "very",
            "sans", "pas", "non", "trop", "ni", "jamais", "eviter", "evite", "mousse", "jeu", "style", "joueur", "est"
    );

    private static final List<ConceptDef> CONCEPTS = List.of(
            new ConceptDef("CONTROL", "Contrôle",
                    List.of("controle", "control", "controlable", "maitrise", "precision", "precis", "precise", "regulier", "regularite", "securite", "securisant", "sur", "safe", "stable", "stabilite"),
                    List.of("control", "controlled", "precision", "precise", "safe", "stable", "consistent", "accuracy", "steady"),
                    "high control precision stability consistent"),
            new ConceptDef("FORGIVING", "Tolérant",
                    List.of("tolerant", "tolerance", "pardonne", "pardonner", "facile", "accessible", "debutant", "debuter", "intermediaire", "progresser", "progression", "confort", "confortable", "maniable", "forgiving"),
                    List.of("forgiving", "easy to play", "easy", "comfortable", "developing", "beginner", "intermediate", "user-friendly", "allround", "margin for error"),
                    "forgiving easy to play comfortable developing control"),
            new ConceptDef("SPEED", "Vitesse / Puissance",
                    List.of("rapide", "vitesse", "puissance", "puissant", "explosif", "explosive", "nerveux", "nerveuse", "dynamique", "foudroyant", "fusant", "speed", "fast", "power", "powerful", "tempo"),
                    List.of("fast", "speed", "power", "powerful", "explosive", "dynamic", "tempo", "offensive", "punch", "high speed"),
                    "fast powerful explosive offensive high speed"),
            new ConceptDef("SLOW", "Vitesse modérée",
                    List.of("lent", "lente", "modere", "moderee", "calme", "amorti", "amortissant", "amortissement", "slow", "dampening"),
                    List.of("slow", "slower", "moderate speed", "dampening", "defensive", "controlled speed", "absorbing"),
                    "slow controlled moderate speed dampening"),
            new ConceptDef("SPIN", "Rotation / Adhérence",
                    List.of("rotation", "rotations", "effet", "effets", "adherent", "adherente", "adherence", "accroche", "accrocheur", "accrocheuse", "spin", "spinny", "grip", "grippy", "rotatif"),
                    List.of("spin", "spinny", "rotation", "grip", "grippy", "high spin", "spin potential", "heavy spin"),
                    "high spin grippy heavy rotation spinny"),
            new ConceptDef("TOPSPIN", "Topspin",
                    List.of("topspin", "topspins", "top", "demarrage", "demarrer", "loop", "looping", "looper", "frotter", "frotte"),
                    List.of("topspin", "loop", "looping", "looper", "opening loop", "heavy loop", "arc"),
                    "topspin opening loop heavy spin arc"),
            new ConceptDef("HIGH_THROW", "Rejet haut",
                    List.of("rejet haut", "angle de rejet haut", "arc haut", "trajectoire haute", "courbe haute", "high throw", "high arc"),
                    List.of("high throw", "high arc", "higher throw", "curved trajectory", "steep arc", "arc"),
                    "high throw angle high arc curved trajectory topspin"),
            new ConceptDef("LOW_THROW", "Rejet bas",
                    List.of("rejet bas", "angle de rejet bas", "trajectoire basse", "tendu", "tendue", "rasant", "low throw", "flat trajectory"),
                    List.of("low throw", "flat", "direct", "lower throw", "flat trajectory", "linear"),
                    "low throw angle direct flat trajectory"),
            new ConceptDef("CATAPULT", "Catapulte / Tensor",
                    List.of("catapulte", "catapult", "trampoline", "effet trampoline", "tensor", "rebond", "elastique", "elasticite", "booste", "booster", "bouncy"),
                    List.of("catapult", "tensor", "elastic", "bouncy", "spring", "dynamic", "speed glue"),
                    "strong catapult tensor bouncy elastic dynamic"),
            new ConceptDef("LINEAR", "Linéaire",
                    List.of("lineaire", "linear", "previsible", "sans catapulte", "direct", "directe", "sec", "seche", "crisp"),
                    List.of("linear", "predictable", "direct", "crisp", "non-bouncy", "no catapult"),
                    "linear predictable direct crisp response"),
            new ConceptDef("DWELL", "Toucher / Dwell",
                    List.of("toucher", "touche", "sensation", "sensations", "dwell", "temps de contact", "contact", "ressenti", "feedback", "feel", "touch"),
                    List.of("feel", "touch", "dwell", "dwell time", "feedback", "ball feeling", "contact"),
                    "great ball feel touch long dwell time feedback"),
            new ConceptDef("SOFT", "Tendre / Souple",
                    List.of("tendre", "souple", "doux", "douce", "moelleux", "mou", "molle", "soft", "medium-soft"),
                    List.of("soft", "medium-soft", "softer", "sponge", "elastic", "supple"),
                    "soft sponge supple forgiving touch"),
            new ConceptDef("MEDIUM_FEEL", "Médium",
                    List.of("medium", "moyen", "moyenne", "equilibre", "equilibree", "intermediaire"),
                    List.of("medium", "balanced", "medium-hard", "medium-soft", "well-balanced"),
                    "medium hardness balanced feel"),
            new ConceptDef("HARD", "Dur / Rigide",
                    List.of("dur", "dure", "ferme", "rigide", "rigidite", "stiff", "hard", "compact", "compacte"),
                    List.of("hard", "stiff", "firm", "harder", "rigid", "dense", "crisp"),
                    "hard stiff firm dense crisp"),
            new ConceptDef("FLEXIBLE", "Flexible",
                    List.of("flexible", "flex", "flexion", "elastique", "vibrant", "vibration", "vibrations"),
                    List.of("flex", "flexible", "elastic", "vibration", "whip", "dwell"),
                    "flexible elastic blade whip dwell"),
            new ConceptDef("TACKY", "Collant / Chinois",
                    List.of("collant", "collante", "adhesif", "chinois", "chinoise", "hybride", "hybrid", "tacky", "sticky", "chinese"),
                    List.of("tacky", "sticky", "chinese", "hybrid", "semi-tacky", "adhesive"),
                    "tacky sticky chinese hybrid topsheet"),
            new ConceptDef("BLOCK", "Bloc",
                    List.of("bloc", "blocs", "bloquer", "block", "blocking", "contre", "contre-attaque"),
                    List.of("block", "blocking", "counter", "counter-hitting", "stable", "passive block", "active block"),
                    "blocking counter-hitting stable crisp block"),
            new ConceptDef("COUNTER_LOOP", "Contre-top",
                    List.of("contre-top", "contre top", "contretop", "counter-loop", "counter loop", "contre-initiative"),
                    List.of("counter", "counter-loop", "counterspin", "counter-topspin", "power loop"),
                    "counter-topspin counter-loop power spin"),
            new ConceptDef("FLAT_HIT", "Frappe / Claque",
                    List.of("frappe", "frapper", "frappe a plat", "claque", "claquer", "smash", "smasher", "plat", "hitting", "flat hit"),
                    List.of("flat", "smash", "hitting", "flat hit", "punch", "direct", "speed"),
                    "flat hitting smash punch direct speed"),
            new ConceptDef("SHORT_GAME", "Petit jeu / Remise",
                    List.of("petit jeu", "poussette", "pousser", "remise", "remise de service", "service", "services", "flip", "flick", "chiquita", "short game"),
                    List.of("short game", "push", "pushing", "receive", "service", "serve", "flick", "flip", "touch"),
                    "short game service receive pushing flick control"),
            new ConceptDef("DEFENSE", "Défense / Coupe",
                    List.of("defense", "defensif", "defensive", "defenseur", "defendre", "coupe", "coupee", "couper", "chop", "chopper", "chopping", "taille", "taillee", "def"),
                    List.of("defensive", "defense", "chop", "chopping", "chopper", "backspin", "underspin", "def"),
                    "defensive chopping heavy backspin defense control"),
            new ConceptDef("DISRUPTION", "Gêne / Inversion",
                    List.of("gene", "genant", "genante", "inversion", "inverser", "perturbant", "perturbation", "flottant", "flottante", "ecrasement", "trompeur", "deceptive", "disruptive", "wobble"),
                    List.of("disruptive", "deceptive", "reversal", "spin reversal", "wobble", "disturbing", "unpredictable", "knuckle", "sink"),
                    "disruptive spin reversal deceptive wobble pips"),
            new ConceptDef("MID_DISTANCE", "Mi-distance",
                    List.of("mi-distance", "mi distance", "mid-distance", "mid distance", "loin de la table", "recule"),
                    List.of("mid-distance", "mid distance", "away from the table", "distance", "power", "long trajectory"),
                    "mid-distance away from the table power loop"),
            new ConceptDef("CLOSE_TABLE", "Près de la table",
                    List.of("pres de la table", "proche de la table", "a la table", "close to the table", "jeu rapide a la table"),
                    List.of("close to the table", "close-to-table", "over the table", "quick", "block", "counter"),
                    "close to the table fast blocking counter"),
            new ConceptDef("BACKHAND", "Revers",
                    List.of("revers", "backhand", "bh"),
                    List.of("backhand", "bh", "flick", "block", "control"),
                    "backhand control blocking flick"),
            new ConceptDef("FOREHAND", "Coup droit",
                    List.of("coup droit", "forehand", "fh"),
                    List.of("forehand", "fh", "power", "topspin", "loop"),
                    "forehand power topspin loop"),
            new ConceptDef("LIGHTWEIGHT", "Léger",
                    List.of("leger", "legere", "poids plume", "maniable", "light", "lightweight"),
                    List.of("light", "lightweight", "balsa", "low weight", "maneuverable"),
                    "lightweight light low weight balsa maneuverable"),
            new ConceptDef("CARBON", "Carbone / Composite",
                    List.of("carbone", "carbon", "composite", "alc", "zlc", "arylate", "zylon", "salc", "szlc", "kevlar", "aramid", "fibreglass", "fibre"),
                    List.of("carbon", "alc", "zlc", "arylate", "zylon", "composite", "salc", "szlc", "fiber", "fibre"),
                    "carbon composite alc zlc fiber blade"),
            new ConceptDef("ALL_WOOD_FEEL", "Tout bois",
                    List.of("tout bois", "pur bois", "bois naturel", "all wood", "all-wood"),
                    List.of("all wood", "all-wood", "natural wood", "pure wood"),
                    "all wood natural wood feel")
    );

    private TableTennisQueryAnalyzer() {}

    public static AnalyzedQuery analyze(String rawQuery, EquipmentTargetType targetType) {
        String norm = normalize(rawQuery);
        if (norm.isBlank()) {
            return new AnalyzedQuery(
                    "", "", null, null, null, null,
                    null, EnumSet.noneOf(BladeConstruction.class),
                    null, null, false, false, false,
                    List.of(), Set.of(), List.of()
            );
        }

        // 1. Extract numeric constraints (weight ranges / bounds & sponge hardness degrees)
        Integer minWeight = null;
        Integer maxWeight = null;
        Integer targetWeight = null;

        Matcher rangeM = WEIGHT_RANGE_PATTERN.matcher(norm);
        if (rangeM.find()) {
            int a = Integer.parseInt(rangeM.group(1));
            int b = Integer.parseInt(rangeM.group(2));
            if (a >= 45 && b <= 160 && a <= b) {
                minWeight = a;
                maxWeight = b;
            }
        }
        Matcher maxM = WEIGHT_MAX_PATTERN.matcher(norm);
        if (maxM.find()) {
            int w = Integer.parseInt(maxM.group(1));
            if (w >= 45 && w <= 160) maxWeight = w;
        }
        Matcher minM = WEIGHT_MIN_PATTERN.matcher(norm);
        if (minM.find()) {
            int w = Integer.parseInt(minM.group(1));
            if (w >= 45 && w <= 160) minWeight = w;
        }
        if (minWeight == null && maxWeight == null) {
            Matcher exactM = WEIGHT_EXACT_PATTERN.matcher(norm);
            if (exactM.find()) {
                int w = Integer.parseInt(exactM.group(1));
                if (w >= 45 && w <= 160) targetWeight = w;
            }
        }

        Double targetHardnessDeg = null;
        Matcher hardM = HARDNESS_DEG_PATTERN.matcher(norm);
        if (hardM.find()) {
            double d = Double.parseDouble(hardM.group(1).replace(',', '.'));
            if (d >= 28.0 && d <= 62.0) targetHardnessDeg = d;
        }

        // 2. Detect explicit negations ("sans carbone", "pas trop rapide", "non collant", "pas lourd"...)
        Set<BladeConstruction> negatedConstructions = EnumSet.noneOf(BladeConstruction.class);
        Set<String> negatedConcepts = new LinkedHashSet<>();
        boolean negateTacky = false;
        boolean oxPreferred = norm.contains(" ox") || norm.startsWith("ox ") || norm.equals("ox")
                || norm.contains("sans mousse") || norm.contains("no sponge");
        boolean popularityPreferred = norm.contains("populaire") || norm.contains("best-seller")
                || norm.contains("bestseller") || norm.contains("best seller")
                || norm.contains("plus vendu") || norm.contains("valeur sure")
                || norm.contains("incontournable") || norm.contains("popular")
                || norm.contains("tendance") || norm.contains("trending")
                || norm.contains("en vogue") || norm.contains("nouveaute")
                || norm.contains("recent");

        if (containsNegated(norm, "carbone", "carbon", "composite", "alc", "zlc", "fibre")) {
            negatedConstructions.add(BladeConstruction.COMPOSITE);
            negatedConstructions.add(BladeConstruction.INNER_COMPOSITE);
            negatedConstructions.add(BladeConstruction.OUTER_COMPOSITE);
            negatedConcepts.add("CARBON");
        }
        if (containsNegated(norm, "rapide", "vite", "vitesse", "explosif", "off+", "puissant")) {
            negatedConcepts.add("SPEED");
        }
        if (containsNegated(norm, "collant", "collante", "tacky", "sticky", "chinois")) {
            negateTacky = true;
            negatedConcepts.add("TACKY");
        }
        if (containsNegated(norm, "dur", "dure", "rigide", "stiff", "hard", "ferme")) {
            negatedConcepts.add("HARD");
        }
        if (containsNegated(norm, "tendre", "mou", "molle", "soft", "souple")) {
            negatedConcepts.add("SOFT");
        }
        if (containsNegated(norm, "catapulte", "trampoline", "rebond", "dynamique", "bouncy")) {
            negatedConcepts.add("CATAPULT");
        }
        if (containsNegated(norm, "lourd", "lourde", "heavy")) {
            if (maxWeight == null) maxWeight = 86;
        }
        if (containsNegated(norm, "vibrant", "vibration", "vibrations")) {
            negatedConcepts.add("FLEXIBLE");
        }

        // 3. Structured construction, rubberType & playStyleCategory hints
        BladeConstruction construction = null;
        if (targetType == EquipmentTargetType.BLADE) {
            if (norm.contains("carbone interne") || norm.contains("inner carbon") || norm.contains("innerforce") || norm.contains("inner")) {
                if (!negatedConcepts.contains("CARBON")) construction = BladeConstruction.INNER_COMPOSITE;
            } else if (norm.contains("carbone externe") || norm.contains("outer carbon") || norm.contains("outer")) {
                if (!negatedConcepts.contains("CARBON")) construction = BladeConstruction.OUTER_COMPOSITE;
            } else if (norm.contains("balsa")) {
                construction = BladeConstruction.ALL_WOOD_BALSA;
            } else if (norm.contains("tout bois") || norm.contains("pur bois") || norm.contains("all wood") || norm.contains("all-wood")
                    || negatedConcepts.contains("CARBON")) {
                construction = BladeConstruction.ALL_WOOD;
            } else if (norm.contains("carbone") || norm.contains("carbon") || norm.contains("alc") || norm.contains("zlc")) {
                construction = BladeConstruction.COMPOSITE;
            }
        }

        RubberType rubberType = null;
        if (targetType == EquipmentTargetType.RUBBER) {
            if (norm.contains("picot long") || norm.contains("long pips")) rubberType = RubberType.LONG_PIPS;
            else if (norm.contains("picot court") || norm.contains("short pips")) rubberType = RubberType.SHORT_PIPS;
            else if (norm.contains("mi-long") || norm.contains("mi long") || norm.contains("medium pips")) rubberType = RubberType.MEDIUM_PIPS;
            else if (norm.contains("antitop") || norm.contains("anti-spin") || norm.contains("anti spin")) rubberType = RubberType.ANTI_SPIN;
            else if (norm.contains("backside") || norm.contains("lisse") || norm.contains("inverted")) rubberType = RubberType.BACKSIDE;
        }

        EquipmentCategory category = null;
        if (norm.contains("off+") && !negatedConcepts.contains("SPEED")) category = EquipmentCategory.OFF_PLUS;
        else if (norm.contains("off-")) category = EquipmentCategory.OFF_MINUS;
        else if (norm.contains("all+")) category = EquipmentCategory.ALL_PLUS;
        else if (norm.contains("all-")) category = EquipmentCategory.ALL_MINUS;
        else if (norm.matches(".*\\b(def|defensif|defensive|defenseur|defense|coupe)\\b.*")) category = EquipmentCategory.DEF;
        else if (norm.matches(".*\\b(off|offensif|offensive|attaquant|attaque)\\b.*") && !negatedConcepts.contains("SPEED")) category = EquipmentCategory.OFF;
        else if (norm.matches(".*\\b(all|allround|polyvalent|polyvalente)\\b.*")) category = EquipmentCategory.ALL;

        // 4. Tokenize & strip negated phrases for clean positive matching
        String positiveText = stripNegatedClauses(norm);
        List<String> positiveTokens = tokenize(positiveText);

        // 5. Match ping concepts (exact multi-word, stem, or bounded typo match)
        Map<String, ConceptDef> matchedConceptMap = new LinkedHashMap<>();
        for (ConceptDef concept : CONCEPTS) {
            if (negatedConcepts.contains(concept.id())) continue;
            if (matchesConcept(positiveText, positiveTokens, concept)) {
                matchedConceptMap.put(concept.id(), concept);
            }
        }
        // If user asked for "sans carbone", positively reinforce ALL_WOOD_FEEL
        if (negatedConcepts.contains("CARBON") && targetType == EquipmentTargetType.BLADE) {
            CONCEPTS.stream().filter(c -> c.id().equals("ALL_WOOD_FEEL")).findFirst()
                    .ifPresent(c -> matchedConceptMap.putIfAbsent(c.id(), c));
        }

        // Remaining free tokens not covered by concept triggers or category keywords
        Set<String> categoryTokens = category != null
                ? Set.of("all", "all+", "all-", "allround", "polyvalent", "polyvalente",
                "off", "off+", "off-", "offensif", "offensive", "attaquant", "attaque",
                "def", "defensif", "defensive", "defenseur")
                : Set.of();
        List<String> residualTokens = new ArrayList<>();
        for (String tok : positiveTokens) {
            if (tok.matches("\\d+(?:[.,]\\d+)?(?:g|deg)?")) continue;
            if (categoryTokens.contains(tok)) continue;
            if (!isCoveredByMatchedConcept(tok, matchedConceptMap.values())) {
                residualTokens.add(tok);
            }
        }

        // 6. Build enriched bilingual query for ONNX semantic embedding (Niveau 2)
        StringBuilder sem = new StringBuilder();
        sem.append(targetType == EquipmentTargetType.BLADE ? "table tennis blade " : "table tennis rubber ");
        if (construction != null) sem.append(construction.name().toLowerCase(Locale.ROOT).replace('_', ' ')).append(' ');
        if (rubberType != null) sem.append(rubberType.name().toLowerCase(Locale.ROOT).replace('_', ' ')).append(' ');
        if (category != null) sem.append(category.name().replace("_MINUS", "-").replace("_PLUS", "+")).append(' ');
        if (oxPreferred) sem.append("OX no sponge ");
        if (negateTacky) sem.append("non-tacky european tensor ");
        for (ConceptDef c : matchedConceptMap.values()) {
            sem.append(c.englishEmbeddingHint()).append(' ');
        }
        for (String tok : residualTokens) {
            sem.append(tok).append(' ');
        }
        if (sem.toString().trim().split("\\s+").length < 5) {
            sem.append(positiveText);
        }

        return new AnalyzedQuery(
                norm,
                sem.toString().trim(),
                targetWeight,
                minWeight,
                maxWeight,
                targetHardnessDeg,
                construction,
                negatedConstructions,
                rubberType,
                category,
                negateTacky,
                oxPreferred,
                popularityPreferred,
                new ArrayList<>(matchedConceptMap.values()),
                negatedConcepts,
                residualTokens
        );
    }

    public static String normalize(String input) {
        if (input == null) return "";
        return Normalizer.normalize(input, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .trim();
    }

    public static List<String> tokenize(String normalized) {
        List<String> out = new ArrayList<>();
        if (normalized == null || normalized.isBlank()) return out;
        for (String raw : normalized.split("[^a-z0-9+-]+")) {
            if (raw.length() < 2) continue;
            if (STOP_WORDS.contains(raw)) continue;
            if (!out.contains(raw)) out.add(raw);
        }
        return out;
    }

    /**
     * Checks whether a corpus contains a word matching the given token either directly,
     * by stem prefix, or within a tight Damerau-Levenshtein typo tolerance.
     */
    public static boolean fuzzyMatchesCorpus(String token, String normalizedCorpus, List<String> corpusWords) {
        if (token == null || token.length() < 2) return false;
        if (normalizedCorpus.contains(token)) return true;

        String stem = stem(token);
        if (stem.length() >= 4 && normalizedCorpus.contains(stem)) return true;

        if (token.length() < 5) return false;
        int maxDist = token.length() >= 8 ? 2 : 1;
        for (String word : corpusWords) {
            if (Math.abs(word.length() - token.length()) > maxDist) continue;
            if (word.charAt(0) != token.charAt(0)) continue;
            if (damerauLevenshtein(token, word, maxDist) <= maxDist) {
                return true;
            }
        }
        return false;
    }

    /**
     * Parses approximate sponge hardness in European/ESN degrees from rubber hardness strings
     * (e.g. "47.5°", "50", "Soft", "Medium-Hard", "Hard").
     */
    public static Double estimateHardnessDegrees(String hardnessLabel) {
        if (hardnessLabel == null || hardnessLabel.isBlank()) return null;
        String norm = normalize(hardnessLabel);
        Matcher m = Pattern.compile("(\\d{2}(?:[.,]5)?)").matcher(norm);
        if (m.find()) {
            double val = Double.parseDouble(m.group(1).replace(',', '.'));
            if (val >= 28.0 && val <= 62.0) return val;
        }
        if (norm.contains("extra hard") || norm.contains("tres dur")) return 54.0;
        if (norm.contains("medium-hard") || norm.contains("medium hard") || norm.contains("mi-dur")) return 47.5;
        if (norm.contains("medium-soft") || norm.contains("medium soft") || norm.contains("mi-tendre")) return 41.5;
        if (norm.contains("extra soft") || norm.contains("tres tendre")) return 35.0;
        if (norm.contains("hard") || norm.contains("dur")) return 51.0;
        if (norm.contains("soft") || norm.contains("tendre")) return 38.0;
        if (norm.contains("medium") || norm.contains("moyen")) return 44.5;
        return null;
    }

    private static boolean containsNegated(String norm, String... terms) {
        for (String term : terms) {
            String quoted = Pattern.quote(term);
            Pattern p = Pattern.compile(
                    "\\b(?:sans|pas|non|jamais|eviter|evite|ni)\\s+(?:de\\s+|du\\s+|d'|le\\s+|la\\s+|les\\s+|trop\\s+|tres\\s+|effet\\s+)?+" + quoted + "\\b"
            );
            if (p.matcher(norm).find()) return true;
        }
        return false;
    }

    private static String stripNegatedClauses(String norm) {
        return norm.replaceAll(
                "\\b(?:sans|pas|non|jamais|eviter|evite)\\s+(?:de\\s+|du\\s+|d'|le\\s+|la\\s+|les\\s+|trop\\s+|tres\\s+|effet\\s+)?[a-z0-9+-]+",
                " "
        ).replaceAll("\\s+", " ").trim();
    }

    private static boolean matchesConcept(String positiveText, List<String> positiveTokens, ConceptDef concept) {
        for (String trigger : concept.triggers()) {
            if (trigger.contains(" ")) {
                if (positiveText.contains(trigger)) return true;
            } else {
                String triggerStem = stem(trigger);
                for (String tok : positiveTokens) {
                    if (tok.equals(trigger)) return true;
                    if (triggerStem.length() >= 4 && stem(tok).equals(triggerStem)) return true;
                    if (tok.length() >= 5 && trigger.length() >= 5 && tok.charAt(0) == trigger.charAt(0)) {
                        int maxDist = Math.min(tok.length(), trigger.length()) >= 8 ? 2 : 1;
                        if (Math.abs(tok.length() - trigger.length()) <= maxDist
                                && damerauLevenshtein(tok, trigger, maxDist) <= maxDist) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    private static boolean isCoveredByMatchedConcept(String token, Iterable<ConceptDef> matched) {
        String tokStem = stem(token);
        for (ConceptDef c : matched) {
            for (String trigger : c.triggers()) {
                if (!trigger.contains(" ")) {
                    if (trigger.equals(token) || (tokStem.length() >= 4 && stem(trigger).equals(tokStem))) {
                        return true;
                    }
                    if (token.length() >= 5 && trigger.length() >= 5 && token.charAt(0) == trigger.charAt(0)) {
                        int maxDist = Math.min(token.length(), trigger.length()) >= 8 ? 2 : 1;
                        if (Math.abs(token.length() - trigger.length()) <= maxDist
                                && damerauLevenshtein(token, trigger, maxDist) <= maxDist) {
                            return true;
                        }
                    }
                }
            }
        }
        return false;
    }

    static String stem(String word) {
        if (word == null || word.length() <= 4) return word == null ? "" : word;
        String w = word;
        for (String suffix : List.of("issements", "issement", "ations", "ation", "ements", "ement",
                "ables", "able", "iques", "ique", "antes", "ante", "ants", "ant",
                "ives", "ive", "ifs", "if", "eurs", "eur", "euses", "euse", "ing", "ed", "es", "s")) {
            if (w.endsWith(suffix) && w.length() - suffix.length() >= 4) {
                return w.substring(0, w.length() - suffix.length());
            }
        }
        return w;
    }

    static int damerauLevenshtein(String a, String b, int maxAllowed) {
        int lenA = a.length();
        int lenB = b.length();
        if (Math.abs(lenA - lenB) > maxAllowed) return maxAllowed + 1;

        int[][] d = new int[lenA + 1][lenB + 1];
        for (int i = 0; i <= lenA; i++) d[i][0] = i;
        for (int j = 0; j <= lenB; j++) d[0][j] = j;

        for (int i = 1; i <= lenA; i++) {
            int rowMin = Integer.MAX_VALUE;
            for (int j = 1; j <= lenB; j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                int val = Math.min(
                        Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1),
                        d[i - 1][j - 1] + cost
                );
                if (i > 1 && j > 1
                        && a.charAt(i - 1) == b.charAt(j - 2)
                        && a.charAt(i - 2) == b.charAt(j - 1)) {
                    val = Math.min(val, d[i - 2][j - 2] + 1);
                }
                d[i][j] = val;
                if (val < rowMin) rowMin = val;
            }
            if (rowMin > maxAllowed) return maxAllowed + 1;
        }
        return d[lenA][lenB];
    }

    public record ConceptDef(
            String id,
            String displayLabel,
            List<String> triggers,
            List<String> corpusTerms,
            String englishEmbeddingHint
    ) {}

    public record AnalyzedQuery(
            String normalizedQuery,
            String semanticQuery,
            Integer targetWeightGrams,
            Integer minWeightGrams,
            Integer maxWeightGrams,
            Double targetHardnessDegrees,
            BladeConstruction construction,
            Set<BladeConstruction> negatedConstructions,
            RubberType rubberType,
            EquipmentCategory category,
            boolean negateTacky,
            boolean oxPreferred,
            boolean popularityPreferred,
            List<ConceptDef> matchedConcepts,
            Set<String> negatedConcepts,
            List<String> residualTokens
    ) {}
}
