package dz.esi.hissab.ejb;

import dz.esi.hissab.entity.TraceEntity;
import dz.esi.hissab.util.ExpressionCleaner;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.Persistence;
import jakarta.persistence.TypedQuery;

import net.objecthunter.exp4j.Expression;
import net.objecthunter.exp4j.ExpressionBuilder;

import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * EJB Stateless – Composant CALC
 *
 * Responsabilité :
 *  1. Nettoyer le texte OCR pour en extraire une expression mathématique valide
 *  2. Évaluer l'expression avec la bibliothèque exp4j
 *  3. Sauvegarder la trace (expression + résultat + date) dans SQLite via JPA
 *  4. Permettre la consultation de l'historique
 *
 * Ce composant correspond au composant CMP2 du TD2 (CalcBean) enrichi
 * avec la persistance (CMP3 intégré dans le contexte JEE).
 */
@Stateless
public class CalcBean {

    private static final Logger LOG = Logger.getLogger(CalcBean.class.getName());

    /** Nom de l'unité de persistance définie dans persistence.xml */
    private static final String PERSISTENCE_UNIT = "hissabPU";

    /**
     * Calcule l'expression mathématique extraite par OCR et sauvegarde la trace.
     *
     * Flux :
     *   texteOcr (brut) --> ExpressionCleaner --> expression nettoyée
     *                    --> exp4j evaluation  --> résultat double
     *                    --> TraceEntity       --> SQLite
     *
     * @param texteOcr   texte brut retourné par OCRBean
     * @param nomFichier nom du fichier uploadé (pour la trace)
     * @return TraceEntity sauvegardée contenant expression + résultat
     * @throws Exception si l'expression est invalide ou l'évaluation échoue
     */
    public TraceEntity calculerEtSauvegarder(String texteOcr, String nomFichier) throws Exception {

        LOG.info("[CalcBean] Texte OCR reçu : [" + texteOcr + "]");

        // Étape 1 : Nettoyer le texte OCR pour obtenir une expression mathématique
        String expression = ExpressionCleaner.nettoyer(texteOcr);
        LOG.info("[CalcBean] Expression après nettoyage : [" + expression + "]");

        if (expression == null || expression.isBlank()) {
            throw new Exception(
                "Aucune expression mathématique détectée dans le fichier. "
                + "Texte OCR reçu : [" + texteOcr + "]"
            );
        }

        // Étape 2 : Évaluer l'expression avec exp4j
        double resultatDouble = evaluer(expression);
        String resultatStr = formaterResultat(resultatDouble);
        LOG.info("[CalcBean] Résultat calculé : " + expression + " = " + resultatStr);

        // Étape 3 : Créer et sauvegarder la trace en base
        TraceEntity trace = new TraceEntity(expression, resultatStr, nomFichier, texteOcr);
        sauvegarderTrace(trace);

        return trace;
    }

    /**
     * Évalue une expression mathématique avec exp4j.
     *
     * Opérations supportées :
     *  + - * / ^ (puissance)
     *  () parenthèses
     *  sqrt(), sin(), cos(), tan(), log(), abs()
     *
     * Exemple : "5 + 2 * 6 - 3"  -->  29.0
     *           "sqrt(16) + 2^3"  -->  12.0
     *
     * @param expression expression mathématique (chaîne nettoyée)
     * @return résultat numérique
     * @throws Exception si l'expression est syntaxiquement invalide
     */
    public double evaluer(String expression) throws Exception {
        try {
            Expression exp = new ExpressionBuilder(expression).build();

            // Validation de l'expression avant l'évaluation
            var validationResult = exp.validate();
            if (!validationResult.isValid()) {
                throw new Exception(
                    "Expression invalide : " + validationResult.getErrors()
                );
            }

            return exp.evaluate();

        } catch (IllegalArgumentException e) {
            LOG.log(Level.WARNING, "[CalcBean] Expression invalide : " + expression, e);
            throw new Exception("Expression mathématique invalide : " + e.getMessage());
        }
    }

    /**
     * Retourne l'historique complet des traces sauvegardées,
     * triées par date décroissante (plus récente en premier).
     *
     * @return liste de TraceEntity
     */
    public List<TraceEntity> obtenirHistorique() {
        EntityManagerFactory emf = null;
        EntityManager em = null;
        try {
            emf = Persistence.createEntityManagerFactory(PERSISTENCE_UNIT);
            em  = emf.createEntityManager();

            TypedQuery<TraceEntity> query = em.createQuery(
                "SELECT t FROM TraceEntity t ORDER BY t.dateOperation DESC",
                TraceEntity.class
            );
            return query.getResultList();

        } catch (Exception e) {
            LOG.log(Level.SEVERE, "[CalcBean] Erreur lors de la récupération de l'historique", e);
            return List.of();
        } finally {
            if (em  != null && em.isOpen())   em.close();
            if (emf != null && emf.isOpen()) emf.close();
        }
    }

    /**
     * Retourne les N dernières traces.
     *
     * @param n nombre maximum de traces à retourner
     * @return liste de TraceEntity
     */
    public List<TraceEntity> obtenirDernieresTraces(int n) {
        EntityManagerFactory emf = null;
        EntityManager em = null;
        try {
            emf = Persistence.createEntityManagerFactory(PERSISTENCE_UNIT);
            em  = emf.createEntityManager();

            TypedQuery<TraceEntity> query = em.createQuery(
                "SELECT t FROM TraceEntity t ORDER BY t.dateOperation DESC",
                TraceEntity.class
            );
            query.setMaxResults(n);
            return query.getResultList();

        } catch (Exception e) {
            LOG.log(Level.SEVERE, "[CalcBean] Erreur lors de la récupération des traces", e);
            return List.of();
        } finally {
            if (em  != null && em.isOpen())   em.close();
            if (emf != null && emf.isOpen()) emf.close();
        }
    }

    // ─── Méthodes privées ────────────────────────────────────────────────────

    /**
     * Sauvegarde une TraceEntity dans la base SQLite via JPA.
     * Utilise RESOURCE_LOCAL (pas de transaction JTA sur GlassFish embedded JPA).
     */
    private void sauvegarderTrace(TraceEntity trace) {
        EntityManagerFactory emf = null;
        EntityManager em = null;
        try {
            emf = Persistence.createEntityManagerFactory(PERSISTENCE_UNIT);
            em  = emf.createEntityManager();

            em.getTransaction().begin();
            em.persist(trace);
            em.getTransaction().commit();

            LOG.info("[CalcBean] Trace sauvegardée avec ID : " + trace.getId());

        } catch (Exception e) {
            LOG.log(Level.SEVERE, "[CalcBean] Erreur lors de la sauvegarde de la trace", e);
            if (em != null && em.getTransaction().isActive()) {
                em.getTransaction().rollback();
            }
            // On ne relance pas l'exception : le calcul reste valide même si la trace échoue
        } finally {
            if (em  != null && em.isOpen())   em.close();
            if (emf != null && emf.isOpen()) emf.close();
        }
    }

    /**
     * Formate un double en chaîne lisible :
     *  - Si le résultat est un entier exact : "29" au lieu de "29.0"
     *  - Sinon : arrondi à 6 décimales significatives
     */
    private String formaterResultat(double valeur) {
        if (valeur == Math.floor(valeur) && !Double.isInfinite(valeur)) {
            return String.valueOf((long) valeur);
        }
        // Supprimer les zéros trailing inutiles
        String str = String.format("%.6f", valeur);
        str = str.replaceAll("0+$", "");
        str = str.replaceAll("\\.$", "");
        return str;
    }
}
