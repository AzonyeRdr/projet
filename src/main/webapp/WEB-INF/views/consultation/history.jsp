<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>

<!DOCTYPE html>
<html lang="fr">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Dossier médical</title>
    <link
        href="${pageContext.request.contextPath}/assets/style.css"
        rel="stylesheet"
    >
</head>
<body>
    <header class="topbar">
        <a class="brand" href="${pageContext.request.contextPath}/">
            Antécédents <span>Médicaux</span>
        </a>
    </header>

    <main class="container">
        <c:if test="${not empty error}">
            <p class="alert" role="alert">
                <c:out value="${error}" />
            </p>
        </c:if>

        <c:if test="${not empty patientDetail}">
            <span class="badge">DOSSIER MÉDICAL</span>
            <h1>
                <c:out value="${patientDetail.prenom} ${patientDetail.nom}" />
            </h1>

            <c:if test="${not empty message}">
                <p class="success">
                    <c:out value="${message}" />
                </p>
            </c:if>

            <section class="detail-card">
                <h2>Consultations</h2>

                <c:choose>
                    <c:when test="${empty consultations}">
                        <p>Aucune consultation.</p>
                    </c:when>
                    <c:otherwise>
                        <div class="table-wrap">
                            <table>
                                <thead>
                                    <tr>
                                        <th>Date</th>
                                        <th>Médecin</th>
                                        <th>Établissement</th>
                                        <th>Temp.</th>
                                        <th>BPM</th>
                                        <th>Tension</th>
                                    </tr>
                                </thead>
                                <tbody>
                                    <c:forEach items="${consultations}" var="item">
                                        <tr>
                                            <td>
                                                <c:out value="${item.dateConsultation}" />
                                            </td>
                                            <td>
                                                <c:out value="${item.medecinNom}" />
                                            </td>
                                            <td>
                                                <c:out value="${item.etablissementNom}" />
                                            </td>
                                            <td>
                                                <c:out value="${item.temperature}" />
                                            </td>
                                            <td>
                                                <c:out value="${item.bpm}" />
                                            </td>
                                            <td>
                                                <c:out value="${item.tension}" />
                                            </td>
                                        </tr>
                                    </c:forEach>
                                </tbody>
                            </table>
                        </div>
                    </c:otherwise>
                </c:choose>
            </section>

            <section class="detail-card">
                <h2>Ordonnances</h2>

                <c:choose>
                    <c:when test="${empty ordonnances}">
                        <p>Aucune ordonnance.</p>
                    </c:when>
                    <c:otherwise>
                        <c:forEach items="${ordonnances}" var="ordonnance">
                            <article class="prescription">
                                <h3>
                                    Ordonnance du
                                    <c:out value="${ordonnance.date}" />
                                </h3>
                                <ul>
                                    <c:forEach items="${ordonnance.lignes}" var="line">
                                        <li>
                                            <strong>
                                                <c:out value="${line.medoc}" />
                                            </strong>
                                            —
                                            <c:out value="${line.posologie}" />
                                        </li>
                                    </c:forEach>
                                </ul>
                            </article>
                        </c:forEach>
                    </c:otherwise>
                </c:choose>
            </section>
        </c:if>
    </main>
</body>
</html>
