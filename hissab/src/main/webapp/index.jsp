<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="dz.esi.hissab.entity.TraceEntity" %>
<%@ page import="java.util.List" %>
<%@ page import="java.text.SimpleDateFormat" %>
<!DOCTYPE html>
<html lang="fr">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>HISSAB – Calculatrice OCR</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>

<!-- ════════════════════════════════════════════════════════ HEADER -->
<header class="header">
    <div class="header-inner">
        <div class="logo">
            <span class="logo-icon">∑</span>
            <div>
                <h1>HISSAB</h1>
                <p>Calculatrice intelligente par OCR</p>
            </div>
        </div>
        <nav>
            <a href="${pageContext.request.contextPath}/" class="nav-link active">Accueil</a>
            <a href="${pageContext.request.contextPath}/upload" class="nav-link">Historique</a>
        </nav>
    </div>
</header>

<!-- ════════════════════════════════════════════════════════ MAIN -->
<main class="container">

    <!-- ─── Bloc d'introduction ───────────────────────────────────── -->
    <section class="intro-card">
        <h2>Comment ça marche ?</h2>
        <div class="steps">
            <div class="step">
                <span class="step-num">1</span>
                <p>Uploadez une <strong>image</strong> ou un <strong>PDF</strong> contenant une expression arithmétique</p>
            </div>
            <div class="step-arrow">→</div>
            <div class="step">
                <span class="step-num">2</span>
                <p>L'OCR extrait automatiquement le texte via <strong>OCR.space API</strong></p>
            </div>
            <div class="step-arrow">→</div>
            <div class="step">
                <span class="step-num">3</span>
                <p>L'expression est évaluée par <strong>exp4j</strong> et la trace est sauvegardée</p>
            </div>
        </div>
    </section>

    <!-- ─── Formulaire d'upload ───────────────────────────────────── -->
    <section class="card upload-card">
        <h2>📤 Uploader un fichier</h2>
        <p class="subtitle">Formats acceptés : JPG, PNG, BMP, TIFF, GIF, PDF (max 10 Mo)</p>

        <form action="${pageContext.request.contextPath}/upload"
              method="POST"
              enctype="multipart/form-data"
              id="uploadForm">

            <div class="drop-zone" id="dropZone">
                <div class="drop-icon">📁</div>
                <p>Glissez-déposez votre fichier ici</p>
                <p class="drop-sub">ou</p>
                <label for="fichierInput" class="btn btn-secondary">Choisir un fichier</label>
                <input type="file"
                       id="fichierInput"
                       name="fichier"
                       accept=".jpg,.jpeg,.png,.bmp,.tiff,.tif,.gif,.pdf"
                       style="display:none"
                       onchange="afficherFichierChoisi(this)">
                <p id="fichierChoisi" class="fichier-nom"></p>
            </div>

            <div class="form-actions">
                <button type="submit" class="btn btn-primary" id="btnCalculer">
                    ⚡ Extraire &amp; Calculer
                </button>
            </div>

        </form>
    </section>

    <!-- ─── Zone de résultat (visible seulement après un calcul) ──── -->
    <%
        String erreur     = (String) request.getAttribute("erreur");
        String expression = (String) request.getAttribute("expression");
        String resultat   = (String) request.getAttribute("resultat");
        String texteOcr   = (String) request.getAttribute("texteOcr");
        String nomFichier = (String) request.getAttribute("nomFichier");

        boolean aResultat = (expression != null && resultat != null);
        boolean aErreur   = (erreur != null);
    %>

    <% if (aErreur) { %>
    <section class="card result-card error-card">
        <h2>❌ Erreur</h2>
        <div class="error-box">
            <p><strong>Une erreur est survenue :</strong></p>
            <p><%= erreur %></p>
            <% if (texteOcr != null) { %>
            <hr>
            <p><strong>Texte OCR extrait :</strong> <code><%= texteOcr %></code></p>
            <% } %>
        </div>
        <div class="tips">
            <p><strong>Conseils :</strong></p>
            <ul>
                <li>Assurez-vous que l'image est nette et lisible</li>
                <li>L'expression doit être bien contrastée (noir sur blanc)</li>
                <li>Exemples valides : <code>5 + 2 * 6 - 3</code>, <code>12 / 4 + 8</code></li>
            </ul>
        </div>
    </section>
    <% } %>

    <% if (aResultat) { %>
    <section class="card result-card success-card">
        <h2>✅ Résultat du calcul</h2>

        <div class="result-grid">
            <div class="result-item">
                <span class="result-label">📂 Fichier analysé</span>
                <span class="result-value file-name"><%= nomFichier != null ? nomFichier : "—" %></span>
            </div>

            <% if (texteOcr != null) { %>
            <div class="result-item">
                <span class="result-label">🔍 Texte OCR extrait</span>
                <span class="result-value ocr-text"><%= texteOcr %></span>
            </div>
            <% } %>

            <div class="result-item highlight">
                <span class="result-label">🧮 Expression détectée</span>
                <span class="result-value expression"><%= expression %></span>
            </div>

            <div class="result-item highlight-big">
                <span class="result-label">= Résultat</span>
                <span class="result-value big-result"><%= resultat %></span>
            </div>
        </div>

        <p class="trace-saved">✔ Trace sauvegardée en base de données</p>
    </section>
    <% } %>

    <!-- ─── Tableau des dernières traces ──────────────────────────── -->
    <%
        List<TraceEntity> dernieres =
            (List<TraceEntity>) request.getAttribute("dernieresTraces");
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss");
    %>

    <% if (dernieres != null && !dernieres.isEmpty()) { %>
    <section class="card history-card">
        <div class="history-header">
            <h2>📋 Dernières opérations</h2>
            <a href="${pageContext.request.contextPath}/upload" class="btn btn-ghost">Tout voir</a>
        </div>

        <div class="table-wrapper">
            <table class="history-table">
                <thead>
                    <tr>
                        <th>#</th>
                        <th>Expression</th>
                        <th>Résultat</th>
                        <th>Fichier</th>
                        <th>Date</th>
                    </tr>
                </thead>
                <tbody>
                    <% for (TraceEntity t : dernieres) { %>
                    <tr>
                        <td class="id-cell"><%= t.getId() %></td>
                        <td class="expr-cell"><code><%= t.getExpression() %></code></td>
                        <td class="res-cell"><strong><%= t.getResultat() %></strong></td>
                        <td class="file-cell"><small><%= t.getFichier() != null ? t.getFichier() : "—" %></small></td>
                        <td class="date-cell"><small><%= sdf.format(t.getDateOperation()) %></small></td>
                    </tr>
                    <% } %>
                </tbody>
            </table>
        </div>
    </section>
    <% } %>

</main>

<!-- ════════════════════════════════════════════════════════ FOOTER -->
<footer class="footer">
    <p>HISSAB &mdash; Projet Architecture Logicielle &mdash; ESI SIQ 2025/2026</p>
    <p><small>Composants : <strong>OCRBean</strong> | <strong>CalcBean</strong> | JPA/SQLite | exp4j</small></p>
</footer>

<!-- ════════════════════════════════════════════════════════ SCRIPTS -->
<script>
    // Afficher le nom du fichier sélectionné
    function afficherFichierChoisi(input) {
        const label = document.getElementById('fichierChoisi');
        if (input.files && input.files[0]) {
            label.textContent = '✔ ' + input.files[0].name;
            label.style.color = '#27ae60';
        }
    }

    // Drag & Drop
    const dropZone = document.getElementById('dropZone');
    const fileInput = document.getElementById('fichierInput');

    dropZone.addEventListener('dragover', (e) => {
        e.preventDefault();
        dropZone.classList.add('drag-over');
    });

    dropZone.addEventListener('dragleave', () => {
        dropZone.classList.remove('drag-over');
    });

    dropZone.addEventListener('drop', (e) => {
        e.preventDefault();
        dropZone.classList.remove('drag-over');
        const files = e.dataTransfer.files;
        if (files.length > 0) {
            fileInput.files = files;
            afficherFichierChoisi(fileInput);
        }
    });

    // Désactiver le bouton pendant le traitement
    document.getElementById('uploadForm').addEventListener('submit', function() {
        const btn = document.getElementById('btnCalculer');
        btn.disabled = true;
        btn.textContent = '⏳ Traitement en cours...';
    });
</script>

</body>
</html>
