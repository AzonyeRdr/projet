<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="fr">
	<head>
		<meta charset="utf-8"/>
		<meta content="width=device-width, initial-scale=1" name="viewport"/>
		<title>Compte patient</title>
		<link href="${pageContext.request.contextPath}/assets/style.css" rel="stylesheet"/>
	</head>
	<body>
		<main class="container narrow">
			<a class="back" href="${pageContext.request.contextPath}/patients">&larr; Liste des patients</a>
			<section class="form-card">
				<span class="badge">GESTION PATIENT</span>
				<h1><c:choose><c:when test="${patientUser.id > 0}">Modifier le patient</c:when><c:otherwise>Ajouter un patient</c:otherwise></c:choose></h1>
				<c:if test="${not empty error}">
					<p class="alert" role="alert">${error}</p>
				</c:if>
				<form action="${formAction}" method="post">
					<c:if test="${patientUser.id > 0}">
						<input name="idUtilisateur" type="hidden" value="${patientUser.id}"/>
					</c:if>
					<label for="prenom">Pr&eacute;nom</label>
					<input id="prenom" maxlength="50" name="prenom" required="" type="text"
						value="${empty prenom ? patientUser.prenom : prenom}"/>
					<label for="nom">Nom</label>
					<input id="nom" maxlength="50" name="nom" required="" type="text"
						value="${empty nom ? patientUser.nom : nom}"/>
					<label for="email">Email</label>
					<input id="email" autocomplete="email" maxlength="254" name="email" required="" type="email"
						value="${empty email ? patientUser.email : email}"/>
					<label for="password">Mot de passe</label>
					<input id="password" autocomplete="new-password" minlength="8" name="password" type="password" <c:if test="${patientUser.id == 0}">required=""</c:if>/>
					<c:if test="${patientUser.id > 0}"><small>Laissez vide pour conserver le mot de passe actuel.</small></c:if>
					<button type="submit">Enregistrer</button>
				</form>
			</section>
		</main>
	</body>
</html>
