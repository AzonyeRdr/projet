<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="fr">
 <head>
  <meta charset="utf-8"/>
  <meta content="width=device-width, initial-scale=1" name="viewport"/>
  <title>
   Antecedent M&eacute;dical
  </title>
  <link href="${pageContext.request.contextPath}/assets/style.css" rel="stylesheet"/>
 </head>
 <body>
  <main class="container hero">
   <span class="badge">
    ANT&Eacute;C&Eacute;DENTS M&Eacute;DICAUX
   </span>
   <h1>
    Votre sant&eacute;,
    <span>
     bien accompagn&eacute;e.
    </span>
   </h1>
   <p class="lead">
    Acc&eacute;dez &agrave; votre espace personnel ou g&eacute;rez les dossiers patients en toute simplicit&eacute;.
   </p>
   <div class="actions">
    <a class="button-link" href="${pageContext.request.contextPath}/auth/login">
     Se connecter
    </a>
    <a class="button-link secondary" href="${pageContext.request.contextPath}/auth/register">
     Cr&eacute;er un compte
    </a>
   </div>
   <section class="broker-card" aria-labelledby="broker-title">
    <div class="broker-heading">
     <div>
      <span class="eyebrow">MESSAGERIE INTERNE</span>
      <h2 id="broker-title">Message broker</h2>
     </div>
     <span class="broker-status"><span></span>${brokerStatus}</span>
    </div>
    <p class="broker-description">RabbitMQ diffuse les événements durables de l’application et déclenche la génération des QR codes.</p>
    <ul class="broker-messages">
     <c:forEach var="message" items="${brokerMessages}">
      <li><span class="broker-topic">${message.topic()}</span><span>${message.content()}</span></li>
     </c:forEach>
    </ul>
   </section>
  </main>
 </body>
</html>
