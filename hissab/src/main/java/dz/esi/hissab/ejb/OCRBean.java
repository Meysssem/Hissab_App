package dz.esi.hissab.ejb;

import jakarta.ejb.Stateless;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.logging.Level;
import java.util.logging.Logger;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * EJB Stateless – Composant OCR
 *
 * Responsabilité : envoyer un fichier image ou PDF à l'API OCR.space
 * et retourner le texte extrait brut.
 *
 * API OCR.space documentation : https://ocr.space/ocrapi
 * Clé gratuite : helloworld  (limitée à ~500 req/mois)
 */
@Stateless
public class OCRBean {

    private static final Logger LOG = Logger.getLogger(OCRBean.class.getName());

    /** Endpoint OCR.space */
    private static final String OCR_API_URL = "https://api.ocr.space/parse/image";

    /**
     * Clé API OCR.space.
     * Remplacez par votre clé personnelle obtenue sur https://ocr.space/ocrapi
     * La clé "helloworld" est gratuite mais limitée.
     */
    private static final String API_KEY = "helloworld";

    /** Limite multipart en octets (~10 Mo) */
    private static final int MAX_FILE_SIZE = 10 * 1024 * 1024;

    /**
     * Extrait le texte d'un fichier (image PNG/JPG/BMP/TIFF ou PDF).
     *
     * @param fichier  fichier temporaire uploadé
     * @param nomFichier nom original (utilisé pour détecter l'extension)
     * @return texte extrait par OCR (brut)
     * @throws IOException en cas d'erreur réseau ou API
     */
    public String extraireTexte(File fichier, String nomFichier) throws IOException {

        LOG.info("[OCRBean] Envoi du fichier à OCR.space : " + nomFichier);

        if (fichier == null || !fichier.exists()) {
            throw new IOException("Fichier introuvable : " + nomFichier);
        }

        // Détection du type MIME selon l'extension
        String mimeType = detecterMimeType(nomFichier);
        LOG.info("[OCRBean] Type MIME détecté : " + mimeType);

        // Multipart boundary aléatoire
        String boundary = "----HissabBoundary" + System.currentTimeMillis();

        // Ouverture de la connexion HTTP
        URL url = new URL(OCR_API_URL);
        HttpURLConnection connection = (HttpURLConnection) url.openConnection();
        connection.setDoOutput(true);
        connection.setRequestMethod("POST");
        connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
        connection.setConnectTimeout(30_000);
        connection.setReadTimeout(60_000);

        // Construction du corps multipart
        try (DataOutputStream dos = new DataOutputStream(connection.getOutputStream())) {

            // Champ : apikey
            ecrireChampTexte(dos, boundary, "apikey", API_KEY);

            // Champ : language (fra pour le français, eng pour l'anglais)
            // Les expressions mathématiques sont mieux reconnues avec eng
            ecrireChampTexte(dos, boundary, "language", "eng");

            // Champ : isOverlayRequired (false = réponse plus légère)
            ecrireChampTexte(dos, boundary, "isOverlayRequired", "false");

            // Champ : detectOrientation
            ecrireChampTexte(dos, boundary, "detectOrientation", "true");

            // Champ : scale (améliore la reconnaissance sur petites images)
            ecrireChampTexte(dos, boundary, "scale", "true");

            // Champ : OCREngine (1 = rapide, 2 = meilleur pour formules)
            ecrireChampTexte(dos, boundary, "OCREngine", "2");

            // Champ : fichier (binaire)
            ecrireFichier(dos, boundary, "file", nomFichier, mimeType, fichier);

            // Fin du multipart
            dos.writeBytes("--" + boundary + "--\r\n");
            dos.flush();
        }

        // Lecture de la réponse HTTP
        int codeReponse = connection.getResponseCode();
        LOG.info("[OCRBean] Code réponse HTTP : " + codeReponse);

        StringBuilder reponse = new StringBuilder();
        try (BufferedReader br = new BufferedReader(
                new InputStreamReader(
                        codeReponse == 200
                                ? connection.getInputStream()
                                : connection.getErrorStream(),
                        "UTF-8"))) {
            String ligne;
            while ((ligne = br.readLine()) != null) {
                reponse.append(ligne);
            }
        }

        String jsonBrut = reponse.toString();
        LOG.info("[OCRBean] Réponse JSON brute (extrait) : "
                + jsonBrut.substring(0, Math.min(jsonBrut.length(), 300)));

        return parserReponseOCR(jsonBrut);
    }

    // ─── Méthodes privées ────────────────────────────────────────────────────

    /**
     * Parse la réponse JSON de OCR.space et extrait le texte reconnu.
     */
    private String parserReponseOCR(String jsonBrut) throws IOException {

        JSONObject json = new JSONObject(jsonBrut);

        // Vérification de l'état de la requête
        boolean isErrored = json.optBoolean("IsErroredOnProcessing", false);
        if (isErrored) {
            String erreur = json.optString("ErrorMessage", "Erreur OCR inconnue");
            LOG.severe("[OCRBean] Erreur API OCR.space : " + erreur);
            throw new IOException("Erreur OCR.space : " + erreur);
        }

        // Extraction du texte depuis ParsedResults
        JSONArray parsedResults = json.optJSONArray("ParsedResults");
        if (parsedResults == null || parsedResults.isEmpty()) {
            throw new IOException("OCR.space n'a retourné aucun résultat.");
        }

        StringBuilder texteTotal = new StringBuilder();
        for (int i = 0; i < parsedResults.length(); i++) {
            JSONObject result = parsedResults.getJSONObject(i);
            String texte = result.optString("ParsedText", "");
            texteTotal.append(texte).append(" ");
        }

        String texteFinal = texteTotal.toString().trim();
        LOG.info("[OCRBean] Texte extrait par OCR : [" + texteFinal + "]");

        if (texteFinal.isEmpty()) {
            throw new IOException("OCR.space n'a pas pu lire de texte dans le fichier.");
        }

        return texteFinal;
    }

    /**
     * Écrit un champ texte dans le flux multipart.
     */
    private void ecrireChampTexte(DataOutputStream dos, String boundary,
                                   String nomChamp, String valeur) throws IOException {
        dos.writeBytes("--" + boundary + "\r\n");
        dos.writeBytes("Content-Disposition: form-data; name=\"" + nomChamp + "\"\r\n");
        dos.writeBytes("\r\n");
        dos.writeBytes(valeur + "\r\n");
    }

    /**
     * Écrit un fichier binaire dans le flux multipart.
     */
    private void ecrireFichier(DataOutputStream dos, String boundary,
                                String nomChamp, String nomFichier,
                                String mimeType, File fichier) throws IOException {
        dos.writeBytes("--" + boundary + "\r\n");
        dos.writeBytes("Content-Disposition: form-data; name=\"" + nomChamp
                + "\"; filename=\"" + nomFichier + "\"\r\n");
        dos.writeBytes("Content-Type: " + mimeType + "\r\n");
        dos.writeBytes("\r\n");

        byte[] buffer = new byte[4096];
        int lu;
        try (FileInputStream fis = new FileInputStream(fichier)) {
            while ((lu = fis.read(buffer)) != -1) {
                dos.write(buffer, 0, lu);
            }
        }
        dos.writeBytes("\r\n");
    }

    /**
     * Détermine le type MIME à partir de l'extension du fichier.
     */
    private String detecterMimeType(String nomFichier) {
        String nom = nomFichier.toLowerCase();
        if (nom.endsWith(".pdf"))  return "application/pdf";
        if (nom.endsWith(".png"))  return "image/png";
        if (nom.endsWith(".jpg") || nom.endsWith(".jpeg")) return "image/jpeg";
        if (nom.endsWith(".bmp"))  return "image/bmp";
        if (nom.endsWith(".tif") || nom.endsWith(".tiff")) return "image/tiff";
        if (nom.endsWith(".gif"))  return "image/gif";
        // Par défaut
        return "application/octet-stream";
    }
}
