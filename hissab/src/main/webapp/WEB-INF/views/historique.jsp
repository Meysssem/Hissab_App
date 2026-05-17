<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ page import="dz.esi.hissab.entity.TraceEntity" %>
<%@ page import="java.util.List" %>
<%@ page import="java.text.SimpleDateFormat" %>
<!DOCTYPE html>
<html lang="fr">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>HISSAB – Historique complet</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/css/style.css">
</head>
<body>

<header class="header">
    <div class="header-inner">
        <div class="logo">
            <span class="logo-icon">∑</span>
            <div>
                <h1>HISSAB</h1>
                <p>Historique des calculs</p>
            </div>
        </div>
        <nav>
            <a href="${pageContext.request.contextPath}/" class="nav-link">Accueil</a>
            <a href="${pageContext.request.contextPath}/upload" class="nav-link active">Historique</a>
        </nav>
    </div>
</header>

<main class="container">

    <%
        List<TraceEntity> historique =
            (List<TraceEntity>) request.getAttribute("historique");
        String erreur = (String) request.getAttribute("erreur");
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy HH:mm:ss");
    %>

    <% if (erreur != null) { %>
    <section class="card error-card">
        <p>❌ <%= erreur %></p>
    </section>
    <% } %>

    <section class="card history-card">
        <div class="history-header">
            <h2>📋 Historique complet des opérations</h2>
            <a href="${pageContext.request.contextPath}/" class="btn btn-primary">+ Nouveau calcul</a>
        </div>

        <% if (historique == null || historique.isEmpty()) { %>
        <div class="empty-state">
            <p>🔍 Aucune opération enregistrée.</p>
            <p>Commencez par uploader une image contenant une expression mathématique.</p>
            <a href="${pageContext.request.contextPath}/" class="btn btn-primary">Calculer maintenant</a>
        </div>
        <% } else { %>

        <p class="count-info"><strong><%= historique.size() %></strong> opération(s) enregistrée(s)</p>

        <div class="table-wrapper">
            <table class="history-table full-table">
                <thead>
                    <tr>
                        <th>#</th>
                        <th>Expression</th>
                        <th>Résultat</th>
                        <th>Texte OCR brut</th>
                        <th>Fichier</th>
                        <th>Date &amp; Heure</th>
                    </tr>
                </thead>
                <tbody>
                    <% for (TraceEntity t : historique) { %>
                    <tr>
                        <td class="id-cell"><%= t.getId() %></td>
                        <td class="expr-cell"><code><%= t.getExpression() %></code></td>
                        <td class="res-cell"><strong><%= t.getResultat() %></strong></td>
                        <td class="ocr-cell">
                            <small>
                                <% String ocr = t.getTexteOcr();
                                   if (ocr != null && ocr.length() > 60) {
                                       ocr = ocr.substring(0, 60) + "…";
                                   }
                                %>
                                <%= ocr != null ? ocr : "—" %>
                            </small>
                        </td>
                        <td class="file-cell"><small><%= t.getFichier() != null ? t.getFichier() : "—" %></small></td>
                        <td class="date-cell"><small><%= sdf.format(t.getDateOperation()) %></small></td>
                    </tr>
                    <% } %>
                </tbody>
            </table>
        </div>
        <% } %>
    </section>

</main>

<footer class="footer">
    <p>HISSAB &mdash; Projet Architecture Logicielle &mdash; ESI SIQ 2025/2026</p>
</footer>

</body>
</html>
