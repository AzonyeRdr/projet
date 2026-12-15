<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>

<!DOCTYPE html>
<html lang="fr">
<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Nouvelle consultation</title>
    <link
        href="${pageContext.request.contextPath}/assets/style.css"
        rel="stylesheet"
    >
    <script
        src="${pageContext.request.contextPath}/assets/consultation.js"
        defer
    ></script>
</head>
<body>
    <header class="topbar">
        <a class="brand" href="${pageContext.request.contextPath}/">
            Antécédents <span>Médicaux</span>
        </a>
        <a class="logout" href="${pageContext.request.contextPath}/auth/logout">
            Déconnexion
        </a>
    </header>

    <main class="container">
        <a
            class="back"
            href="${pageContext.request.contextPath}/patient/detail?idUtilisateur=${patientDetail.idUtilisateur}"
        >
            ← Fiche patient
        </a>

        <span class="badge">CONSULTATION</span>
        <h1>Nouvelle consultation</h1>

        <c:if test="${not empty error}">
            <p class="alert" role="alert">
                <c:out value="${error}" />
            </p>
        </c:if>

        <c:if test="${not empty patientDetail}">
            <p>
                Patient :
                <strong>
                    <c:out value="${patientDetail.prenom} ${patientDetail.nom}" />
                </strong>
            </p>

            <form
                class="detail-card medical-form"
                method="post"
                action="${pageContext.request.contextPath}/consultations/create"
            >
                <input
                    type="hidden"
                    name="idPatient"
                    value="${patientDetail.idUtilisateur}"
                >

                <div class="form-grid">
                    <label>
                        Établissement existant
                        <select name="idEtablissement">
                            <option value="">Choisir…</option>
                            <c:forEach items="${etablissements}" var="e">
                                <option value="${e.id}">
                                    <c:out value="${e.nom}" />
                                </option>
                            </c:forEach>
                        </select>
                    </label>

                    <label>
                        Ou nouvel établissement
                        <input
                            name="nouvelEtablissement"
                            maxlength="150"
                            placeholder="Nom de l'établissement"
                        >
                    </label>

                    <label>
                        Température (°C)
                        <input
                            name="temperature"
                            type="number"
                            min="25"
                            max="45"
                            step="0.1"
                        >
                    </label>

                    <label>
                        Fréquence cardiaque (BPM)
                        <input name="bpm" type="number" min="1" max="300">
                    </label>

                    <label>
                        Tension artérielle
                        <input
                            name="tension"
                            maxlength="30"
                            placeholder="Ex. 120/80"
                        >
                    </label>
                </div>

                <h2>Ordonnance (facultative)</h2>

                <div class="prescription-lines" id="prescription-lines">
                    <div class="prescription-line" data-prescription-line>
                        <label>
                            Médicament <span data-line-number>1</span>
                            <input name="medoc" maxlength="200" aria-label="Médicament 1">
                        </label>
                        <label>
                            Posologie <span data-line-number>1</span>
                            <input name="posologie" maxlength="500" aria-label="Posologie 1">
                        </label>
                        <button
                            class="button secondary"
                            type="button"
                            data-remove-prescription
                            aria-label="Supprimer la ligne 1"
                            hidden
                        >Supprimer</button>
                    </div>
                </div>
                <template id="prescription-line-template">
                    <div class="prescription-line" data-prescription-line>
                        <label>
                            Médicament <span data-line-number></span>
                            <input name="medoc" maxlength="200">
                        </label>
                        <label>
                            Posologie <span data-line-number></span>
                            <input name="posologie" maxlength="500">
                        </label>
                        <button
                            class="button secondary"
                            type="button"
                            data-remove-prescription
                        >Supprimer</button>
                    </div>
                </template>
                <button class="button secondary" type="button" id="add-prescription-line">
                    Ajouter un médicament
                </button>

                <button type="submit">Enregistrer la consultation</button>
            </form>
        </c:if>
    </main>
</body>
</html>
