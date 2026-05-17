package dz.esi.hissab.util;

import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Utilitaire – Nettoyage du texte OCR pour extraire une expression mathématique.
 *
 * Le texte retourné par OCR.space peut contenir :
 *  - des espaces et sauts de ligne superflus
 *  - des caractères parasites (!, @, #, …)
 *  - des lettres mélangées aux chiffres (OCR confond parfois O et 0, l et 1)
 *  - des opérateurs écrits différemment (× → *, ÷ → /)
 *
 * Ce module effectue plusieurs passes de nettoyage pour obtenir
 * une expression évaluable par exp4j.
 */
public class ExpressionCleaner {

    private static final Logger LOG = Logger.getLogger(ExpressionCleaner.class.getName());

    // Empêcher l'instanciation (classe utilitaire)
    private ExpressionCleaner() {}

    /**
     * Nettoie un texte OCR brut et extrait la première expression mathématique valide.
     *
     * Transformations appliquées (dans l'ordre) :
     *  1. Remplacement des caractères Unicode mathématiques (×, ÷, −, …)
     *  2. Remplacement des erreurs OCR courantes (O→0, l→1, x→*)
     *  3. Suppression des caractères non mathématiques
     *  4. Normalisation des espaces
     *  5. Extraction de la sous-chaîne la plus longue formant une expression valide
     *
     * @param texteOcr texte brut retourné par OCRBean
     * @return expression mathématique nettoyée, ou chaîne vide si rien trouvé
     */
    public static String nettoyer(String texteOcr) {

        if (texteOcr == null || texteOcr.isBlank()) {
            return "";
        }

        LOG.info("[ExpressionCleaner] Entrée : [" + texteOcr + "]");

        String texte = texteOcr;

        // ── Passe 1 : Normalisation Unicode ────────────────────────────────
        texte = texte.replace("×", "*");   // Multiplication unicode
        texte = texte.replace("÷", "/");   // Division unicode
        texte = texte.replace("−", "-");   // Tiret Unicode (U+2212) → moins ASCII
        texte = texte.replace("–", "-");   // Tiret demi-cadratin
        texte = texte.replace("—", "-");   // Tiret cadratin
        texte = texte.replace("²", "^2");  // Exposant 2
        texte = texte.replace("³", "^3");  // Exposant 3
        texte = texte.replace(",", ".");   // Virgule décimale → point

        // ── Passe 2 : Correction erreurs OCR communes ──────────────────────
        // Attention : ne remplacer que les cas non-ambigus
        // On remplace 'x' isolé (entouré d'espaces ou chiffres) par '*'
        texte = texte.replaceAll("(?<=\\d)\\s*[xX]\\s*(?=\\d)", "*");

        // 'O' majuscule entouré de chiffres → '0'
        texte = texte.replaceAll("(?<=\\d)O(?=\\d)", "0");
        texte = texte.replaceAll("(?<=^|[+\\-*/^(\\s])O(?=\\d)", "0");

        // 'l' minuscule isolé entouré de chiffres → '1'
        texte = texte.replaceAll("(?<=\\d)l(?=\\d)", "1");

        // ── Passe 3 : Extraction de la meilleure expression ────────────────
        // On cherche des sous-chaînes contenant chiffres + opérateurs (+,-,*,/,^,(),.)
        // et on prend la plus longue séquence valide
        String expression = extraireExpression(texte);

        // ── Passe 4 : Nettoyage final de l'expression extraite ─────────────
        if (expression != null && !expression.isBlank()) {
            // Supprimer opérateurs en début/fin (sauf '-' unaire)
            expression = expression.replaceAll("^[+*/^]+", "");
            expression = expression.replaceAll("[+\\-*/^]+$", "");
            expression = expression.trim();
        }

        LOG.info("[ExpressionCleaner] Sortie : [" + expression + "]");
        return (expression == null) ? "" : expression;
    }

    /**
     * Extrait la sous-chaîne qui ressemble le plus à une expression mathématique.
     *
     * Stratégie :
     *  - On cherche toutes les séquences contenant au moins un chiffre et un opérateur
     *  - On retourne la plus longue
     *
     * @param texte texte après pré-traitement
     * @return expression candidate, ou null
     */
    private static String extraireExpression(String texte) {

        // Regex : séquence de chiffres, opérateurs, espaces, points, parenthèses
        // Au minimum : un chiffre, un opérateur, un chiffre
        Pattern pattern = Pattern.compile(
            "[\\d\\s().+\\-*/^]+"  // caractères mathématiques
        );

        Matcher matcher = pattern.matcher(texte);

        String meilleure = null;
        int maxScore = 0;

        while (matcher.find()) {
            String candidate = matcher.group().trim();

            // Doit contenir au moins un chiffre
            if (!candidate.matches(".*\\d.*")) continue;

            // Doit contenir au moins un opérateur (sinon c'est juste un nombre)
            boolean aOperateur = candidate.contains("+")
                              || candidate.contains("-")
                              || candidate.contains("*")
                              || candidate.contains("/")
                              || candidate.contains("^");

            // Score = longueur de la séquence (favorise les expressions longues)
            int score = candidate.length() + (aOperateur ? 100 : 0);

            if (score > maxScore) {
                maxScore  = score;
                meilleure = candidate;
            }
        }

        // Si aucune expression avec opérateur trouvée, chercher un nombre seul
        if (meilleure == null) {
            Pattern numPattern = Pattern.compile("\\d+([.,]\\d+)?");
            Matcher numMatcher = numPattern.matcher(texte);
            if (numMatcher.find()) {
                meilleure = numMatcher.group().replace(",", ".");
            }
        }

        return meilleure;
    }

    /**
     * Vérifie si une expression nettoyée est évaluable (parenthèses équilibrées,
     * opérateurs bien placés).
     *
     * @param expression expression à valider
     * @return true si l'expression semble syntaxiquement correcte
     */
    public static boolean estValide(String expression) {
        if (expression == null || expression.isBlank()) return false;

        // Vérification de l'équilibre des parenthèses
        int profondeur = 0;
        for (char c : expression.toCharArray()) {
            if (c == '(') profondeur++;
            else if (c == ')') profondeur--;
            if (profondeur < 0) return false;
        }
        if (profondeur != 0) return false;

        // Doit contenir au moins un chiffre
        if (!expression.matches(".*\\d.*")) return false;

        // Ne doit pas avoir deux opérateurs consécutifs (sauf -( ou +( )
        if (expression.matches(".*[+\\-*/^]{2,}.*")) return false;

        return true;
    }
}
