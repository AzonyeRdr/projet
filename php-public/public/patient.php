<?php

declare(strict_types=1);

function envValue(string $name, string $fallback): string
{
    $value = getenv($name);
    return $value === false || trim($value) === '' ? $fallback : trim($value);
}

function e(mixed $value): string
{
    return htmlspecialchars((string) ($value ?? ''), ENT_QUOTES | ENT_SUBSTITUTE, 'UTF-8');
}

$patientId = trim((string) filter_input(INPUT_GET, 'idPatient', FILTER_UNSAFE_RAW));
$error = null;
$patient = null;
$consultations = [];
$prescriptions = [];

if (!preg_match('/^(?:[1-9][0-9]*|[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[1-5][0-9a-fA-F]{3}-[89abAB][0-9a-fA-F]{3}-[0-9a-fA-F]{12})$/', $patientId)) {
    http_response_code(400);
    $error = 'Identifiant patient manquant ou invalide.';
} else {
    try {
        $apiBaseUrl = rtrim(envValue('MEDICAL_API_BASE_URL', 'http://127.0.0.1:8080/Am'), '/');
        $apiUrl = $apiBaseUrl . '/api/patient/history?' . http_build_query(['idPatient' => $patientId]);
        $context = stream_context_create(['http' => [
            'method' => 'GET',
            'header' => "Accept: application/json\r\nConnection: close\r\n",
            'timeout' => 5,
            'ignore_errors' => true,
        ]]);
        $json = file_get_contents($apiUrl, false, $context);
        if ($json === false) {
            throw new RuntimeException('L’API médicale ne répond pas.');
        }
        $statusLine = $http_response_header[0] ?? '';
        if (!preg_match('/\s2\d\d\s/', $statusLine)) {
            throw new RuntimeException('L’API médicale a retourné une erreur: ' . $statusLine);
        }
        $data = json_decode($json, true, 512, JSON_THROW_ON_ERROR);
        if (isset($data['error'])) {
            http_response_code(404);
            $error = (string) $data['error'];
        } else {
            $patient = $data['patient'] ?? null;
            $consultations = $data['consultations'] ?? [];
            $prescriptions = $data['ordonnances'] ?? [];
            if (!is_array($patient) || !is_array($consultations) || !is_array($prescriptions))
                throw new RuntimeException('Réponse invalide de l’API médicale.');
        }
    } catch (Throwable $exception) {
        http_response_code(503);
        error_log($exception->getMessage());
        $error = 'Le service médical est temporairement indisponible.';
    }
}
?>
<!doctype html>
<html lang="fr">

<head>
    <meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Dossier médical du patient</title>
    <link rel="stylesheet" href="style.css">
</head>

<body>
    <header><strong>Antécédents <span>Médicaux</span></strong></header>
    <main>
        <?php if ($error !== null): ?>
            <section class="alert">
                <h1>Accès au dossier impossible</h1>
                <p><?= e($error) ?></p>
            </section>
        <?php else: ?>
            <p class="badge">DOSSIER PATIENT · PHP</p>
            <h1><?= e($patient['prenom']) ?> <?= e($patient['nom']) ?></h1>
            <p class="muted">Patient n° <?= e($patient['id']) ?> · Identifiant vital <?= e($patient['idVital'] ?: 'non renseigné') ?></p>

            <section>
                <h2>Consultations</h2>
                <?php if ($consultations === []): ?><p>Aucune consultation enregistrée.</p><?php else: ?>
                    <div class="table-wrap">
                        <table>
                            <thead>
                                <tr>
                                    <th>Date</th>
                                    <th>Médecin</th>
                                    <th>Établissement</th>
                                    <th>Température</th>
                                    <th>BPM</th>
                                    <th>Tension</th>
                                </tr>
                            </thead>
                            <tbody><?php foreach ($consultations as $consultation): ?><tr>
                                        <td><?= e($consultation['dateConsultation']) ?></td>
                                        <td><?= e($consultation['medecin']) ?></td>
                                        <td><?= e($consultation['etablissement']) ?></td>
                                        <td><?= e($consultation['temperature']) ?><?= $consultation['temperature'] !== null ? ' °C' : '' ?></td>
                                        <td><?= e($consultation['bpm']) ?></td>
                                        <td><?= e($consultation['tension']) ?></td>
                                    </tr><?php endforeach; ?></tbody>
                        </table>
                    </div>
                <?php endif; ?>
            </section>

            <section>
                <h2>Ordonnances</h2>
                <?php if ($prescriptions === []): ?><p>Aucune ordonnance enregistrée.</p><?php else: ?>
                    <?php foreach ($prescriptions as $prescription): ?><article>
                            <h3>Ordonnance du <?= e($prescription['date']) ?></h3>
                            <ul><?php foreach ($prescription['lignes'] as $line): ?>
                                    <li><strong><?= e($line['medoc']) ?></strong> — <?= e($line['posologie']) ?></li>
                                <?php endforeach; ?>
                            </ul>
                        </article><?php endforeach; ?>
                <?php endif; ?>
            </section>
        <?php endif; ?>
    </main>
</body>

</html>
