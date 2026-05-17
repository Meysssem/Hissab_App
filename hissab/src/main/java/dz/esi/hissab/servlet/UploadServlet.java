package dz.esi.hissab.servlet;

import dz.esi.hissab.ejb.CalcBean;
import dz.esi.hissab.ejb.OCRBean;
import dz.esi.hissab.entity.TraceEntity;

import jakarta.ejb.EJB;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.MultipartConfig;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.Part;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Servlet principal – Gestion de l'upload et orchestration du traitement.
 *
 * Flux de traitement :
 *   1. Réception du fichier uploadé (image ou PDF)
 *   2. Sauvegarde temporaire du fichier
 *   3. Appel OCRBean.extraireTexte() → texte brut
 *   4. Appel CalcBean.calculerEtSauvegarder() → résultat + trace DB
 *   5. Redirection vers index.jsp avec le résultat
 *
 * URL : /upload (POST)
 * URL : /upload (GET)  → consultation de l'historique
 */
@WebServlet(name = "UploadServlet", urlPatterns = {"/upload"})
@MultipartConfig(
    fileSizeThreshold = 1024 * 1024,      // 1 MB – seuil avant écriture disque
    maxFileSize       = 10 * 1024 * 1024, // 10 MB – taille max fichier
    maxRequestSize    = 15 * 1024 * 1024  // 15 MB – taille max requête
)
public class UploadServlet extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(UploadServlet.class.getName());

    /** Extensions de fichiers acceptées */
    private static final String[] EXTENSIONS_AUTORISEES = {
        ".jpg", ".jpeg", ".png", ".bmp", ".tiff", ".tif", ".gif", ".pdf"
    };

    /**
     * Injection des EJBs.
     * Note : Sur GlassFish 8, l'injection @EJB fonctionne dans les Servlets
     * si les EJBs sont dans le même WAR (EJB Lite).
     */
    @EJB
    private OCRBean ocrBean;

    @EJB
    private CalcBean calcBean;

    // ─── GET : Consultation de l'historique ──────────────────────────────────

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        LOG.info("[UploadServlet] GET /upload → historique");

        try {
            List<TraceEntity> historique = calcBean.obtenirHistorique();
            request.setAttribute("historique", historique);
            request.setAttribute("mode", "historique");
        } catch (Exception e) {
            LOG.log(Level.WARNING, "[UploadServlet] Erreur chargement historique", e);
            request.setAttribute("historique", List.of());
            request.setAttribute("erreur", "Impossible de charger l'historique : " + e.getMessage());
        }

        request.getRequestDispatcher("/WEB-INF/views/historique.jsp")
               .forward(request, response);
    }

    // ─── POST : Traitement de l'upload ───────────────────────────────────────

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        LOG.info("[UploadServlet] POST /upload → traitement fichier");

        request.setCharacterEncoding("UTF-8");

        // ── Étape 1 : Récupérer la partie fichier ────────────────────────────
        Part filePart;
        try {
            filePart = request.getPart("fichier");
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "[UploadServlet] Erreur récupération part multipart", e);
            retournerErreur(request, response, "Erreur lors de la réception du fichier : " + e.getMessage());
            return;
        }

        if (filePart == null || filePart.getSize() == 0) {
            retournerErreur(request, response, "Aucun fichier reçu. Veuillez sélectionner une image ou un PDF.");
            return;
        }

        // ── Étape 2 : Extraire le nom original du fichier ────────────────────
        String nomFichier = extraireNomFichier(filePart);
        LOG.info("[UploadServlet] Fichier reçu : " + nomFichier + " (" + filePart.getSize() + " octets)");

        // Vérification de l'extension
        if (!estExtensionAutorisee(nomFichier)) {
            retournerErreur(request, response,
                "Format de fichier non supporté. Formats acceptés : JPG, PNG, BMP, TIFF, GIF, PDF.");
            return;
        }

        // ── Étape 3 : Sauvegarder le fichier temporairement ─────────────────
        File fichierTemp = null;
        try {
            fichierTemp = creerFichierTemporaire(filePart, nomFichier);
            LOG.info("[UploadServlet] Fichier temporaire créé : " + fichierTemp.getAbsolutePath());
        } catch (IOException e) {
            LOG.log(Level.SEVERE, "[UploadServlet] Erreur création fichier temporaire", e);
            retournerErreur(request, response, "Erreur lors de la sauvegarde du fichier : " + e.getMessage());
            return;
        }

        String texteOcr     = null;
        TraceEntity trace   = null;
        String erreurMsg    = null;

        try {
            // ── Étape 4 : OCR ─────────────────────────────────────────────────
            LOG.info("[UploadServlet] Appel OCRBean...");
            texteOcr = ocrBean.extraireTexte(fichierTemp, nomFichier);
            LOG.info("[UploadServlet] Texte extrait : [" + texteOcr + "]");

            // ── Étape 5 : Calcul + Persistance ───────────────────────────────
            LOG.info("[UploadServlet] Appel CalcBean...");
            trace = calcBean.calculerEtSauvegarder(texteOcr, nomFichier);
            LOG.info("[UploadServlet] Résultat : " + trace.getExpression() + " = " + trace.getResultat());

        } catch (Exception e) {
            LOG.log(Level.WARNING, "[UploadServlet] Erreur traitement : " + e.getMessage(), e);
            erreurMsg = e.getMessage();
        } finally {
            // Nettoyage du fichier temporaire dans tous les cas
            if (fichierTemp != null && fichierTemp.exists()) {
                boolean supprime = fichierTemp.delete();
                LOG.info("[UploadServlet] Fichier temporaire supprimé : " + supprime);
            }
        }

        // ── Étape 6 : Préparer la réponse vers index.jsp ─────────────────────
        request.setAttribute("nomFichier", nomFichier);
        request.setAttribute("texteOcr", texteOcr);

        if (erreurMsg != null) {
            request.setAttribute("erreur", erreurMsg);
        } else {
            request.setAttribute("trace", trace);
            request.setAttribute("expression", trace.getExpression());
            request.setAttribute("resultat",   trace.getResultat());
        }

        // Charger les dernières traces pour afficher dans le tableau
        try {
            List<TraceEntity> dernieres = calcBean.obtenirDernieresTraces(10);
            request.setAttribute("dernieresTraces", dernieres);
        } catch (Exception e) {
            LOG.log(Level.WARNING, "[UploadServlet] Impossible de charger les traces récentes", e);
        }

        request.getRequestDispatcher("/index.jsp").forward(request, response);
    }

    // ─── Méthodes utilitaires privées ────────────────────────────────────────

    /**
     * Extrait le nom de fichier depuis le header Content-Disposition de la Part.
     * Compatible avec les différents navigateurs (Firefox, Chrome, Safari).
     */
    private String extraireNomFichier(Part part) {
        String contentDisposition = part.getHeader("content-disposition");
        if (contentDisposition == null) return "upload_inconnu";

        for (String token : contentDisposition.split(";")) {
            token = token.trim();
            if (token.startsWith("filename")) {
                // Extrait la valeur entre guillemets
                String nomComplet = token.substring(token.indexOf('=') + 1).trim()
                                        .replace("\"", "");
                // Sur Windows, le chemin complet peut être envoyé
                if (nomComplet.contains("\\")) {
                    nomComplet = nomComplet.substring(nomComplet.lastIndexOf('\\') + 1);
                }
                if (nomComplet.contains("/")) {
                    nomComplet = nomComplet.substring(nomComplet.lastIndexOf('/') + 1);
                }
                return nomComplet.isEmpty() ? "upload_inconnu" : nomComplet;
            }
        }
        return "upload_inconnu";
    }

    /**
     * Vérifie si l'extension du fichier est dans la liste autorisée.
     */
    private boolean estExtensionAutorisee(String nomFichier) {
        String nom = nomFichier.toLowerCase();
        for (String ext : EXTENSIONS_AUTORISEES) {
            if (nom.endsWith(ext)) return true;
        }
        return false;
    }

    /**
     * Sauvegarde le fichier uploadé dans le répertoire temporaire système.
     *
     * @param part       Part multipart contenant le fichier
     * @param nomFichier nom original du fichier
     * @return objet File pointant vers le fichier temporaire
     */
    private File creerFichierTemporaire(Part part, String nomFichier) throws IOException {
        // Déterminer l'extension
        String extension = "";
        int dotIndex = nomFichier.lastIndexOf('.');
        if (dotIndex >= 0) {
            extension = nomFichier.substring(dotIndex); // ex: ".png"
        }

        // Créer un fichier temporaire unique dans /tmp
        Path tempPath = Files.createTempFile("hissab_", extension);
        File fichierTemp = tempPath.toFile();

        // Copier le flux de la Part vers le fichier temporaire
        try (InputStream inputStream = part.getInputStream()) {
            Files.copy(inputStream, tempPath, StandardCopyOption.REPLACE_EXISTING);
        }

        return fichierTemp;
    }

    /**
     * Redirige vers index.jsp avec un message d'erreur.
     */
    private void retournerErreur(HttpServletRequest request,
                                  HttpServletResponse response,
                                  String message) throws ServletException, IOException {
        LOG.warning("[UploadServlet] Erreur renvoyée à l'utilisateur : " + message);
        request.setAttribute("erreur", message);
        request.getRequestDispatcher("/index.jsp").forward(request, response);
    }
}
